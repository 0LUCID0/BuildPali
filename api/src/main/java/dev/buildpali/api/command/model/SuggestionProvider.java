package dev.buildpali.api.command.model;

import java.util.List;

/**
 * Provider for command argument suggestions.
 */
@FunctionalInterface
public interface SuggestionProvider {
    /**
     * Get suggestions for the current input.
     */
    List<String> getSuggestions(CommandContext context, String currentInput);
}

