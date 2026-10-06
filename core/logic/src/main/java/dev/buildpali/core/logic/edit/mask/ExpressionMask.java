package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.ExpressionParser;

/**
 * WorldEdit's expression mask, {@code =y>64 && x<0}: matches where the expression is above
 * zero, with x, y, z the block's world coordinates. The parser keeps state while it reads,
 * so each thread gets its own.
 */
public final class ExpressionMask implements Mask {

    private final String expression;
    private final ThreadLocal<ExpressionParser> parser;

    public ExpressionMask(String expression) {
        RuntimeException error = ExpressionParser.validateError(expression);
        if (error != null) {
            throw new InputException("msg.parse.mask.bad_expression", "Bad expression '" + expression + "': " + error.getMessage(),
                "expression", expression, "error", error).withCause(error);
        }
        this.expression = expression;
        this.parser = ThreadLocal.withInitial(() -> new ExpressionParser(expression));
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        return parser.get().evaluate(pos.getX(), pos.getY(), pos.getZ()) > 0;
    }

    @Override
    public String toString() {
        return "=" + expression;
    }
}
