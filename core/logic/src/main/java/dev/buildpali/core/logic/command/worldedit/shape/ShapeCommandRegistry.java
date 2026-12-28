package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandWords;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Registry for all shape commands.
 * Manages command registration and dispatch.
 */
public class ShapeCommandRegistry {
    private final Map<String, ShapeCommand> commands = new LinkedHashMap<>();
    private final Map<String, Pattern> patterns = new HashMap<>();

    public ShapeCommandRegistry() {
        // Commands will be registered via register() method
    }

    /**
     * Register a shape command.
     */
    public void register(ShapeCommand command) {
        commands.put(command.getId(), command);
        patterns.put(command.getId(), CommandWords.grammar(command.getPatternString()));
    }

    /**
     * Find a command that matches the given input string.
     * @return the matching command, or null if no command matches
     */
    public ShapeCommand findCommand(String input) {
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
                ShapeCommand command = commands.get(entry.getKey());
                return new CommandMatch(command, matcher);
            }
        }
        return null;
    }

    /**
     * Get all registered commands.
     */
    public Collection<ShapeCommand> getAllCommands() {
        return commands.values();
    }

    /**
     * Get a command by ID.
     */
    public ShapeCommand getCommand(String id) {
        return commands.get(id);
    }

    /**
     * Helper class to hold both command and matcher.
     */
    public static class CommandMatch {
        public final ShapeCommand command;
        public final Matcher matcher;

        public CommandMatch(ShapeCommand command, Matcher matcher) {
            this.command = command;
            this.matcher = matcher;
        }
    }
}
