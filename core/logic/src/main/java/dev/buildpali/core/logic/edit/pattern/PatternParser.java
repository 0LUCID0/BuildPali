package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.util.InputDepth;
import dev.buildpali.api.command.syntax.QuotedLiteral;
import dev.buildpali.core.logic.edit.UserFunctions;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.paint.PaintPhysics;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.MaskParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

/**
 * Parser for BuildPali's native pattern syntax.
 *
 * <p>Supported forms: single blocks ({@code stone}, {@code oak_stairs[facing=north]}),
 * block tags ({@code #logs}), random/weighted comma lists ({@code weight(3,stone),dirt}),
 * grouped sub-patterns ({@code (stone,dirt)}), and functions ({@code noise(...)},
 * {@code gradient(...)}, {@code hand()}, ...). WorldEdit and FAWE pattern forms are refused
 * with the rewritten native form from {@link WorldEditPatterns}.</p>
 */
public class PatternParser {

    private static final java.util.regex.Pattern PERCENT_WEIGHT =
        java.util.regex.Pattern.compile("\\d+(?:\\.\\d+)?%(.+)");

    /**
     * Parses a pattern string using BuildPali's native pattern syntax.
     *
     * @param patternString the pattern expression
     * @param blockResolver resolver for single block names/states
     * @return the parsed {@link Pattern}
     * @throws InputException if the syntax is invalid or uses WorldEdit/FAWE notation
     */
    public static Pattern parse(String patternString, BlockResolver blockResolver) {
        if (patternString == null || patternString.trim().isEmpty()) {
            throw new InputException("msg.parse.pattern.pattern_string_cannot_be_null_empty",
                "Pattern string cannot be null or empty");
        }

        String trimmed = InputDepth.check(patternString.trim());
        checkBalanced(trimmed);

        // Strip redundant outer grouping parentheses ((a, b)) -> a, b
        String unwrapped = unwrapOuterParens(trimmed);
        if (!unwrapped.equals(trimmed)) {
            return parse(unwrapped, blockResolver);
        }

        // Refuse WorldEdit / FAWE forms with canonical native rewrite hint
        if (isWorldEditForm(trimmed)) {
            String converted = WorldEditPatterns.convert(trimmed);
            throw new InputException("msg.parse.pattern.worldedit_form",
                "Write patterns in BuildPali syntax: " + converted,
                "converted", converted);
        }

        List<String> parts = MaskParser.splitTop(trimmed, ',', false);
        if (parts.size() == 1) {
            return parseItem(parts.get(0).trim(), blockResolver);
        }

        List<WeightedPattern.WeightedEntry> entries = new ArrayList<>();
        boolean hasWeights = false;
        for (String raw : parts) {
            String part = raw.trim();
            if (part.isEmpty()) {
                throw new InputException("msg.parse.pattern.no_valid_blocks_pattern",
                    "Empty entry in pattern: " + patternString, "patternString", patternString);
            }
            if (isWorldEditForm(part)) {
                String converted = WorldEditPatterns.convert(trimmed);
                throw new InputException("msg.parse.pattern.worldedit_form",
                    "Write patterns in BuildPali syntax: " + converted,
                    "converted", converted);
            }
            if (isWeightCall(part)) hasWeights = true;
            entries.addAll(PatternFunctions.parseEntries(part, blockResolver));
        }

        if (entries.isEmpty()) {
            throw new InputException("msg.parse.pattern.no_valid_blocks_pattern",
                "No valid blocks in pattern: " + patternString, "patternString", patternString);
        }

        if (!hasWeights) {
            List<Block> singleBlocks = extractSingleBlocks(entries);
            if (singleBlocks != null) {
                return new RandomPattern(singleBlocks);
            }
            List<Pattern> innerPatterns = new ArrayList<>(entries.size());
            for (WeightedPattern.WeightedEntry e : entries) {
                innerPatterns.add(e.getPattern());
            }
            return RandomPattern.ofPatterns(innerPatterns);
        }

        List<WeightedPattern.WeightedBlock> singleWeighted = extractWeightedBlocks(entries);
        if (singleWeighted != null) {
            return new WeightedPattern(singleWeighted);
        }
        return WeightedPattern.ofPatterns(entries);
    }

    /** {@link #parse} for code that decides each cell on its own (a brush): refuses a pattern that must know all of them. */
    public static Pattern parsePerCell(String patternString, BlockResolver blockResolver) {
        Pattern pattern = parse(patternString, blockResolver);
        if (pattern.needsAllCells()) throw ExactPattern.refusedPerCell();
        return pattern;
    }

    private static Pattern parseItem(String item, BlockResolver blockResolver) {
        if (item.isEmpty()) {
            throw new InputException("msg.parse.pattern.pattern_string_cannot_be_null_empty",
                "Pattern string cannot be null or empty");
        }

        if (UserFunctions.isParameter(item)) return UserFunctions.parameter(item, Pattern.class);

        // Function call: name(args...)
        String[] call = splitCall(item);
        if (call != null) {
            Pattern custom = UserFunctions.pattern(call[0], call[1], blockResolver);
            if (custom != null) return custom;
            return PatternFunctions.call(call[0], call[1], item, blockResolver);
        }

        // Native single-# block tag: #logs, #minecraft:wool
        if (item.startsWith("#")) {
            return parseTagPattern(item.substring(1).trim(), blockResolver);
        }

        // Refusal for bare function name without (): e.g., hand -> hand()
        if (PatternFunctions.isFunction(item)) {
            String lower = item.toLowerCase(Locale.ROOT);
            String fixed = lower + "()";
            throw new InputException("msg.parse.pattern.function_needs_brackets",
                "Write '" + fixed + "' — pattern functions take parentheses",
                "fixed", fixed);
        }

        // Block id/state resolution
        Block block = blockResolver.resolve(item);
        if (block != null) {
            return new SingleBlockPattern(placed(block, item));
        }

        throw new InputException("msg.parse.pattern.unknown_block",
            "Unknown block: " + item, "block", item);
    }

    /**
     * {@code block} as an edit places it when it was asked for as {@code written}: leaves are persistent, so what was
     * built does not wither, unless their {@code persistent} was written out. A change of kind that keeps the state
     * ({@code keep()}, {@code swap()}) and copied blocks keep their own; tree tools do not come through here.
     */
    static Block placed(Block block, String written) {
        if (block == null || !PaintPhysics.keepsPersistent(block.getId()) || written.contains("persistent=")) return block;
        return block.withProperty("persistent", "true");
    }

    private static Pattern parseTagPattern(String rawTag, BlockResolver blockResolver) {
        return new RandomPattern(tagBlocks(rawTag, blockResolver));
    }

    /** The blocks of a tag, each in its default state; refuses an unknown or empty tag. */
    static List<Block> tagBlocks(String rawTag, BlockResolver blockResolver) {
        String ns = PlatformBlockInfo.namespaced(rawTag);
        PlatformBlockInfo info = PlatformBlockInfo.get();
        if (rawTag.isEmpty() || !info.tagExists(ns)) {
            throw new InputException("msg.parse.mask.unknown_block_tag",
                "Unknown block tag: #" + rawTag, "tag", rawTag);
        }
        List<Block> blocks = new ArrayList<>();
        for (String id : info.tagBlocks(ns)) {
            blocks.add(placed(blockResolver.resolve(id), id));
        }
        if (blocks.isEmpty()) {
            throw new InputException("msg.parse.pattern.block_tag_holds_no_blocks",
                "Block tag #" + rawTag + " holds no blocks", "spec", rawTag);
        }
        return blocks;
    }

    /**
     * Returns {@code true} when {@code s} uses WorldEdit or FAWE pattern notation that should
     * be refused natively and rewritten with {@link WorldEditPatterns}.
     */
    static boolean isWorldEditForm(String s) {
        if (s == null) return false;
        String t = s.trim();
        if (t.isEmpty()) return false;
        List<String> parts = MaskParser.splitTop(t, ',', false);
        for (String raw : parts) {
            String p = raw.trim();
            if (p.isEmpty()) continue;
            if (p.startsWith("%") || p.startsWith("*") || p.startsWith("^")
                    || (p.startsWith("$") && !UserFunctions.isParameter(p)) || p.startsWith("##")) {
                return true;
            }
            if (p.startsWith("#") && (p.indexOf('[') >= 0 || p.toLowerCase(Locale.ROOT).startsWith("#color:")
                    || p.indexOf('@') >= 0 || p.indexOf('(') >= 0 || WorldEditPatterns.isLegacyHash(p))) {
                return true;
            }
            Matcher pct = PERCENT_WEIGHT.matcher(p);
            if (pct.matches()) return true;
            if (WorldEditPatterns.splitTrailingRatio(p) != null) return true;
            if (WorldEditPatterns.hasBlockData(p) || WorldEditPatterns.isSlotFormulaOrNumber(p)) return true;
        }
        return false;
    }

    /** Splits {@code name(args)} when the entire trimmed string is a function call. */
    static String[] splitCall(String s) {
        int open = s.indexOf('(');
        if (open <= 0 || !s.endsWith(")")) return null;
        String name = s.substring(0, open).trim();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_') return null;
        }
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            int literalEnd = QuotedLiteral.end(s, i);
            if (literalEnd > i) {
                i = literalEnd - 1;
                continue;
            }
            if (c == '(' || c == '[') depth++;
            else if (c == ')' || c == ']') {
                depth--;
                if (depth == 0 && i < s.length() - 1) return null;
            }
        }
        return new String[]{name, s.substring(open + 1, s.length() - 1)};
    }

    /** Returns {@code true} if {@code s} starts with {@code (} matching its final {@code )}. */
    static boolean isWrappedInParens(String s) {
        if (s.length() < 2 || !s.startsWith("(") || !s.endsWith(")")) return false;
        int depth = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int literalEnd = QuotedLiteral.end(s, i);
            if (literalEnd > i) {
                i = literalEnd - 1;
                continue;
            }
            if (c == '(' || c == '[') depth++;
            else if (c == ')' || c == ']') {
                depth--;
                if (depth == 0) return i == s.length() - 1;
            }
        }
        return false;
    }

    static String unwrapOuterParens(String s) {
        String cur = s;
        while (isWrappedInParens(cur)) {
            cur = cur.substring(1, cur.length() - 1).trim();
        }
        return cur;
    }

    private static boolean isWeightCall(String item) {
        String unwrapped = unwrapOuterParens(item.trim());
        String[] call = splitCall(unwrapped);
        return call != null && "weight".equalsIgnoreCase(call[0]);
    }

    private static void checkBalanced(String s) {
        int paren = 0;
        int bracket = 0;
        for (int i = 0; i < s.length(); i++) {
            int literalEnd = QuotedLiteral.end(s, i);
            if (literalEnd > i) {
                i = literalEnd - 1;
                continue;
            }
            char c = s.charAt(i);
            if (c == '(') paren++;
            else if (c == ')') paren--;
            else if (c == '[') bracket++;
            else if (c == ']') bracket--;
            if (paren < 0 || bracket < 0) {
                throw new InputException("msg.parse.pattern.unbalanced_brackets",
                    "Unbalanced brackets in pattern: " + s, "pattern", s);
            }
        }
        if (paren != 0 || bracket != 0) {
            throw new InputException("msg.parse.pattern.unbalanced_brackets",
                "Unbalanced brackets in pattern: " + s, "pattern", s);
        }
    }

    private static List<Block> extractSingleBlocks(List<WeightedPattern.WeightedEntry> entries) {
        List<Block> out = new ArrayList<>(entries.size());
        for (WeightedPattern.WeightedEntry e : entries) {
            if (!(e.getPattern() instanceof SingleBlockPattern)) return null;
            out.add(((SingleBlockPattern) e.getPattern()).getBlock());
        }
        return out;
    }

    private static List<WeightedPattern.WeightedBlock> extractWeightedBlocks(List<WeightedPattern.WeightedEntry> entries) {
        List<WeightedPattern.WeightedBlock> out = new ArrayList<>(entries.size());
        for (WeightedPattern.WeightedEntry e : entries) {
            if (!(e.getPattern() instanceof SingleBlockPattern)) return null;
            out.add(new WeightedPattern.WeightedBlock(
                ((SingleBlockPattern) e.getPattern()).getBlock(), e.getWeight()));
        }
        return out;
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

    /** A resolver for a pattern laid along a path: {@code gradient(path,...)} reads from it where a place lies. */
    public interface PathResolver extends BlockResolver {
        /** From 0 at the start of the path to 1 at its end; NaN off the path. */
        double along(BlockPos3i pos);
    }
}
