package dev.buildpali.core.logic.materials;

import dev.buildpali.api.materials.MappingException;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.materials.UnknownMappingPolicy;

import java.util.regex.Pattern;

/**
 * The blocks behind the numbers of Minecraft 1.12 and older ({@code 35:14} is red wool), for texts that still use them.
 */
public final class NumberIds {
    private NumberIds() {}

    private static final Pattern NUMBER = Pattern.compile("(\\d{1,3})(?::\\d{1,2})?");
    /** Blocks had the numbers 0 to 255; the ones after them were items. */
    private static final int LAST_BLOCK = 255;

    private static final Pattern NUMERIC_TOKEN = Pattern.compile("[+-]?\\d+(?:\\s*:\\s*[+\\-\\d.\\s:]*)?");

    /** Reject unmapped numbers before a suffix can become a weight or a negated mask can match everything. */
    public static String convertToken(String token) {
        String mapped = block(token);
        if (mapped == null && NUMERIC_TOKEN.matcher(token).matches()) {
            throw new InputException("msg.parse.invalid_number_id", "Unknown block number or data value: " + token,
                "number", token);
        }
        return mapped;
    }

    /** Read on first use: most servers never see a number. */
    private static final class Table {
        static final LegacyIdMetaMapper IDS = LegacyIdMetaMapper.createFromConfig(UnknownMappingPolicy.REJECT, null);
    }

    /** {@code 35:14} or {@code 35} (data value 0) as today's block with its state, without {@code minecraft:}; null when no block had it. */
    public static String block(String number) {
        java.util.regex.Matcher m = NUMBER.matcher(number);
        if (!m.matches() || Integer.parseInt(m.group(1)) > LAST_BLOCK) return null;
        try {
            String id = Table.IDS.mapLegacyToCanonical(number);
            return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
        } catch (MappingException unknown) {
            return null;
        }
    }
}
