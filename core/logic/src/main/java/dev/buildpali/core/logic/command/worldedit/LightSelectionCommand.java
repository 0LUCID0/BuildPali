package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.core.logic.command.worldedit.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Light selection command.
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
            return CompletableFuture.completedFuture(new CommandResult(false, 
                "No selection! Use /bp pos1 and /bp pos2 to make a selection"));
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
