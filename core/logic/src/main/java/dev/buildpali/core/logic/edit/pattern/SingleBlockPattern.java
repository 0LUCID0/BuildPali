package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.Objects;

/**
 * Simple single-block pattern implementation.
 * Always returns the same block regardless of location.
 */
public class SingleBlockPattern implements Pattern {

    private final Block block;

    public SingleBlockPattern(Block block) {
        this.block = Objects.requireNonNull(block, "block cannot be null");
    }

    public Block getBlock() {
        return block;
    }

    @Override
    public String getId() {
        return "block";
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        return block;
    }

    @Override
    public String toString() {
        return NbtFunctions.text(block);
    }
}

