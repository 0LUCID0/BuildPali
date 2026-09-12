package dev.buildpali.core.logic.command.worldedit;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.expression.ExpressionParser;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Generate selection command.
 * Usage: generate <pattern> <expression>
 */
public class GenerateSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "generate";
    }

    @Override
    public String getPatternString() {
        return "^generate\\s+(\\S+)\\s+(.+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(new CommandResult(false, 
                "No selection! Use /bp pos1 and /bp pos2 to make a selection"));
        }

        String patternStr = context.getGroup(1);
        String expression = context.getGroup(2).trim();

        Pattern pattern;
        try {
            pattern = PatternParser.parse(patternStr, context.getBlockProvider()::getBlock);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid pattern: " + e.getMessage()));
        }

        ExpressionParser parser;
        try {
            parser = new ExpressionParser(expression);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid expression: " + e.getMessage()));
        }

        SelectionBounds bounds = context.getBounds();
        double cx = (bounds.minX() + bounds.maxX()) / 2.0;
        double cy = (bounds.minY() + bounds.maxY()) / 2.0;
        double cz = (bounds.minZ() + bounds.maxZ()) / 2.0;
        int placed = 0;

        try {
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                dev.buildpali.core.logic.expression.ExpressionBudget.check();   // the player's //timeout
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    try {
                        if (parser.evaluateBoolean(x - cx, y - cy, z - cz)) {
                            // Note: session pattern handles masking internally or we can wrap it,
                            // but session pattern placement is directly delegating.
                            // To be safe, we can test custom mask manually if the session doesn't filter pattern block pos:
                            if (context.getActiveMask() != null || context.getGlobalMask() != null) {
                                BlockPos3i pos = BlockPos3i.of(x, y, z);
                                Block cur = context.getWorldAccess().getBlock(pos);
                                String curId = cur != null ? cur.getId() : "minecraft:air";
                                if (context.getActiveMask() != null && !context.getActiveMask().test(pos, curId)) continue;
                                if (context.getGlobalMask() != null && !context.getGlobalMask().test(pos, curId)) continue;
                            }
                            context.getSession().setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
                            placed++;
                        }
                    } catch (Exception ignored) {}
                }
            }
        }
        } catch (dev.buildpali.core.logic.expression.ExpressionBudget.TimeoutException e) {
            context.getSession().cancel();
            return CompletableFuture.completedFuture(new CommandResult(false,
                "Generate stopped: " + e.getMessage() + " (/bp util timeout); nothing was placed"));
        }

        final int count = placed;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Generated %d blocks using '%s'", count, expression))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: generate <pattern> <expression>\nExample: generate stone x^2+y^2+z^2 < 100";
    }
}
