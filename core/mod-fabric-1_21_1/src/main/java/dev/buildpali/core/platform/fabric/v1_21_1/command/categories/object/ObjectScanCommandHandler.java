package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.object.VoxelInstanceSegmenter;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import net.minecraft.block.BlockState;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Handles /bp object scan and segmentation execution.
 */
public final class ObjectScanCommandHandler {

    private ObjectScanCommandHandler() {}

    public static String formatCount(long count) {
        return String.format(Locale.ROOT, "%,d", count);
    }

    public static void say(ServerCommandSource source, String key, Object... kv) {
        source.sendMessage(BuildPaliCoreFabricMod.msg(key, kv));
    }

    public static int executeScan(CommandContext<ServerCommandSource> ctx, int radius) {
        return executeScan(ctx, radius, null);
    }

    /** The scan round {@code at} (null: round the player). */
    public static int executeScan(CommandContext<ServerCommandSource> ctx, int radius, BlockPos at) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "error.player_only");
            return 0;
        }

        ServerWorld world = source.getWorld();
        BlockPos center = at != null ? at : player.getBlockPos();
        say(source, "msg.object.scanning", "radius", radius);

        long t0 = System.nanoTime();
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        var access = new FabricWorldAccess(world);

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

        say(source, "msg.object.scanned", "blocks", formatCount(blocks.size()), "objects", objects.size(),
            "ms", String.format(Locale.ROOT, "%.2f", ms));

        int limit = Math.min(5, objects.size());
        for (int i = 0; i < limit; i++) {
            VoxelObject o = objects.get(i);
            say(source, "msg.object.scan_entry", "n", i + 1, "id", "obj-" + (i + 1), "name", o.name(),
                "blocks", formatCount(o.blockCount()), "pivot", o.pivot(), "type", o.objectType().displayName());
        }

        if (!objects.isEmpty()) {
            say(source, "msg.object.auto_selected");
        }

        return objects.size();
    }
}
