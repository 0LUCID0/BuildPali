// dev/buildpali/api/macro/MacroDefinition.java
package dev.buildpali.api.macro;

import java.util.Objects;

/**
 * Immutable macro definition.
 *
 * A macro is identified by an ID and owned optionally by a player.
 * It stores a human-readable name, a script body, and an optional description.
 */
public final class MacroDefinition {

    private final String id;
    private final String ownerId;       // nullable → global macro if null
    private final String name;
    private final String scriptBody;
    private final String description;   // nullable

    public MacroDefinition(String id,
                           String ownerId,
                           String name,
                           String scriptBody,
                           String description) {

        this.id = Objects.requireNonNull(id, "id");
        this.ownerId = ownerId;
        this.name = Objects.requireNonNull(name, "name");
        this.scriptBody = Objects.requireNonNull(scriptBody, "scriptBody");
        this.description = description;
    }

    /** Unique macro identifier. */
    public String getId() {
        return id;
    }

    /** Owner player ID. Null means global macro. */
    public String getOwnerId() {
        return ownerId;
    }

    /** Display name for UI / listing. */
    public String getName() {
        return name;
    }

    /** Raw script text. */
    public String getScriptBody() {
        return scriptBody;
    }

    /** Optional description. */
    public String getDescription() {
        return description;
    }
}