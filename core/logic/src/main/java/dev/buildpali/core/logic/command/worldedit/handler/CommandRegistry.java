package dev.buildpali.core.logic.command.worldedit.handler;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Registry for command handlers and their patterns.
 * Manages pattern matching and handler lookup for BuildPali commands.
 */
public class CommandRegistry {
    private final Map<String, CommandHandlerEntry> handlers = new LinkedHashMap<>();

    private static class CommandHandlerEntry {
        final Pattern pattern;
        final CommandHandler handler;

        CommandHandlerEntry(Pattern pattern, CommandHandler handler) {
            this.pattern = pattern;
            this.handler = handler;
        }
    }

    /**
     * Register a command handler with its pattern.
     *
     * @param pattern the regex pattern for this command
     * @param handler the handler implementation
     */
    public void register(Pattern pattern, CommandHandler handler) {
        String handlerName = handler.getHandlerName();
        handlers.put(handlerName, new CommandHandlerEntry(pattern, handler));
    }

    /**
     * Find a handler for the given command.
     *
     * @param command the full command string
     * @return an entry containing the matcher and handler, or empty if no match
     */
    public Optional<MatcherEntry> findHandler(String command) {
        for (CommandHandlerEntry entry : handlers.values()) {
            Matcher matcher = entry.pattern.matcher(command);
            if (matcher.matches()) {
                return Optional.of(new MatcherEntry(matcher, entry.handler));
            }
        }
        return Optional.empty();
    }

    /**
     * Matcher and handler pair.
     */
    public static class MatcherEntry {
        public final Matcher matcher;
        public final CommandHandler handler;

        MatcherEntry(Matcher matcher, CommandHandler handler) {
            this.matcher = matcher;
            this.handler = handler;
        }
    }
}
