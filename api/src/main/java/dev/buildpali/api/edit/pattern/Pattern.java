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

    /**
     * Whether {@link #apply} needs the block it replaces (to keep its state, say). Edit
     * sessions read the world for it only when this says so: off the server thread each read
     * is a trip to it, and a set of a few thousand blocks slowed to seconds.
     */
    default boolean readsCurrentBlock() {
        return false;
    }

    /** {@link #readDistance()} of a pattern whose reads have no fixed bound (a non-constant offset, light). */
    int UNBOUNDED_READS = Integer.MAX_VALUE;

    /**
     * How far from its own cell {@link #apply} reads the world (Chebyshev distance): 0 for its own cell only,
     * n for a bounded neighbourhood, {@link #UNBOUNDED_READS} when not bounded. An edit whose pattern reads
     * neighbours must read the pre-edit state, so its session holds every write until the area is decided.
     */
    default int readDistance() {
        return 0;
    }

    /**
     * Whether {@link #apply} answers only after the edit has collected every cell it will write (a pattern that gives
     * each material an exact count). Edit sessions then evaluate the area at commit; code that decides one cell at a time
     * must refuse such a pattern. A pattern that holds others answers for them.
     */
    default boolean needsAllCells() {
        return false;
    }

    /**
     * Horizontal (X/Z Chebyshev) distance this pattern reads around its cell. Defaults to {@link #readDistance()};
     * vertical-only patterns may return 0 so column-order streaming needs no horizontal border copies.
     */
    default int horizontalReadDistance() {
        return readDistance();
    }
}