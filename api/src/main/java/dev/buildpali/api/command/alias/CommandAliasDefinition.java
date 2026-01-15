package dev.buildpali.api.command.alias;

import java.util.Objects;

/**
 * Represents a single user-defined or built-in alias.
 * Example: name = "rtw", expansion = "retexture red:wool white:concrete -seed random"
 */
public final class CommandAliasDefinition {

    private final String name;          // alias key: "rtw"
    private final String expansion;     // full expanded command string
    private final String description;   // optional description shown in /alias list
    private final boolean userDefined;  // true if loaded from user JSON

    public CommandAliasDefinition(
            String name,
            String expansion,
            String description,
            boolean userDefined
    ) {
        this.name = Objects.requireNonNull(name, "name");
        this.expansion = Objects.requireNonNull(expansion, "expansion");
        this.description = description;
        this.userDefined = userDefined;
    }

    public String getName() {
        return name;
    }

    public String getExpansion() {
        return expansion;
    }

    public String getDescription() {
        return description;
    }

    public boolean isUserDefined() {
        return userDefined;
    }
}