package dev.buildpali.core.logic.command.worldedit;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.pattern.PatternParser;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Overlay selection command.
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
        return "^(?://|/?bp\\s+)?overlay\\s+([\\w:,%_.-]+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(new CommandResult(false, 
                "No selection! Use /bp pos1 and /bp pos2 to make a selection"));
        }

        String blockPattern = context.getGroup(1);
        Pattern pattern;
        try {
            pattern = PatternParser.parse(
                blockPattern,
                context.getBlockProvider()::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid pattern: " + e.getMessage()));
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
