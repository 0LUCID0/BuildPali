package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Matches a quoted Java regular expression against complete namespaced block IDs, caching one result per ID. */
public final class BlockIdRegexMask implements Mask {
    private final Pattern pattern;
    private final Map<String, Boolean> matches = new ConcurrentHashMap<>();

    private BlockIdRegexMask(String source) {
        try {
            pattern = Pattern.compile(source);
        } catch (PatternSyntaxException error) {
            throw new InputException("msg.parse.mask.invalid_regex", "Invalid block ID regex: " + error.getDescription(),
                    "reason", error.getDescription());
        }
    }

    static Mask parse(String literal) {
        String s = literal.trim();
        if (!s.startsWith("'") || quotedEnd(s, 0) != s.length()) {
            throw new InputException("msg.parse.mask.regex_quote", "Enclose the block ID regex in single quotes.");
        }
        return new BlockIdRegexMask(s.substring(1, s.length() - 1).replace("''", "'"));
    }

    static String format(String source) {
        return "regex('" + source.replace("'", "''") + "')";
    }

    // A doubled apostrophe is literal. Backslashes belong to the Java regex.
    private static int quotedEnd(String text, int opening) {
        for (int i = opening + 1; i < text.length(); i++) {
            if (text.charAt(i) != '\'') continue;
            if (i + 1 == text.length() || text.charAt(i + 1) != '\'') return i + 1;
            i++;
        }
        return -1;
    }

    /** Returns the exclusive end of a regex literal at this apostrophe, or the original index outside one. */
    public static int literalEnd(String text, int index) {
        if (text.charAt(index) != '\'') return index;
        int p = index - 1;
        while (p >= 0 && Character.isWhitespace(text.charAt(p))) p--;
        if (p < 5 || text.charAt(p) != '(' || !text.regionMatches(true, p - 5, "regex", 0, 5)) return index;
        int end = quotedEnd(text, index);
        // While reading an unfinished command, keep the remaining text in the literal.
        // parse() reports a missing closing quote once the argument is evaluated.
        return end < 0 ? text.length() : end;
    }

    @Override
    public boolean isPositionIndependent() {
        return true;
    }

    @Override public boolean test(BlockPos3i pos, String blockId) {
        return blockId != null && matches.computeIfAbsent(blockId,
                id -> pattern.matcher(PlatformBlockInfo.namespaced(id)).matches());
    }

    @Override public String toString() {
        return format(pattern.pattern());
    }
}
