package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.SingleBlockPattern;
import dev.buildpali.core.logic.pos.PackedPos;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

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
        // a pattern with block-entity SNBT may hold spaces inside its {...} (Command:"say hi")
        return "^(?://|/?bp\\s+)?set\\s+(\\S*\\{.*\\}\\S*|\\S+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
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
                CommandResult.refused("msg.engine.bad_pattern", "detail", e)
            );
        }

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        Predicate<BlockPos3i> region = context.getRegion();
        if (region == null && context.getActiveMask() == null && context.getGlobalMask() == null
                && pattern instanceof SingleBlockPattern) {
            long totalVolume = (long) (bounds.maxX() - bounds.minX() + 1)
                * (bounds.maxY() - bounds.minY() + 1)
                * (bounds.maxZ() - bounds.minZ() + 1);
            if (totalVolume > 0 && totalVolume <= Integer.MAX_VALUE) {
                Block singleBlock = ((SingleBlockPattern) pattern).getBlock();
                if (context.getSession().fillBox(
                        BlockPos3i.of(bounds.minX(), bounds.minY(), bounds.minZ()),
                        BlockPos3i.of(bounds.maxX(), bounds.maxY(), bounds.maxZ()),
                        singleBlock)) {
                    final int count = (int) totalVolume;
                    return context.getSession().commit().thenApply(result ->
                        new CommandResult(true, String.format("Set %d blocks", count))
                    );
                }
            }
        }

        if (SectionHaloExecutor.canStream(context, null, pattern)) {
            final int count = SectionHaloExecutor.execute(context, null, pattern);
            return context.getSession().commit().thenApply(result ->
                new CommandResult(true, String.format("Set %d blocks", count))
            );
        }

        int[] blockCount = {0};
        if ((pattern.readsCurrentBlock() || context.getActiveMask() != null || context.getGlobalMask() != null)
                && context.getWorldAccess() != null) {
            context.getWorldAccess().prefetch(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ());
        }

        // Fill selection with pattern, a section at a time: a section the fill covers is replaced whole
        PackedPos.forEachBySection(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ(),
            (x, y, z) -> {
                BlockPos3i pos = BlockPos3i.of(x, y, z);
                if (region != null && !region.test(pos)) return;
                context.getSession().setBlockWithPattern(pos, pattern);
                blockCount[0]++;
            });

        final int count = blockCount[0];
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Set %d blocks", count
            ))
        );
    }
}
