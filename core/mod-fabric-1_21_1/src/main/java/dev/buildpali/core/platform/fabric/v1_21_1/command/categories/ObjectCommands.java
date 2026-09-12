package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.object.VoxelInstanceSegmenter;
import dev.buildpali.core.logic.object.VoxelObjectModifier;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.util.RaycastHelper;
import net.minecraft.block.BlockState;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/**
 * World Objectification commands (/bp object scan, select, target, move, rotate, flip, clone, delete, replace, recipe, info).
 */
public final class ObjectCommands {
    private ObjectCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> obj = CommandManager.literal("object")
            .executes(ctx -> {
                say(ctx.getSource(), "msg.object.usage");
                return 1;
            });

        // /bp object scan [radius]
        obj.then(CommandManager.literal("scan")
            .executes(ctx -> executeScan(ctx, 15))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(5, 50))
                .executes(ctx -> executeScan(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));

        // /bp object list
        obj.then(CommandManager.literal("list")
            .executes(ObjectCommands::executeList));

        // /bp object select <id>
        obj.then(CommandManager.literal("select")
            .then(CommandManager.argument("id", StringArgumentType.string())
                .executes(ctx -> executeSelect(ctx, StringArgumentType.getString(ctx, "id")))));

        // /bp object target
        obj.then(CommandManager.literal("target")
            .executes(ObjectCommands::executeTarget));

        // /bp object next
        obj.then(CommandManager.literal("next")
            .executes(ObjectCommands::executeNext));

        // /bp object prev
        obj.then(CommandManager.literal("prev")
            .executes(ObjectCommands::executePrev));

        // /bp object deselect
        obj.then(CommandManager.literal("deselect")
            .executes(ObjectCommands::executeDeselect));

        // /bp object info
        obj.then(CommandManager.literal("info")
            .executes(ObjectCommands::executeInfo));

        // /bp object move <dx> <dy> <dz> [-copy]
        obj.then(CommandManager.literal("move")
            .then(CommandManager.argument("dx", IntegerArgumentType.integer(-256, 256))
                .then(CommandManager.argument("dy", IntegerArgumentType.integer(-256, 256))
                    .then(CommandManager.argument("dz", IntegerArgumentType.integer(-256, 256))
                        .executes(ctx -> executeMove(ctx,
                                IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"),
                                IntegerArgumentType.getInteger(ctx, "dz"), false))
                        .then(CommandManager.literal("-copy")
                            .executes(ctx -> executeMove(ctx,
                                    IntegerArgumentType.getInteger(ctx, "dx"),
                                    IntegerArgumentType.getInteger(ctx, "dy"),
                                    IntegerArgumentType.getInteger(ctx, "dz"), true)))))));

        // /bp object rotate <deg>
        obj.then(CommandManager.literal("rotate")
            .then(CommandManager.argument("degrees", IntegerArgumentType.integer(-360, 360))
                .executes(ctx -> executeRotate(ctx, IntegerArgumentType.getInteger(ctx, "degrees")))));

        // /bp object flip <axis>
        obj.then(CommandManager.literal("flip")
            .then(CommandManager.argument("axis", StringArgumentType.word())
                .executes(ctx -> executeFlip(ctx, StringArgumentType.getString(ctx, "axis")))));

        // /bp object clone [dx] [dy] [dz]
        obj.then(CommandManager.literal("clone")
            .executes(ctx -> executeMove(ctx, 0, 0, 0, true))
            .then(CommandManager.argument("dx", IntegerArgumentType.integer(-256, 256))
                .then(CommandManager.argument("dy", IntegerArgumentType.integer(-256, 256))
                    .then(CommandManager.argument("dz", IntegerArgumentType.integer(-256, 256))
                        .executes(ctx -> executeMove(ctx,
                                IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"),
                                IntegerArgumentType.getInteger(ctx, "dz"), true))))));

        // /bp object delete
        obj.then(CommandManager.literal("delete")
            .executes(ObjectCommands::executeDelete));

        // /bp object replace <from> <to>
        obj.then(CommandManager.literal("replace")
            .then(CommandManager.argument("from", StringArgumentType.word())
                .then(CommandManager.argument("to", StringArgumentType.word())
                    .executes(ctx -> executeReplace(ctx,
                            StringArgumentType.getString(ctx, "from"),
                            StringArgumentType.getString(ctx, "to"))))));

        // /bp object recipe repeat <count>
        obj.then(CommandManager.literal("recipe")
            .then(CommandManager.literal("repeat")
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                    .executes(ctx -> executeRecipeRepeat(ctx, IntegerArgumentType.getInteger(ctx, "count"))))));

        // /bp object analyze
        obj.then(CommandManager.literal("analyze")
            .executes(ObjectCommands::executeAnalyze));

        parent.then(obj);
    }

    /** Sends {@code key} (from the lang files) with its named values. */
    private static void say(ServerCommandSource source, String key, Object... kv) {
        source.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(key, kv));
    }

    /** 1,234-style counts. */
    private static String n(long count) {
        return String.format(Locale.ROOT, "%,d", count);
    }

    private static int executeScan(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "msg.object.player_only");
            return 0;
        }

        ServerWorld world = source.getWorld();
        BlockPos center = player.getBlockPos();
        say(source, "msg.object.scanning", "radius", radius);

        long t0 = System.nanoTime();
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        // the whole block — states and contents — so a moved object keeps its stairs' facing
        // (a bare id reset every block to its default state)
        var access = new dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess(world);

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos p = center.add(x, y, z);
                    BlockState s = world.getBlockState(p);
                    if (!s.isAir()) {
                        BlockPos3i bpPos = new BlockPos3i(p.getX(), p.getY(), p.getZ());
                        Block bpBlock = access.getBlock(bpPos);
                        blocks.put(bpPos, new ClipboardBlockEntry(bpPos, bpBlock, null));
                    }
                }
            }
        }

        List<VoxelObject> objects = VoxelInstanceSegmenter.segment(blocks, 8);
        VoxelObjectSessionManager.getInstance().registerObjects(player.getUuidAsString(), objects);
        double ms = (System.nanoTime() - t0) / 1_000_000.0;

        say(source, "msg.object.scanned", "blocks", n(blocks.size()), "objects", objects.size(),
            "ms", String.format(Locale.ROOT, "%.2f", ms));

        int limit = Math.min(5, objects.size());
        for (int i = 0; i < limit; i++) {
            VoxelObject o = objects.get(i);
            say(source, "msg.object.scan_entry", "n", i + 1, "id", "obj-" + (i + 1), "name", o.name(),
                "blocks", n(o.blockCount()), "pivot", o.pivot(), "type", o.objectType().displayName());
        }

        if (!objects.isEmpty()) {
            say(source, "msg.object.auto_selected");
        }

        return objects.size();
    }

    private static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        Map<String, VoxelObject> objects = VoxelObjectSessionManager.getInstance().getObjects(player.getUuidAsString());
        if (objects.isEmpty()) {
            say(ctx.getSource(), "msg.object.none");
            return 0;
        }

        String selectedId = VoxelObjectSessionManager.getInstance().getSelectedObjectId(player.getUuidAsString());
        say(ctx.getSource(), "msg.object.list_header", "count", objects.size());

        for (Map.Entry<String, VoxelObject> entry : objects.entrySet()) {
            String key = entry.getKey();
            VoxelObject obj = entry.getValue();
            boolean isSel = key.equals(selectedId);
            say(ctx.getSource(), "msg.object.list_entry", "mark", isSel ? "§a▶" : "§7 ", "id", key, "name", obj.name(),
                "blocks", n(obj.blockCount()), "type", obj.objectType().displayName(), "pivot", obj.pivot());
        }

        return objects.size();
    }

    private static int executeSelect(CommandContext<ServerCommandSource> ctx, String id) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().selectObject(player.getUuidAsString(), id);
        if (obj == null) {
            say(ctx.getSource(), "msg.object.not_found", "id", id);
            return 0;
        }

        say(ctx.getSource(), "msg.object.selected", "name", obj.name(), "type", obj.objectType().displayName(),
            "blocks", n(obj.blockCount()), "min", obj.minBound(), "max", obj.maxBound());
        return 1;
    }

    private static int executeTarget(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        BlockHitResult hit = RaycastHelper.raycastBlockOnly(player, 128.0, false);
        if (hit == null) {
            say(ctx.getSource(), "msg.object.no_target");
            return 0;
        }

        BlockPos targetPos = hit.getBlockPos();
        Map.Entry<String, VoxelObject> found = VoxelObjectSessionManager.getInstance().findObjectAt(player.getUuidAsString(), targetPos);
        if (found == null) {
            say(ctx.getSource(), "msg.object.not_in_object", "pos", targetPos.toShortString());
            return 0;
        }

        VoxelObjectSessionManager.getInstance().selectObject(player.getUuidAsString(), found.getKey());
        VoxelObject obj = found.getValue();
        say(ctx.getSource(), "msg.object.targeted", "id", found.getKey(), "name", obj.name(),
            "type", obj.objectType().displayName(), "blocks", n(obj.blockCount()));
        return 1;
    }

    private static int executeNext(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Map.Entry<String, VoxelObject> next = VoxelObjectSessionManager.getInstance().selectNext(player.getUuidAsString());
        if (next == null) {
            say(ctx.getSource(), "msg.object.none");
            return 0;
        }
        say(ctx.getSource(), "msg.object.next", "id", next.getKey(), "name", next.getValue().name(),
            "type", next.getValue().objectType().displayName(), "blocks", n(next.getValue().blockCount()));
        return 1;
    }

    private static int executePrev(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Map.Entry<String, VoxelObject> prev = VoxelObjectSessionManager.getInstance().selectPrev(player.getUuidAsString());
        if (prev == null) {
            say(ctx.getSource(), "msg.object.none");
            return 0;
        }
        say(ctx.getSource(), "msg.object.prev", "id", prev.getKey(), "name", prev.getValue().name(),
            "type", prev.getValue().objectType().displayName(), "blocks", n(prev.getValue().blockCount()));
        return 1;
    }

    private static int executeDeselect(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObjectSessionManager.getInstance().deselect(player.getUuidAsString());
        say(ctx.getSource(), "msg.object.deselected");
        return 1;
    }

    private static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected_hint");
            return 0;
        }

        String selId = VoxelObjectSessionManager.getInstance().getSelectedObjectId(player.getUuidAsString());
        BlockPos3i min = obj.minBound();
        BlockPos3i max = obj.maxBound();
        int w = max.getX() - min.getX() + 1;
        int h = max.getY() - min.getY() + 1;
        int d = max.getZ() - min.getZ() + 1;

        say(ctx.getSource(), "msg.object.info", "id", selId, "name", obj.name(), "type", obj.objectType().displayName(),
            "blocks", n(obj.blockCount()), "w", w, "h", h, "d", d, "min", min, "max", max, "pivot", obj.pivot());

        if (obj.recipe() != null) {
            say(ctx.getSource(), "msg.object.recipe", "recipe", obj.recipe().toSummaryString());
        }

        return 1;
    }

    private static int executeMove(CommandContext<ServerCommandSource> ctx, int dx, int dy, int dz, boolean isCopy) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        ServerWorld world = ctx.getSource().getWorld();
        VoxelObject transformed = VoxelObjectModifier.translate(obj, dx, dy, dz);
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, isCopy);

        say(ctx.getSource(), isCopy ? "msg.object.cloned" : "msg.object.moved",
            "offset", String.format(Locale.ROOT, "%+d, %+d, %+d", dx, dy, dz), "count", n(placed), "pivot", transformed.pivot());
        return placed;
    }

    private static int executeRotate(CommandContext<ServerCommandSource> ctx, int deg) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        ClipboardTransform.Rotation rot = ClipboardTransform.Rotation.fromDegrees(deg);
        VoxelObject transformed = VoxelObjectModifier.rotate(obj, rot);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        say(ctx.getSource(), "msg.object.rotated", "deg", rot.getDegrees(), "count", n(placed));
        return placed;
    }

    private static int executeFlip(CommandContext<ServerCommandSource> ctx, String axisStr) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        ClipboardTransform.FlipAxis axis;
        if (axisStr.equalsIgnoreCase("x")) axis = ClipboardTransform.FlipAxis.X;
        else if (axisStr.equalsIgnoreCase("y")) axis = ClipboardTransform.FlipAxis.Y;
        else axis = ClipboardTransform.FlipAxis.Z;

        VoxelObject transformed = VoxelObjectModifier.flip(obj, axis);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        say(ctx.getSource(), "msg.object.flipped", "axis", axis.name(), "count", n(placed));
        return placed;
    }

    private static int executeDelete(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        ServerWorld world = ctx.getSource().getWorld();
        int cleared = VoxelObjectSessionManager.getInstance().deleteObject(player, world, obj);

        say(ctx.getSource(), "msg.object.deleted", "count", n(cleared));
        return cleared;
    }

    private static int executeReplace(CommandContext<ServerCommandSource> ctx, String from, String to) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        if (!from.contains(":")) from = "minecraft:" + from;
        if (!to.contains(":")) to = "minecraft:" + to;

        VoxelObject transformed = VoxelObjectModifier.replaceMaterial(obj, from, to);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        say(ctx.getSource(), "msg.object.replaced", "from", from, "to", to, "count", n(placed));
        return placed;
    }

    private static int executeRecipeRepeat(CommandContext<ServerCommandSource> ctx, int repeatCount) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        VoxelObject transformed = VoxelObjectModifier.extendShapeGrammar(obj, repeatCount);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        say(ctx.getSource(), "msg.object.recipe_extended", "repeat", repeatCount, "count", n(placed));
        return placed;
    }

    private static int executeAnalyze(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "msg.object.player_only");
            return 0;
        }

        SelectionService sel = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        BlockPos3i p1 = sel != null ? sel.getPos1() : null;
        BlockPos3i p2 = sel != null ? sel.getPos2() : null;

        if (p1 == null || p2 == null) {
            say(source, "msg.object.no_selection");
            return 0;
        }

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        int w = maxX - minX + 1;
        int h = maxY - minY + 1;
        int d = maxZ - minZ + 1;

        say(source, "msg.object.analyze", "w", w, "h", h, "d", d, "voxels", n((long) w * h * d));

        return 1;
    }
}
