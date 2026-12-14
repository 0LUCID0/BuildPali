package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Turns the surface of the selection into grass over two blocks of dirt, so edited terrain looks natural.
 * Converts surface blocks of selection to grass and dirt.
 * Usage: /bp naturalize
 */
public class NaturalizeSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "naturalize";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?naturalize$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        Block grass = context.getBlockProvider().getBlock("minecraft:grass_block");
        if (grass == null) grass = context.getBlockProvider().getBlock("grass_block");
        Block dirt = context.getBlockProvider().getBlock("minecraft:dirt");
        if (grass == null || dirt == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.block_missing", "block", "grass_block, dirt"));
        }

        final Block grassBlock = grass;
        final Block dirtBlock = dirt;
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
                        if (topY < bounds.minY()) continue;
                        WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                            context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, topY, z), grassBlock);
                        if (topY - 1 >= bounds.minY()) {
                            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, topY - 1, z), dirtBlock);
                        }
                        if (topY - 2 >= bounds.minY()) {
                            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, topY - 2, z), dirtBlock);
                        }
                    }
                }
            }
        }

        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Naturalized %d blocks", result.getSuccessCount()))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp naturalize\nExample: /bp naturalize";
    }
}
