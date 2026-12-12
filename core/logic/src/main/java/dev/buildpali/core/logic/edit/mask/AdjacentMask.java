package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Neighbour-count mask: a block passes when between {@code min} and {@code max} of
 * its neighbours match {@code inner}. {@code touching(m,min..max)} counts all six faces;
 * {@code beside(m,min..max)} only the four sideways ones.
 */
public class AdjacentMask implements WorldAwareMask {

    private static final int[][] FACES = {
        {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}
    };

    private final Mask inner;
    private final int min;
    private final int max;
    private final boolean sidewaysOnly;
    private WorldAccessor world;

    public AdjacentMask(Mask inner, int min, int max, boolean sidewaysOnly) {
        this.inner = inner;
        this.min = min;
        this.max = max;
        this.sidewaysOnly = sidewaysOnly;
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
        return ReadDistance.plus(1, inner.readDistance());   // the six faces, then the inner mask there
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return true;   // unbound: pass, like the other neighbour masks
        int count = 0;
        int faces = sidewaysOnly ? 4 : 6;
        for (int i = 0; i < faces; i++) {
            BlockPos3i n = BlockPos3i.of(pos.getX() + FACES[i][0], pos.getY() + FACES[i][1], pos.getZ() + FACES[i][2]);
            String id = world.getBlockAt(n);
            if (inner.test(n, id != null ? id : "minecraft:air")) count++;
        }
        return count >= min && count <= max;
    }

    @Override
    public String toString() {
        return (sidewaysOnly ? "beside(" : "touching(") + inner + "," + min + ".." + max + ")";
    }
}
