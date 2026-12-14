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
        ExpressionParser approx = new ExpressionParser("approx(x,y)");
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
        assertEquals(18.0, new ExpressionParser("2 * 3 ** 2").evaluate(0, 0, 0));
        assertEquals(512.0, new ExpressionParser("2**3**2").evaluate(0, 0, 0));
        assertEquals(-4.0, new ExpressionParser("-2**2").evaluate(0, 0, 0));
        assertEquals(0.25, new ExpressionParser("2**-2").evaluate(0, 0, 0));
        assertNotNull(ExpressionParser.validateError("2^3"));
        assertNotNull(ExpressionParser.validateError("2* *3"));
    }

    @Test
    @DisplayName("&& binds looser than comparisons")
    void andAfterComparisons() {
        ExpressionParser p = new ExpressionParser("y == 0 && x**2 + z**2 <= 4");
        assertTrue(p.evaluateBoolean(1, 0, 1));
        assertFalse(p.evaluateBoolean(0, 1, 0), "y is not 0");
        assertFalse(p.evaluateBoolean(2, 0, 2), "outside the disc");
    }

    @Test
    @DisplayName("|| binds looser than &&")
    void orAfterAnd() {
        ExpressionParser p = new ExpressionParser("x > 5 || y > 5 && z > 5");
        assertTrue(p.evaluateBoolean(6, 0, 0), "x > 5 alone is enough");
        assertFalse(p.evaluateBoolean(0, 6, 0), "y > 5 needs z > 5 too");
        assertTrue(p.evaluateBoolean(0, 6, 6));
    }

    @Test
    @DisplayName("plain arithmetic and comparisons still work")
    void arithmetic() {
        assertEquals(7.0, new ExpressionParser("1 + 2 * 3").evaluate(0, 0, 0), 1e-9);
        assertTrue(new ExpressionParser("x**2 + y**2 + z**2 < 25").evaluateBoolean(1, 2, 3));
        assertFalse(new ExpressionParser("x**2 + y**2 + z**2 < 25").evaluateBoolean(3, 3, 3));
        assertTrue(new ExpressionParser("(x < 1 || x > 3) && y == 0").evaluateBoolean(4, 0, 0));
    }

    @Test
    @DisplayName("deg() and rad() name an angle's unit; sin and cos take radians")
    void angleUnits() {
        assertEquals(0.5, new ExpressionParser("sin(deg(30))").evaluate(0, 0, 0), 1e-9);
        assertEquals(0.5, new ExpressionParser("sin(rad(0.5235987755982988))").evaluate(0, 0, 0), 1e-9);
        assertEquals(Math.PI, new ExpressionParser("deg(180)").evaluate(0, 0, 0), 1e-9);
    }
}
