package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskExpressionWorld;
import dev.buildpali.core.logic.expression.CompiledExpression;
import dev.buildpali.core.logic.expression.ExpressionParser;
import dev.buildpali.core.logic.materials.NumberIds;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The expression pattern {@code expr(x%16)}: the whole part of the result is the number ID of the block a cell gets
 * ({@link NumberIds}); x, y, z are world coordinates, and a number no block had leaves the cell as it is.
 */
public final class ExpressionPattern implements Pattern {

    private final String expression;
    private final CompiledExpression formula;
    private final boolean readsWorld;
    private final PatternParser.BlockResolver resolver;
    private final Map<Integer, Optional<Block>> blocks = new ConcurrentHashMap<>();

    public ExpressionPattern(String expression, PatternParser.BlockResolver resolver) {
        try {
            this.formula = ExpressionParser.compile(expression);
        } catch (RuntimeException error) {
            throw new InputException("msg.parse.mask.bad_expression", "Bad expression '" + expression + "': " + error.getMessage(),
                "expression", expression, "error", error).withCause(error);
        }
        this.expression = expression;
        this.resolver = resolver;
        this.readsWorld = MaskExpressionWorld.checkMasks(formula);
    }

    @Override
    public String getId() {
        return "expr";
    }

    @Override
    public int readDistance() {
        return readsWorld ? UNBOUNDED_READS : 0;   // is(mask, dx, dy, dz) offsets need not be constants
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        CompiledExpression.World world = null;
        if (readsWorld) {
            if (ctx == null || ctx.getWorld() == null) return null;
            world = new MaskExpressionWorld(MaskBinding.accessor(ctx.getWorld(), null, null, null,
                ctx.getPlayer() == null ? null : ctx.getPlayer().getUniqueId().toString()));
        }
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        double value = formula.evaluateAt(x, y, z, x, y, z, world);
        if (!(value >= 0 && value < 256)) return null;
        return blocks.computeIfAbsent((int) value, this::blockOf).orElse(null);
    }

    private Optional<Block> blockOf(int number) {
        String id = NumberIds.block(String.valueOf(number));
        if (id == null) return Optional.empty();
        try {
            return Optional.ofNullable(PatternParser.placed(resolver.resolve(id), id));
        } catch (RuntimeException notInThisGame) {
            return Optional.empty();
        }
    }

    @Override
    public String toString() {
        return "expr(" + expression + ")";
    }
}
