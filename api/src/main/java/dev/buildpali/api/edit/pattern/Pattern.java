package dev.buildpali.api.edit.pattern;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Represents a block-producing function used during world editing.
 *
 * A Pattern decides what block should be placed at a given position.
 * It may use world state, randomness, masks, or contextual parameters.
 *
 * Patterns must be stateless and fully reusable. All states must be supplied
 * through the PatternContext.
 */
public interface Pattern {

    /**
     * Returns the unique identifier of this pattern.
     * Examples: "block", "noise", "clipboard", "gradient".
     *
     * @return lowercase unique pattern id
     */
    String getId();

    /**
     * Computes the block that should be placed at the specified position.
     *
     * Implementations may:
     *   - Use currentBlock to determine replacement behavior.
     *   - Use the context to read world or region information.
     *   - Use random generators inside the context.
     *
     * The returned block must be immutable.
     *
     * @param ctx           contextual information for pattern evaluation
     * @param pos           target position
     * @param currentBlock  existing block at the position
     * @return the block that should be placed
     */
    Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock);
}