package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import java.util.concurrent.CompletableFuture;

/**
 * Interface for selection-based commands (Set, Fill, Replace, etc.).
 * These commands require a selected region to operate on.
 */
public interface SelectionCommand {
    /**
     * Get the command identifier (e.g., "set", "fill", "replace").
     */
    String getId();

    /**
     * Get the regex pattern for this command.
     */
    String getPatternString();

    /**
     * Execute the command with the given context.
     */
    CompletableFuture<CommandResult> execute(SelectionCommandContext context);

    /**
     * Get a helpful usage message for this command.
     */
    String getUsageMessage();
}
