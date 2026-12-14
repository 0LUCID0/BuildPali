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
        if (context.getWorldAccess() != null) {
            context.getWorldAccess().flush();
            context.getWorldAccess().prefetch(
                bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ());
        }
        for (int cx = bounds.minX() >> 4; cx <= bounds.maxX() >> 4; cx++) {
            int sx0 = Math.max(bounds.minX(), cx << 4);
            int sx1 = Math.min(bounds.maxX(), (cx << 4) + 15);
            for (int cz = bounds.minZ() >> 4; cz <= bounds.maxZ() >> 4; cz++) {
                int sz0 = Math.max(bounds.minZ(), cz << 4);
                int sz1 = Math.min(bounds.maxZ(), (cz << 4) + 15);
                for (int x = sx0; x <= sx1; x++) {
                    for (int z = sz0; z <= sz1; z++) {
                        int topY = WorldEditCommandsHelper.findTopSolidY(
                            context.getWorldAccess(), x, z, bounds.minY(), bounds.maxY());
                        int placeY = topY + 1;
                        if (topY < bounds.minY() || placeY > bounds.maxY() + 1) continue;
                        context.getSession().setBlockWithPattern(BlockPos3i.of(x, placeY, z), pattern);
                    }
                }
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
