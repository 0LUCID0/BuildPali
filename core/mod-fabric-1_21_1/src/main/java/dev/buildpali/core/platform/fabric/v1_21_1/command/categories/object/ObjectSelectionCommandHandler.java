package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import dev.buildpali.core.platform.fabric.v1_21_1.util.RaycastHelper;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.function.IntSupplier;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.formatCount;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.say;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.typeName;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.note;

/**
 * Handles object selection, cycling, targeting, and inspection commands.
 */
public final class ObjectSelectionCommandHandler {

    private ObjectSelectionCommandHandler() {}

    /**
     * {@code work} once the player's scan and edits issued before it are done: it reads or picks among the objects they
     * leave. Its result, or 1 when it has to wait (it reports to the player itself when it runs).
     */
    public static int inTurn(CommandContext<ServerCommandSource> ctx, IntSupplier work) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        boolean[] ran = {false};
        int result = PlayerWorkQueue.getOrCreate(player.getUuidAsString())
            .runInTurn(player.getServer(), JobFootprint.NO_BLOCKS, "object", () -> {
                ran[0] = true;
                return work.getAsInt();
            });
        return ran[0] ? result : 1;
    }

    public static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        Map<String, VoxelObject> objects = VoxelObjectSessionManager.getInstance().getObjects(player.getUuidAsString());
        if (objects.isEmpty()) {
            say(ctx.getSource(), "msg.object.none");
            return 0;
        }

        java.util.Set<String> selected = java.util.Set.copyOf(VoxelObjectSessionManager.getInstance().getSelectedIds(player.getUuidAsString()));
        say(ctx.getSource(), "msg.object.list_header", "count", objects.size());

        for (Map.Entry<String, VoxelObject> entry : objects.entrySet()) {
            String key = entry.getKey();
            VoxelObject obj = entry.getValue();
            boolean isSel = selected.contains(key);
            say(ctx.getSource(), "msg.object.list_entry", "mark", isSel ? "§a▶" : "§7 ", "id", key, "name", obj.name() + note(obj),
                "blocks", formatCount(obj.blockCount()), "type", typeName(obj.objectType()), "pivot", obj.pivot());
            sayElsewhere(ctx.getSource(), player, key);
        }
        say(ctx.getSource(), "msg.object.list_ids");

        return objects.size();
    }

    public static int executeSelect(CommandContext<ServerCommandSource> ctx, String id) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().selectObject(player.getUuidAsString(), id);
        if (obj == null) {
            say(ctx.getSource(), "msg.object.not_found", "id", id);
            return 0;
        }

        say(ctx.getSource(), "msg.object.selected", "name", obj.name(), "type", typeName(obj.objectType()),
            "blocks", formatCount(obj.blockCount()), "min", obj.minBound(), "max", obj.maxBound());
        sayElsewhere(ctx.getSource(), player, VoxelObjectSessionManager.getInstance().getSelectedObjectId(player.getUuidAsString()));
        return 1;
    }

    /** Tells where the object of this key stands when that is another dimension than the player's. */
    private static void sayElsewhere(ServerCommandSource to, ServerPlayerEntity player, String key) {
        String dimension = VoxelObjectSessionManager.getInstance().elsewhere(player, key);
        if (dimension != null) say(to, "msg.object.stands_in", "id", key, "dimension", dimension);
    }

    public static int executeTarget(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        BlockHitResult hit = RaycastHelper.raycastBlockOnly(player, 128.0, false);
        if (hit == null) {
            say(ctx.getSource(), "msg.object.no_target");
            return 0;
        }

        BlockPos targetPos = hit.getBlockPos();   // where the player looks now, not when its turn comes
        return inTurn(ctx, () -> selectAt(ctx, player, targetPos));
    }

    private static int selectAt(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, BlockPos targetPos) {
        Map.Entry<String, VoxelObject> found = VoxelObjectSessionManager.getInstance().findObjectAt(player, targetPos);
        if (found == null) {
            say(ctx.getSource(), "msg.object.not_in_object", "pos", targetPos.toShortString());
            return 0;
        }

        VoxelObjectSessionManager.getInstance().selectObject(player.getUuidAsString(), found.getKey());
        VoxelObject obj = found.getValue();
        say(ctx.getSource(), "msg.object.targeted", "id", found.getKey(), "name", obj.name(),
            "type", typeName(obj.objectType()), "blocks", formatCount(obj.blockCount()));
        return 1;
    }

    public static int executeNext(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Map.Entry<String, VoxelObject> next = VoxelObjectSessionManager.getInstance().selectNext(player.getUuidAsString());
        if (next == null) {
            say(ctx.getSource(), "msg.object.none");
            return 0;
        }
        say(ctx.getSource(), "msg.object.next", "id", next.getKey(), "name", next.getValue().name(),
            "type", typeName(next.getValue().objectType()), "blocks", formatCount(next.getValue().blockCount()));
        return 1;
    }

    public static int executePrev(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Map.Entry<String, VoxelObject> prev = VoxelObjectSessionManager.getInstance().selectPrev(player.getUuidAsString());
        if (prev == null) {
            say(ctx.getSource(), "msg.object.none");
            return 0;
        }
        say(ctx.getSource(), "msg.object.prev", "id", prev.getKey(), "name", prev.getValue().name(),
            "type", typeName(prev.getValue().objectType()), "blocks", formatCount(prev.getValue().blockCount()));
        return 1;
    }

    public static int executeDeselect(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObjectSessionManager.getInstance().deselect(player.getUuidAsString());
        say(ctx.getSource(), "msg.object.deselected");
        return 1;
    }

    public static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            say(ctx.getSource(), "msg.object.nothing_selected_hint");
            return 0;
        }

        int others = VoxelObjectSessionManager.getInstance().getSelectedIds(player.getUuidAsString()).size() - 1;
        if (others > 0) say(ctx.getSource(), "msg.object.info_several", "count", formatCount(others));
        String selId = VoxelObjectSessionManager.getInstance().getSelectedObjectId(player.getUuidAsString());
        // where it stands now (the source baked with its transform), not the box it was scanned in
        int[] box = VoxelObjectSessionManager.getInstance().placedBounds(player.getUuidAsString(), selId, obj);
        BlockPos3i min = box != null ? BlockPos3i.of(box[0], box[1], box[2]) : obj.minBound();
        BlockPos3i max = box != null ? BlockPos3i.of(box[3], box[4], box[5]) : obj.maxBound();
        int w = max.getX() - min.getX() + 1;
        int h = max.getY() - min.getY() + 1;
        int d = max.getZ() - min.getZ() + 1;

        say(ctx.getSource(), "msg.object.info", "id", selId, "name", obj.name(), "type", typeName(obj.objectType()),
            "blocks", formatCount(obj.blockCount()), "w", w, "h", h, "d", d, "min", min, "max", max, "pivot", obj.pivot());

        sayElsewhere(ctx.getSource(), player, selId);
        if (obj.recipe() != null) {
            say(ctx.getSource(), "msg.object.recipe", "recipe", obj.recipe().toSummaryString());
        }

        return 1;
    }
}
