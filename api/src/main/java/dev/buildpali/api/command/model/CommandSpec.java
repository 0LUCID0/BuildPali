package dev.buildpali.api.command.model;

import java.util.List;
import java.util.Objects;

/**
 * Specification for a command.
 */
public final class CommandSpec {
    private final CommandMeta meta;
    private final List<ArgumentSpec> arguments;
    private final List<SuggestionProvider> suggestionProviders;

    public CommandSpec(CommandMeta meta, List<ArgumentSpec> arguments, List<SuggestionProvider> suggestionProviders) {
        this.meta = meta;
        this.arguments = arguments;
        this.suggestionProviders = suggestionProviders;
    }

    public CommandMeta meta() {
        return meta;
    }

    public List<ArgumentSpec> arguments() {
        return arguments;
    }

    public List<SuggestionProvider> suggestionProviders() {
        return suggestionProviders;
    }

    public CommandMeta getMeta() {
        return meta;
    }

    public List<ArgumentSpec> getArguments() {
        return arguments;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof CommandSpec)) return false;
        CommandSpec other = (CommandSpec) obj;
        return Objects.equals(meta, other.meta) &&
               Objects.equals(arguments, other.arguments) &&
               Objects.equals(suggestionProviders, other.suggestionProviders);
    }

    @Override
    public int hashCode() {
        int result = meta != null ? meta.hashCode() : 0;
        result = 31 * result + (arguments != null ? arguments.hashCode() : 0);
        result = 31 * result + (suggestionProviders != null ? suggestionProviders.hashCode() : 0);
        return result;
    }
}

