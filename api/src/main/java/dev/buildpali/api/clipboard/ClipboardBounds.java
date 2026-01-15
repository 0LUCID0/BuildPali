package dev.buildpali.api.clipboard;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Represents the bounds of a clipboard.
 */
public interface ClipboardBounds {
    /**
     * Get the minimum point.
     */
    BlockPos3i getMin();

    /**
     * Get the maximum point.
     */
    BlockPos3i getMax();

    /**
     * Check if a position is within the bounds.
     */
    default boolean contains(BlockPos3i pos) {
        BlockPos3i min = getMin();
        BlockPos3i max = getMax();
        return pos.getX() >= min.getX() && pos.getX() <= max.getX() &&
               pos.getY() >= min.getY() && pos.getY() <= max.getY() &&
               pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }
}

