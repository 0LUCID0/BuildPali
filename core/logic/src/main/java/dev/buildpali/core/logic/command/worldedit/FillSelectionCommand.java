package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Fill selection command (fills selection with pattern).
 * Usage: /bp fill <block>
 */
public class FillSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "fill";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?fill\\s+([\\w:,%_.-]+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(new CommandResult(false, 
                "No selection! Use /bp pos1 and /bp pos2 to make a selection (or /bp wand for selection tool)"));
        }

        String blockPattern = context.getGroup(1);
        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        SelectionBounds bounds = context.getBounds();
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    context.getSession().setBlockWithPattern(BlockPos3i.of(x, y, z), parse.pattern());
                }
            }
        }

        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Set %d blocks", result.getSuccessCount()))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp fill <block>\nExample: /bp fill stone";
    }
}
