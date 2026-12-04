package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Counts the non-air blocks in the selection, or only those of one given block type, and reports the number.
 * Usage: count [block]
 */
public class CountSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "count";
    }

    @Override
    public String getPatternString() {
        return "^count(?:\\s+(\\S+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String blockFilter = context.getGroup(1);
        SelectionBounds bounds = context.getBounds();
        int total = 0, matched = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    total++;
                    Block b = context.getWorldAccess().getBlock(BlockPos3i.of(x, y, z));
                    if (blockFilter == null) {
                        if (b != null && !WorldEditCommandsHelper.isAir(b)) matched++;
                    } else {
                        if (b != null) {
                            String id = b.getId();
                            if (id.equals(blockFilter) || id.endsWith(":" + blockFilter)) matched++;
                        }
                    }
                }
            }
        }

        final int finalTotal = total, finalMatched = matched;
        String msg = blockFilter == null
                ? String.format("Non-air blocks: %d / %d (%.1f%%)", finalMatched, finalTotal, 100.0*finalMatched/Math.max(1,finalTotal))
                : String.format("'%s' count: %d / %d (%.1f%%)", blockFilter, finalMatched, finalTotal, 100.0*finalMatched/Math.max(1,finalTotal));
        return CompletableFuture.completedFuture(new CommandResult(true, msg));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: count [block]\nExample: count stone";
    }
}
