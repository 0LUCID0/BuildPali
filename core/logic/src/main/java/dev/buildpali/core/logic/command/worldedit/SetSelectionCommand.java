package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.util.concurrent.CompletableFuture;

/**
 * Set command - fills the selection with a pattern.
 * Usage: /bp set <block>
 */
public class SetSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "set";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?set\\s+([\\w:,%_.-]+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "No selection! Use /bp pos1 and /bp pos2 to make a selection")
            );
        }

        String blockPattern = context.getGroup(1);

        return executeSet(context, blockPattern);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp set <block>\n" +
                "Fills the selection with the specified block/pattern.\n" +
                "Example: /bp set stone\n" +
                "Example: /bp set 50%stone,50%dirt\n" +
                "Note: Requires a selection (use /bp pos1 and /bp pos2)";
    }

    private CompletableFuture<CommandResult> executeSet(
            SelectionCommandContext context,
            String blockPattern) {

        // Parse pattern
        Pattern pattern;
        try {
            pattern = PatternParser.parse(
                blockPattern,
                context.getBlockProvider()::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid pattern: " + e.getMessage())
            );
        }

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        int blockCount = 0;

        // Fill selection with pattern
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    context.getSession().setBlockWithPattern(
                        BlockPos3i.of(x, y, z),
                        pattern
                    );
                    blockCount++;
                }
            }
        }

        final int count = blockCount;
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Set %d blocks", count
            ))
        );
    }
}
