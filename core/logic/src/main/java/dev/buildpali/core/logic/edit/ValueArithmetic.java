package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;
import java.util.function.Function;

/** Evaluates arithmetic in typed value slots with multiplication precedence and checked block displacements. */
final class ValueArithmetic {
    private final String text;
    private final Function<String, Object> atom;
    private int cursor;

    ValueArithmetic(String text, Function<String, Object> atom) {
        this.text = text;
        this.atom = atom;
    }

    Object evaluate() {
        Object value = sum(0);
        peek();
        if (cursor != text.length()) throw UserFunctions.invalid("Unexpected input at " + cursor + ": " + text);
        return value;
    }

    private char peek() {
        while (cursor < text.length() && Character.isWhitespace(text.charAt(cursor))) cursor++;
        return cursor == text.length() ? 0 : text.charAt(cursor);
    }

    private Object sum(int depth) {
        Object value = product(depth);
        char op;
        while ((op = peek()) == '+' || op == '-') {
            cursor++;
            value = apply(value, op, product(depth));
        }
        return value;
    }

    private Object product(int depth) {
        Object value = unary(depth);
        char op;
        while ((op = peek()) == '*' || op == '/') {
            cursor++;
            value = apply(value, op, unary(depth));
        }
        return value;
    }

    private Object unary(int depth) {
        if (depth > 64) throw UserFunctions.invalid("Arithmetic nesting exceeds 64");
        char c = peek();
        if (c == '-') {
            cursor++;
            return apply(unary(depth + 1), '*', -1.0);
        }
        if (c == '+') {
            cursor++;
            Object value = unary(depth + 1);
            if (value instanceof Double) return value;
            throw UserFunctions.invalid("Unary + requires a number");
        }
        if (c == '(') {
            cursor++;
            Object value = sum(depth + 1);
            if (peek() != ')') throw UserFunctions.invalid("Missing ) in " + text);
            cursor++;
            return value;
        }
        int start = cursor;
        boolean numeric = Character.isDigit(c) || c == '.';
        while (cursor < text.length()) {
            c = text.charAt(cursor);
            if (numeric && (c == '+' || c == '-') && cursor > start
                    && "eEpP".indexOf(text.charAt(cursor - 1)) >= 0) {
                cursor++;
                continue;
            }
            if (Character.isWhitespace(c) || "()+-*/".indexOf(c) >= 0) break;
            cursor++;
        }
        if (start == cursor) throw UserFunctions.invalid("Expected a value at " + cursor + ": " + text);
        int end = cursor;
        if (peek() == '(') {
            int nesting = 0;
            do {
                c = text.charAt(cursor++);
                if (c == '(') nesting++;
                if (c == ')') nesting--;
            } while (cursor < text.length() && nesting > 0);
            if (nesting != 0) throw UserFunctions.invalid("Missing ) in " + text);
            end = cursor;
        }
        return atom.apply(text.substring(start, end));
    }

    private static Object apply(Object a, char op, Object b) {
        if (a instanceof Double && b instanceof Double) {
            double x = (Double) a, y = (Double) b;
            double result;
            switch (op) {
                case '+': result = x + y; break;
                case '-': result = x - y; break;
                case '*': result = x * y; break;
                default: result = x / y;
            }
            if (!Double.isFinite(result)) throw UserFunctions.invalid("Non-finite numeric result for " + op);
            return result;
        }
        if (op == '*' && a instanceof Double) return apply(b, op, a);
        if (!(a instanceof FunctionValues.Coordinate)) throw UserFunctions.invalid("Invalid operands for " + op);
        FunctionValues.Coordinate left = (FunctionValues.Coordinate) a;
        BlockPos3i v = left.value;
        if (left.kind == UserFunctions.Kind.offset) {
            try {
                if (op == '*' && b instanceof Double) {
                    int n = FunctionValues.integer((Double) b);
                    return displacement(Math.multiplyExact(v.getX(), n), Math.multiplyExact(v.getY(), n), Math.multiplyExact(v.getZ(), n));
                }
                if (b instanceof FunctionValues.Coordinate && ((FunctionValues.Coordinate) b).kind == UserFunctions.Kind.offset) {
                    BlockPos3i w = ((FunctionValues.Coordinate) b).value;
                    if (op == '+') return displacement(Math.addExact(v.getX(), w.getX()), Math.addExact(v.getY(), w.getY()), Math.addExact(v.getZ(), w.getZ()));
                    if (op == '-') return displacement(Math.subtractExact(v.getX(), w.getX()), Math.subtractExact(v.getY(), w.getY()), Math.subtractExact(v.getZ(), w.getZ()));
                }
            } catch (ArithmeticException e) {
                throw UserFunctions.invalid("Block displacement out of range");
            }
        }
        throw UserFunctions.invalid("Invalid operands for " + op);
    }

    private static FunctionValues.Coordinate displacement(int x, int y, int z) {
        return new FunctionValues.Coordinate(UserFunctions.Kind.offset, BlockPos3i.of(x, y, z));
    }
}
