package dev.buildpali.api.materials;

/**
 * Policy to apply when a legacy mapping cannot be resolved.
 */
public enum UnknownMappingPolicy {
    /**
     * Throw an error / reject the operation. (Strict)
     */
    REJECT,

    /**
     * Return a safe fallback block (e.g., "minecraft:air").
     */
    FALLBACK_TO_AIR,

    /**
     * Log a warning and fallback to a provided default.
     */
    WARN_AND_FALLBACK
}

