package dev.buildpali.core.logic.edit.remap;

import java.util.Collections;
import java.util.Map;

/**
 * Result of a single block remap operation.
 */
public final class RemapResult {
    private final boolean remapped;
    private final String originalId;
    private final String targetId;
    private final Map<String, String> preservedProperties;
    private final SkipReason skipReason;

    private RemapResult(boolean remapped, String originalId, String targetId,
                       Map<String, String> preservedProperties, SkipReason skipReason) {
        this.remapped = remapped;
        this.originalId = originalId;
        this.targetId = targetId;
        this.preservedProperties = preservedProperties;
        this.skipReason = skipReason;
    }

    public boolean isRemapped() { return remapped; }
    public String getOriginalId() { return originalId; }
    public String getTargetId() { return targetId; }
    public Map<String, String> getPreservedProperties() {
        return preservedProperties != null ? preservedProperties : Collections.emptyMap();
    }
    public SkipReason getSkipReason() { return skipReason; }

    public static RemapResult success(String originalId, String targetId, Map<String, String> properties) {
        return new RemapResult(true, originalId, targetId, properties, null);
    }

    public static RemapResult skipped(String originalId, SkipReason reason) {
        return new RemapResult(false, originalId, null, null, reason);
    }
}
