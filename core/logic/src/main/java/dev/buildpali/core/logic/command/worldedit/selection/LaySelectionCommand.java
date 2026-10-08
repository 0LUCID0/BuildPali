package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.core.logic.edit.pattern.PatternParser;

import java.util.concurrent.CompletableFuture;

/**
 * FastAsyncWorldEdit's //lay: in every column of the selection, the top block (the highest
 * that isn't air) becomes the pattern — a new surface on terrain as it lies, where overlay
 * would put one on top of it.
 * Usage: /bp lay &lt;pattern&gt;
 */
public class LaySelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "lay";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?lay\\s+(\\S+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }
        Pattern pattern;
        try {
            pattern = PatternParser.parse(context.getGroup(1), context.getBlockProvider()::getBlock);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_pattern", "detail", e));
        }
        SelectionBounds b = context.getBounds();
        int laid = 0;
        for (int x = b.minX(); x <= b.maxX(); x++) {
            for (int z = b.minZ(); z <= b.maxZ(); z++) {
                int top = WorldEditCommandsHelper.findTopSolidY(context.getWorldAccess(), x, z, b.minY(), b.maxY());
                if (top < b.minY()) continue;
                context.getSession().setBlockWithPattern(BlockPos3i.of(x, top, z), pattern);
                laid++;
            }
        }
        final int count = laid;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Lay: %d columns' top block set", count)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: lay <pattern>  (each column's top block becomes the pattern)";
    }
}
