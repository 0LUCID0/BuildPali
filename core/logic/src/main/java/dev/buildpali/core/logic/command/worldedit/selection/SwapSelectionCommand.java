package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


import java.util.concurrent.CompletableFuture;

/**
 * Swap command - exchanges two block types in the selection.
 * Usage: /bp swap <block1> <block2>
 */
public class SwapSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "swap";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?swap\\s+(\\S+)\\s+(\\S+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }

        String block1Pattern = context.getGroup(1);
        String block2Pattern = context.getGroup(2);

        return executeSwap(context, block1Pattern, block2Pattern);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp swap <block1> <block2>\n" +
                "Exchanges all occurrences of block1 with block2 in the selection.\n" +
                "Example: /bp swap stone dirt\n" +
                "Example: /bp swap oak_log spruce_log\n" +
                "Note: Requires a selection (use /bp pos1 and /bp pos2)";
    }

    private CompletableFuture<CommandResult> executeSwap(
            SelectionCommandContext context,
            String block1Pattern,
            String block2Pattern) {

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        int swappedCount = 0;

        // Store blocks to swap in temporary list to avoid double-swapping
        List<BlockPos3i> block1Positions = new ArrayList<>();
        List<BlockPos3i> block2Positions = new ArrayList<>();

        // First pass: identify blocks to swap
        String p1 = block1Pattern.toLowerCase(Locale.ROOT);
        String p2 = block2Pattern.toLowerCase(Locale.ROOT);

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    Block currentBlock = context.getWorldAccess().getBlock(pos);

                    if (currentBlock != null) {
                        String blockId = currentBlock.getId().toLowerCase(Locale.ROOT);
                        if (blockId.contains(p1)) {
                            block1Positions.add(pos);
                        } else if (blockId.contains(p2)) {
                            block2Positions.add(pos);
                        }
                    }
                }
            }
        }

        // Get actual blocks
        Block block1 = context.getBlockProvider().getBlock(block1Pattern);
        Block block2 = context.getBlockProvider().getBlock(block2Pattern);

        if (block1 == null || block2 == null) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.unknown_block", "block", (block1 == null ? block1Pattern : block2Pattern))
            );
        }

        // Second pass: perform swap
        for (BlockPos3i pos : block1Positions) {
            context.getSession().setBlock(pos, block2);
            swappedCount++;
        }
        for (BlockPos3i pos : block2Positions) {
            context.getSession().setBlock(pos, block1);
            swappedCount++;
        }

        final int count = swappedCount;
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Swapped %d blocks (%s ⟷ %s)", count, block1Pattern, block2Pattern
            ))
        );
    }
}
