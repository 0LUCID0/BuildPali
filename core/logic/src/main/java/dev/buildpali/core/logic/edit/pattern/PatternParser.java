package dev.buildpali.core.logic.edit.pattern;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.BlockPos3i;


import dev.buildpali.api.world.Block;

import java.util.ArrayList;
import java.util.List;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;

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
            throw new InputException("msg.parse.pattern.pattern_string_cannot_be_null_empty", "Pattern string cannot be null or empty");
        }

        String trimmed = patternString.trim();

        // ── Special prefix patterns ────────────────────────────────────────────

        // ## / #existing — keep the current block unchanged (identity pattern)
        if (trimmed.equals("##") || trimmed.equalsIgnoreCase("#existing")
                || trimmed.equalsIgnoreCase("#keep")) {
            return new Pattern() {
                @Override public String getId() { return "existing"; }
                // it is what is there: a pattern that moves it (#offset[#existing][0][-1][0]) must read it
                @Override public boolean readsCurrentBlock() { return true; }
                @Override public Block apply(
                        PatternContext ctx,
                        BlockPos3i pos,
                        Block currentBlock) {
                    return currentBlock; // no-op — return what's already there
                }
                @Override public String toString() { return "##"; }
            };
        }

        // FastAsyncWorldEdit's bracketed patterns: #linear[..], #mask[..], #offset[..], #spread[..],
        // #typeswap[..], #buffer[..], #simplex / #perlin / #rmf / #voronoi [scale][list], #hotbar ...
        Pattern fawe = FawePatternSyntax.parse(trimmed, blockResolver);
        if (fawe != null) return fawe;

        // ##wool — a random block of the tag;  ##*wool — any state of any of them (WorldEdit)
        if (trimmed.startsWith("##")) {
            return parseTagPattern(trimmed.substring(2).trim(), blockResolver);
        }

        // #clipboard / #copy, optionally shifted: #clipboard@[1,0,0] (WorldEdit)
        Matcher clip = CLIPBOARD.matcher(trimmed);
        if (clip.matches()) {
            BlockPos3i offset = clip.group(1) == null ? null : BlockPos3i.of(
                Integer.parseInt(clip.group(1)), Integer.parseInt(clip.group(2)), Integer.parseInt(clip.group(3)));
            return new ClipboardPattern(null, offset); // fallback = keep existing
        }

        // #hand / hand — use block in player's main hand
        if (trimmed.equalsIgnoreCase("#hand") || trimmed.equalsIgnoreCase("hand")) {
            return new HandPattern();
        }

        // ^spruce_stairs, ^[facing=north], ^spruce_stairs[facing=north] — change what's there (WorldEdit)
        if (trimmed.startsWith("^")) {
            return parseApplyPattern(trimmed.substring(1).trim(), blockResolver);
        }

        // *oak_log — a random state of the block (WorldEdit)
        if (trimmed.startsWith("*")) {
            String id = trimmed.substring(1).trim();
            return new RandomPattern(allStatesOf(id, blockResolver));
        }

        // FAWE's biome pattern ($plains, #biome[plains]): the biome where it's applied, the block kept
        if (trimmed.startsWith("$") || (lower0(trimmed).startsWith("#biome[") && trimmed.endsWith("]"))) {
            String id = trimmed.startsWith("$") ? trimmed.substring(1).trim()
                : trimmed.substring("#biome[".length(), trimmed.length() - 1).trim();
            if (id.isEmpty()) throw new InputException("msg.parse.pattern.biome_pattern_needs_biome_plains", "A biome pattern needs a biome: $plains");
            String ns = PlatformBlockInfo.namespaced(id);
            if (!PlatformBlockInfo.get().biomeExists(ns)) {
                throw new InputException("msg.parse.mask.unknown_biome", "Unknown biome: " + id, "biome", id);
            }
            return new BiomeApplyPattern(ns);
        }

        // #biome — use biome-appropriate surface block
        if (trimmed.equalsIgnoreCase("#biome")) {
            return new BiomePattern();
        }

        // #perlin[scale](pat1,pat2,...) or #perlin(pat1,pat2,...)
        // e.g. #perlin[0.05](stone,dirt,grass_block)
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("#perlin")) {
            return parseNoisePattern(trimmed, blockResolver);
        }

        // #color:ff0000, #color:255,0,0, #color:red, #color[ff0000] — FAWE's colour pattern: the palette
        // block nearest the colour (within the player's //gtexture)
        if (lower.startsWith("#color")) {
            return ColorPattern.parse(trimmed.substring("#color".length()), blockResolver);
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
            // "50%stone" alone is a list of one (WorldEdit): always that block
            Matcher weighted = SINGLE_WEIGHTED.matcher(trimmed);
            if (weighted.matches()) return parse(weighted.group(1), blockResolver);
            // Canonical ratio on a single entry ("stone:3") -> parse base block
            String[] singleRatio = splitTrailingRatio(trimmed);
            if (singleRatio != null) return parse(singleRatio[0], blockResolver);
            // Single block pattern (may carry a state: oak_stairs[facing=east,half=bottom])
            Block block = blockResolver.resolve(trimmed);
            if (block == null) {
                throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + trimmed, "block", trimmed);
            }
            return new SingleBlockPattern(block);
        }

        List<WeightedPattern.WeightedBlock> weightedBlocks = new ArrayList<>();
        boolean hasWeights = false;
        for (String part : parts) {
            part = part.trim();
            if (part.isEmpty()) continue;

            String[] ratio = splitTrailingRatio(part);
            // Check for weight prefix (e.g., "50%stone") or canonical ratio suffix (e.g., "stone:3")
            if (part.contains("%")) {
                hasWeights = true;
                int percentIndex = part.indexOf('%');
                String weightStr = part.substring(0, percentIndex).trim();
                String blockName = part.substring(percentIndex + 1).trim();

                try {
                    double weight = Double.parseDouble(weightStr);
                    if (weight < 0 || weight > 100) {
                        throw new InputException("msg.parse.pattern.weight_must_be_between", "Weight must be between 0 and 100: " + weightStr, "weightStr", weightStr);
                    }
                    Block block = blockResolver.resolve(blockName);
                    if (block == null) {
                        throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + blockName, "block", blockName);
                    }
                    weightedBlocks.add(new WeightedPattern.WeightedBlock(block, weight));
                } catch (NumberFormatException e) {
                    throw new InputException("msg.parse.pattern.invalid_weight_pattern", "Invalid weight in pattern: " + part, "part", part).withCause(e);
                }
            } else if (ratio != null) {
                hasWeights = true;
                try {
                    double weight = Double.parseDouble(ratio[1]);
                    if (weight <= 0 || Double.isNaN(weight) || Double.isInfinite(weight)) {
                        throw new InputException("msg.parse.pattern.invalid_weight_pattern", "Invalid weight in pattern: " + part, "part", part);
                    }
                    Block block = blockResolver.resolve(ratio[0]);
                    if (block == null) {
                        throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + ratio[0], "block", ratio[0]);
                    }
                    weightedBlocks.add(new WeightedPattern.WeightedBlock(block, weight));
                } catch (NumberFormatException e) {
                    throw new InputException("msg.parse.pattern.invalid_weight_pattern", "Invalid weight in pattern: " + part, "part", part).withCause(e);
                }
            } else {
                Block block = blockResolver.resolve(part);
                if (block == null) {
                    throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + part, "block", part);
                }
                weightedBlocks.add(new WeightedPattern.WeightedBlock(block, 1.0));
            }
        }

        if (weightedBlocks.isEmpty()) {
            throw new InputException("msg.parse.pattern.no_valid_blocks_pattern", "No valid blocks in pattern: " + patternString, "patternString", patternString);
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

    private static String lower0(String s) {
        return s.toLowerCase(Locale.ROOT);
    }

    /**
     * Splits canonical ratio syntax ({@code stone:3}, {@code oak_stairs[facing=north]:2.5}) outside brackets/braces.
     * Returns {@code null} for plain namespaced ids like {@code minecraft:stone} whose suffix is non-numeric.
     */
    static String[] splitTrailingRatio(String part) {
        if (part == null || part.isEmpty()) return null;
        int bracketDepth = 0;
        int braceDepth = 0;
        int lastColon = -1;
        for (int i = 0; i < part.length(); i++) {
            char c = part.charAt(i);
            if (c == '[') bracketDepth++;
            else if (c == ']' && bracketDepth > 0) bracketDepth--;
            else if (c == '{') braceDepth++;
            else if (c == '}' && braceDepth > 0) braceDepth--;
            else if (c == ':' && bracketDepth == 0 && braceDepth == 0) {
                lastColon = i;
            }
        }
        if (lastColon <= 0 || lastColon >= part.length() - 1) return null;
        String base = part.substring(0, lastColon).trim();
        String suffix = part.substring(lastColon + 1).trim();
        if (base.isEmpty() || !RATIO_NUMBER.matcher(suffix).matches()) return null;
        return new String[]{base, suffix};
    }

    private static final java.util.regex.Pattern RATIO_NUMBER = java.util.regex.Pattern.compile(
        "\\d+(?:\\.\\d+)?");

    /** A weight in front of a single entry: 50%stone. */
    private static final java.util.regex.Pattern SINGLE_WEIGHTED = java.util.regex.Pattern.compile(
        "\\d+(?:\\.\\d+)?%(.+)");
    /** #clipboard or #copy, with an optional @[x,y,z] offset. */
    private static final java.util.regex.Pattern CLIPBOARD = java.util.regex.Pattern.compile(
        "#(?:clipboard|copy)(?:@\\[\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*])?",
        java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern TYPE_AND_STATE = java.util.regex.Pattern.compile(
        "([a-z0-9_.:/-]*)(?:\\[([^\\]]*)])?", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** {@code wool} → a random block of #wool; {@code *wool} → a random state of any of them. */
    private static Pattern parseTagPattern(String spec, BlockResolver blockResolver) {
        boolean anyState = spec.startsWith("*");
        String tag = PlatformBlockInfo.namespaced(anyState ? spec.substring(1) : spec);
        PlatformBlockInfo info = PlatformBlockInfo.get();
        if (spec.isEmpty() || !info.tagExists(tag)) {
            throw new InputException("msg.parse.mask.unknown_block_tag", "Unknown block tag: ##" + spec, "tag", spec);
        }
        List<Block> blocks = new ArrayList<>();
        for (String id : info.tagBlocks(tag)) {
            if (anyState) blocks.addAll(allStatesOf(id, blockResolver));
            else blocks.add(blockResolver.resolve(id));
        }
        if (blocks.isEmpty()) throw new InputException("msg.parse.pattern.block_tag_holds_no_blocks", "Block tag ##" + spec + " holds no blocks", "spec", spec);
        return new RandomPattern(blocks);
    }

    /** {@code spruce_stairs}, {@code [facing=north]} or {@code spruce_stairs[facing=north]} after the ^. */
    private static Pattern parseApplyPattern(String spec, BlockResolver blockResolver) {
        Matcher m = TYPE_AND_STATE.matcher(spec);
        if (spec.isEmpty() || !m.matches() || (m.group(1).isEmpty() && m.group(2) == null)) {
            throw new InputException("msg.parse.pattern.needs_block_state_spruce_stairs_facing_n", "^ needs a block and/or a state: ^spruce_stairs, ^[facing=north]");
        }
        Block type = m.group(1).isEmpty() ? null : blockResolver.resolve(m.group(1));
        if (!m.group(1).isEmpty() && type == null) {
            throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + m.group(1), "block", m.group(1));
        }
        Map<String, String> props = new LinkedHashMap<>();
        if (m.group(2) != null) {
            for (String kv : m.group(2).split(",")) {
                int eq = kv.indexOf('=');
                if (eq <= 0 || eq == kv.length() - 1) {
                    throw new InputException("msg.parse.mask.bad_block_property_want_name_value", "Bad block property '" + kv.trim() + "' (want name=value)", "pair", kv.trim());
                }
                props.put(kv.substring(0, eq).trim().toLowerCase(Locale.ROOT),
                          kv.substring(eq + 1).trim().toLowerCase(Locale.ROOT));
            }
        }
        return new TypeOrStateApplyPattern(type, props);
    }

    /** Every state of {@code id}, as blocks — the game lists them; without it there is no list. */
    private static List<Block> allStatesOf(String id, BlockResolver blockResolver) {
        if (id == null || id.isEmpty()) throw new InputException("msg.parse.pattern.needs_block_oak_log", "* needs a block: *oak_log");
        Block base = blockResolver.resolve(id);
        if (base == null) throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + id, "block", id);
        List<Map<String, String>> states = PlatformBlockInfo.get()
            .allStates(PlatformBlockInfo.namespaced(id));
        List<Block> out = new ArrayList<>();
        for (Map<String, String> state : states) {
            Block b = base;
            for (Map.Entry<String, String> p : state.entrySet()) b = b.withProperty(p.getKey(), p.getValue());
            out.add(b);
        }
        if (out.isEmpty()) out.add(base);   // a block without states has just the one
        return out;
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
            throw new InputException("msg.parse.pattern.scatter_requires_inner_pattern_scatter_s", "#scatter requires an inner pattern, e.g. #scatter[0.3](stone)");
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
            throw new InputException("msg.parse.pattern.perlin_requires_inner_patterns_perlin_st", "#perlin requires inner patterns, e.g. #perlin[0.05](stone,dirt)");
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
            throw new InputException("msg.parse.pattern.perlin_no_valid_inner_patterns_found", "#perlin: no valid inner patterns found");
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

