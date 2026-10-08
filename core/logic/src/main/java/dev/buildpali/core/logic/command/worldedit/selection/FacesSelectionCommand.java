package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.util.concurrent.CompletableFuture;

/**
 * Faces command - creates all 6 faces (surfaces) of the selection.
 * Usage: /bp faces <block>
 */
public class FacesSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "faces";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?faces\\s+(\\S+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }

        String blockPattern = context.getGroup(1);

        return executeFaces(context, blockPattern);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp faces <block>\n" +
                "Creates all 6 faces (surfaces) of the selection boundaries.\n" +
                "Example: /bp faces stone\n" +
                "Example: /bp faces oak_planks\n" +
                "Note: Creates floor, ceiling, and all 4 walls";
    }

    private CompletableFuture<CommandResult> executeFaces(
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

        // Create all 6 faces
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                // Floor (minY)
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(x, bounds.minY(), z),
                    pattern
                );
                blockCount++;
                // Ceiling (maxY)
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(x, bounds.maxY(), z),
                    pattern
                );
                blockCount++;
            }
        }

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY() + 1; y < bounds.maxY(); y++) {
                // North (minZ)
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(x, y, bounds.minZ()),
                    pattern
                );
                blockCount++;
                // South (maxZ)
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(x, y, bounds.maxZ()),
                    pattern
                );
                blockCount++;
            }
        }

        for (int z = bounds.minZ() + 1; z < bounds.maxZ(); z++) {
            for (int y = bounds.minY() + 1; y < bounds.maxY(); y++) {
                // West (minX)
                context.getSession().setBlockWithPattern(
                    BlockPos3i.of(bounds.minX(), y, z),
                    pattern
                );
                blockCount++;
                // East (maxX)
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
                "Created faces with %d blocks", count
            ))
        );
    }
}
