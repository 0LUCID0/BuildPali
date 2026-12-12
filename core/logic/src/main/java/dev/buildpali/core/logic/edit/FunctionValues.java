package dev.buildpali.core.logic.edit;

import dev.buildpali.core.logic.expression.ExpressionParser;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Parses numeric and block-coordinate values for typed calls, keeping positions distinct from displacements. */
public final class FunctionValues {
    private FunctionValues() {}

    private static final Set<String> NAMES = new HashSet<>(Arrays.asList(
        "x", "y", "z", "position", "offset", "translate", "difference", "length", "distance", "percent", "deg", "rad", "slope"));

    static boolean reserved(String name) { return NAMES.contains(name); }

    static final class Coordinate {
        final UserFunctions.Kind kind;
        final BlockPos3i value;
        Coordinate(UserFunctions.Kind kind, BlockPos3i value) {
            this.kind = kind;
            this.value = value;
        }
    }

    public static BlockPos3i position(String text) {
        return coordinate(UserFunctions.Kind.position, text);
    }

    public static BlockPos3i offset(String text) {
        return coordinate(UserFunctions.Kind.offset, text);
    }

    private static BlockPos3i coordinate(UserFunctions.Kind kind, String text) {
        return ((Coordinate) parse(kind, text, SimpleBlock::of)).value;
    }

    public static double number(String text) {
        return (Double) parse(UserFunctions.Kind.number, text, SimpleBlock::of);
    }

    /** Applies slot-specific units such as percent or degrees to their individual arithmetic operands. */
    public static double number(String expression, java.util.function.Function<String, Double> unit) {
        Object result = new ValueArithmetic(expression, token -> {
            Double converted = unit.apply(token);
            return converted == null ? atom(token, SimpleBlock::of) : converted;
        }).evaluate();
        if (!(result instanceof Double) || !Double.isFinite((Double) result))
            throw UserFunctions.invalid("Expected a finite number: " + expression);
        return (Double) result;
    }

    static Object parse(UserFunctions.Kind expected, String expression, PatternParser.BlockResolver resolver) {
        Object result = new ValueArithmetic(expression, token -> atom(token, resolver)).evaluate();
        if (expected == UserFunctions.Kind.number && result instanceof Double) return result;
        if (result instanceof Coordinate && ((Coordinate) result).kind == expected) return result;
        throw UserFunctions.invalid("Expected " + expected + ": " + expression);
    }

    static Object atom(String text, PatternParser.BlockResolver resolver) {
        if (UserFunctions.isParameter(text)) {
            Object value = UserFunctions.parameter(text, Object.class);
            if (value instanceof Coordinate || value instanceof Double) return value;
            throw UserFunctions.invalid("Expected a numeric or coordinate parameter: " + text);
        }
        int open = text.indexOf('(');
        if (open < 0) {
            try {
                double value = Double.parseDouble(text);
                if (Double.isFinite(value)) return value;
            } catch (NumberFormatException ignored) {
                // a constant such as pi, read below the way formulas read it
            }
            Double leaf = numericLeaf(text);
            if (leaf != null) return leaf;
            throw UserFunctions.invalid("Invalid value: " + text);
        }
        String name = text.substring(0, open).trim();
        String arguments = text.substring(open + 1, text.length() - 1);
        Object user = UserFunctions.call(name, arguments, null, resolver);
        if (user != null) return user;
        List<String> a = arguments.trim().isEmpty() ? Collections.emptyList() : MaskParser.splitTop(arguments, ',', false);
        try {
            if ((name.equals("position") || name.equals("offset")) && a.size() == 3) {
                UserFunctions.Kind expected = UserFunctions.Kind.valueOf(name);
                return new Coordinate(expected, BlockPos3i.of(component(a.get(0)), component(a.get(1)), component(a.get(2))));
            }
            if (name.equals("translate") && a.size() == 2) {
                BlockPos3i p = position(a.get(0)), d = offset(a.get(1));
                return new Coordinate(UserFunctions.Kind.position, BlockPos3i.of(Math.addExact(p.getX(), d.getX()),
                    Math.addExact(p.getY(), d.getY()), Math.addExact(p.getZ(), d.getZ())));
            }
            if (name.equals("difference") && a.size() == 2) {
                BlockPos3i end = position(a.get(0)), start = position(a.get(1));
                return new Coordinate(UserFunctions.Kind.offset, BlockPos3i.of(Math.subtractExact(end.getX(), start.getX()),
                    Math.subtractExact(end.getY(), start.getY()), Math.subtractExact(end.getZ(), start.getZ())));
            }
            if ((name.equals("x") || name.equals("y") || name.equals("z")) && a.size() == 1) {
                Object v = new ValueArithmetic(a.get(0), token -> atom(token, resolver)).evaluate();
                if (!(v instanceof Coordinate)) throw UserFunctions.invalid(name + " needs a position or offset");
                BlockPos3i point = ((Coordinate) v).value;
                return (double) (name.equals("x") ? point.getX() : name.equals("y") ? point.getY() : point.getZ());
            }
            if (name.equals("distance") && a.size() == 2)
                return distance(position(a.get(0)), position(a.get(1)));
            if (name.equals("length") && a.size() == 1)
                return distance(offset(a.get(0)), BlockPos3i.ZERO);
        } catch (ArithmeticException ex) {
            throw UserFunctions.invalid("Block coordinate out of range: " + text);
        }
        Double leaf = numericLeaf(text);
        if (leaf != null) return leaf;
        throw UserFunctions.invalid("Invalid value expression: " + text);
    }

    // names a value slot must not read: the cell position, chance and the world have no meaning in an argument
    private static final Set<String> POSITIONAL = new HashSet<>(Arrays.asList(
        "x", "y", "z", "rand", "simplex", "perlin", "ridged", "voronoi", "is"));
    private static final java.util.regex.Pattern NAME = java.util.regex.Pattern.compile("[A-Za-z_][A-Za-z_0-9]*");
    private static final java.util.regex.Pattern LEAF = java.util.regex.Pattern.compile("[A-Za-z_][A-Za-z_0-9]*(\\(.*\\))?");
    private static final java.util.regex.Pattern OTHER_OPERATORS = java.util.regex.Pattern.compile("[\\^<>=!&|%?:]");

    /**
     * A number leaf (a constant such as {@code pi}, a function such as {@code sqrt(16)}) read by the formula engine,
     * {@link ExpressionParser}, so numbers mean the same in an argument as in a formula; null when it is not one or it
     * reads a position, chance or the world.
     */
    static Double numericLeaf(String text) {
        // a name or a call, without operators an argument does not have (^ is not a power here: one symbol, one meaning)
        if (!LEAF.matcher(text).matches() || OTHER_OPERATORS.matcher(text).find()) return null;
        java.util.regex.Matcher m = NAME.matcher(text);
        while (m.find()) if (POSITIONAL.contains(m.group())) return null;
        try {
            double v = new ExpressionParser(text).evaluate(0, 0, 0);
            return Double.isFinite(v) ? v : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static int component(String expression) {
        return integer(number(expression));
    }

    static int integer(double d) {
        if (d != Math.rint(d) || d < Integer.MIN_VALUE || d > Integer.MAX_VALUE)
            throw UserFunctions.invalid("Expected a block integer: " + d);
        return (int) d;
    }

    public static double distance(BlockPos3i a, BlockPos3i b) {
        double dx = (double) a.getX() - b.getX(), dy = (double) a.getY() - b.getY(), dz = (double) a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
