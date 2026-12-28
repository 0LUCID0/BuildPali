package dev.buildpali.core.logic.expression;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.NoiseFunctions;
import dev.buildpali.core.logic.expression.CompiledExpression.Op;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/**
 * The formula layer's only reader: turns a formula's text into a {@link CompiledExpression} once, and owns its names and grammar.
 *
 * <p>Example formulas:</p>
 * <ul>
 *   <li>"y < sin(x/5) * 10" - Sine wave terrain</li>
 *   <li>"x**2 + z**2 < 100" - Cylinder</li>
 *   <li>"x**2 + y**2 + z**2 < 25" - Sphere</li>
 *   <li>"abs(x) + abs(z) < 10" - Diamond</li>
 * </ul>
 *
 * <p>A formula is one expression that gives one number: no statements, assignments, loops, own functions or commands.
 * Where the caller hands evaluation a {@link CompiledExpression.World} (masks, the script brush, generate),
 * {@code is('mask', dx, dy, dz)} reads the block at that offset from the block being decided.</p>
 *
 * <p>Parts: functions and constants; the entry points ({@link #compile}, {@link #compileWithoutWorld}, {@link #value});
 * the recursive-descent grammar; the {@code is()} reader; help.</p>
 */
public final class ExpressionParser {

    /** How deep brackets, calls, signs and powers may nest: a refusal instead of a stack overflow. */
    static final int MAX_DEPTH = 256;

    /** What a formula may read, which depends on where it stands. */
    private enum Reads {
        /** A cell: position, chance, noise and the world. */
        CELL,
        /** A cell, where no world is at hand. */
        NO_WORLD,
        /** A value slot or {@code $calc(...)}: only constants and position-free functions. */
        VALUE
    }

    private final String expression;
    private final Reads reads;
    private final CompiledExpression.Builder out = new CompiledExpression.Builder();
    private int pos = -1;
    private int ch;
    private int depth;

    /** Functions of a point: the noises, each 0..1 and the same every time for the same point. */
    interface PointFunction {
        double apply(double x, double y, double z);
    }

    private static final Map<String, PointFunction> POINT_FUNCTIONS = new HashMap<>();
    static {
        POINT_FUNCTIONS.put("simplex", NoiseFunctions::simplex01);
        POINT_FUNCTIONS.put("perlin", NoiseFunctions::perlin01);
        POINT_FUNCTIONS.put("ridged", NoiseFunctions::ridged01);
        POINT_FUNCTIONS.put("voronoi", NoiseFunctions::voronoi01);
    }

    // Pre-defined functions
    private static final Map<String, DoubleUnaryOperator> FUNCTIONS = new HashMap<>();
    private static final Map<String, DoubleBinaryOperator> BINARY_FUNCTIONS = new HashMap<>();

    static {
        // Trigonometric
        FUNCTIONS.put("sin", Math::sin);
        FUNCTIONS.put("cos", Math::cos);
        FUNCTIONS.put("tan", Math::tan);
        FUNCTIONS.put("asin", Math::asin);
        FUNCTIONS.put("acos", Math::acos);
        FUNCTIONS.put("atan", Math::atan);
        // Units: an angle written in degrees or radians, as radians (what sin and cos take)
        FUNCTIONS.put("deg", Math::toRadians);
        FUNCTIONS.put("rad", x -> x);

        // Hyperbolic
        FUNCTIONS.put("sinh", Math::sinh);
        FUNCTIONS.put("cosh", Math::cosh);
        FUNCTIONS.put("tanh", Math::tanh);

        // Exponential/Logarithmic
        FUNCTIONS.put("sqrt", Math::sqrt);
        FUNCTIONS.put("cbrt", Math::cbrt);
        FUNCTIONS.put("exp", Math::exp);
        FUNCTIONS.put("ln", Math::log);
        FUNCTIONS.put("log", Math::log10);
        FUNCTIONS.put("log2", x -> Math.log(x) / Math.log(2));

        // Rounding
        FUNCTIONS.put("abs", Math::abs);
        FUNCTIONS.put("floor", Math::floor);
        FUNCTIONS.put("ceil", Math::ceil);
        FUNCTIONS.put("round", x -> (double) Math.round(x));
        FUNCTIONS.put("sign", Math::signum);

        // Other
        FUNCTIONS.put("rand", x -> Math.random() * x);

        // Binary functions
        BINARY_FUNCTIONS.put("min", Math::min);
        BINARY_FUNCTIONS.put("max", Math::max);
        BINARY_FUNCTIONS.put("pow", Math::pow);
        BINARY_FUNCTIONS.put("atan2", Math::atan2);
        BINARY_FUNCTIONS.put("mod", (a, b) -> a % b);
        BINARY_FUNCTIONS.put("approx", ExpressionParser::approx);
    }

    // Match FAWE's signed-long distance calculation, including its inclusive ULP boundary.
    private static double approx(double a, double b) {
        long left = Double.doubleToRawLongBits(a);
        long right = Double.doubleToRawLongBits(b);
        if (left < 0) left = Long.MIN_VALUE - left;
        if (right < 0) right = Long.MIN_VALUE - right;
        return Math.abs(left - right) <= 450359963L ? 1.0 : 0.0;
    }

    // Constants
    private static final Map<String, Double> CONSTANTS = new HashMap<>();
    static {
        CONSTANTS.put("pi", Math.PI);
        CONSTANTS.put("e", Math.E);
        CONSTANTS.put("tau", Math.PI * 2);
    }

    /** The formula layer as {@code $calc(...)} calls it. */
    public static final ValueTemplate.Formula VALUES = ExpressionParser::value;

    private ExpressionParser(String expression, Reads reads) {
        this.expression = expression.toLowerCase(Locale.ROOT).trim();
        this.reads = reads;
    }

    /**
     * Reads a formula of a cell once; the result can be kept and evaluated by any number of threads.
     *
     * @throws RuntimeException why it cannot be read (an InputException the player's language can show)
     */
    public static CompiledExpression compile(String expression) {
        return new ExpressionParser(expression, Reads.CELL).read();
    }

    /** {@link #compile} for a place with no world to read: {@code is()} is refused while reading. */
    public static CompiledExpression compileWithoutWorld(String expression) {
        return new ExpressionParser(expression, Reads.NO_WORLD).read();
    }

    /**
     * The number a formula outside any cell gives. It reads constants and position-free functions; names that read the
     * position, chance or the world are refused.
     */
    public static double value(String expression) {
        return new ExpressionParser(expression, Reads.VALUE).read().evaluate(0, 0, 0);
    }

    /** Null when {@code expression} can be read, else why not (an InputException the player's language can show). */
    public static RuntimeException validateError(String expression) {
        try {
            compile(expression);
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    /** Names that mean something only for a cell: its position, chance, noise and the world. */
    private static boolean readsCell(String name) {
        switch (name) {
            case "x": case "y": case "z": case "rand": case "is": return true;
            default: return POINT_FUNCTIONS.containsKey(name);
        }
    }

    private CompiledExpression read() {
        nextChar();
        parseExpression();
        if (pos < expression.length()) throw unexpected();
        return out.build();
    }

    private InputException unexpected() {
        return new InputException("msg.parse.expr.unexpected_character", "Unexpected character: " + (char) ch, "char", (char) ch);
    }

    private void nextChar() {
        ch = (++pos < expression.length()) ? expression.charAt(pos) : -1;
    }

    private boolean eat(int charToEat) {
        while (ch == ' ') nextChar();
        if (ch == charToEat) {
            nextChar();
            return true;
        }
        return false;
    }

    // Grammar:
    // expression = or
    // or = and ('||' and)*
    // and = comparison ('&&' comparison)*
    // comparison = term (('<' | '>' | '<=' | '>=' | '==' | '!=') term)*
    // term = factor (('+' | '-') factor)*
    // factor = unary (('*' | '/' | '%') unary)*
    // unary = ('+' | '-')? power
    // power = primary ('**' unary)?
    // primary = number | variable | function | '(' expression ')'
    //
    // && and || bind looser than comparisons: they used to sit at the comparison level, so
    // "y == 0 && x**2+z**2 <= 4" read as "((y == 0 && x**2+z**2) <= 4)" — true everywhere.

    private void parseExpression() {
        parseOr();
    }

    private void parseOr() {
        parseAnd();
        while (eat('|')) {
            second('|', "||");
            parseAnd();
            out.add(Op.OR);
        }
    }

    private void parseAnd() {
        parseComparison();
        while (eat('&')) {
            second('&', "&&");
            parseComparison();
            out.add(Op.AND);
        }
    }

    private void parseComparison() {
        parseTerm();
        for (;;) {
            if (eat('<')) {
                rightSide(eat('=') ? Op.LE : Op.LT);
            } else if (eat('>')) {
                rightSide(eat('=') ? Op.GE : Op.GT);
            } else if (eat('=')) {
                second('=', "==");
                rightSide(Op.EQ);
            } else if (eat('!')) {
                second('=', "!=");
                rightSide(Op.NE);
            } else {
                return;
            }
        }
    }

    /** The second character of an operator, right after the first; without it the refusal shows the whole operator. */
    private void second(char expected, String operator) {
        if (ch != expected) {
            String written = operator.substring(0, 1);
            throw new InputException("msg.parse.expr.half_operator", "Write " + operator + ", not " + written + " alone",
                "written", written, "fixed", operator);
        }
        nextChar();
    }

    private void rightSide(Op comparison) {
        parseTerm();
        out.add(comparison);
    }

    private void parseTerm() {
        parseFactor();
        for (;;) {
            Op op = eat('+') ? Op.ADD : eat('-') ? Op.SUBTRACT : null;
            if (op == null) return;
            parseFactor();
            out.add(op);
        }
    }

    private void parseFactor() {
        parseUnary();
        for (;;) {
            Op op = eat('*') ? Op.MULTIPLY : eat('/') ? Op.DIVIDE : eat('%') ? Op.REMAINDER : null;
            if (op == null) return;
            parseUnary();
            out.add(op);
        }
    }

    /** Every way to nest (brackets, call arguments, signs, powers) comes back through here, so the depth is bounded here. */
    private void parseUnary() {
        if (++depth > MAX_DEPTH) {
            throw new InputException("msg.parse.expr.too_deep", "The formula nests deeper than " + MAX_DEPTH, "max", MAX_DEPTH);
        }
        if (eat('+')) {
            parseUnary();
        } else if (eat('-')) {
            parseUnary();
            out.add(Op.NEGATE);
        } else if (eat('!')) {
            parseUnary();
            out.add(Op.NOT);
        } else {
            parsePower();
        }
        depth--;
    }

    private void parsePower() {
        parsePrimary();
        while (ch == ' ') nextChar();
        if (expression.startsWith("**", pos)) {
            nextChar();
            nextChar();
            parseUnary();
            out.add(Op.POWER);
        }
    }

    private void parsePrimary() {
        // Skip whitespace
        while (ch == ' ') nextChar();

        if ((ch >= '0' && ch <= '9') || ch == '.') {
            parseNumber();
        } else if (eat('(')) {
            parseExpression();
            if (!eat(')')) {
                throw new InputException("msg.parse.expr.missing_closing_parenthesis", "Missing closing parenthesis");
            }
        } else if ((ch >= 'a' && ch <= 'z') || ch == '_') {
            parseIdentifier();
        } else {
            throw unexpected();
        }
    }

    private void parseNumber() {
        int start = pos;
        while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
        out.number(Double.parseDouble(expression.substring(start, pos)));
    }

    private void parseIdentifier() {
        int start = pos;
        while ((ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9') || ch == '_') nextChar();
        String name = expression.substring(start, pos);
        if (reads == Reads.VALUE && readsCell(name)) {
            throw new InputException("msg.parse.expr.not_in_value",
                name + " reads a cell's position, chance or the world, which a value does not have", "name", name);
        }
        if (eat('(')) parseCall(name);
        else parseName(name);
    }

    /** A call, its opening parenthesis already eaten. */
    private void parseCall(String name) {
        if (name.equals("is")) {
            parseIs();
            return;
        }
        DoubleUnaryOperator unary = FUNCTIONS.get(name);
        if (unary != null) {
            parseExpression();
            closeCall(name);
            out.call(Op.CALL1, unary);
            return;
        }
        DoubleBinaryOperator binary = BINARY_FUNCTIONS.get(name);
        if (binary != null) {
            parseExpression();
            if (!eat(',')) {
                throw new InputException("msg.parse.expr.expected_comma_function", "Expected comma in function " + name, "name", name);
            }
            parseExpression();
            closeCall(name);
            out.call(Op.CALL2, binary);
            return;
        }
        PointFunction point = POINT_FUNCTIONS.get(name);
        if (point != null) {
            parseThree(name, "3");
            closeCall(name, "3");
            out.call(Op.CALL3, point);
            return;
        }
        throw new InputException("msg.parse.expr.unknown_function", "Unknown function: " + name, "name", name);
    }

    /** Three comma-separated arguments; {@code count} is what the function takes, for the refusal. */
    private void parseThree(String name, String count) {
        for (int i = 0; i < 3; i++) {
            if (i > 0 && !eat(',')) throw wrongArgumentCount(name, count);
            parseExpression();
        }
    }

    private void closeCall(String name) {
        if (!eat(')')) {
            throw new InputException("msg.parse.expr.missing_closing_parenthesis_for_function",
                "Missing closing parenthesis for function " + name, "name", name);
        }
    }

    private void closeCall(String name, String count) {
        while (ch == ' ') nextChar();
        if (ch == ',') throw wrongArgumentCount(name, count);
        closeCall(name);
    }

    private void parseName(String name) {
        switch (name) {
            case "x": out.add(Op.X); return;
            case "y": out.add(Op.Y); return;
            case "z": out.add(Op.Z); return;
            default: break;
        }
        Double number = CONSTANTS.get(name);
        if (number == null) {
            throw new InputException("msg.parse.expr.unknown_variable_constant", "Unknown variable or constant: " + name, "name", name);
        }
        out.number(number);
    }

    private static InputException wrongArgumentCount(String name, String count) {
        return new InputException("msg.parse.expr.wrong_argument_count", name + "() takes " + count + " arguments",
            "name", name, "count", count);
    }

    /**
     * {@code is('mask')} or {@code is('mask', dx, dy, dz)}: 1 when the block at that offset from the block being decided
     * matches the mask, else 0. The opening parenthesis is already eaten.
     */
    private void parseIs() {
        while (ch == ' ') nextChar();
        if (ch != '\'' && ch != '"') throw needsMask();
        int quote = ch;
        nextChar();
        int start = pos;
        while (ch != quote) {
            if (ch == -1) throw new InputException("msg.parse.expr.unclosed_quote", "A quote is not closed");
            nextChar();
        }
        String mask = expression.substring(start, pos).trim();
        nextChar();
        if (eat(',')) {
            parseThree("is", "1 or 4");
        } else {
            for (int i = 0; i < 3; i++) out.number(0);
        }
        closeCall("is", "1 or 4");
        if (mask.isEmpty()) throw needsMask();
        if (reads == Reads.NO_WORLD) throw needsWorld();
        out.is(mask);
    }

    private static InputException needsMask() {
        return new InputException("msg.parse.expr.is_needs_mask", "is() needs a mask in quotes first: is('stone', 0, -1, 0)");
    }

    static InputException needsWorld() {
        return new InputException("msg.parse.expr.needs_world",
            "is() reads the world, so it works only in masks (=...), the script brush and //generate", "name", "is");
    }

    /**
     * Get a description of available functions and variables.
     */
    public static String getHelpText() {
        return "Variables: x, y, z\n" +
            "Constants: pi, e, tau\n\n" +
            "Operators: + - * / ** % < > <= >= == != && ||\n\n" +
            "Functions (unary):\n" +
            "  sin, cos, tan, asin, acos, atan\n" +
            "  sinh, cosh, tanh\n" +
            "  sqrt, cbrt, exp, ln, log, log2\n" +
            "  abs, floor, ceil, round, sign\n" +
            "  rand(max)\n\n" +
            "Functions (binary):\n" +
            "  min(a,b), max(a,b), pow(a,b)\n" +
            "  atan2(y,x), mod(a,b), approx(a,b)\n\n" +
            "Noise (0..1, same for the same point):\n" +
            "  simplex(x,y,z), perlin(x,y,z), ridged(x,y,z), voronoi(x,y,z)\n\n" +
            "World (masks, script brush, //generate):\n" +
            "  is('mask', dx,dy,dz)  1 when the block at that offset matches\n\n" +
            "Examples:\n" +
            "  x**2 + z**2 < 100       (cylinder)\n" +
            "  x**2 + y**2 + z**2 < 25  (sphere)\n" +
            "  y < sin(x/5) * 10     (sine wave)\n" +
            "  abs(x) + abs(z) < 10  (diamond)";
    }
}
