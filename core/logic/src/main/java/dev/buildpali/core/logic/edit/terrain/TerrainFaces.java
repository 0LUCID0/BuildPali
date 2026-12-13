package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.HashMap;
import java.util.Map;

/**
 * What the terrain operations and sculpt brushes count as air and as solid, and the face counts built on it, so
 * every shaping tool agrees on which blocks are open ground.
 */
public final class TerrainFaces {

    private TerrainFaces() {}

    /** The six face directions. */
    public static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** Null or an air block. */
    public static boolean isAir(Block b) {
        return b == null || Block.isAirId(b.getId());
    }

    /** Neither air nor a fluid. */
    public static boolean solid(Block b) {
        if (isAir(b)) return false;
        String id = b.getId();
        return !(id.endsWith(":water") || id.endsWith(":lava"));
    }

    /** The same block (any two airs are the same). */
    public static boolean same(Block a, Block b) {
        if (isAir(a) && isAir(b)) return true;
        if (a == null || b == null) return false;
        return a.getId().equals(b.getId()) && a.getProperties().equals(b.getProperties());
    }

    /** Faces of {@code p} open to air in {@code state} (a missing entry is air). */
    public static int airFaces(Map<BlockPos3i, Block> state, BlockPos3i p) {
        int n = 0;
        for (int[] f : FACES) {
            if (isAir(state.get(BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2])))) n++;
        }
        return n;
    }

    /** Faces of {@code p} against a solid block in {@code state}. */
    public static int solidFaces(Map<BlockPos3i, Block> state, BlockPos3i p) {
        int n = 0;
        for (int[] f : FACES) {
            if (solid(state.get(BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2])))) n++;
        }
        return n;
    }

    /** The commonest solid block on {@code p}'s faces in {@code state} (first seen wins a tie), or null. */
    public static Block commonestSolidNeighbour(Map<BlockPos3i, Block> state, BlockPos3i p) {
        Map<String, Integer> count = new HashMap<String, Integer>();
        Map<String, Block> sample = new HashMap<String, Block>();
        String best = null;
        int bestCount = 0;
        for (int[] f : FACES) {
            Block n = state.get(BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2]));
            if (!solid(n)) continue;
            Integer k = count.get(n.getId());
            int c = k == null ? 1 : k + 1;
            count.put(n.getId(), c);
            if (!sample.containsKey(n.getId())) sample.put(n.getId(), n);
            if (c > bestCount) { best = n.getId(); bestCount = c; }
        }
        return best == null ? null : sample.get(best);
    }
}
