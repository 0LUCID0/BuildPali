package dev.buildpali.api.command.model;

import dev.buildpali.api.command.spi.CommandHandler;

/**
 * Registry for command specifications.
 */
public interface CommandRegistry {
    /**
     * Register a command with its handler.
     */
    void register(CommandSpec spec, CommandHandler handler);

    /**
     * Register a command without handler.
     */
    default void register(CommandSpec spec) {
        register(spec, null);
    }

    /**
     * Get a command by name.
     */
    CommandSpec getCommand(String name);

    /**
     * Get a command handler by name.
     */
    CommandHandler getHandler(String name);

    /**
     * Check if a command is registered.
     */
    boolean hasCommand(String name);

    /**
     * Unregister a command.
     */
    void unregister(String name);
}

