package dev.buildpali.core.logic.edit.pattern;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.BlockPos3i;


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
     * Splits on commas outside [] and () — "50%oak_stairs[facing=east,half=top],stone"
     * is two entries, not three. A plain split tore block states apart.
     */
    static String[] splitTopLevel(String s) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '[' || c == '(') {
                depth++;
            } else if ((c == ']' || c == ')') && depth > 0) {
                depth--;
            } else if (c == ',' && depth == 0) {
                out.add(s.substring(start, i));
                start = i + 1;
            }
        }
        out.add(s.substring(start));
        return out.toArray(new String[0]);
    }

    /**
     * Parses a pattern string and returns the appropriate Pattern implementation.
     *
     * @param patternString the pattern string (e.g., "stone", "stone,dirt", "50%stone,30%dirt")
     * @param blockResolver function to resolve block names to Block objects
     * @return the parsed Pattern
     * @throws IllegalArgumentException if the pattern string is invalid
     */
    public static Pattern parse(
            String patternString,
            BlockResolver blockResolver) {

        if (patternString == null || patternString.trim().isEmpty()) {
            throw new IllegalArgumentException("Pattern string cannot be null or empty");
        }

        String trimmed = patternString.trim();

        // ── Special prefix patterns ────────────────────────────────────────────

        // ## / #existing — keep the current block unchanged (identity pattern)
        if (trimmed.equals("##") || trimmed.equalsIgnoreCase("#existing")
                || trimmed.equalsIgnoreCase("#keep")) {
            return new Pattern() {
                @Override public String getId() { return "existing"; }
                @Override public Block apply(
                        PatternContext ctx,
                        BlockPos3i pos,
                        Block currentBlock) {
                    return currentBlock; // no-op — return what's already there
                }
                @Override public String toString() { return "##"; }
            };
        }

        // #clipboard — use active player clipboard as spatial pattern
        if (trimmed.equalsIgnoreCase("#clipboard")) {
            return new ClipboardPattern(); // fallback = keep existing
        }

        // #hand — use block in player's main hand
        if (trimmed.equalsIgnoreCase("#hand")) {
            return new HandPattern();
        }

        // #biome — use biome-appropriate surface block
        if (trimmed.equalsIgnoreCase("#biome")) {
            return new BiomePattern();
        }

        // #perlin[scale](pat1,pat2,...) or #perlin(pat1,pat2,...)
        // e.g. #perlin[0.05](stone,dirt,grass_block)
        String lower = trimmed.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("#perlin")) {
            return parseNoisePattern(trimmed, blockResolver);
        }

        // #scatter[density](pattern)  — FAWE-style scatter
        // e.g. #scatter[0.3](stone)  or  #scatter[0.1](stone,dirt)
        if (lower.startsWith("#scatter")) {
            return parseScatterPattern(trimmed, blockResolver);
        }

        // %<n>%<pattern>  — surface-layer pattern (top N layers only)
        if (trimmed.startsWith("%")) {
            int secondPct = trimmed.indexOf('%', 1);
            if (secondPct > 1) {
                try {
                    int depth = Integer.parseInt(trimmed.substring(1, secondPct));
                    String innerStr = trimmed.substring(secondPct + 1).trim();
                    if (!innerStr.isEmpty() && depth >= 1) {
                        Pattern innerPat = parse(innerStr, blockResolver);
                        return new SurfaceLayerPattern(depth, innerPat);
                    }
                } catch (NumberFormatException ignored) {
                    // fall through to normal block parsing
                }
            }
        }

        // Check if it's a multi-block pattern
        String[] parts = splitTopLevel(trimmed);
        if (parts.length == 1) {
            // Single block pattern (may carry a state: oak_stairs[facing=east,half=bottom])
            Block block = blockResolver.resolve(trimmed);
            if (block == null) {
                throw new IllegalArgumentException("Unknown block: " + trimmed);
            }
            return new SingleBlockPattern(block);
        }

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

    // ── Scatter Pattern Parser ───────────────────────────────────────────────

    /**
     * Parses {@code #scatter[density](pattern)} or {@code #scatter[density]pattern}
     */
    private static Pattern parseScatterPattern(
            String trimmed, BlockResolver blockResolver) {

        double density = 0.3; // default: 30%
        String innerPart = trimmed;

        int bracketStart = trimmed.indexOf('[');
        int bracketEnd   = trimmed.indexOf(']');
        if (bracketStart > 0 && bracketEnd > bracketStart) {
            try {
                density = Double.parseDouble(trimmed.substring(bracketStart + 1, bracketEnd).trim());
            } catch (NumberFormatException ignored) {}
            innerPart = trimmed.substring(bracketEnd + 1).trim();
        } else {
            innerPart = trimmed.substring("#scatter".length()).trim();
        }

        if (innerPart.startsWith("(") && innerPart.endsWith(")")) {
            innerPart = innerPart.substring(1, innerPart.length() - 1).trim();
        }

        if (innerPart.isEmpty()) {
            throw new IllegalArgumentException("#scatter requires an inner pattern, e.g. #scatter[0.3](stone)");
        }

        Pattern inner = parse(innerPart, blockResolver);
        return new ScatterPattern(density, inner);
    }

    // ── Noise Pattern Parser ─────────────────────────────────────────────────

    /**
     * Parses {@code #perlin[scale](pat1,pat2,...)} or {@code #perlin(pat1,...)}
     */
    private static Pattern parseNoisePattern(
            String trimmed, BlockResolver blockResolver) {

        double scale = 0.05; // default
        String innerPart = trimmed;

        // Extract optional [scale]
        int bracketStart = trimmed.indexOf('[');
        int bracketEnd   = trimmed.indexOf(']');
        if (bracketStart > 0 && bracketEnd > bracketStart) {
            try {
                scale = Double.parseDouble(trimmed.substring(bracketStart + 1, bracketEnd).trim());
            } catch (NumberFormatException ignored) { /* keep default */ }
            innerPart = trimmed.substring(bracketEnd + 1).trim();
        } else {
            // strip "#perlin" prefix
            innerPart = trimmed.substring("#perlin".length()).trim();
        }

        // Strip surrounding parentheses if present
        if (innerPart.startsWith("(") && innerPart.endsWith(")")) {
            innerPart = innerPart.substring(1, innerPart.length() - 1).trim();
        }

        if (innerPart.isEmpty()) {
            throw new IllegalArgumentException("#perlin requires inner patterns, e.g. #perlin[0.05](stone,dirt)");
        }

        // Parse comma-separated inner patterns
        String[] parts = splitTopLevel(innerPart);
        List<Pattern> innerPatterns = new ArrayList<>();
        for (String part : parts) {
            part = part.trim();
            if (!part.isEmpty()) {
                innerPatterns.add(parse(part, blockResolver));
            }
        }
        if (innerPatterns.isEmpty()) {
            throw new IllegalArgumentException("#perlin: no valid inner patterns found");
        }
        return new NoisePattern(scale, innerPatterns);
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

