package dev.buildpali.api.command.model;

import dev.buildpali.api.identity.Player;

import java.util.Map;

/**
 * Context for command execution.
 */
public interface CommandContext {
    /**
     * Get the player who executed the command.
     */
    Player getPlayer();

    /**
     * Get an argument value.
     */
    <T> T getArgument(String name, Class<T> type);

    /**
     * Get all arguments.
     */
    Map<String, Object> getArguments();

    /**
     * Get the raw command string.
     */
    String getRawCommand();

    /**
     * Get the command specification.
     */
    CommandSpec getCommandSpec();
}

