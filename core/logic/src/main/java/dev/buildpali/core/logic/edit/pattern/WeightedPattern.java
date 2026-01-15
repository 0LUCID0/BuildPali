package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * Pattern that randomly selects from multiple blocks with weighted probabilities.
 * WorldEdit syntax: "50%stone,30%dirt,20%grass_block"
 */
public class WeightedPattern implements Pattern {

    private final List<WeightedBlock> weightedBlocks;
    private final double totalWeight;
    private final Random random;

    public WeightedPattern(List<WeightedBlock> weightedBlocks) {
        this(weightedBlocks, new Random());
    }

    public WeightedPattern(List<WeightedBlock> weightedBlocks, Random random) {
        if (weightedBlocks == null || weightedBlocks.isEmpty()) {
            throw new IllegalArgumentException("weightedBlocks cannot be null or empty");
        }
        this.weightedBlocks = new ArrayList<>(weightedBlocks);
        this.random = Objects.requireNonNull(random, "random");

        double sum = 0;
        for (WeightedBlock wb : weightedBlocks) {
            sum += wb.weight;
        }
        this.totalWeight = sum;
    }

    @Override
    public String getId() {
        return "weighted";
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        double value = random.nextDouble() * totalWeight;
        double cumulative = 0;

        for (WeightedBlock wb : weightedBlocks) {
            cumulative += wb.weight;
            if (value <= cumulative) {
                return wb.block;
            }
        }

        // Fallback (should not happen)
        return weightedBlocks.get(weightedBlocks.size() - 1).block;
    }

    public List<WeightedBlock> getWeightedBlocks() {
        return Collections.unmodifiableList(weightedBlocks);
    }

    public double getTotalWeight() {
        return totalWeight;
    }

    /**
     * Represents a block with its weight.
     */
    public static class WeightedBlock {
        private final Block block;
        private final double weight;

        public WeightedBlock(Block block, double weight) {
            this.block = Objects.requireNonNull(block, "block");
            if (weight <= 0) {
                throw new IllegalArgumentException("weight must be positive");
            }
            this.weight = weight;
        }

        public Block getBlock() {
            return block;
        }

        public double getWeight() {
            return weight;
        }
    }
}

