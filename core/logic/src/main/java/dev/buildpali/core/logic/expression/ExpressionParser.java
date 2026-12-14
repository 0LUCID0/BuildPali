package dev.buildpali.core.logic.expression;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.NoiseFunctions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;
import java.util.Locale;

/**
 * Mathematical expression parser and evaluator for 3D generation.
 * Supports variables (x, y, z) and common math functions.
 *
 * <p>Example expressions:</p>
 * <ul>
 *   <li>"y < sin(x/5) * 10" - Sine wave terrain</li>
 *   <li>"x**2 + z**2 < 100" - Cylinder</li>
 *   <li>"x**2 + y**2 + z**2 < 25" - Sphere</li>
 *   <li>"abs(x) + abs(z) < 10" - Diamond</li>
 * </ul>
 *
 * <p>Where the caller gives it a {@link World} (masks, the script brush, //generate), {@code is('mask', dx, dy, dz)}
 * reads the block at that offset from the block being decided; noise functions need no world.</p>
 *
 * <p>Parts: functions and constants; evaluation entry points and the world hook; the recursive-descent grammar;
 * the {@code is()} reader; validation and help.</p>
 */
public class ExpressionParser {

    private final String expression;
    private int pos = -1;
    private int ch;

    // Variables for current evaluation
    private double varX, varY, varZ;
    /** World position of the block being decided: is() offsets count from here. */
    private int baseX, baseY, baseZ;
    /** What is() reads through; null where the expression has no world (//calc, //deform). */
    private World world;
    /** Validation: world functions answer 0 instead of refusing for want of a world. */
    private boolean validating;
    /** Mask texts is() asked for while validating, or null when not collecting. */
    private List<String> seenMasks;

    /**
     * The world an expression's {@code is()} reads. Masks hand one over (see the mask package's
     * {@code MaskExpressionWorld}), so the mask text inside {@code is()} means what it means anywhere else.
     */
    public interface World {
        /** True when the block at world position (x, y, z) matches {@code mask} (mask syntax). */
        boolean matches(String mask, int x, int y, int z);
    }

    /** Functions of a point: the noises, each 0..1 and the same every time for the same point. */
    private interface PointFunction {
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

    public ExpressionParser(String expression) {
        this.expression = normalizeExpression(expression);
    }

    private static String normalizeExpression(String expression) {
        return expression.toLowerCase(Locale.ROOT).trim();
    }

    /**
     * Evaluate the expression with given x, y, z coordinates.
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @param z Z coordinate
     * @return The result (for boolean expressions, 1.0 = true, 0.0 = false)
     */
    public double evaluate(double x, double y, double z) {
        return evaluateAt(x, y, z, (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    /**
     * Evaluate with x, y, z as given (an offset, or coordinates centred on a selection) while the block being decided
     * sits at world position (bx, by, bz), which {@code is()} offsets count from.
     */
    public double evaluateAt(double x, double y, double z, int bx, int by, int bz) {
        this.varX = x;
        this.varY = y;
        this.varZ = z;
        this.baseX = bx;
        this.baseY = by;
        this.baseZ = bz;
        this.pos = -1;
        nextChar();
        double result = parseExpression();
        if (pos < expression.length()) {
            throw new InputException("msg.parse.expr.unexpected_character", "Unexpected character: " + (char) ch, "char", (char) ch);
        }
        return result;
    }

    /**
     * Evaluate as a boolean (true if result > 0 or result != 0).
     */
    public boolean evaluateBoolean(double x, double y, double z) {
        return evaluate(x, y, z) > 0;
    }

    /** Gives {@code is()} the world to read; null takes it away. Returns this parser. */
    public ExpressionParser withWorld(World world) {
        this.world = world;
        return this;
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

    private double parseExpression() {
        return parseOr();
    }

    private double parseOr() {
        double x = parseAnd();
        while (eat('|')) {
            eat('|');   // || or |
            double right = parseAnd();
            x = (x != 0 || right != 0) ? 1.0 : 0.0;
        }
        return x;
    }

    private double parseAnd() {
        double x = parseComparison();
        while (eat('&')) {
            eat('&');   // && or &
            double right = parseComparison();
            x = (x != 0 && right != 0) ? 1.0 : 0.0;
        }
        return x;
    }

    private double parseComparison() {
        double x = parseTerm();
        for (;;) {
            if (eat('<')) {
                if (eat('=')) {
                    x = (x <= parseTerm()) ? 1.0 : 0.0;
                } else {
                    x = (x < parseTerm()) ? 1.0 : 0.0;
                }
            } else if (eat('>')) {
                if (eat('=')) {
                    x = (x >= parseTerm()) ? 1.0 : 0.0;
                } else {
                    x = (x > parseTerm()) ? 1.0 : 0.0;
                }
            } else if (eat('=')) {
                if (eat('=')) {
                    x = (x == parseTerm()) ? 1.0 : 0.0;
                }
            } else if (eat('!')) {
                if (eat('=')) {
                    x = (x != parseTerm()) ? 1.0 : 0.0;
                }
            } else {
                return x;
            }
        }
    }

    private double parseTerm() {
        double x = parseFactor();
        for (;;) {
            if (eat('+')) x += parseFactor();
            else if (eat('-')) x -= parseFactor();
            else return x;
        }
    }

    private double parseFactor() {
        double x = parseUnary();
        for (;;) {
            if (eat('*')) x *= parseUnary();
            else if (eat('/')) x /= parseUnary();
            else if (eat('%')) x %= parseUnary();
            else return x;
        }
    }

    private double parseUnary() {
        if (eat('+')) return +parseUnary();
        if (eat('-')) return -parseUnary();
        if (eat('!')) return (parseUnary() == 0) ? 1.0 : 0.0;
        return parsePower();
    }

    private double parsePower() {
        double x = parsePrimary();
        while (ch == ' ') nextChar();
        if (expression.startsWith("**", pos)) {
            nextChar();
            nextChar();
            x = Math.pow(x, parseUnary());
        }
        return x;
    }

    private double parsePrimary() {
        // Skip whitespace
        while (ch == ' ') nextChar();

        // Number
        if ((ch >= '0' && ch <= '9') || ch == '.') {
            return parseNumber();
        }

        // Parentheses
        if (eat('(')) {
            double x = parseExpression();
            if (!eat(')')) {
                throw new InputException("msg.parse.expr.missing_closing_parenthesis", "Missing closing parenthesis");
            }
            return x;
        }

        // Identifier (variable, constant, or function)
        if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || ch == '_') {
            return parseIdentifier();
        }

        throw new InputException("msg.parse.expr.unexpected_character", "Unexpected character: " + (char) ch, "char", (char) ch);
    }

    private double parseNumber() {
        StringBuilder sb = new StringBuilder();
        while ((ch >= '0' && ch <= '9') || ch == '.') {
            sb.append((char) ch);
            nextChar();
        }
        return Double.parseDouble(sb.toString());
    }

    private double parseIdentifier() {
        StringBuilder sb = new StringBuilder();
        while ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') ||
               (ch >= '0' && ch <= '9') || ch == '_') {
            sb.append((char) ch);
            nextChar();
        }
        String name = sb.toString().toLowerCase(Locale.ROOT);

        // Check for function call
        if (eat('(')) {
            if (name.equals("is")) return parseIs();

            // Unary function
            DoubleUnaryOperator fn = FUNCTIONS.get(name);
            if (fn != null) {
                double arg = parseExpression();
                if (!eat(')')) {
                    throw new InputException("msg.parse.expr.missing_closing_parenthesis_for_function", "Missing closing parenthesis for function " + name, "name", name);
                }
                return fn.applyAsDouble(arg);
            }

            // Binary function
            if (BINARY_FUNCTIONS.containsKey(name)) {
                double arg1 = parseExpression();
                if (!eat(',')) {
                    throw new InputException("msg.parse.expr.expected_comma_function", "Expected comma in function " + name, "name", name);
                }
                double arg2 = parseExpression();
                if (!eat(')')) {
                    throw new InputException("msg.parse.expr.missing_closing_parenthesis_for_function", "Missing closing parenthesis for function " + name, "name", name);
                }
                return BINARY_FUNCTIONS.get(name).applyAsDouble(arg1, arg2);
            }

            // Function of a point (noise)
            PointFunction pf = POINT_FUNCTIONS.get(name);
            if (pf != null) {
                double[] a = parseArguments(name, 3);
                return pf.apply(a[0], a[1], a[2]);
            }

            throw new InputException("msg.parse.expr.unknown_function", "Unknown function: " + name, "name", name);
        }

        // Variable
        switch (name) {
            case "x": return varX;
            case "y": return varY;
            case "z": return varZ;
        }

        // Constant
        if (CONSTANTS.containsKey(name)) {
            return CONSTANTS.get(name);
        }

        throw new InputException("msg.parse.expr.unknown_variable_constant", "Unknown variable or constant: " + name, "name", name);
    }

    /** Reads exactly {@code count} comma-separated arguments and the closing parenthesis of function {@code name}. */
    private double[] parseArguments(String name, int count) {
        double[] args = new double[count];
        for (int i = 0; i < count; i++) {
            if (i > 0 && !eat(',')) throw wrongArgumentCount(name, String.valueOf(count));
            args[i] = parseExpression();
        }
        if (!eat(')')) {
            if (ch == ',') throw wrongArgumentCount(name, String.valueOf(count));
            throw new InputException("msg.parse.expr.missing_closing_parenthesis_for_function", "Missing closing parenthesis for function " + name, "name", name);
        }
        return args;
    }

    private static InputException wrongArgumentCount(String name, String count) {
        return new InputException("msg.parse.expr.wrong_argument_count", name + "() takes " + count + " arguments",
            "name", name, "count", count);
    }

    /**
     * {@code is('mask')} or {@code is('mask', dx, dy, dz)}: 1 when the block at that offset from the block being decided
     * matches the mask, else 0. The opening parenthesis is already eaten.
     */
    private double parseIs() {
        while (ch == ' ') nextChar();
        if (ch != '\'' && ch != '"') {
            throw new InputException("msg.parse.expr.is_needs_mask", "is() needs a mask in quotes first: is('stone', 0, -1, 0)");
        }
        int quote = ch;
        StringBuilder mask = new StringBuilder();
        nextChar();
        while (ch != quote) {
            if (ch == -1) throw new InputException("msg.parse.expr.unclosed_quote", "A quote is not closed");
            mask.append((char) ch);
            nextChar();
        }
        nextChar();
        int dx = 0, dy = 0, dz = 0;
        if (eat(',')) {
            dx = (int) Math.round(parseExpression());
            if (!eat(',')) throw wrongArgumentCount("is", "1 or 4");
            dy = (int) Math.round(parseExpression());
            if (!eat(',')) throw wrongArgumentCount("is", "1 or 4");
            dz = (int) Math.round(parseExpression());
        }
        if (!eat(')')) {
            if (ch == ',') throw wrongArgumentCount("is", "1 or 4");
            throw new InputException("msg.parse.expr.missing_closing_parenthesis_for_function", "Missing closing parenthesis for function is", "name", "is");
        }
        String text = mask.toString().trim();
        if (text.isEmpty()) {
            throw new InputException("msg.parse.expr.is_needs_mask", "is() needs a mask in quotes first: is('stone', 0, -1, 0)");
        }
        if (seenMasks != null) seenMasks.add(text);
        if (world == null) {
            if (validating) return 0;
            throw new InputException("msg.parse.expr.needs_world",
                "is() reads the world, so it works only in masks (=...), the script brush and //generate", "name", "is");
        }
        return world.matches(text, baseX + dx, baseY + dy, baseZ + dz) ? 1.0 : 0.0;
    }

    /**
     * The mask texts the expression's {@code is()} calls read, in order (empty when it reads no world, or doesn't
     * parse). Callers parse each with the mask parser, so a bad mask is refused before any block is decided.
     */
    public static List<String> worldMasks(String expression) {
        ExpressionParser parser = new ExpressionParser(expression);
        parser.validating = true;
        parser.seenMasks = new ArrayList<>();
        try {
            parser.evaluate(0, 0, 0);
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
        return parser.seenMasks;
    }

    /**
     * Validate the expression without evaluating.
     * @return null if valid, error message if invalid
     */
    public static String validate(String expression) {
        RuntimeException e = validateError(expression);
        return e == null ? null : e.getMessage();
    }

    /** Null when {@code expression} evaluates, else why not (an InputException the player's language can show). */
    public static RuntimeException validateError(String expression) {
        try {
            ExpressionParser parser = new ExpressionParser(expression);
            parser.validating = true;
            parser.evaluate(0, 0, 0);
            return null;
        } catch (RuntimeException e) {
            return e;
        }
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
