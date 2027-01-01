package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Handles pattern resolution and application against world blocks for AsyncEditSession.
 */
class EditSessionPatternApplier {

    private Function<BlockPos3i, Block> currentBlocks;
    private PatternContext patternContext;

    long seed() {
        PatternContext c = patternContext;
        return c == null ? 0L : c.getSeed();
    }

    void setEnvironment(Function<BlockPos3i, Block> currentBlocks, PatternContext context) {
        this.currentBlocks = currentBlocks;
        this.patternContext = context;
    }

    void apply(BlockPos3i pos, Pattern pattern, Predicate<BlockPos3i> writeFilter, BiConsumer<BlockPos3i, Block> setBlockAction) {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(pattern, "pattern");
        if (writeFilter != null && !writeFilter.test(pos)) {
            return;
        }
        Block current = currentBlocks != null && pattern.readsCurrentBlock() ? currentBlocks.apply(pos) : null;
        applyExplicit(pos, pattern, current, setBlockAction);
    }

    void applyWithCurrent(BlockPos3i pos, Pattern pattern, Block currentBlock, Predicate<BlockPos3i> writeFilter, BiConsumer<BlockPos3i, Block> setBlockAction) {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(pattern, "pattern");
        if (writeFilter != null && !writeFilter.test(pos)) {
            return;
        }
        applyExplicit(pos, pattern, currentBlock, setBlockAction);
    }

    /** The block {@code pattern} gives for {@code pos}, or null when it keeps the one there. */
    Block blockAt(BlockPos3i pos, Pattern pattern) {
        return pattern.apply(patternContext, pos, pattern.readsCurrentBlock() ? currentAt(pos) : null);
    }

    /** The block at {@code pos} as patterns see it, or null when nothing reads the world for them. */
    Block currentAt(BlockPos3i pos) {
        return currentBlocks == null ? null : currentBlocks.apply(pos);
    }

    void placeAll(WholeAreaCells cells, BiConsumer<BlockPos3i, Block> setBlockAction) {
        cells.place(patternContext, setBlockAction);
    }

    private void applyExplicit(BlockPos3i pos, Pattern pattern, Block current, BiConsumer<BlockPos3i, Block> setBlockAction) {
        Block block = pattern.apply(patternContext, pos, current);
        if (block == null || block == current) {
            return;
        }
        setBlockAction.accept(pos, block);
    }
}
