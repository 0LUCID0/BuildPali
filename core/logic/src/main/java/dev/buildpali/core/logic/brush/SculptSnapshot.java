package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.core.logic.edit.terrain.TerrainFaces;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

/**
 * The blocks in a brush's sphere (plus a one-block margin) as they were before the dab, so
 * passes read a fixed picture instead of their own writes. Shared by the sculpt brushes
 * (melt, roughen) that count a block's open faces.
 */
final class SculptSnapshot {

    static final int[][] FACES = TerrainFaces.FACES;

    final BlockPos3i center;
    final int radius;
    final Map<BlockPos3i, Block> blocks = new HashMap<BlockPos3i, Block>();
    /** Positions inside the sphere (and the brush's bounds), in a fixed order. */
    final List<BlockPos3i> sphere = new ArrayList<BlockPos3i>();

    SculptSnapshot(BrushTool.BrushContext context, int radius) {
        this.center = context.getTargetPos();
        this.radius = radius;
        double r2 = BlockSampling.reachSquared(radius);
        for (int x = -radius - 1; x <= radius + 1; x++) {
            for (int y = -radius - 1; y <= radius + 1; y++) {
                for (int z = -radius - 1; z <= radius + 1; z++) {
                    BlockPos3i p = BlockPos3i.of(center.getX() + x, center.getY() + y, center.getZ() + z);
                    blocks.put(p, context.getBlock(p));
                    if ((double) x * x + (double) y * y + (double) z * z <= r2 && context.isWithinBounds(p)) {
                        sphere.add(p);
                    }
                }
            }
        }
    }

    static boolean isAir(Block b) {
        return TerrainFaces.isAir(b);
    }

    /** Faces of {@code p} open to air in {@code state}. */
    static int airFaces(Map<BlockPos3i, Block> state, BlockPos3i p) {
        return TerrainFaces.airFaces(state, p);
    }

    /** Faces of {@code p} against a solid block in {@code state}. */
    static int solidFaces(Map<BlockPos3i, Block> state, BlockPos3i p) {
        return TerrainFaces.solidFaces(state, p);
    }

    /** The commonest solid block on {@code p}'s faces in {@code state}, or null. */
    static Block commonestSolidNeighbour(Map<BlockPos3i, Block> state, BlockPos3i p) {
        return TerrainFaces.commonestSolidNeighbour(state, p);
    }

    /** Writes every sphere position whose block in {@code after} differs from before (null = air). */
    int writeChanges(BrushTool.BrushContext context, Map<BlockPos3i, Block> after) {
        int changed = 0;
        for (BlockPos3i p : sphere) {
            Block was = blocks.get(p), now = after.get(p);
            if (same(was, now)) continue;
            context.setBlock(p, isAir(now) ? null : now);
            changed++;
        }
        return changed;
    }

    static boolean same(Block a, Block b) {
        return TerrainFaces.same(a, b);
    }
}
