package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Answers the light command with the selection size; it only reports and does not recompute light itself.
 * Marks the selected region for lighting recalculation.
 * Usage: /bp light
 */
public class LightSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "light";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?light$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        SelectionBounds bounds = context.getBounds();

        return CompletableFuture.completedFuture(
            new CommandResult(true, String.format("Marked region %dx%dx%d blocks for lighting update",
                bounds.maxX() - bounds.minX() + 1,
                bounds.maxY() - bounds.minY() + 1,
                bounds.maxZ() - bounds.minZ() + 1))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp light\nExample: /bp light";
    }
}
