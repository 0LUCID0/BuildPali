package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.expression.CompiledExpression;
import dev.buildpali.core.logic.expression.ExpressionParser;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskExpressionWorld;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;
import dev.buildpali.core.logic.expression.ExpressionBudget;

/**
 * Fills the cells of the selection where a math expression holds with a pattern, to build shapes from formulas.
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
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String patternStr = context.getGroup(1);
        String expression = context.getGroup(2).trim();

        Pattern pattern;
        try {
            pattern = PatternParser.parse(patternStr, context.getBlockProvider()::getBlock);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_pattern", "detail", e));
        }

        CompiledExpression formula;
        CompiledExpression.World world = null;
        SelectionBounds bounds = context.getBounds();
        try {
            formula = ExpressionParser.compile(expression);
            if (MaskExpressionWorld.checkMasks(formula)) {
                // is() reads the world; the selection is #region for the masks inside it
                world = new MaskExpressionWorld(MaskBinding.accessor(context.getWorldAccess(),
                    BlockPos3i.of(bounds.minX(), bounds.minY(), bounds.minZ()),
                    BlockPos3i.of(bounds.maxX(), bounds.maxY(), bounds.maxZ())));
            }
        } catch (Exception e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_expression", "detail", e));
        }

        double cx = (bounds.minX() + bounds.maxX()) / 2.0;
        double cy = (bounds.minY() + bounds.maxY()) / 2.0;
        double cz = (bounds.minZ() + bounds.maxZ()) / 2.0;
        int placed = 0;

        try {
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                ExpressionBudget.check();   // the player's //timeout
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    try {
                        if (formula.evaluateAt(x - cx, y - cy, z - cz, x, y, z, world) > 0) {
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
        } catch (ExpressionBudget.TimeoutException e) {
            context.getSession().cancel();
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.generate_timeout", "detail", e));
        }

        final int count = placed;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Generated %d blocks using '%s'", count, expression))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: generate <pattern> <expression>\nExample: generate stone x**2+y**2+z**2 < 100";
    }
}
