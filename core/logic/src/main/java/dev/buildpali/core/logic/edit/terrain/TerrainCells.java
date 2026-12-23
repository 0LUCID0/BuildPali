package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/** The blocks a terrain operation reads and writes: a brush's context or an edit session over the world. */
public interface TerrainCells {

    /** The block at {@code pos}; air or null where there is none. */
    Block get(BlockPos3i pos);

    /** Coordinate overload so tight grid scans avoid allocating a {@link BlockPos3i} per cell. */
    default Block get(int x, int y, int z) {
        return get(BlockPos3i.of(x, y, z));
    }

    /** Sets {@code pos} to {@code block}; null clears it to air. */
    void set(BlockPos3i pos, Block block);

    /** Whether the operation may touch {@code pos}. */
    boolean inBounds(BlockPos3i pos);

    /** Coordinate overload of {@link #inBounds(BlockPos3i)}. */
    default boolean inBounds(int x, int y, int z) {
        return inBounds(BlockPos3i.of(x, y, z));
    }

    /**
     * Reads {@code [x0, x0+nx) x [y0, y0+ny) x [z0, z0+nz)} into {@code out} in {@code (x * ny + y) * nz + z} order
     * (z fastest). Implementations backed by chunk sections can override this to avoid per-cell lookups.
     */
    default void readBox(int x0, int y0, int z0, int nx, int ny, int nz, Block[] out) {
        int idx = 0;
        for (int x = 0; x < nx; x++) {
            int wx = x0 + x;
            for (int y = 0; y < ny; y++) {
                int wy = y0 + y;
                for (int z = 0; z < nz; z++, idx++) {
                    out[idx] = get(wx, wy, z0 + z);
                }
            }
        }
    }
}
