package dev.buildpali.core.logic.util;

import dev.buildpali.api.msg.InputException;

/**
 * Refuses typed text nested so deep that reading it would run out of stack: the parsers call themselves for each level,
 * and a stack overflow on the server thread stops the server, not only the command.
 */
public final class InputDepth {

    /** Most brackets inside one another in a mask or pattern (formulas have their own limit in ExpressionParser). */
    public static final int MAX_BRACKETS = 64;
    /** Most signs in a row that each open a level of their own ({@code !!!x}, {@code ---x}). */
    public static final int MAX_PREFIXES = 64;
    /** Most levels in block or entity data: past 512 the game writes a chunk it then cannot read back. */
    public static final int MAX_NBT = 128;

    private InputDepth() {}

    /** @throws InputException when {@code text} (a mask or pattern) nests too deep */
    public static String check(String text) {
        if (text != null && (brackets(text, false) > MAX_BRACKETS || prefixes(text) > MAX_PREFIXES)) throw refused(MAX_BRACKETS);
        return text;
    }

    /** @throws InputException when {@code snbt} (block or entity data as text) nests too deep; quoted text doesn't count */
    public static String checkNbt(String snbt) {
        if (snbt != null && brackets(snbt, true) > MAX_NBT) throw refused(MAX_NBT);
        return snbt;
    }

    private static InputException refused(int max) {
        return new InputException("msg.parse.too_deep", "Nested more than " + max + " levels deep", "max", max);
    }

    private static int brackets(String s, boolean quotes) {
        int depth = 0, most = 0;
        char quote = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == '\\') i++;
                else if (c == quote) quote = 0;
            } else if (quotes && (c == '"' || c == '\'')) {
                quote = c;
            } else if (c == '(' || c == '[' || c == '{') {
                most = Math.max(most, ++depth);
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            }
        }
        return most;
    }

    private static int prefixes(String s) {
        int run = 0, most = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '!' || c == '-' || c == '+' || c == '~') most = Math.max(most, ++run);
            else if (c != ' ') run = 0;
        }
        return most;
    }
}
