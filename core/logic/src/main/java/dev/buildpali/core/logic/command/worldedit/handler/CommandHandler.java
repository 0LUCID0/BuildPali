package dev.buildpali.core.logic.command.worldedit.handler;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;

/**
 * Interface for handling individual BuildPali commands.
 * Each command (sphere, cuboid, etc.) has its own handler implementation.
 */
public interface CommandHandler {
    /**
     * Check if this handler can handle the given command.
     *
     * @param command the full command string
     * @return true if this handler can handle the command
     */
    boolean canHandle(String command);

    /**
     * Execute the command.
     *
     * @param matcher the regex matcher containing parsed command groups
     * @param command the original command string
     * @return a future that completes when the command finishes
     */
    CompletableFuture<CommandResult> handle(Matcher matcher, String command);

    /**
     * Get the name of this handler for debugging/logging.
     *
     * @return handler name (e.g., "SPHERE", "CUBOID")
     */
    String getHandlerName();
}
