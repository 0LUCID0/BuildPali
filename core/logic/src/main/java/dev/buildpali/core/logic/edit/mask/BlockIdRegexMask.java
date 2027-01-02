package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.command.syntax.QuotedLiteral;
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
        if (!s.startsWith("'") || QuotedLiteral.quotedEnd(s, 0) != s.length()) {
            throw new InputException("msg.parse.mask.regex_quote", "Enclose the block ID regex in single quotes.");
        }
        return new BlockIdRegexMask(s.substring(1, s.length() - 1).replace("''", "'"));
    }

    static String format(String source) {
        return "regex('" + source.replace("'", "''") + "')";
    }

    @Override
    public boolean needsOnlyTheBlockId() {
        return true;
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
