// dev/buildpali/api/presets/CommandPreset.java
package dev.buildpali.api.preset;

import java.util.Objects;

/**
 * Value object representing a stored command preset.
 *
 * A command preset stores:
 *  - id: unique identifier (namespaced or user-local)
 *  - ownerId: optional player ID (null → global preset)
 *  - commandLine: the full command string to execute
 *  - description: optional human-readable description
 *
 * This API is immutable and contains no processing logic.
 */
public final class CommandPreset {

    private final String id;
    private final String ownerId;       // nullable → global preset
    private final String commandLine;
    private final String description;   // nullable

    public CommandPreset(
            String id,
            String ownerId,
            String commandLine,
            String description
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.commandLine = Objects.requireNonNull(commandLine, "commandLine");
        this.ownerId = ownerId;
        this.description = description;
    }

    /**
     * Unique preset identifier.
     */
    public String getId() {
        return id;
    }

    /**
     * Player ID that owns this preset.
     * Null indicates a global preset.
     */
    public String getOwnerId() {
        return ownerId;
    }

    /**
     * Full command text stored in this preset.
     */
    public String getCommandLine() {
        return commandLine;
    }

    /**
     * Optional description for UI or documentation.
     */
    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return "CommandPreset{" +
                "id='" + id + '\'' +
                ", ownerId='" + ownerId + '\'' +
                ", commandLine='" + commandLine + '\'' +
                ", description='" + description + '\'' +
                '}';
    }
}