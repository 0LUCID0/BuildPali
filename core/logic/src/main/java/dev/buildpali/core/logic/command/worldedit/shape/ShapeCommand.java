package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.world.BlockPos3i;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;

/**
 * Command interface for BuildPali shape commands.
 * All shape commands (sphere, cube, cylinder, etc.) should implement this interface.
 */
public interface ShapeCommand {
    /**
     * Get the command identifier (e.g., "sphere", "cylinder").
     */
    String getId();

    /**
     * Get the regex pattern for this command.
     */
    String getPatternString();

    /**
     * Execute the command with the given context.
     */
    CompletableFuture<CommandResult> execute(ShapeCommandContext context);

    /**
     * Get a helpful usage message for this command.
     */
    String getUsageMessage();
}
