package dev.buildpali.api.command.model;

import java.util.List;
import java.util.Objects;

/**
 * Metadata for a command.
 */
public final class CommandMeta {
    private final String name;
    private final List<String> aliases;
    private final String description;
    private final String permission;
    private final String usage;

    public CommandMeta(String name, List<String> aliases, String description, String permission, String usage) {
        this.name = name;
        this.aliases = aliases;
        this.description = description;
        this.permission = permission;
        this.usage = usage;
    }

    public String name() {
        return name;
    }

    public List<String> aliases() {
        return aliases;
    }

    public String description() {
        return description;
    }

    public String permission() {
        return permission;
    }

    public String usage() {
        return usage;
    }

    public String getName() {
        return name;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof CommandMeta)) return false;
        CommandMeta other = (CommandMeta) obj;
        return Objects.equals(name, other.name) &&
               Objects.equals(aliases, other.aliases) &&
               Objects.equals(description, other.description) &&
               Objects.equals(permission, other.permission) &&
               Objects.equals(usage, other.usage);
    }

    @Override
    public int hashCode() {
        int result = name != null ? name.hashCode() : 0;
        result = 31 * result + (aliases != null ? aliases.hashCode() : 0);
        result = 31 * result + (description != null ? description.hashCode() : 0);
        result = 31 * result + (permission != null ? permission.hashCode() : 0);
        result = 31 * result + (usage != null ? usage.hashCode() : 0);
        return result;
    }
}

