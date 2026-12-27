package dev.buildpali.core.logic.expression;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins expression operator precedence (comparisons bind tighter than &&, && tighter than ||) and the angle units.
 */
class ExpressionParserTest {

    @Test
    void approxUsesFawesInclusiveDistanceBetweenRepresentableDoubles() {
        CompiledExpression approx = ExpressionParser.compile("approx(x,y)");
        long one = Double.doubleToRawLongBits(1.0);
        double edge = Double.longBitsToDouble(one + 450359963L);
        assertEquals(1.0, approx.evaluate(1, edge, 0));
        assertEquals(0.0, approx.evaluate(1, Math.nextUp(edge), 0));
        assertEquals(1.0, approx.evaluate(-edge, -1, 0));
        assertEquals(1.0, approx.evaluate(-0.0, 0.0, 0));
        assertEquals(1.0, approx.evaluate(1, 0.999999999, 0));
        assertEquals(0.0, approx.evaluate(1, 0.9, 0));
        assertNotNull(ExpressionParser.validateError("1 ~= 1"));
        assertNotNull(ExpressionParser.validateError("approx(1)"));
    }

    @Test
    void powerBindsBeforeMultiplicationAndUnaryMinus() {
        assertEquals(18.0, ExpressionParser.compile("2 * 3 ** 2").evaluate(0, 0, 0));
        assertEquals(512.0, ExpressionParser.compile("2**3**2").evaluate(0, 0, 0));
        assertEquals(-4.0, ExpressionParser.compile("-2**2").evaluate(0, 0, 0));
        assertEquals(0.25, ExpressionParser.compile("2**-2").evaluate(0, 0, 0));
        assertNotNull(ExpressionParser.validateError("2^3"));
        assertNotNull(ExpressionParser.validateError("2* *3"));
    }

    @Test
    @DisplayName("&& binds looser than comparisons")
    void andAfterComparisons() {
        CompiledExpression p = ExpressionParser.compile("y == 0 && x**2 + z**2 <= 4");
        assertTrue(p.evaluate(1, 0, 1) > 0);
        assertFalse(p.evaluate(0, 1, 0) > 0, "y is not 0");
        assertFalse(p.evaluate(2, 0, 2) > 0, "outside the disc");
    }

    @Test
    @DisplayName("|| binds looser than &&")
    void orAfterAnd() {
        CompiledExpression p = ExpressionParser.compile("x > 5 || y > 5 && z > 5");
        assertTrue(p.evaluate(6, 0, 0) > 0, "x > 5 alone is enough");
        assertFalse(p.evaluate(0, 6, 0) > 0, "y > 5 needs z > 5 too");
        assertTrue(p.evaluate(0, 6, 6) > 0);
    }

    @Test
    @DisplayName("plain arithmetic and comparisons still work")
    void arithmetic() {
        assertEquals(7.0, ExpressionParser.compile("1 + 2 * 3").evaluate(0, 0, 0), 1e-9);
        assertTrue(ExpressionParser.compile("x**2 + y**2 + z**2 < 25").evaluate(1, 2, 3) > 0);
        assertFalse(ExpressionParser.compile("x**2 + y**2 + z**2 < 25").evaluate(3, 3, 3) > 0);
        assertTrue(ExpressionParser.compile("(x < 1 || x > 3) && y == 0").evaluate(4, 0, 0) > 0);
    }

    @Test
    @DisplayName("deg() and rad() name an angle's unit; sin and cos take radians")
    void angleUnits() {
        assertEquals(0.5, ExpressionParser.compile("sin(deg(30))").evaluate(0, 0, 0), 1e-9);
        assertEquals(0.5, ExpressionParser.compile("sin(rad(0.5235987755982988))").evaluate(0, 0, 0), 1e-9);
        assertEquals(Math.PI, ExpressionParser.compile("deg(180)").evaluate(0, 0, 0), 1e-9);
    }
}
