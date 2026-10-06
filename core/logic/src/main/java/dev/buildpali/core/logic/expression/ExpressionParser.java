package dev.buildpali.core.logic.expression;

import dev.buildpali.api.msg.InputException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/**
 * Mathematical expression parser and evaluator for 3D generation.
 * Supports variables (x, y, z) and common math functions.
 *
 * <p>Example expressions:</p>
 * <ul>
 *   <li>"y < sin(x/5) * 10" - Sine wave terrain</li>
 *   <li>"x^2 + z^2 < 100" - Cylinder</li>
 *   <li>"x^2 + y^2 + z^2 < 25" - Sphere</li>
 *   <li>"abs(x) + abs(z) < 10" - Diamond</li>
 * </ul>
 */
public class ExpressionParser {

    private final String expression;
    private int pos = -1;
    private int ch;

    // Variables for current evaluation
    private double varX, varY, varZ;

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
        return expression.toLowerCase(java.util.Locale.ROOT).trim();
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
        this.varX = x;
        this.varY = y;
        this.varZ = z;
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
    // power = primary ('^' primary)?
    // primary = number | variable | function | '(' expression ')'
    //
    // && and || bind looser than comparisons: they used to sit at the comparison level, so
    // "y == 0 && x^2+z^2 <= 4" read as "((y == 0 && x^2+z^2) <= 4)" — true everywhere.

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
        if (eat('^')) x = Math.pow(x, parseUnary());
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
        String name = sb.toString().toLowerCase(java.util.Locale.ROOT);

        // Check for function call
        if (eat('(')) {
            // Unary function
            java.util.function.DoubleUnaryOperator fn = FUNCTIONS.get(name);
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
            "Operators: + - * / ^ % < > <= >= == != && ||\n\n" +
            "Functions (unary):\n" +
            "  sin, cos, tan, asin, acos, atan\n" +
            "  sinh, cosh, tanh\n" +
            "  sqrt, cbrt, exp, ln, log, log2\n" +
            "  abs, floor, ceil, round, sign\n" +
            "  rand(max)\n\n" +
            "Functions (binary):\n" +
            "  min(a,b), max(a,b), pow(a,b)\n" +
            "  atan2(y,x), mod(a,b)\n\n" +
            "Examples:\n" +
            "  x^2 + z^2 < 100       (cylinder)\n" +
            "  x^2 + y^2 + z^2 < 25  (sphere)\n" +
            "  y < sin(x/5) * 10     (sine wave)\n" +
            "  abs(x) + abs(z) < 10  (diamond)";
    }
}
