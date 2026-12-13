package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainGravity;
import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * FastAsyncWorldEdit's //fall: floating blocks in the selection fall — in every column the
 * blocks that aren't air settle, in order, onto whatever is under them, down to the
 * selection's bottom (the gravity brush over a whole selection).
 * Usage: /bp fall
 */
public class FallSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "fall";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?fall$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }
        // the same operation as the gravity brush, over the selection's columns
        SelectionBounds b = context.getBounds();
        int moved = TerrainGravity.apply(TerrainArea.box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ(), 0),
            TerrainSelectionCommand.cells(context));
        final int count = moved;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Fall: %d blocks settled", count)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: fall  (floating blocks in the selection fall to what is under them)";
    }
}
