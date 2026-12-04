package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.pattern.PatternParser;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Places a pattern on top of each surface column in the selection, to lay a cover over terrain.
 * Overlays a pattern on top of the surface in selection.
 * Usage: /bp overlay <block>
 */
public class OverlaySelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "overlay";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?overlay\\s+(\\S+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String blockPattern = context.getGroup(1);
        Pattern pattern;
        try {
            pattern = PatternParser.parse(
                blockPattern,
                context.getBlockProvider()::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_pattern", "detail", e));
        }

        SelectionBounds bounds = context.getBounds();
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                int topY = WorldEditCommandsHelper.findTopSolidY(context.getWorldAccess(), x, z, bounds.minY(), bounds.maxY());
                int placeY = topY + 1;
                if (topY < bounds.minY() || placeY > bounds.maxY() + 1) continue;
                context.getSession().setBlockWithPattern(BlockPos3i.of(x, placeY, z), pattern);
            }
        }

        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Overlay placed %d blocks", result.getSuccessCount()))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp overlay <block>\nExample: /bp overlay stone";
    }
}
