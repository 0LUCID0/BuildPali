package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Map;

/**
 * What a ghost shows of the blocks an edit takes away. The ghosts drew only the blocks put in: a maze clearing its
 * corridors, a paste with air or a shape in air showed nothing where blocks would go. A cell that turns to air while a
 * block stands there now goes into the ghost's cells as air, which {@link GhostMesh} draws as a red box.
 */
final class GhostRemovals {

    /** Past this many cells looked at, no removals are shown (a big edit's ghost would cost a frame to build). */
    static final int MAX_CHECKED = 200_000;

    private GhostRemovals() {}

    /**
     * Puts air into {@code cells} (keyed relative to {@code anchor}) for each of {@code cleared} (relative) with a block
     * in the world now and nothing put there already. Reads the client's world, so it may run off the render thread.
     */
    static void add(Map<BlockPos, BlockState> cells, BlockPos anchor, Iterable<BlockPos> cleared) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null || anchor == null) return;
        BlockPos.Mutable at = new BlockPos.Mutable();
        int checked = 0;
        for (BlockPos rel : cleared) {
            if (++checked > MAX_CHECKED) return;
            if (cells.get(rel) != null) continue;
            at.set(anchor.getX() + rel.getX(), anchor.getY() + rel.getY(), anchor.getZ() + rel.getZ());
            BlockState now;
            try {
                now = world.getBlockState(at);
            } catch (RuntimeException e) {
                continue;
            }
            if (!now.isAir()) cells.put(rel.toImmutable(), Blocks.AIR.getDefaultState());
        }
    }
}
