package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternParser;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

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
        return "^(?://|/?bp\\s+)?replace\\s+(\\S+)\\s+(\\S+)$";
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
                new CommandResult(false, "Invalid source mask: " + e.getMessage())
            );
        }

        boolean keepStates = toPattern.startsWith("^") && toPattern.length() > 1;
        Pattern toPatternParsed = null;
        Block typeBlock = null;
        if (keepStates) {
            String type = toPattern.substring(1);
            typeBlock = context.getBlockProvider().getBlock(type.contains(":") ? type : "minecraft:" + type);
            if (typeBlock == null) {
                return CompletableFuture.completedFuture(new CommandResult(false, "Unknown block: " + type));
            }
        } else {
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
        }

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        int replacedCount = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    Block currentBlock = context.getWorldAccess().getBlock(pos);
                    String currentId = currentBlock == null ? "minecraft:air" : currentBlock.getId();
                    if (!from.test(pos, currentId)) continue;
                    if (keepStates) {
                        Block b = typeBlock;
                        if (currentBlock != null) {
                            // the target skips states it doesn't have
                            for (Map.Entry<String, String> p : currentBlock.getProperties().entrySet()) {
                                b = b.withProperty(p.getKey(), p.getValue());
                            }
                        }
                        context.getSession().setBlock(pos, b);
                    } else {
                        context.getSession().setBlockWithPattern(pos, toPatternParsed);
                    }
                    replacedCount++;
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
}
