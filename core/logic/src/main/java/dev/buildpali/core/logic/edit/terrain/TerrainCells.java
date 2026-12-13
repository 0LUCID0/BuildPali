package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/** The blocks a terrain operation reads and writes: a brush's context or an edit session over the world. */
public interface TerrainCells {

    /** The block at {@code pos}; air or null where there is none. */
    Block get(BlockPos3i pos);

    /** Sets {@code pos} to {@code block}; null clears it to air. */
    void set(BlockPos3i pos, Block block);

    /** Whether the operation may touch {@code pos}. */
    boolean inBounds(BlockPos3i pos);
}
