package dev.buildpali.core.logic.brush;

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

    static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    final BlockPos3i center;
    final int radius;
    final Map<BlockPos3i, Block> blocks = new HashMap<BlockPos3i, Block>();
    /** Positions inside the sphere (and the brush's bounds), in a fixed order. */
    final List<BlockPos3i> sphere = new ArrayList<BlockPos3i>();

    SculptSnapshot(BrushTool.BrushContext context, int radius) {
        this.center = context.getTargetPos();
        this.radius = radius;
        double r2 = (double) radius * radius;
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
        if (b == null) return true;
        String id = b.getId();
        return id.endsWith(":air") || id.endsWith(":cave_air") || id.endsWith(":void_air") || "air".equals(id);
    }

    /** Faces of {@code p} open to air in {@code state}. */
    static int airFaces(Map<BlockPos3i, Block> state, BlockPos3i p) {
        int n = 0;
        for (int[] f : FACES) {
            if (isAir(state.get(BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2])))) n++;
        }
        return n;
    }

    /** Faces of {@code p} against a solid block in {@code state}. */
    static int solidFaces(Map<BlockPos3i, Block> state, BlockPos3i p) {
        int n = 0;
        for (int[] f : FACES) {
            if (BlendBrush.solid(state.get(BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2])))) n++;
        }
        return n;
    }

    /** The commonest solid block on {@code p}'s faces in {@code state}, or null. */
    static Block commonestSolidNeighbour(Map<BlockPos3i, Block> state, BlockPos3i p) {
        Map<String, Integer> count = new HashMap<String, Integer>();
        Map<String, Block> sample = new HashMap<String, Block>();
        String best = null;
        int bestCount = 0;
        for (int[] f : FACES) {
            Block n = state.get(BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2]));
            if (!BlendBrush.solid(n)) continue;
            Integer k = count.get(n.getId());
            int c = k == null ? 1 : k + 1;
            count.put(n.getId(), c);
            if (!sample.containsKey(n.getId())) sample.put(n.getId(), n);
            if (c > bestCount) { best = n.getId(); bestCount = c; }
        }
        return best == null ? null : sample.get(best);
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
        if (isAir(a) && isAir(b)) return true;
        if (a == null || b == null) return false;
        return a.getId().equals(b.getId()) && a.getProperties().equals(b.getProperties());
    }
}
