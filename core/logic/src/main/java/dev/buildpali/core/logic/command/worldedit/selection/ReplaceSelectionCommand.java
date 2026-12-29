package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.BlockMask;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.SingleBlockPattern;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import java.util.function.Predicate;

/**
 * Replace command - replaces blocks in the selection.
 * Usage: /bp replace <from> <to>
 *
 * <p>{@code from} is a mask ("stone", "stone,dirt", "#solid", "!air"): "stone" means stone,
 * not every block whose id contains "stone" (cobblestone, stone_bricks, redstone_ore...).
 * {@code to} is a pattern; "^type" changes only the block type and keeps each block's states,
 * so replacing oak stairs with "^spruce_stairs" keeps every stair facing the way it did.</p>
 */
public class ReplaceSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "replace";
    }

    @Override
    public String getPatternString() {
        // the new pattern may carry block-entity SNBT with spaces inside its {...}
        return "^(?://|/?bp\\s+)?replace\\s+(\\S+)\\s+(\\S*\\{.*\\}\\S*|\\S+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }

        String fromPattern = context.getGroup(1);
        String toPattern = context.getGroup(2);

        return executeReplace(context, fromPattern, toPattern);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp replace <from> <to>\n" +
                "Replaces all blocks matching the 'from' mask with the 'to' pattern in the selection.\n" +
                "Example: /bp replace stone dirt\n" +
                "Example: /bp replace oak_stairs ^spruce_stairs   (keeps facing, half, ...)\n" +
                "Note: Requires a selection (use /bp pos1 and /bp pos2)";
    }

    private CompletableFuture<CommandResult> executeReplace(
            SelectionCommandContext context,
            String fromPattern,
            String toPattern) {

        Mask from;
        try {
            from = MaskParser.parse(fromPattern);
        } catch (RuntimeException e) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.bad_mask", "detail", e)
            );
        }
        // ^spruce_stairs (keep the state) and every other pattern go through the parser
        Pattern toPatternParsed;
        try {
            toPatternParsed = PatternParser.parse(
                toPattern,
                context.getBlockProvider()::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.bad_pattern", "detail", e)
            );
        }

        if (context.getRegion() == null && context.getActiveMask() == null && context.getGlobalMask() == null
                && from instanceof BlockMask && toPatternParsed instanceof SingleBlockPattern
                && !toPatternParsed.readsCurrentBlock()
                && context.getWorldAccess() instanceof BulkBlockWriter
                && ((BulkBlockWriter) context.getWorldAccess()).writesInBulk()) {
            String fromBlockId = ((BlockMask) from).singleBlockId();
            Block toBlock = ((SingleBlockPattern) toPatternParsed).getBlock();
            if (fromBlockId != null && fromBlockId.indexOf('*') < 0 && toBlock != null
                    && !fromBlockId.equals(toBlock.getId())) {
                SelectionCommandContext.SelectionBounds b = context.getBounds();
                if (context.getSession().replaceBox(
                        BlockPos3i.of(b.minX(), b.minY(), b.minZ()),
                        BlockPos3i.of(b.maxX(), b.maxY(), b.maxZ()),
                        fromBlockId, toBlock)) {
                    return context.getSession().commit().thenApply(result ->
                        new CommandResult(true, String.format("Replaced (%s → %s)", fromPattern, toPattern)));
                }
            }
        }

        if (SectionHaloExecutor.canStream(context, from, toPatternParsed)) {
            final int count = SectionHaloExecutor.execute(context, from, toPatternParsed);
            return context.getSession().commit().thenApply(result ->
                new CommandResult(true, String.format(
                    "Replaced %d blocks (%s → %s)", count, fromPattern, toPattern
                ))
            );
        }

        // >stone, #surface, $plains... read the world; #region reads the selection
        // through the session's pre-edit view: past its hold limit, cells this replace already wrote read as they were
        MaskBinding.bind(from, context.getSession() != null
                ? context.getSession().preEditView(context.getWorldAccess()) : context.getWorldAccess(),
            context.getSelectionPos1(), context.getSelectionPos2(), context.getSelectionPos1(),
            context.getSession() != null ? context.getSession().getSourceId() : null,
            () -> context.getSession() != null ? context.getSession().seed() : 0L);
        // a from-mask that reads neighbours (#surface, >stone) must see the world as it was before this replace
        if (context.getSession() != null) context.getSession().declareReads(ReadDistance.of(from));

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        int[] replacedCount = {0};
        // the walk reads every block: the world copies its chunks ahead of it (a wait per chunk was most of a replace)
        context.getWorldAccess().prefetch(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ());

        Predicate<BlockPos3i> region = context.getRegion();
        // a section at a time (see PackedPos.forEachBySection): a section whose every block matches is replaced whole
        PackedPos.forEachBySection(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ(),
            (x, y, z) -> {
                BlockPos3i pos = BlockPos3i.of(x, y, z);
                if (region != null && !region.test(pos)) return;
                Block currentBlock = context.getWorldAccess().getBlock(pos);
                String currentId = currentBlock == null ? "minecraft:air" : currentBlock.getId();
                if (!from.test(pos, currentId)) return;
                // the pattern gets the block just read (^type keeps its state)
                context.getSession().setBlockWithPattern(pos, toPatternParsed, currentBlock);
                replacedCount[0]++;
            });

        final int count = replacedCount[0];
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Replaced %d blocks (%s → %s)", count, fromPattern, toPattern
            ))
        );
    }
}
