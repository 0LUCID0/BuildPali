package dev.buildpali.api.type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Holds the named types and reads type expressions ({@code integer(1..64)}, {@code integer(default=5)},
 * {@code list(pattern)}), so an alias declaration, a command argument and a tool schema name a type the same way.
 *
 * <p>A name is registered once: a later type cannot take a built-in's name. Expressions are the form decided in
 * {@code docs/guides/COMMAND_FORM_DESIGN.md} chapter 5: a name, then optional arguments, each a range {@code a..b}
 * (either end may be empty, only for number types), {@code default=value} (quoted with {@code '} when it holds a
 * comma or parenthesis, a quote inside written twice) or, for {@code list}, the element type.
 */
public final class TypeRegistry {

    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern RANGE = Pattern.compile("((?:[^.]|\\.(?!\\.))*)\\.\\.(.*)"); // ends may hold a decimal point: 0.01..1

    private final Map<String, ValueType> types = new LinkedHashMap<>();

    /** A registry holding {@link BasicTypes#all()}. */
    public static TypeRegistry withBasics() {
        TypeRegistry r = new TypeRegistry();
        for (ValueType t : BasicTypes.all()) r.register(t);
        return r;
    }

    /** Adds a type; refused when the name is taken, is not a plain lower-case name, or names {@code list}. */
    public synchronized void register(ValueType type) {
        String name = type.name();
        if (!NAME.matcher(name).matches()) throw new IllegalArgumentException("Bad type name: " + name);
        if ("list".equals(name) || types.containsKey(name))
            throw new IllegalArgumentException("Type name already taken: " + name);
        if (type.parent() != null && types.get(type.parent().name()) != type.parent())
            throw new IllegalArgumentException("Parent of " + name + " is not registered: " + type.parent().name());
        types.put(name, type);
    }

    /** The type of that name, or null. */
    public synchronized ValueType get(String name) {
        return types.get(name);
    }

    /** The registered names, in registration order. */
    public synchronized List<String> names() {
        return Collections.unmodifiableList(new ArrayList<>(types.keySet()));
    }

    /** The type a type expression means. Throws {@link IllegalArgumentException} saying what is wrong. */
    public ValueType resolve(String expression) {
        String text = expression == null ? "" : expression.trim();
        int open = text.indexOf('(');
        String name = open < 0 ? text : text.substring(0, open).trim();
        List<String> args = Collections.emptyList();
        if (open >= 0) {
            if (!text.endsWith(")")) throw new IllegalArgumentException("Missing ')' in type: " + text);
            args = splitTop(text.substring(open + 1, text.length() - 1));
        }
        if ("list".equals(name)) return list(text, args);
        ValueType base = get(name);
        if (base == null) throw new IllegalArgumentException("Unknown type: " + name);
        Double min = null, max = null;
        boolean ranged = false;
        String defaultText = null;
        for (String arg : args) {
            if (arg.startsWith("default=")) {
                if (defaultText != null) throw new IllegalArgumentException("Two defaults in type: " + text);
                defaultText = unquote(arg.substring("default=".length()));
                continue;
            }
            Matcher m = RANGE.matcher(arg);
            if (!m.matches()) throw new IllegalArgumentException("Unknown type argument '" + arg + "' in: " + text);
            if (ranged) throw new IllegalArgumentException("Two ranges in type: " + text);
            if (!base.isA(BasicTypes.NUMBER)) throw new IllegalArgumentException("Only number types take a range: " + text);
            ranged = true;
            min = bound(base, m.group(1), text);
            max = bound(base, m.group(2), text);
            if (min != null && max != null && min > max) throw new IllegalArgumentException("Empty range in type: " + text);
        }
        if (args.isEmpty()) return base;
        ValueType declared = new Declared(text, base, ranged, min, max, defaultText);
        if (defaultText != null && !declared.accepts(defaultText))
            throw new IllegalArgumentException("Default '" + defaultText + "' does not fit type: " + text);
        return declared;
    }

    private ValueType list(String text, List<String> args) {
        String element = null, defaultText = null;
        for (String arg : args) {
            if (arg.startsWith("default=")) defaultText = unquote(arg.substring("default=".length()));
            else if (element == null) element = arg;
            else throw new IllegalArgumentException("list takes one element type: " + text);
        }
        if (element == null) throw new IllegalArgumentException("list needs an element type: " + text);
        ValueType of = resolve(element);
        if (of.isA(BasicTypes.STRING) && !of.isA(BasicTypes.WORD))
            throw new IllegalArgumentException("A list cannot hold text with spaces: " + text);
        ValueType list = new ListOf(text, of, defaultText);
        if (defaultText != null && !list.accepts(defaultText))
            throw new IllegalArgumentException("Default '" + defaultText + "' does not fit type: " + text);
        return list;
    }

    private static Double bound(ValueType base, String end, String text) {
        String e = end.trim();
        if (e.isEmpty()) return null;
        if (!base.accepts(e)) throw new IllegalArgumentException("Range end '" + e + "' is not a " + base.name() + ": " + text);
        return ((Number) base.parse(e)).doubleValue();
    }

    /** {@code 'a,b'} → {@code a,b}, {@code ''} inside → {@code '}; other text as it is. */
    static String unquote(String text) {
        String t = text.trim();
        if (t.length() >= 2 && t.startsWith("'") && t.endsWith("'")) return t.substring(1, t.length() - 1).replace("''", "'");
        return t;
    }

    /**
     * Splits at commas that are outside quotes and outside ( ), [ ] and { }, trimming each part; an empty input gives
     * no parts. This is the one comma rule of the symbol table, used here for type arguments and list values.
     */
    public static List<String> splitTop(String text) {
        List<String> parts = new ArrayList<>();
        if (text.trim().isEmpty()) return parts;
        int depth = 0, start = 0;
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\'') quoted = !quoted;
            else if (quoted) continue;
            else if (c == '(' || c == '[' || c == '{') depth++;
            else if (c == ')' || c == ']' || c == '}') depth--;
            else if (c == ',' && depth == 0) {
                parts.add(text.substring(start, i).trim());
                start = i + 1;
            }
        }
        parts.add(text.substring(start).trim());
        return parts;
    }

    /** A registered type narrowed by a range and/or given a default. */
    private static final class Declared implements ValueType {
        private final String text;
        private final ValueType base;
        private final boolean ranged;
        private final Double min, max;
        private final String defaultText;

        Declared(String text, ValueType base, boolean ranged, Double min, Double max, String defaultText) {
            this.text = text;
            this.base = base;
            this.ranged = ranged;
            this.min = min;
            this.max = max;
            this.defaultText = defaultText;
        }

        @Override public String name() { return text; }
        @Override public ValueType parent() { return base; }
        @Override public String defaultText() { return defaultText; }
        @Override public List<String> suggestions(String prefix) { return base.suggestions(prefix); }
        /** A range narrows the type; a default alone does not make it more specific. */
        @Override public int depth() { return base.depth() + (ranged ? 1 : 0); }

        @Override public boolean accepts(String t) {
            if (!base.accepts(t)) return false;
            if (!ranged) return true;
            double v = ((Number) base.parse(t)).doubleValue();
            return (min == null || v >= min) && (max == null || v <= max);
        }

        @Override public Object parse(String t) {
            if (!accepts(t)) throw new IllegalArgumentException("Not a " + text + ": " + t);
            return base.parse(t);
        }

        @Override public String toString() { return text; }
    }

    /** Several values of one type joined by commas: {@code stone,dirt} for {@code list(pattern)}. */
    private static final class ListOf implements ValueType {
        private final String text;
        private final ValueType element;
        private final String defaultText;

        ListOf(String text, ValueType element, String defaultText) {
            this.text = text;
            this.element = element;
            this.defaultText = defaultText;
        }

        @Override public String name() { return text; }
        @Override public ValueType parent() { return null; }
        @Override public ValueType element() { return element; }
        @Override public String defaultText() { return defaultText; }

        @Override public boolean accepts(String t) {
            if (t == null || t.trim().isEmpty()) return false;
            for (String part : splitTop(t)) if (!element.accepts(part)) return false;
            return true;
        }

        @Override public Object parse(String t) {
            if (!accepts(t)) throw new IllegalArgumentException("Not a " + text + ": " + t);
            List<Object> values = new ArrayList<>();
            for (String part : splitTop(t)) values.add(element.parse(part));
            return Collections.unmodifiableList(values);
        }

        @Override public String toString() { return text; }
    }
}
