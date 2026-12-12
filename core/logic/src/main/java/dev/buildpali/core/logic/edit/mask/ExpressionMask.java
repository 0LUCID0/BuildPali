package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.ExpressionParser;

/**
 * WorldEdit's expression mask, {@code =y>64 && x<0}: matches where the expression is above
 * zero, with x, y, z the block's world coordinates; {@code is('mask', dx, dy, dz)} reads the
 * bound world. The parser keeps state while it reads, so each thread gets its own.
 */
public final class ExpressionMask implements WorldAwareMask {

    private final String expression;
    private final ThreadLocal<ExpressionParser> parser;
    /** True when the expression calls is(), and so needs a world to mean anything. */
    private final boolean readsWorld;
    private volatile ExpressionParser.World world;

    public ExpressionMask(String expression) {
        RuntimeException error = ExpressionParser.validateError(expression);
        if (error != null) {
            throw new InputException("msg.parse.mask.bad_expression", "Bad expression '" + expression + "': " + error.getMessage(),
                "expression", expression, "error", error).withCause(error);
        }
        this.expression = expression;
        this.readsWorld = MaskExpressionWorld.checkMasks(expression);
        this.parser = ThreadLocal.withInitial(() -> new ExpressionParser(expression));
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
        ExpressionParser.World w = world;
        if (readsWorld && w == null) return true;   // unbound: pass everything, as the other world masks do
        return parser.get().withWorld(w).evaluate(pos.getX(), pos.getY(), pos.getZ()) > 0;
    }

    @Override
    public String toString() {
        return "=" + expression;
    }
}
