package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.world.Block;

import java.util.ArrayList;
import java.util.List;

/**
 * Parser for WorldEdit-style pattern strings.
 *
 * Supported formats:
 * - Single block: "stone"
 * - Random pattern: "stone,dirt,grass_block"
 * - Weighted pattern: "50%stone,30%dirt,20%grass_block"
 * - Mixed: "stone,50%dirt,grass_block" (non-weighted blocks get weight 1.0)
 */
public class PatternParser {

    /**
     * Parses a pattern string and returns the appropriate Pattern implementation.
     *
     * @param patternString the pattern string (e.g., "stone", "stone,dirt", "50%stone,30%dirt")
     * @param blockResolver function to resolve block names to Block objects
     * @return the parsed Pattern
     * @throws IllegalArgumentException if the pattern string is invalid
     */
    public static dev.buildpali.api.edit.pattern.Pattern parse(
            String patternString,
            BlockResolver blockResolver) {

        if (patternString == null || patternString.trim().isEmpty()) {
            throw new IllegalArgumentException("Pattern string cannot be null or empty");
        }

        String trimmed = patternString.trim();

        // Check if it's a multi-block pattern
        if (!trimmed.contains(",")) {
            // Single block pattern
            Block block = blockResolver.resolve(trimmed);
            if (block == null) {
                throw new IllegalArgumentException("Unknown block: " + trimmed);
            }
            return new SingleBlockPattern(block);
        }

        // Split by comma
        String[] parts = trimmed.split(",");
        List<WeightedPattern.WeightedBlock> weightedBlocks = new ArrayList<>();
        boolean hasWeights = false;
        for (String part : parts) {
            part = part.trim();
            if (part.isEmpty()) continue;

            // Check for weight prefix (e.g., "50%stone")
            if (part.contains("%")) {
                hasWeights = true;
                int percentIndex = part.indexOf('%');
                String weightStr = part.substring(0, percentIndex).trim();
                String blockName = part.substring(percentIndex + 1).trim();

                try {
                    double weight = Double.parseDouble(weightStr);
                    if (weight < 0 || weight > 100) {
                        throw new IllegalArgumentException("Weight must be between 0 and 100: " + weightStr);
                    }
                    Block block = blockResolver.resolve(blockName);
                    if (block == null) {
                        throw new IllegalArgumentException("Unknown block: " + blockName);
                    }
                    weightedBlocks.add(new WeightedPattern.WeightedBlock(block, weight));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Invalid weight in pattern: " + part, e);
                }
            } else {
                Block block = blockResolver.resolve(part);
                if (block == null) {
                    throw new IllegalArgumentException("Unknown block: " + part);
                }
                weightedBlocks.add(new WeightedPattern.WeightedBlock(block, 1.0));
            }
        }

        if (weightedBlocks.isEmpty()) {
            throw new IllegalArgumentException("No valid blocks in pattern: " + patternString);
        }

        // If all blocks have equal weight (no % specified or all weight 1.0), use RandomPattern
        if (!hasWeights) {
            List<Block> blocks = new ArrayList<>();
            for (WeightedPattern.WeightedBlock wb : weightedBlocks) {
                blocks.add(wb.getBlock());
            }
            return new RandomPattern(blocks);
        }

        // Otherwise use WeightedPattern
        return new WeightedPattern(weightedBlocks);
    }

    /**
     * Functional interface for resolving block names to Block objects.
     */
    @FunctionalInterface
    public interface BlockResolver {
        /**
         * Resolves a block name to a Block object.
         *
         * @param blockName the block name (e.g., "stone", "minecraft:stone")
         * @return the Block object
         * @throws IllegalArgumentException if the block name is invalid
         */
        Block resolve(String blockName);
    }
}

