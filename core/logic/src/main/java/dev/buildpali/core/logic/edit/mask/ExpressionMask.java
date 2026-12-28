package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.CompiledExpression;
import dev.buildpali.core.logic.expression.ExpressionParser;

/**
 * The expression mask {@code expr(y>64 && x<0)}: matches where the expression is above
 * zero, with x, y, z the block's world coordinates; {@code is('mask', dx, dy, dz)} reads the
 * bound world.
 */
public final class ExpressionMask implements WorldAwareMask {

    private final String expression;
    private final CompiledExpression formula;
    /** True when the expression calls is(), and so needs a world to mean anything. */
    private final boolean readsWorld;
    private volatile CompiledExpression.World world;

    public ExpressionMask(String expression) {
        try {
            this.formula = ExpressionParser.compile(expression);
        } catch (RuntimeException error) {
            throw new InputException("msg.parse.mask.bad_expression", "Bad expression '" + expression + "': " + error.getMessage(),
                "expression", expression, "error", error).withCause(error);
        }
        this.expression = expression;
        this.readsWorld = MaskExpressionWorld.checkMasks(formula);
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        world = accessor == null ? null : new MaskExpressionWorld(accessor);
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    @Override
    public int readDistance() {
        return readsWorld ? ReadDistance.UNBOUNDED : 0;   // is(mask, dx, dy, dz) offsets need not be constants
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        CompiledExpression.World w = world;
        if (readsWorld && w == null) return true;   // unbound: pass everything, as the other world masks do
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        return formula.evaluateAt(x, y, z, x, y, z, w) > 0;
    }

    @Override
    public String toString() {
        return "expr(" + expression + ")";
    }
}
