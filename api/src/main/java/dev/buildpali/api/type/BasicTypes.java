package dev.buildpali.api.type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The text and number types every other type builds on (string, word, number, integer, boolean), kept here so modules
 * without core:logic read the same definitions.
 */
public final class BasicTypes {

    private BasicTypes() {}

    private static final Pattern DECIMAL = Pattern.compile("-?(\\d+(\\.\\d*)?|\\.\\d+)([eE][-+]?\\d+)?");
    private static final Pattern WHOLE = Pattern.compile("-?\\d+");

    /** Any text, spaces included (a quoted word). */
    public static final ValueType STRING = new Simple("string", null) {
        @Override public boolean accepts(String text) { return text != null; }
        @Override protected Object read(String text) { return text; }
    };

    /** One word: no spaces. */
    public static final ValueType WORD = new Simple("word", STRING) {
        @Override public boolean accepts(String text) {
            return text != null && !text.isEmpty() && text.chars().noneMatch(Character::isWhitespace);
        }
        @Override protected Object read(String text) { return text; }
    };

    /** A finite decimal number ({@code 2}, {@code -0.5}, {@code 1e3}); no NaN, infinity or hex. */
    public static final ValueType NUMBER = new Simple("number", WORD) {
        @Override public boolean accepts(String text) {
            if (text == null || !DECIMAL.matcher(text).matches()) return false;
            return Double.isFinite(Double.parseDouble(text));
        }
        @Override protected Object read(String text) { return Double.parseDouble(text); }
    };

    /** A whole number that fits a block coordinate ({@code int}). */
    public static final ValueType INTEGER = new Simple("integer", NUMBER) {
        @Override public boolean accepts(String text) {
            if (text == null || !WHOLE.matcher(text).matches()) return false;
            try {
                Integer.parseInt(text);
                return true;
            } catch (NumberFormatException tooLarge) {
                return false;
            }
        }
        @Override protected Object read(String text) { return Integer.parseInt(text); }
    };

    /** {@code true} or {@code false}. */
    public static final ValueType BOOLEAN = new Simple("boolean", WORD) {
        @Override public boolean accepts(String text) { return "true".equals(text) || "false".equals(text); }
        @Override protected Object read(String text) { return Boolean.parseBoolean(text); }
        @Override public List<String> suggestions(String prefix) { return startingWith(Arrays.asList("false", "true"), prefix); }
    };

    /** All of them, parents first. */
    public static List<ValueType> all() {
        return Arrays.asList(STRING, WORD, NUMBER, INTEGER, BOOLEAN);
    }

    /** The words of {@code words} that start with {@code prefix}, ignoring case. */
    public static List<String> startingWith(List<String> words, String prefix) {
        String p = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String w : words) if (w.toLowerCase(Locale.ROOT).startsWith(p)) out.add(w);
        return out;
    }

    /** A type whose parse is its accepts check followed by {@link #read}. */
    public abstract static class Simple implements ValueType {
        private final String name;
        private final ValueType parent;

        protected Simple(String name, ValueType parent) {
            this.name = name;
            this.parent = parent;
        }

        @Override public String name() { return name; }
        @Override public ValueType parent() { return parent; }

        @Override public Object parse(String text) {
            if (!accepts(text)) throw new IllegalArgumentException("Not a " + name + ": " + text);
            return read(text);
        }

        /** The value of text that {@link #accepts} took. */
        protected abstract Object read(String text);

        @Override public String toString() { return name; }
    }
}
