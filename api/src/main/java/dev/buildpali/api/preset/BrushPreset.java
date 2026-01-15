// dev/buildpali/api/presets/BrushPreset.java
package dev.buildpali.api.preset;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Value object representing a saved brush preset.
 *
 * A preset stores:
 *  - id: unique identifier (namespaced or user-scoped)
 *  - ownerId: optional player ID (null means global preset)
 *  - brushType: the registered brush ID ("sphere", "noise", "clipboard", ...)
 *  - options: key-value pairs representing brush parameters
 *
 * The API is immutable and contains no logic.
 */
public final class BrushPreset {

    private final String id;
    private final String ownerId; // nullable = global preset
    private final String brushType;
    private final Map<String, String> options;

    public BrushPreset(
            String id,
            String ownerId,
            String brushType,
            Map<String, String> options
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.brushType = Objects.requireNonNull(brushType, "brushType");
        this.ownerId = ownerId;
        this.options = options == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(options);
    }

    /**
     * Unique preset identifier.
     */
    public String getId() {
        return id;
    }

    /**
     * Optional player ID that owns this preset.
     * Null indicates a global preset shared for everyone.
     */
    public String getOwnerId() {
        return ownerId;
    }

    /**
     * ID of the brush type (must exist in BrushRegistry at runtime).
     */
    public String getBrushType() {
        return brushType;
    }

    /**
     * Immutable map of stored brush options.
     */
    public Map<String, String> getOptions() {
        return options;
    }

    @Override
    public String toString() {
        return "BrushPreset{" +
                "id='" + id + '\'' +
                ", ownerId='" + ownerId + '\'' +
                ", brushType='" + brushType + '\'' +
                ", options=" + options +
                '}';
    }
}