package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.util.concurrent.CompletableFuture;

/**
 * Walls command - creates walls around selection boundaries.
 * Usage: /bp walls <block>
 */
public class WallsSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "walls";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?walls\\s+(\\S+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }

        String blockPattern = context.getGroup(1);

        return executeWalls(context, blockPattern);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp walls <block>\n" +
                "Creates walls (4 vertical sides) around the selection boundaries.\n" +
                "Example: /bp walls stone\n" +
                "Example: /bp walls oak_planks\n" +
                "Note: Only creates the 4 vertical walls, not floor/ceiling";
    }

    private CompletableFuture<CommandResult> executeWalls(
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
                CommandResult.refused("msg.engine.bad_pattern", "detail", e)
            );
        }

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        int blockCount = 0;

        // Create walls (4 vertical sides)
        for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
            // North wall (minZ)
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(x, y, bounds.minZ()),
                    pattern
                );
                blockCount++;
            }
            // South wall (maxZ)
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(x, y, bounds.maxZ()),
                    pattern
                );
                blockCount++;
            }
            // West wall (minX)
            for (int z = bounds.minZ() + 1; z < bounds.maxZ(); z++) {
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(bounds.minX(), y, z),
                    pattern
                );
                blockCount++;
            }
            // East wall (maxX)
            for (int z = bounds.minZ() + 1; z < bounds.maxZ(); z++) {
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(bounds.maxX(), y, z),
                    pattern
                );
                blockCount++;
            }
        }

        final int count = blockCount;
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Created walls with %d blocks", count
            ))
        );
    }
}
