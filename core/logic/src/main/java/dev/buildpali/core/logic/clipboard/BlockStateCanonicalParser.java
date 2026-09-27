package dev.buildpali.core.logic.clipboard;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Utility for serializing and parsing canonical block state strings (e.g. "minecraft:oak_log[axis=y]").
 */
public final class BlockStateCanonicalParser {

    private BlockStateCanonicalParser() {}

    /**
     * Serializes block type and properties into a canonical string format.
     */
    public static String toCanonicalString(String blockType, Map<String, String> properties) {
        if (properties == null || properties.isEmpty()) {
            return blockType;
        }

        StringBuilder sb = new StringBuilder(blockType);
        sb.append('[');

        boolean first = true;
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            if (!first) sb.append(',');
            sb.append(entry.getKey()).append('=').append(entry.getValue());
            first = false;
        }

        sb.append(']');
        return sb.toString();
    }

    /**
     * Parsed components from a canonical string.
     */
    public static final class ParsedState {
        private final String blockType;
        private final Map<String, String> properties;

        public ParsedState(String blockType, Map<String, String> properties) {
            this.blockType = blockType;
            this.properties = properties;
        }

        public String getBlockType() {
            return blockType;
        }

        public Map<String, String> getProperties() {
            return properties;
        }
    }

    /**
     * Parses a canonical block state string into blockType and properties map.
     */
    public static ParsedState parse(String canonical) {
        if (canonical == null || canonical.isEmpty()) {
            return new ParsedState("minecraft:air", Collections.emptyMap());
        }

        int bracketStart = canonical.indexOf('[');
        if (bracketStart < 0) {
            return new ParsedState(canonical, Collections.emptyMap());
        }

        String blockType = canonical.substring(0, bracketStart);
        int bracketEnd = canonical.indexOf(']', bracketStart);
        if (bracketEnd < 0) bracketEnd = canonical.length();

        String propsStr = canonical.substring(bracketStart + 1, bracketEnd);
        Map<String, String> props = new HashMap<>();

        if (!propsStr.isEmpty()) {
            int start = 0;
            int len = propsStr.length();
            while (start < len) {
                int comma = propsStr.indexOf(',', start);
                if (comma < 0) comma = len;
                int eq = propsStr.indexOf('=', start);
                if (eq > start && eq < comma) {
                    props.put(propsStr.substring(start, eq).trim(), propsStr.substring(eq + 1, comma).trim());
                }
                start = comma + 1;
            }
        }

        return new ParsedState(blockType, props);
    }
}
