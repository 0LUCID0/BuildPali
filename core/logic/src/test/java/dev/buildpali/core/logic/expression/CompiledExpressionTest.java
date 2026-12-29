package dev.buildpali.core.logic.expression;

import dev.buildpali.api.msg.InputException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Proves the compiled formula gives what the per-cell reader ({@link InterpretedExpression}) gave, results and refusals,
 * also when threads share it, and that a formula stays one expression: no loops, assignments, recursion or commands.
 */
class CompiledExpressionTest {

    private static final double[][] POINTS = {
        {0, 0, 0}, {1, 2, 3}, {-1.5, 0.25, 7}, {12, -64, 319.5}, {1e6, -1e6, 0.1}, {-0.0, 1e-9, -3},
        {Double.NaN, 1, 2}, {Double.POSITIVE_INFINITY, -1, 0.5}
    };

    private static final String[] VALID = {
        "1", ".5", "1.", "x", " y ", "pi", "e * tau", "1+2*3", "1 - 2 - 3", "8/4/2", "7 % 4 * 2", "x/0", "0/0", "-x", "+x", "--x", "- -x", "!x", "!!x",
        "-2**2", "2**3**2", "2**-2", "2 ** x", "(1+2)*3", "((x))", "x < y", "x<=y", "x > y", "x>=y", "x == y", "x != y", "x < y < z",
        "x < 1 && y > 2", "x < 1 || y > 2", "x > 5 || y > 5 && z > 5", "!(x < 1) == 1",
        "sin(x)", "cos(x)", "tan(x)", "asin(x/2)", "acos(x)", "atan(x)", "deg(x)", "rad(x)", "sinh(x)", "cosh(x)", "tanh(x)",
        "sqrt(x)", "cbrt(x)", "exp(x)", "ln(x)", "log(x)", "log2(x)", "abs(x)", "floor(x)", "ceil(x)", "round(x)", "sign(x)",
        "min(x,y)", "max(x, y)", "pow(x,2)", "atan2(y,x)", "mod(x,3)", "approx(x, x+0.0000000001)", "SIN(X) + Max(Y, Z)", "sin (x)",
        "simplex(x/10,y/10,z/10)", "perlin(x/10, y/10, z/10)", "ridged(x/9,y/9,z/9)", "voronoi(x/7,y/7,z/7)",
        "y < sin(x/5) * 10", "x**2 + y**2 + z**2 < 25", "abs(x) + abs(z) < 10", "min(max(x, 1), sqrt(abs(y))) ** 2 - 3 * z"
    };

    private static final String[] INVALID = {
        "", "   ", "1+", "*2", "(1", "1)", "1 2", "x y", "2^3", "2* *3", "1 ~= 1", "1.2.3", ".", "sin", "sin(", "sin()", "sin(1", "sin(1,2)",
        "min(1)", "min(1", "min(1,2", "min(1,2,3)", "foo", "foo(1)", "simplex(1,2)", "simplex(1,2,3", "simplex(1,2,3 ,4)", "simplex(1,2,3,4)",
        "is(stone)", "is('stone", "is('stone', 1)", "is('stone', 1, 2)", "is('stone', 1, 2, 3, 4)", "is('stone'", "is('  ')", "is()", "x = 3", "x =", "x !", "1 = = 1", "x < 1 & y > 2", "x < 1 | y > 2", "x & & y", "x $ 2", "\"a\""
    };

    private static void sameRefusal(String text, RuntimeException old, RuntimeException now) {
        if (old == null || now == null) {
            assertEquals(old, now, text);
            return;
        }
        assertEquals(old.getClass(), now.getClass(), text);
        assertEquals(old.getMessage(), now.getMessage(), text);
        if (old instanceof InputException) {
            assertEquals(((InputException) old).getKey(), ((InputException) now).getKey(), text);
            assertArrayEquals(((InputException) old).getArgs(), ((InputException) now).getArgs(), text);
        }
    }

    private static void sameResults(String text) {
        InterpretedExpression old = new InterpretedExpression(text);
        CompiledExpression now = ExpressionParser.compile(text);
        for (double[] p : POINTS) {
            assertEquals(old.evaluate(p[0], p[1], p[2]), now.evaluate(p[0], p[1], p[2]), text + " at " + Arrays.toString(p));
        }
    }

    @Test
    void everyOperatorAndFunctionGivesTheOldResult() {
        for (String text : VALID) sameResults(text);
    }

    @Test
    void refusalsAreTheOldOnes() {
        for (String text : INVALID) {
            RuntimeException old = InterpretedExpression.validateError(text);
            assertNotNull(old, text);
            sameRefusal(text, old, ExpressionParser.validateError(text));
        }
        for (String text : VALID) assertNull(ExpressionParser.validateError(text), text);
    }

    @Test
    void halfAnOperatorIsRefusedWithTheWholeOne() {
        String[][] cases = {{"x < 1 & y > 2", "&&"}, {"x < 1 | y > 2", "||"}, {"x = 3", "=="}, {"x =", "=="}, {"x !", "!="}};
        for (String[] c : cases) {
            RuntimeException refused = ExpressionParser.validateError(c[0]);
            assertEquals("msg.parse.expr.half_operator", ((InputException) refused).getKey(), c[0]);
            assertArrayEquals(new Object[]{"written", c[1].substring(0, 1), "fixed", c[1]}, ((InputException) refused).getArgs(), c[0]);
        }
    }

    /** Random formulas, some then broken by cutting or swapping a character: result or refusal, both readers agree. */
    @Test
    void generatedFormulasAgree() {
        Random random = new Random(20261227);
        int refused = 0;
        for (int i = 0; i < 20000; i++) {
            String text = formula(random, 4);
            if (i % 2 == 0) {
                int at = random.nextInt(text.length());
                text = text.substring(0, at) + "()+*,<=&|! x1.".charAt(random.nextInt(14)) + text.substring(at + 1);
            }
            RuntimeException old = InterpretedExpression.validateError(text);
            sameRefusal(text, old, ExpressionParser.validateError(text));
            if (old == null) sameResults(text);
            else refused++;
        }
        assertTrue(refused > 1000 && refused < 10000, "broken formulas are part of the comparison: " + refused);
    }

    private static String formula(Random r, int depth) {
        if (depth == 0 || r.nextInt(5) == 0) return new String[]{"x", "y", "z", "pi", "2", "0.5", "10"}[r.nextInt(7)];
        switch (r.nextInt(6)) {
            case 0: return "(" + formula(r, depth - 1) + ")";
            case 1: return "-!+".charAt(r.nextInt(3)) + formula(r, depth - 1);
            case 2: return new String[]{"sin", "abs", "sqrt", "floor", "round"}[r.nextInt(5)] + "(" + formula(r, depth - 1) + ")";
            case 3: return new String[]{"min", "max", "pow", "mod"}[r.nextInt(4)] + "(" + formula(r, depth - 1) + ", " + formula(r, depth - 1) + ")";
            default:
                String op = new String[]{"+", "-", "*", "/", "%", "**", "<", "<=", ">", ">=", "==", "!=", "&&", "||"}[r.nextInt(14)];
                return formula(r, depth - 1) + (r.nextBoolean() ? " " + op + " " : op) + formula(r, depth - 1);
        }
    }

    @Test
    void theWorldIsReadInTheOldOrderAtTheOldPlaces() {
        String text = "is('Stone') + 2*is(\"#air\", x, 0.6, -1) && !is(' dirt ', is('sand'), 1, z)";
        List<String> oldReads = new ArrayList<>();
        List<String> newReads = new ArrayList<>();
        InterpretedExpression old = new InterpretedExpression(text).withWorld((m, x, y, z) -> oldReads.add(m + x + "," + y + "," + z));
        CompiledExpression now = ExpressionParser.compile(text);
        CompiledExpression.World world = (m, x, y, z) -> newReads.add(m + x + "," + y + "," + z);
        assertEquals(old.evaluateAt(1.4, 2, 3, 10, 20, 30), now.evaluateAt(1.4, 2, 3, 10, 20, 30, world));
        assertEquals(4, newReads.size());
        assertEquals(oldReads, newReads);
        assertEquals(InterpretedExpression.worldMasks(text), now.worldMasks());
    }

    @Test
    void withoutAWorldTheRefusalComesWhereItDid() {
        for (String text : new String[]{"is('stone')", "is('stone') + (", "( + is('stone')", "1 + is('stone', 0, -1, 0)"}) {
            RuntimeException old = assertThrows(RuntimeException.class, () -> new InterpretedExpression(text).evaluate(0, 0, 0));
            sameRefusal(text, old, assertThrows(RuntimeException.class, () -> ExpressionParser.compileWithoutWorld(text)));
        }
        assertThrows(InputException.class, () -> ExpressionParser.compile("is('stone')").evaluate(0, 0, 0));
    }

    @Test
    void threadsShareOneCompiledFormula() throws Exception {
        String text = "min(x*3 + y, z**2) - sin(x) * (y < z) + perlin(x/9, y/9, z/9)";
        CompiledExpression shared = ExpressionParser.compile(text);
        ExecutorService threads = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> runs = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                int offset = t * 1000;
                runs.add(threads.submit(() -> {
                    InterpretedExpression own = new InterpretedExpression(text);
                    int wrong = 0;
                    for (int i = 0; i < 20000; i++) {
                        double x = offset + i, y = i % 37, z = i % 11;
                        if (own.evaluate(x, y, z) != shared.evaluate(x, y, z)) wrong++;
                    }
                    return wrong;
                }));
            }
            for (Future<Integer> run : runs) assertEquals(0, run.get());
        } finally {
            threads.shutdownNow();
        }
    }

    @Test
    void longFormulasEvaluateAndDeepOnesAreRefused() {
        StringBuilder sum = new StringBuilder("0");
        for (int i = 0; i < 20000; i++) sum.append("+1");
        assertEquals(20000.0, ExpressionParser.compile(sum.toString()).evaluate(0, 0, 0));
        assertNull(ExpressionParser.validateError(repeat("(", 200) + "1" + repeat(")", 200)));
        for (String open : new String[]{"(", "-", "sin(", "2**", "min(1,"}) {
            RuntimeException e = ExpressionParser.validateError(repeat(open, 100000) + "1");
            assertTrue(e instanceof InputException, open);
            assertEquals("msg.parse.expr.too_deep", ((InputException) e).getKey(), open);
        }
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }

    @Test
    void aValueReadsOnlyConstantsAndPositionFreeFunctions() {
        assertEquals(4 + Math.PI, ExpressionParser.value("sqrt(16) + pi"), 1e-12);
        for (String cell : new String[]{"x", "Y + 1", "z", "rand(1)", "simplex(1,2,3)", "perlin(1,2,3)", "ridged(1,2,3)", "voronoi(1,2,3)", "is('stone')"}) {
            InputException e = assertThrows(InputException.class, () -> ExpressionParser.value(cell), cell);
            assertEquals("msg.parse.expr.not_in_value", e.getKey(), cell);
        }
        for (String unknown : new String[]{"j", "$j", "$$"}) {
            assertThrows(InputException.class, () -> ExpressionParser.value(unknown), unknown);
        }
    }

    // What formulas will not become (COMMAND_FORM_DESIGN section 4): each is refused by the reader, in a cell and in a value.

    private static void refused(String... texts) {
        for (String text : texts) {
            assertNotNull(ExpressionParser.validateError(text), text);
            assertThrows(RuntimeException.class, () -> ExpressionParser.value(text), text);
        }
    }

    @Test
    void noLoops() {
        refused("while(x < 3)", "while(1, 2)", "while (x<3) { 1 }", "for(1, 2, 3)", "loop(3)", "1..3", "sum(1..3)", "x < 3 ? 1 : 2");
    }

    @Test
    void noChangingVariables() {
        refused("x = 3", "x += 1", "x++", "a = 1", "a = 1; a + 1", "x; y", "let(a, 1)");
    }

    @Test
    void noRecursionOrOwnFunctions() {
        refused("f(1)", "f(x) = f(x - 1)", "f = 1", "eval('x')", "expr(1)", "$calc(1)");
    }

    @Test
    void noCommands() {
        refused("run('say hi')", "command('bp edit set stone')", "/bp edit set stone", "bp edit set stone", "'say hi'", "result(1)", "`ls`");
    }
}
