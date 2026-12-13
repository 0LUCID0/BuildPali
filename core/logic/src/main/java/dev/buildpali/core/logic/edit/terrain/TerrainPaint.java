package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.BlockPos3i;

/** Puts a terrain operation's material at a position: a brush's one block, or an edit command's pattern. */
public interface TerrainPaint {
    void put(BlockPos3i pos);
}
