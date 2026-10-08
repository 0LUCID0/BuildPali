package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.util.concurrent.CompletableFuture;

/**
 * Center command - the selection's middle block: one along an axis of odd size, two along one of even size.
 * Usage: /bp center <block>
 *
 * <p>"edit center" sent this word, and nothing answered it ("Unknown command").</p>
 */
public class CenterSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "center";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?center\\s+(\\S+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }
        Pattern pattern;
        try {
            pattern = PatternParser.parse(context.getGroup(1), context.getBlockProvider()::getBlock);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_pattern", "detail", e));
        }
        SelectionCommandContext.SelectionBounds s = context.getBounds();
        int count = 0;
        for (int x = Math.floorDiv(s.minX() + s.maxX(), 2); x <= Math.floorDiv(s.minX() + s.maxX() + 1, 2); x++) {
            for (int y = Math.floorDiv(s.minY() + s.maxY(), 2); y <= Math.floorDiv(s.minY() + s.maxY() + 1, 2); y++) {
                for (int z = Math.floorDiv(s.minZ() + s.maxZ(), 2); z <= Math.floorDiv(s.minZ() + s.maxZ() + 1, 2); z++) {
                    context.getSession().setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
                    count++;
                }
            }
        }
        final int n = count;
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Set the centre: %d blocks", n)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp center <block>\n" +
                "Sets the selection's middle block (two along an axis of even size).\n" +
                "Example: /bp center glowstone";
    }
}
