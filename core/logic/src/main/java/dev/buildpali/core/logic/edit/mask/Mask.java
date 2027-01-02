package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * A mask determines which blocks should be affected by an operation.
 *
 * <p>Masks are used to filter block modifications based on position,
 * block type, height, or other criteria. They integrate with the
 * PatternParser and can be combined using boolean logic.</p>
 *
 * <h2>Usage Example</h2>
 * <pre>
 * Mask mask = MaskParser.parse("!air");
 *
 * for (BlockPos3i pos : selection) {
 *     Block currentBlock = world.getBlock(pos);
 *     if (mask.test(pos, currentBlock)) {
 *         queue.setBlock(pos, newBlock);
 *     }
 * }
 * </pre>
 *
 * @author BuildPali
 */
@FunctionalInterface
public interface Mask {

    /**
     * Tests whether a block at the given position passes this mask.
     *
     * @param pos the block position
     * @param currentBlockId the current block's ID (e.g., "minecraft:stone")
     * @return true if the block should be affected, false to skip
     */
    boolean test(BlockPos3i pos, String currentBlockId);

    /**
     * How far from the tested cell this mask reads the world (Chebyshev distance): 0 for the cell itself, n for a
     * bounded neighbourhood, {@link ReadDistance#UNBOUNDED} when not bounded. Composites carry the largest part.
     */
    default int readDistance() {
        return 0;
    }

    /**
     * Horizontal (X/Z Chebyshev) distance this mask reads around the tested cell. Defaults to {@link #readDistance()};
     * vertical-only masks (such as {@code >block} / {@code <block}) return 0 so column-order streaming needs no
     * horizontal border copies.
     */
    default int horizontalReadDistance() {
        return readDistance();
    }

    /**
     * Whether {@link #test} inspects its {@code currentBlockId} argument. Masks that only test neighbouring or
     * positional properties return {@code false} so section streaming can skip reading the cell itself.
     */
    default boolean readsCurrentBlock() {
        return true;
    }

    /**
     * Whether {@link #test} depends only on block types/states (never on absolute coordinates), allowing an entire
     * uniform section region to be evaluated with a single test.
     */
    default boolean isPositionIndependent() {
        return false;
    }

    /**
     * Whether {@link #test} can be answered from the block id alone, with no cell, world, selection or player: what a
     * list of blocks ({@code palette=}) needs. False unless a mask says so, so a new one is refused there, not guessed.
     */
    default boolean needsOnlyTheBlockId() {
        return false;
    }

    /**
     * Creates a mask that passes if BOTH this mask AND the other mask pass.
     *
     * @param other the other mask
     * @return a new intersection (AND) mask
     */
    default Mask and(Mask other) {
        return CompositeMask.and(this, other);
    }

    /**
     * Creates a mask that passes if EITHER this mask OR the other mask passes.
     *
     * @param other the other mask
     * @return a new union (OR) mask
     */
    default Mask or(Mask other) {
        return CompositeMask.or(this, other);
    }

    /**
     * Creates a mask that passes if this mask does NOT pass.
     *
     * @return a new negation (NOT) mask
     */
    default Mask negate() {
        return CompositeMask.not(this);
    }

    /**
     * A mask that always passes (matches everything).
     */
    Mask ALLOW_ALL = new Mask() {
        @Override public boolean test(BlockPos3i pos, String blockId) { return true; }
        @Override public boolean needsOnlyTheBlockId() { return true; }
        @Override public String toString() { return "true"; }
    };

    /**
     * A mask that never passes (matches nothing).
     */
    Mask DENY_ALL = new Mask() {
        @Override public boolean test(BlockPos3i pos, String blockId) { return false; }
        @Override public boolean needsOnlyTheBlockId() { return true; }
        @Override public String toString() { return "false"; }
    };

    /**
     * A mask that only passes for air blocks.
     */
    Mask AIR_ONLY = new Mask() {
        @Override public boolean test(BlockPos3i pos, String blockId) { return isAir(blockId); }
        @Override public boolean needsOnlyTheBlockId() { return true; }
        @Override public String toString() { return "air()"; }
    };

    /**
     * A mask that passes for non-air blocks.
     */
    Mask NON_AIR = new Mask() {
        @Override public boolean test(BlockPos3i pos, String blockId) { return !isAir(blockId); }
        @Override public boolean needsOnlyTheBlockId() { return true; }
        @Override public String toString() { return "existing()"; }
    };

    /**
     * Checks if a block ID represents air.
     */
    static boolean isAir(String blockId) {
        if (blockId == null) return true;
        return blockId.equals("minecraft:air")
            || blockId.equals("air")
            || blockId.endsWith(":air")
            || blockId.equals("minecraft:cave_air")
            || blockId.equals("minecraft:void_air");
    }
}

