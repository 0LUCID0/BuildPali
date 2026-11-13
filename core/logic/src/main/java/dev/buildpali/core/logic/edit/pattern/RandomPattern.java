package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Pattern that randomly selects from multiple blocks with equal probability.
 * WorldEdit syntax: "stone,dirt,grass_block"
 */
public class RandomPattern implements Pattern {

    private final List<Block> blocks;
    private final Block[] blockArray;
    private final Random random;

    public RandomPattern(List<Block> blocks) {
        this(blocks, ThreadLocalRandom.current());
    }

    public RandomPattern(List<Block> blocks, Random random) {
        if (blocks == null || blocks.isEmpty()) {
            throw new IllegalArgumentException("blocks cannot be null or empty");
        }
        this.blocks = new ArrayList<>(blocks);
        this.blockArray = blocks.toArray(new Block[0]);
        this.random = Objects.requireNonNull(random, "random");
    }

    @Override
    public String getId() {
        return "random";
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        return blockArray[random.nextInt(blockArray.length)];
    }

    public List<Block> getBlocks() {
        return Collections.unmodifiableList(blocks);
    }

    public int size() {
        return blocks.size();
    }
}

