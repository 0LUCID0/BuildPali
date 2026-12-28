package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

import java.util.Locale;

/**
 * Neighbour-count mask: a block passes when between {@code min} and {@code max} of its neighbours match {@code inner}.
 * {@link Reach} says which cells count as neighbours.
 */
public class AdjacentMask implements WorldAwareMask {

    /** Which cells around a block are counted, by the function's name. */
    public enum Reach {
        /** The four sideways. */
        BESIDE(4),
        /** All six faces. */
        TOUCHING(6),
        /** Edges and corners too. */
        AROUND(26);

        /** How many cells that is. */
        public final int cells;

        Reach(int cells) {
            this.cells = cells;
        }

        /** The reach of the function {@code fn}. */
        public static Reach of(String fn) {
            return valueOf(fn.toUpperCase(Locale.ROOT));
        }
    }

    /** Nearest first: the four sides, up and down, then edges and corners. */
    private static final int[][] CELLS = cells();

    private final Mask inner;
    private final int min;
    private final int max;
    private final Reach reach;
    private WorldAccessor world;

    public AdjacentMask(Mask inner, int min, int max, Reach reach) {
        this.inner = inner;
        this.min = min;
        this.max = max;
        this.reach = reach;
    }

    private static int[][] cells() {
        int[][] out = new int[Reach.AROUND.cells][];
        int n = 0;
        for (int[] face : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}}) out[n++] = face;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (Math.abs(x) + Math.abs(y) + Math.abs(z) > 1) out[n++] = new int[]{x, y, z};
                }
            }
        }
        return out;
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        this.world = accessor;
        WorldAwareMask.bindIfAware(inner, accessor);
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    @Override
    public int readDistance() {
        return ReadDistance.plus(1, inner.readDistance());   // the cells around, then the inner mask there
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return true;   // unbound: pass, like the other neighbour masks
        int count = 0;
        for (int i = 0; i < reach.cells; i++) {
            BlockPos3i n = BlockPos3i.of(pos.getX() + CELLS[i][0], pos.getY() + CELLS[i][1], pos.getZ() + CELLS[i][2]);
            String id = world.getBlockAt(n);
            if (inner.test(n, id != null ? id : "minecraft:air") && ++count > max) return false;
        }
        return count >= min;
    }

    @Override
    public String toString() {
        return reach.name().toLowerCase(Locale.ROOT) + "(" + inner + "," + min + ".." + max + ")";
    }
}
