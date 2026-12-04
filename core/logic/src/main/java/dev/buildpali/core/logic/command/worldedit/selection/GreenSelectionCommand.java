package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Turns exposed dirt on the surface of the selection into grass.
 * Converts surface dirt blocks in selection to grass.
 * Usage: /bp green
 */
public class GreenSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "green";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?green$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        Block grass = context.getBlockProvider().getBlock("minecraft:grass_block");
        if (grass == null) grass = context.getBlockProvider().getBlock("grass_block");
        if (grass == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.block_missing", "block", "grass_block"));
        }

        final Block grassBlock = grass;
        SelectionBounds bounds = context.getBounds();

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                int topY = WorldEditCommandsHelper.findTopSolidY(context.getWorldAccess(), x, z, bounds.minY(), bounds.maxY());
                if (topY < bounds.minY()) continue;
                Block top = context.getWorldAccess().getBlock(BlockPos3i.of(x, topY, z));
                if (WorldEditCommandsHelper.isDirtLike(top)) {
                    WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                        context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, topY, z), grassBlock);
                }
            }
        }

        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Greened %d blocks", result.getSuccessCount()))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp green\nExample: /bp green";
    }
}
