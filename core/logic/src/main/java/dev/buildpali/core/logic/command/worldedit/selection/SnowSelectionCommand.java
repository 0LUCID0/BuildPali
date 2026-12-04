package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Covers the exposed surface blocks in the selection with a snow layer.
 * Places a snow layer on top of surface blocks in selection.
 * Usage: /bp snow
 */
public class SnowSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "snow";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?snow$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        Block snowLayer = context.getBlockProvider().getBlock("minecraft:snow");
        if (snowLayer == null) snowLayer = context.getBlockProvider().getBlock("snow");
        if (snowLayer == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.block_missing", "block", "snow"));
        }

        final Block snowLayerBlock = snowLayer;
        SelectionBounds bounds = context.getBounds();

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                int topY = WorldEditCommandsHelper.findTopSolidY(context.getWorldAccess(), x, z, bounds.minY(), bounds.maxY());
                int placeY = topY + 1;
                if (topY < bounds.minY() || placeY > bounds.maxY() + 1) continue;
                Block top = context.getWorldAccess().getBlock(BlockPos3i.of(x, topY, z));
                if (WorldEditCommandsHelper.isLiquid(top)) continue;
                Block above = context.getWorldAccess().getBlock(BlockPos3i.of(x, placeY, z));
                if (WorldEditCommandsHelper.isAir(above)) {
                    WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                        context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, placeY, z), snowLayerBlock);
                }
            }
        }

        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Snow placed on %d blocks", result.getSuccessCount()))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp snow\nExample: /bp snow";
    }
}
