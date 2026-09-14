package dev.buildpali.core.platform.fabric.v1_21_1.command.parser;

import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import java.util.Locale;

/**
 * Parses user-provided block strings into canonical {@link Identifier}s.
 */
public final class BlockArgumentParser {

    private static final String DEFAULT_NAMESPACE = Identifier.DEFAULT_NAMESPACE;

    private BlockArgumentParser() {
    }

    /**
     * Parse a raw argument value into a block identifier. Accepts both
     * fully-qualified IDs (e.g. "minecraft:stone") and bare names ("stone").
     *
     * @param raw user provided argument
     * @return resolved identifier
     * @throws IllegalArgumentException if the value is empty, malformed or unknown
     */
    public static Identifier parse(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Block argument is required");
        }

        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Block argument cannot be empty");
        }

        String normalized = trimmed.toLowerCase(Locale.ROOT);
        String namespace = DEFAULT_NAMESPACE;
        String path = normalized;

        int colonIndex = normalized.indexOf(':');
        if (colonIndex >= 0) {
            namespace = normalized.substring(0, colonIndex);
            path = normalized.substring(colonIndex + 1);
        }

        if (path.isEmpty()) {
            throw new IllegalArgumentException("Block name is missing after namespace: " + raw);
        }

        String canonical = namespace + ":" + path;
        Identifier identifier = Identifier.tryParse(canonical);
        if (identifier == null) {
            throw new IllegalArgumentException("Invalid block identifier: " + raw);
        }

        if (!Registries.BLOCK.containsId(identifier)) {
            // If namespace was not explicitly specified, search mod namespaces
            if (colonIndex < 0) {
                for (Identifier regId : Registries.BLOCK.getIds()) {
                    if (regId.getPath().equals(path)) {
                        return regId;
                    }
                }
            }
            throw new IllegalArgumentException("Unknown block: " + identifier);
        }

        return identifier;
    }
}
