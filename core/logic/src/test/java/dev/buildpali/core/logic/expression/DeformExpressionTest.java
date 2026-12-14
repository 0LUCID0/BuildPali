package dev.buildpali.core.logic.expression;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** WorldEdit's deform statements over BuildPali's expression parser. */
class DeformExpressionTest {

    private static double[] run(String src, double x, double y, double z) {
        double[] p = {x, y, z};
        DeformExpression.parse(src).apply(p);
        return p;
    }

    @Test
    void assignmentsRunInOrderOnTheMovedPoint() {
        assertArrayEquals(new double[]{2, 3, 4}, run("y-=1", 2, 4, 4), 1e-9);
        assertArrayEquals(new double[]{3, 1, 1}, run("x*=1.5", 2, 1, 1), 1e-9);
        assertArrayEquals(new double[]{5, 2, 0}, run("x=5; y=x-3", 1, 1, 0), 1e-9, "the second sees the first's x");
        assertArrayEquals(new double[]{1, 1, 0.5}, run("z/=2", 1, 1, 1), 1e-9);
        assertArrayEquals(new double[]{1, 1 + Math.sin(1), 0}, run("y+=sin(x)", 1, 1, 0), 1e-9);
    }

    @Test
    void comparisonsAreNotDeforms() {
        assertTrue(DeformExpression.isDeform("y-=0.2"));
        assertTrue(DeformExpression.isDeform("x = 1"));
        assertFalse(DeformExpression.isDeform("x**2+z**2 < 100"));
        assertFalse(DeformExpression.isDeform("y==3"));
        assertFalse(DeformExpression.isDeform("x<=4"));
        assertFalse(DeformExpression.isDeform("y >= 2"));
    }

    @Test
    void badStatementsAreRefusedByName() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DeformExpression.parse("y-=1; x<2"));
        assertTrue(e.getMessage().contains("x<2"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> DeformExpression.parse("y-=(1"));
        assertThrows(IllegalArgumentException.class, () -> DeformExpression.parse(" ; "));
    }

    @Test
    void divisionByZeroLeavesTheCoordinate() {
        assertArrayEquals(new double[]{3, 0, 0}, run("x/=0", 3, 0, 0), 1e-9);
    }
}
