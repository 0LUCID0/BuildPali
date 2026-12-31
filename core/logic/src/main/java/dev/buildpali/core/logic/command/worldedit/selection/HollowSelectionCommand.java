package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;


import java.util.concurrent.CompletableFuture;

/**
 * Hollow command - removes interior blocks from selection.
 * Usage: /bp hollow [thickness]
 */
public class HollowSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "hollow";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?hollow(?:\\s+(\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }

        int thickness = 1;
        if (context.getGroup(1) != null) {
            thickness = Integer.parseInt(context.getGroup(1));
        }

        return executeHollow(context, thickness);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp hollow [thickness]\n" +
                "Removes interior blocks from selection, keeping a shell of specified thickness.\n" +
                "Example: /bp hollow (removes all interior, keeps 1-block shell)\n" +
                "Example: /bp hollow 2 (keeps 2-block thick shell)\n" +
                "Note: Requires a selection (use /bp pos1 and /bp pos2)";
    }

    private CompletableFuture<CommandResult> executeHollow(
            SelectionCommandContext context,
            int thickness) {

        Block air = context.getBlockProvider().getBlock("minecraft:air");
        if (air == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.block_missing", "block", "air"));
        }

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        int removedCount = 0;

        // Remove interior blocks, keeping outer shell
        for (int x = bounds.minX() + thickness; x < bounds.maxX() - thickness + 1; x++) {
            for (int y = bounds.minY() + thickness; y < bounds.maxY() - thickness + 1; y++) {
                for (int z = bounds.minZ() + thickness; z < bounds.maxZ() - thickness + 1; z++) {
                    context.getSession().setBlock(
                        BlockPos3i.of(x, y, z),
                        air
                    );
                    removedCount++;
                }
            }
        }

        final int count = removedCount;
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Hollowed out %d blocks (thickness: %d)", count, thickness
            ))
        );
    }
}
