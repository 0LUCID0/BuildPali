package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.util.concurrent.CompletableFuture;

/**
 * Replace command - replaces blocks in the selection.
 * Usage: /bp replace <from> <to>
 */
public class ReplaceSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "replace";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?replace\\s+([\\w:,%_.-]+)\\s+([\\w:,%_.-]+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "No selection! Use /bp pos1 and /bp pos2 to make a selection")
            );
        }

        String fromPattern = context.getGroup(1);
        String toPattern = context.getGroup(2);

        return executeReplace(context, fromPattern, toPattern);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp replace <from> <to>\n" +
                "Replaces all blocks matching 'from' pattern with 'to' pattern in selection.\n" +
                "Example: /bp replace stone dirt\n" +
                "Example: /bp replace oak_log spruce_log\n" +
                "Note: Requires a selection (use /bp pos1 and /bp pos2)";
    }

    private CompletableFuture<CommandResult> executeReplace(
            SelectionCommandContext context,
            String fromPattern,
            String toPattern) {

        // Parse toPattern
        Pattern toPatternParsed;
        try {
            toPatternParsed = PatternParser.parse(
                toPattern,
                context.getBlockProvider()::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid target pattern: " + e.getMessage())
            );
        }

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        int replacedCount = 0;
        final String lowerFromPattern = fromPattern.toLowerCase(java.util.Locale.ROOT);

        // Replace matching blocks
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    Block currentBlock = context.getWorldAccess().getBlock(pos);

                    // Check if current block matches fromPattern
                    if (matchesPattern(currentBlock, lowerFromPattern)) {
                        context.getSession().setBlockWithPattern(pos, toPatternParsed);
                        replacedCount++;
                    }
                }
            }
        }

        final int count = replacedCount;
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Replaced %d blocks (%s → %s)", count, fromPattern, toPattern
            ))
        );
    }

    /**
     * Simple pattern matching - checks if block ID contains the pattern.
     */
    private boolean matchesPattern(Block block, String lowerPattern) {
        if (block == null) return false;
        String blockId = block.getId().toLowerCase(java.util.Locale.ROOT);
        return blockId.contains(lowerPattern);
    }
}
