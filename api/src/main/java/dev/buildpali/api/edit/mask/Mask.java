package dev.buildpali.api.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.annotations.SPI;

/**
 * Represents a boolean condition used to determine whether a block position
 * is eligible for editing. Masks are used by brushes, patterns, and operations
 * to selectively filter which coordinates are affected.
 *
 * A Mask is stateless and should be fully reusable. Implementations may
 * reference world state through the MaskContext, but must not modify it.
 *
 * Core modules provide concrete mask implementations. Platform modules
 * should not implement this interface.
 */
@SPI
public interface Mask {

    /**
     * Returns the unique identifier of this mask.
     * Example: "solid", "surface", "noise", "biome", etc.
     *
     * @return lowercase unique mask identifier
     */
    String getId();

    /**
     * Tests whether the given position passes this mask's condition.
     * If the mask returns true, the block is eligible for modification.
     *
     * Implementations may inspect the world, biome, lighting, or any other
     * contextual information exposed through the MaskContext.
     *
     * @param ctx context providing access to world, selection region,
     *            random sources, and other mask-related info
     * @param pos the block position being evaluated
     * @param currentBlock the block currently presents at the given position
     * @return true if the mask allows this position to be modified
     */
    boolean test(MaskContext ctx, BlockPos3i pos, Block currentBlock);

    /** How far from the tested cell this mask reads the world: 0 its own cell, n bounded, {@code Integer.MAX_VALUE} unbounded. */
    default int readDistance() {
        return 0;
    }
}