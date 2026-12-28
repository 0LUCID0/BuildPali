package dev.buildpali.core.logic.util;

import dev.buildpali.core.logic.expression.ExpressionParser;

/**
 * Utility evaluator for constant scalar math expressions (e.g. {@code //calc}).
 */
public final class ExpressionEvaluator {

    private ExpressionEvaluator() {
    }

    public static double evaluate(String expr) {
        if (expr == null || expr.trim().isEmpty()) {
            throw new IllegalArgumentException("Expression cannot be blank");
        }
        return ExpressionParser.compileWithoutWorld(expr).evaluate(0.0, 0.0, 0.0);
    }
}
