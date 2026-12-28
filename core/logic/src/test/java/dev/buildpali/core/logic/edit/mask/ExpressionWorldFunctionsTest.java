package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.CompiledExpression;
import dev.buildpali.core.logic.expression.DeformExpression;
import dev.buildpali.core.logic.expression.ExpressionParser;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Proves the expression functions that read the world ({@code is()}) and the noise functions: is() reads the block at
 * an offset through the mask parser, refuses where there is no world, and a mask that uses it passes everything
 * until bound.
 */
class ExpressionWorldFunctionsTest {

    /** A tiny world: stone at (0, 63, 0), air everywhere else. */
    private static WorldAwareMask.WorldAccessor stoneAt0630() {
        final Map<BlockPos3i, String> blocks = new HashMap<>();
        blocks.put(BlockPos3i.of(0, 63, 0), "minecraft:stone");
        return pos -> {
            String id = blocks.get(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()));
            return id != null ? id : "minecraft:air";
        };
    }

    @Test
    void noiseIsInRangeAndTheSameForTheSamePoint() {
        CompiledExpression p = ExpressionParser.compile("simplex(x/10, y/10, z/10)");
        double a = p.evaluate(3, 70, -4);
        assertTrue(a >= 0 && a <= 1, "0..1, was " + a);
        assertEquals(a, p.evaluate(3, 70, -4), 0.0);
        boolean varies = false;
        for (int i = 1; i < 20 && !varies; i++) varies = p.evaluate(3 + i * 7, 70, -4) != a;
        assertTrue(varies, "noise that never changes is not noise");
        for (String f : Arrays.asList("perlin", "ridged", "voronoi")) {
            double v = ExpressionParser.compile(f + "(x, y, z)").evaluate(1.5, 2.5, 3.5);
            assertTrue(v >= 0 && v <= 1, f + " 0..1, was " + v);
        }
    }

    @Test
    void noiseTakesThreeArguments() {
        InputException e = assertThrows(InputException.class, () -> ExpressionParser.compile("simplex(x, y)").evaluate(0, 0, 0));
        assertEquals("msg.parse.expr.wrong_argument_count", e.getKey());
    }

    @Test
    void isValidatesButRefusesToRunWithoutAWorld() {
        assertNull(ExpressionParser.validateError("is('stone', 0, -1, 0)"), "validation has no world and must not refuse");
        InputException e = assertThrows(InputException.class, () -> ExpressionParser.compile("is('stone', 0, -1, 0)").evaluate(0, 64, 0));
        assertEquals("msg.parse.expr.needs_world", e.getKey());
    }

    @Test
    void isReadsTheBlockAtTheOffsetFromTheBlockBeingDecided() {
        CompiledExpression p = ExpressionParser.compile("is('stone', 0, -1, 0)");
        CompiledExpression.World world = new MaskExpressionWorld(stoneAt0630());
        assertEquals(1.0, p.evaluateAt(0, 64, 0, 0, 64, 0, world), 0.0, "stone right below");
        assertEquals(0.0, p.evaluateAt(1, 64, 0, 1, 64, 0, world), 0.0, "air below");
        assertEquals(0.0, ExpressionParser.compile("is('stone')").evaluateAt(0, 64, 0, 0, 64, 0, world), 0.0, "no offset reads the block itself");
        // offsets count from the block's world position even when x, y, z are something else (brush offsets)
        assertEquals(1.0, p.evaluateAt(5, 5, 5, 0, 64, 0, world), 0.0);
    }

    @Test
    void worldMasksListsTheMaskTextsInOrder() {
        assertEquals(Arrays.asList("stone", "#air"), ExpressionParser.compile("is('stone',0,-1,0) && !is(\"#air\")").worldMasks());
        assertTrue(ExpressionParser.compile("x**2 + z**2 < 9").worldMasks().isEmpty());
    }

    @Test
    void isRefusesWhatItCannotRead() {
        assertEquals("msg.parse.expr.is_needs_mask", keyOf("is(stone)"));
        assertEquals("msg.parse.expr.unclosed_quote", keyOf("is('stone"));
        assertEquals("msg.parse.expr.wrong_argument_count", keyOf("is('stone', 1)"));
        assertEquals("msg.parse.expr.is_needs_mask", keyOf("is('  ')"));
    }

    private static String keyOf(String expression) {
        RuntimeException e = ExpressionParser.validateError(expression);
        assertNotNull(e, expression + " should be refused");
        return ((InputException) e).getKey();
    }

    @Test
    void expressionMaskReadsTheBoundWorld() {
        Mask m = MaskParser.parse("expr(y > 60 && is('stone', 0, -1, 0))");
        assertTrue(m instanceof WorldAwareMask);
        assertTrue(m.test(BlockPos3i.of(9, 64, 9), "minecraft:air"), "unbound passes everything, as the other world masks");
        WorldAwareMask.bindIfAware(m, stoneAt0630());
        assertTrue(m.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));
        assertFalse(m.test(BlockPos3i.of(1, 64, 0), "minecraft:air"));
    }

    @Test
    void negatedIsAndMasksWithoutIsKeepWorking() {
        Mask m = MaskParser.parse("expr(!is('stone', 0, -1, 0))");
        WorldAwareMask.bindIfAware(m, stoneAt0630());
        assertFalse(m.test(BlockPos3i.of(0, 64, 0), "minecraft:air"));
        assertTrue(m.test(BlockPos3i.of(1, 64, 0), "minecraft:air"));
        Mask plain = MaskParser.parse("expr(y > 60)");
        assertTrue(plain.test(BlockPos3i.of(0, 61, 0), "minecraft:air"), "a plain expression needs no binding");
        assertFalse(plain.test(BlockPos3i.of(0, 60, 0), "minecraft:air"));
    }

    @Test
    void aBadMaskInsideIsIsRefusedWhenTheMaskIsMade() {
        assertThrows(RuntimeException.class, () -> MaskParser.parse("expr(is('##', 0, -1, 0))"));
    }

    @Test
    void deformRefusesIsBecauseItHasNoWorld() {
        InputException e = assertThrows(InputException.class, () -> DeformExpression.parse("y += is('stone', 0, -1, 0)"));
        assertEquals("msg.parse.expr.needs_world", e.getKey());
    }
}
