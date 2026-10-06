package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.msg.InputException;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;

/**
 * Registry for transform parsers. Singleton pattern.
 */
public final class TransformRegistry {
    private static final TransformRegistry INSTANCE = new TransformRegistry();

    private final Map<String, TransformParser> parsers = new ConcurrentHashMap<>();

    private TransformRegistry() {}

    public static TransformRegistry getInstance() {
        return INSTANCE;
    }

    public void register(String name, TransformParser parser) {
        if (name == null || parser == null) return;
        parsers.put(name.toLowerCase(java.util.Locale.ROOT), parser);
    }

    public Set<String> getAvailableTransforms() {
        return Collections.unmodifiableSet(parsers.keySet());
    }

    /**
     * Factory method: input format should be like "#rotate[90]" or "#rotate" or "rotate[90]".
     * Returns the parsed ITransform or throws IllegalArgumentException if unknown/invalid.
     */
    public ITransform create(String input) {
        if (input == null) throw new IllegalArgumentException("input is null");
        String s = input.trim();
        // Accept either with or without leading '#'
        if (!s.startsWith("#")) s = "#" + s;

        String name;
        String args = null;
        int idx = s.indexOf('[');
        if (idx >= 0) {
            int end = s.indexOf(']', idx);
            if (end < 0) throw new InputException("msg.parse.transform.missing_closing_transform_args", "Missing closing ']' in transform args");
            name = s.substring(1, idx).trim().toLowerCase(java.util.Locale.ROOT); // skip '#'
            args = s.substring(idx + 1, end).trim();
        } else {
            name = s.substring(1).trim().toLowerCase(java.util.Locale.ROOT); // skip '#'
        }

        TransformParser parser = parsers.get(name);
        if (parser == null) throw new InputException("msg.parse.transform.unknown_transform", "Unknown transform: " + name, "name", name);
        return parser.parse(args);
    }
}
