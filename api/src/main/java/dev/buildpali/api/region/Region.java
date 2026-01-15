package dev.buildpali.api.region;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Represents a discrete 3D region of blocks.
 *
 * A Region describes a set of block coordinates within a world. Implementations
 * may represent simple shapes (cuboids, spheres, cylinders) or more complex
 * selections (polygons, unions, etc.).
 *
 * Regions are immutable views: calling methods must not modify the underlying
 * world. Implementations may choose lazy iteration for large selections.
 */
public interface Region {

    /**
     * Returns the minimum (inclusive) block position covered by this region.
     * For empty regions, implementations may return an arbitrary value or
     * throw an IllegalStateException depending on policy.
     *
     * @return minimum block position (inclusive)
     */
    BlockPos3i getMinimumPoint();

    /**
     * Returns the maximum (inclusive) block position covered by this region.
     * For empty regions, implementations may return an arbitrary value or
     * throw an IllegalStateException depending on policy.
     *
     * @return maximum block position (inclusive)
     */
    BlockPos3i getMaximumPoint();

    /**
     * Checks whether the given block position is contained in this region.
     *
     * @param pos block position to test
     * @return true if the position is inside the region
     */
    boolean contains(BlockPos3i pos);

    /**
     * Returns an iterable over all block positions contained in this region.
     * Implementations may return a lazy iterable to avoid materializing
     * large collections in memory.
     *
     * The iteration order is implementation-defined but should be stable
     * for a given region instance.
     *
     * @return iterable over all block positions in the region
     */
    Iterable<BlockPos3i> positions();
}