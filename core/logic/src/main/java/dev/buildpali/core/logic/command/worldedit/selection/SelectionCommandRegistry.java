package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandWords;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Registry for all selection-based commands.
 * Manages command registration and dispatch.
 */
public class SelectionCommandRegistry {
    private final Map<String, SelectionCommand> commands = new LinkedHashMap<>();
    private final Map<String, Pattern> patterns = new HashMap<>();

    public SelectionCommandRegistry() {
        // Commands will be registered via register() method
    }

    /**
     * Register a selection command.
     */
    public void register(SelectionCommand command) {
        commands.put(command.getId(), command);
        patterns.put(command.getId(), CommandWords.grammar(command.getPatternString()));
    }

    /**
     * Find a command that matches the given input string.
     * @return the matching command, or null if no command matches
     */
    public SelectionCommand findCommand(String input) {
        for (Map.Entry<String, Pattern> entry : patterns.entrySet()) {
            Matcher matcher = entry.getValue().matcher(input);
            if (matcher.matches()) {
                return commands.get(entry.getKey());
            }
        }
        return null;
    }

    /**
     * Find command and matcher together.
     * @return CommandMatch if found, null otherwise
     */
    public CommandMatch findCommandWithMatcher(String input) {
        for (Map.Entry<String, Pattern> entry : patterns.entrySet()) {
            Matcher matcher = entry.getValue().matcher(input);
            if (matcher.matches()) {
                SelectionCommand command = commands.get(entry.getKey());
                return new CommandMatch(command, matcher);
            }
        }
        return null;
    }

    /**
     * Get all registered commands.
     */
    public Collection<SelectionCommand> getAllCommands() {
        return commands.values();
    }

    /**
     * Get a command by ID.
     */
    public SelectionCommand getCommand(String id) {
        return commands.get(id);
    }

    /**
     * Helper class to hold both command and matcher.
     */
    public static class CommandMatch {
        public final SelectionCommand command;
        public final Matcher matcher;

        public CommandMatch(SelectionCommand command, Matcher matcher) {
            this.command = command;
            this.matcher = matcher;
        }
    }
}
