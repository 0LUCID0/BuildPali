package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.object.VoxelObjectModifier;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.Locale;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.formatCount;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.say;

/**
 * Handles object spatial transforms (move, rotate, flip), replacement, deletion, and recipe repetition.
 */
public final class ObjectModificationCommandHandler {

    private ObjectModificationCommandHandler() {}

    public static int executeMove(CommandContext<ServerCommandSource> ctx, int dx, int dy, int dz, boolean isCopy) {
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
            "offset", String.format(Locale.ROOT, "%+d, %+d, %+d", dx, dy, dz), "count", formatCount(placed), "pivot", transformed.pivot());
        return placed;
    }

    public static int executeRotate(CommandContext<ServerCommandSource> ctx, int deg) {
        return executeRotate(ctx, deg, "y");
    }

    public static int executeRotate(CommandContext<ServerCommandSource> ctx, int deg, String axisStr) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        String normAxis = axisStr == null ? "y" : axisStr.trim().toLowerCase(Locale.ROOT);
        if (!"x".equals(normAxis) && !"y".equals(normAxis) && !"z".equals(normAxis)) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", "axis=" + axisStr, "allowed", "x, y, z"));
            return 0;
        }

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        ClipboardTransform.Rotation rot = ClipboardTransform.Rotation.fromDegrees(deg);
        ClipboardTransform.RotationAxis rotAxis = ClipboardTransform.RotationAxis.parse(normAxis);
        VoxelObject transformed = VoxelObjectModifier.rotate(obj, rot, rotAxis);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        say(ctx.getSource(), "msg.object.rotated", "deg", rot.getDegrees(), "count", formatCount(placed));
        return placed;
    }

    public static int executeFlip(CommandContext<ServerCommandSource> ctx, String direction) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        String resolved = BasicClipboardActionHandler.resolveFlipDirection(
            direction, player.getHorizontalFacing().getName(), player.getPitch());
        ClipboardTransform.FlipAxis axis;
        switch (resolved.toLowerCase(Locale.ROOT)) {
            case "y": case "up": case "down": axis = ClipboardTransform.FlipAxis.Y; break;
            case "z": case "north": case "south": axis = ClipboardTransform.FlipAxis.Z; break;
            default: axis = ClipboardTransform.FlipAxis.X; break;
        }

        VoxelObject transformed = VoxelObjectModifier.flip(obj, axis);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        say(ctx.getSource(), "msg.object.flipped", "axis", axis.name(), "count", formatCount(placed));
        return placed;
    }

    public static int executeDelete(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected");
            return 0;
        }

        ServerWorld world = ctx.getSource().getWorld();
        int cleared = VoxelObjectSessionManager.getInstance().deleteObject(player, world, obj);

        say(ctx.getSource(), "msg.object.deleted", "count", formatCount(cleared));
        return cleared;
    }

    public static int executeReplace(CommandContext<ServerCommandSource> ctx, String from, String to) {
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

        say(ctx.getSource(), "msg.object.replaced", "from", from, "to", to, "count", formatCount(placed));
        return placed;
    }

    public static int executeRecipeRepeat(CommandContext<ServerCommandSource> ctx, int repeatCount) {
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

        say(ctx.getSource(), "msg.object.recipe_extended", "repeat", repeatCount, "count", formatCount(placed));
        return placed;
    }

    public static int executeAnalyze(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "error.player_only");
            return 0;
        }

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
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

        say(source, "msg.object.analyze", "w", w, "h", h, "d", d, "voxels", formatCount((long) w * h * d));

        return 1;
    }
}
