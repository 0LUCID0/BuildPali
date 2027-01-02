package dev.buildpali.api.command.syntax;

import dev.buildpali.api.msg.InputException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The template layer: puts named values into a text and repeats a text over a range, without ever calculating itself.
 *
 * <p>{@code $name} and {@code $(name)} are the value, {@code $name[0]} an item
 * of a list, {@code $name.opposite} a part of it, {@code $name?} an optional place,
 * {@code $...} the words left over (an alias), {@code $calc(formula)} a number from the formula layer, {@code $$} a plain {@code $}. A named value has its {@code $}
 * inside {@code $calc(...)} too: {@code $calc($r*2)}. Values go in as they are and are not read again, so a template
 * cannot recurse, loop or change a name. The text in {@code regex('...')} is left alone; the quoted template of
 * {@code nbt(chest,'...',i=1..3)} gets the outer values but keeps its own names and {@code $$}.</p>
 *
 * <p>Parts: the scope and formula it is given; filling a text; {@code $calc} and its corrections; ranges; names.</p>
 */
public final class ValueTemplate {

    /** The most texts one range may give. */
    public static final int MAX_EXPANSIONS = 4096;
    /** The longest text a filled template may become. */
    public static final int MAX_LENGTH = 65536;

    private static final Pattern NAME = Pattern.compile("[a-z_][a-z0-9_]*");
    private static final Pattern WHOLE = Pattern.compile("[-+]?\\d{1,9}");
    /** The part that counts the items of a list. */
    private static final String LENGTH = "length";
    private static final Pattern INDEX = Pattern.compile("\\d{1,9}");
    private static final Pattern NUMBER = Pattern.compile("[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?");
    /** A power after a place: {@code **}, or {@code ^} unless coordinates as seen ({@code ^ ^ ^5}) follow. */
    private static final Pattern RAISED = Pattern.compile("\\s*(\\*\\*|\\^(?!\\S*\\s+\\^))");
    /** {@code $calc} and the values of the situation, which no declaration may take. */
    private static final Set<String> TAKEN = new HashSet<>(Arrays.asList(
        "calc", "pos", "pos1", "pos2", "facing", "hand", "player"));

    /** {@code list(name)} or {@code list(name,lines)} in a range's place. */
    private static final Pattern LIST = Pattern.compile("list\\(([^,()]*)(?:,(.*))?\\)");

    private static volatile Lists lists = name -> {
        throw new InputException("msg.parse.template.no_list", "There is no list " + name, "name", name, "file", name + ".txt");
    };

    private ValueTemplate() {}

    /** Where {@code n=list(names)} finds its lines. */
    public interface Lists {
        /**
         * The lines of the list {@code name}, in order.
         *
         * @throws InputException when there is no such list, or it cannot be read
         */
        List<String> lines(String name);
    }

    /** Sets where lists come from (the server's list files). */
    public static void setLists(Lists source) {
        lists = source;
    }

    /** The names a template can see. */
    public interface Scope {
        /** The value of {@code name}, or null when there is none. */
        String value(String name);

        /** The part {@code part} (a property) of the value of {@code name}, or null when it has none. */
        default String part(String name, String part) {
            return null;
        }

        /** The properties {@link #part} gives of {@code name}, for the refusal of any other. */
        default Collection<String> parts(String name) {
            return Collections.emptyList();
        }

        /**
         * The items of the value of {@code name}, which {@code $name[0]} starts to count: one for a single value, none for
         * an empty one. Null where values have no items.
         */
        default List<String> items(String name) {
            return null;
        }

        /** Every name, for the hint about a mistyped one. */
        Collection<String> names();

        /** Whether {@code $name?} (written as {@code name=value}, or as nothing without a value) means something here. */
        default boolean optionalPlaces() {
            return false;
        }

        /** What {@code $...} stands for (the words no other place took), or null where it means nothing. */
        default String rest() {
            return null;
        }

        /**
         * Whether a value may itself be a {@code $name} that a later filling knows: a {@code $calc(...)} over one is
         * passed on with the values put in, instead of being calculated here.
         */
        default boolean passesNames() {
            return false;
        }

        /** Whether the text is a template that is filled again later, so {@code $$} has to stay {@code $$}. */
        default boolean keepsEscapes() {
            return false;
        }
    }

    /** The formula layer, as {@code $calc(...)} calls it. */
    public interface Formula {
        /** The number {@code expression} gives; named values are already numbers in it. */
        double evaluate(String expression);
    }

    /** A template that cannot be filled, and where in its text the reason is. */
    public static final class TemplateException extends InputException {
        private static final long serialVersionUID = 1L;
        private final int position;
        private String unknownName;

        TemplateException(int position, String key, String english, Object... args) {
            super(key, english, args);
            this.position = position;
        }

        public int position() {
            return position;
        }

        /** The name nothing defines, or null when the refusal is about something else. */
        public String unknownName() {
            return unknownName;
        }
    }

    /** The outer scope inside {@code $calc(...)}: every value is a number, in brackets so that {@code $r**2} of -3 is 9. */
    private static final class Numbers implements Scope {
        private final Scope outer;
        private final boolean passNames;

        Numbers(Scope outer, boolean passNames) {
            this.outer = outer;
            this.passNames = passNames;
        }

        @Override
        public String value(String name) {
            return number(name, outer.value(name));
        }

        @Override
        public String part(String name, String part) {
            return number(name + "." + part, outer.part(name, part));
        }

        @Override
        public Collection<String> parts(String name) {
            return outer.parts(name);
        }

        @Override
        public List<String> items(String name) {
            return outer.items(name);
        }

        @Override
        public Collection<String> names() {
            return outer.names();
        }

        private String number(String name, String value) {
            if (value == null) return null;
            if (passNames && value.indexOf('$') >= 0) return "(" + value + ")";
            double number = NUMBER.matcher(value.trim()).matches() ? Double.parseDouble(value.trim()) : Double.NaN;
            if (Double.isNaN(number) || Double.isInfinite(number)) {
                throw new InputException("msg.parse.template.not_number",
                    "$" + name + " is not a number: " + value, "name", name, "value", value);
            }
            return "(" + BigDecimal.valueOf(number).toPlainString() + ")";
        }
    }

    /**
     * What an outer template knows inside the quoted template of a function: the names declared there stay names for the
     * function to fill, and the outer values go in written so that it reads them back as they are.
     */
    private static final class Outer implements Scope {
        private final Scope outer;
        private final Set<String> declared;

        Outer(Scope outer, Set<String> declared) {
            this.outer = outer;
            this.declared = declared;
        }

        @Override
        public String value(String name) {
            return declared.contains(name) ? "$(" + name + ")" : quoted(outer.value(name));
        }

        @Override
        public String part(String name, String part) {
            return declared.contains(name) ? null : quoted(outer.part(name, part));
        }

        @Override
        public Collection<String> parts(String name) {
            return outer.parts(name);
        }

        @Override
        public List<String> items(String name) {
            List<String> items = declared.contains(name) ? null : outer.items(name);
            if (items == null) return null;
            List<String> written = new ArrayList<>();
            for (String item : items) written.add(quoted(item));
            return written;
        }

        private String quoted(String value) {
            if (value == null) return null;
            // a name the outer scope passes on is filled by the next template around this one
            String kept = outer.passesNames() ? value : value.replace("$", "$$");
            return kept.replace("'", "''");
        }

        @Override
        public Collection<String> names() {
            Set<String> all = new LinkedHashSet<>(outer.names());
            all.addAll(declared);
            return all;
        }

        @Override
        public boolean optionalPlaces() {
            return outer.optionalPlaces();
        }

        @Override
        public String rest() {
            return quoted(outer.rest());
        }

        @Override
        public boolean passesNames() {
            return true;
        }

        @Override
        public boolean keepsEscapes() {
            return true;
        }
    }

    /** {@code text} with every place filled from {@code scope}. */
    public static String fill(String text, Scope scope, Formula formula) {
        if (text.indexOf('$') < 0) return text;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            int literalEnd = QuotedLiteral.end(text, i);
            if (literalEnd > i) {
                boolean own = QuotedLiteral.isTemplate(text, i);
                // the rest of the call too: its other texts, ranges and condition use the names it declares
                int end = own ? QuotedLiteral.callEnd(text, literalEnd) : literalEnd;
                String kept = text.substring(i, end);
                out.append(own ? fill(kept, new Outer(scope, QuotedLiteral.declaredAfter(text, literalEnd)), formula) : kept);
                i = end;
            } else if (c != '$') {
                out.append(c);
                i++;
            } else {
                int before = out.length();
                i = fillPlace(text, i, scope, formula, out);
                // a formula reads -3**2 as -(3**2): the value is one number, so it is (-3)**2
                if (out.length() > before && out.charAt(before) == '-' && RAISED.matcher(text).region(i, text.length()).lookingAt()
                        && NUMBER.matcher(out.substring(before)).matches()) {
                    out.insert(before, '(').append(')');
                }
                // a place that gives nothing takes the space before it along
                if (out.length() == before && before > 0 && out.charAt(before - 1) == ' '
                        && (i == text.length() || text.charAt(i) == ' ')) {
                    out.setLength(before - 1);
                }
            }
            if (out.length() > MAX_LENGTH) {
                throw new TemplateException(i, "msg.parse.template.too_long",
                    "The filled text is longer than " + MAX_LENGTH + " characters", "max", MAX_LENGTH);
            }
        }
        return out.toString();
    }

    /** Fills the place whose {@code $} is at {@code at}; returns where the text goes on. */
    private static int fillPlace(String text, int at, Scope scope, Formula formula, StringBuilder out) {
        int i = at + 1;
        char next = charAt(text, i);
        if (next == '$') {
            out.append(scope.keepsEscapes() ? "$$" : "$");
            return i + 1;
        }
        if (next == '(') {
            int close = closing(text, i);
            if (close < 0) throw unclosed(at, "$(");
            String name = text.substring(i + 1, close).trim();
            if (nameEnd(name, 0) != name.length() || name.isEmpty()) {
                String calculation = asCalculation(name, scope, formula);
                throw calculation != null ? writeAs(at, calculation) : strayDollar(at);
            }
            out.append(valueOf(name, at, scope));
            return close + 1;
        }
        if (text.startsWith("...", i)) {
            String rest = scope.rest();
            if (rest == null) throw strayDollar(at);
            out.append(rest);
            return i + 3;
        }
        int end = nameEnd(text, i);
        if (end == i) throw strayDollar(at);
        String name = text.substring(i, end);
        if (name.equals("calc") && charAt(text, end) == '(') {
            if (scope instanceof Numbers) {
                throw new TemplateException(at, "msg.parse.template.calc_inside",
                    "Inside $calc(...) brackets are enough: write (...) without $calc");
            }
            int close = closing(text, end);
            if (close < 0) throw unclosed(at, "$calc(");
            String passed = scope.passesNames() ? passed(text.substring(end + 1, close), scope) : null;
            if (passed != null) {
                out.append("$calc(").append(passed).append(')');
                return close + 1;
            }
            out.append(calculate(text.substring(end + 1, close), at, scope, formula));
            return close + 1;
        }
        if (charAt(text, end) == '?') {
            if (!scope.optionalPlaces()) {
                throw new TemplateException(at, "msg.parse.template.optional_not_here",
                    "$" + name + "? is an optional place of an alias or a plan; one item of a list at random is pick($" + name + ")",
                    "name", name);
            }
            String value = scope.value(name);
            if (value != null) out.append(name).append('=').append(value);
            return end + 1;
        }
        int itemEnd = itemEnd(text, end);
        if (itemEnd > end) {
            String item = item(name, text, end + 1, itemEnd, at, scope instanceof Numbers ? ((Numbers) scope).outer : scope, formula);
            out.append(scope instanceof Numbers ? ((Numbers) scope).number(text.substring(at + 1, itemEnd + 1), item) : item);
            return itemEnd + 1;
        }
        int partEnd = charAt(text, end) == '.' ? partEnd(text, end + 1) : end + 1;
        if (partEnd > end + 1) {
            String part = text.substring(end + 1, partEnd);
            // only the part has to be a number: the whole may be a list
            Scope whole = scope instanceof Numbers ? ((Numbers) scope).outer : scope;
            valueOf(name, at, whole);
            if (isDeclared(whole, name)) {
                out.append('$').append(name).append('.').append(part);   // for the function around the text to fill
                return partEnd;
            }
            List<String> items = part.equals(LENGTH) ? whole.items(name) : null;
            String value = items == null ? scope.part(name, part) : scope instanceof Numbers ? "(" + items.size() + ")" : String.valueOf(items.size());
            if (value == null) {
                List<String> parts = new ArrayList<>(whole.parts(name));
                if (whole.items(name) != null) parts.add(LENGTH);
                String there = parts.isEmpty() ? "-" : "." + String.join(", .", parts);
                throw new TemplateException(at, "msg.parse.template.no_part",
                    "$" + name + " has no part ." + part + ", only " + there + " (text right after a value: $(" + name + ")." + part + ")",
                    "name", name, "part", part, "parts", there);
            }
            out.append(value);
            return partEnd;
        }
        out.append(valueOf(name, at, scope));
        return end;
    }

    /**
     * The item of a list that {@code $name[...]} is, counted from 0, its number at {@code from} to {@code to}. Of a name
     * that the function around the text declares, the place itself, for that function to fill.
     */
    private static String item(String name, String text, int from, int to, int at, Scope scope, Formula formula) {
        valueOf(name, at, scope);
        String written = text.substring(from, to);
        boolean variable = soleName(written) != null;
        if (!variable && !INDEX.matcher(written).matches()) {
            throw new TemplateException(at, "msg.parse.template.not_an_index",
                "$" + name + "[" + written + "]: brackets take the number of one item, from 0, or a variable: $" + name + "[0], $" + name
                    + "[$i]", "name", name, "written", written);
        }
        StringBuilder filled = new StringBuilder();
        if (variable) fillPlace(text, from, scope, formula, filled);
        String index = variable ? filled.toString().trim() : written;
        if (isDeclared(scope, name)) return "$" + name + "[" + index + "]";
        if (!INDEX.matcher(index).matches()) {
            throw new TemplateException(at, "msg.parse.template.item_not_whole",
                "$" + name + "[" + written + "]: " + index + " is not a whole number from 0", "name", name, "written", written,
                "value", index);
        }
        List<String> items = scope.items(name);
        if (items == null) {
            throw new TemplateException(at, "msg.parse.template.no_items",
                "$" + name + " has no items here (text right after a value: $(" + name + ")[" + written + "])",
                "name", name, "written", written);
        }
        int n = Integer.parseInt(index);
        if (n >= items.size()) {
            throw new TemplateException(at, "msg.parse.template.no_item",
                "$" + name + "[" + n + "]: the list has " + items.size() + " items, counted from 0", "name", name, "index", n,
                "count", items.size());
        }
        return items.get(n);
    }

    private static boolean isDeclared(Scope scope, String name) {
        return scope instanceof Outer && ((Outer) scope).declared.contains(name);
    }

    /**
     * Where the item number in brackets at {@code open} closes, or -1: brackets with a {@code =} or nothing in them are a
     * block state ({@code $wall[facing=north]}), and text goes on as it is.
     */
    private static int itemEnd(String text, int open) {
        if (charAt(text, open) != '[') return -1;
        int close = text.indexOf(']', open);
        return close > open + 1 && text.substring(open, close).indexOf('=') < 0 ? close : -1;
    }

    /** The calculation with its values put in, when one of them is a name for a later filling; null when none is. */
    private static String passed(String expression, Scope scope) {
        try {
            String filled = fill(expression, new Numbers(scope, true), null);
            return filled.indexOf('$') >= 0 ? filled : null;
        } catch (InputException refused) {
            return null;   // calculating it says what is wrong
        }
    }

    private static String valueOf(String name, int at, Scope scope) {
        String value = scope.value(name);
        if (value == null) throw unknown(name, at, scope);
        return value;
    }

    /** The refusal of a name nothing defines, with the close name it may have been meant to be. */
    private static TemplateException unknown(String name, int at, Scope scope) {
        String near = ClosestName.of(name, scope.names());
        TemplateException refusal;
        if (near == null) {
            refusal = new TemplateException(at, "msg.parse.template.unknown_name",
                "No value is named $" + name + " ($$ is a plain $)", "name", name);
        } else {
            refusal = new TemplateException(at, "msg.parse.template.unknown_name_near",
                "No value is named $" + name + ": did you mean $" + near + "? ($$ is a plain $)", "name", name, "near", near);
        }
        refusal.unknownName = name;
        return refusal;
    }

    private static TemplateException writeAs(int at, String fixed) {
        return new TemplateException(at, "msg.parse.template.write_as", "Write it " + fixed, "fixed", fixed);
    }

    private static TemplateException strayDollar(int at) {
        return new TemplateException(at, "msg.parse.template.stray_dollar",
            "A $ is followed by a name; write $$ for a plain $");
    }

    private static TemplateException unclosed(int at, String open) {
        return new TemplateException(at, "msg.parse.template.unclosed", open + "...) is not closed", "open", open);
    }

    private static String calculate(String expression, int at, Scope scope, Formula formula) {
        try {
            return calculate(expression, scope, formula);
        } catch (RuntimeException e) {
            String fixed = asCalculation(expression, scope, formula);
            if (fixed != null) throw writeAs(at, fixed);
            TemplateException failure = new TemplateException(at, "msg.parse.template.calc",
                "$calc(" + expression + "): " + e.getMessage(), "expression", expression, "error", e);
            failure.initCause(e);
            throw failure;
        }
    }

    private static String calculate(String expression, Scope scope, Formula formula) {
        if (formula == null) throw new IllegalStateException("No formula layer is registered");
        double result = formula.evaluate(fill(expression, new Numbers(scope, false), null));
        if (Double.isNaN(result) || Double.isInfinite(result)) {
            throw new InputException("msg.parse.template.not_finite", "The result is not a finite number");
        }
        return number(result);
    }

    // ---- number places: only numbers can stand there, so a calculation needs no $calc( ) ----

    /** Whether {@code text}, or a number of it ({@code x,y,z}, {@code 1..3}), is written as a calculation. */
    public static boolean hasCalculation(String text) {
        for (String part : numberParts(text)) if (isCalculation(part)) return true;
        return false;
    }

    /**
     * {@code text} of a number place filled: each of its numbers ({@code 100+$r,64,0}, {@code 1..$f+2}) calculated, the
     * separators and a coordinate's {@code ~} or {@code ^} kept.
     *
     * @throws RuntimeException when a calculation in it gives no number
     */
    public static String numbers(String text, Scope scope, Formula formula) {
        StringBuilder out = new StringBuilder();
        for (String part : numberParts(text)) {
            if (!isCalculation(part)) {
                out.append(fill(part, scope, formula));
                continue;
            }
            int from = isRelative(part) ? 1 : 0;
            out.append(part, 0, from).append(calculate(part.substring(from).replace("$calc(", "("), scope, formula));
        }
        return out.toString();
    }

    /** {@code text} with every calculation in it written as {@code number}. */
    public static String withoutCalculations(String text, String number) {
        StringBuilder out = new StringBuilder();
        for (String part : numberParts(text)) {
            out.append(isCalculation(part) ? (isRelative(part) ? part.substring(0, 1) : "") + number : part.indexOf('$') >= 0 ? number : part);
        }
        return out.toString();
    }

    private static boolean isRelative(String part) {
        return part.startsWith("~") || part.startsWith("^");
    }

    private static boolean isCalculation(String part) {
        String p = part.trim();
        if (p.length() < 2 || soleName(p) != null || NUMBER.matcher(p).matches()) return false;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (c == '+' || c == '*' || c == '/' || c == '%' || c == '(' || c == '-') {
                if (i > (isRelative(p) ? 1 : 0) || c == '(' || c == '-' && p.startsWith("$", i + 1)) return true;
            }
        }
        return false;
    }

    /** {@code text} cut at each {@code ,} {@code ;} and {@code ..} outside brackets; these are parts of their own. */
    private static List<String> numberParts(String text) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(' || c == '[') depth++;
            else if (c == ')' || c == ']') depth--;
            boolean dots = c == '.' && charAt(text, i + 1) == '.';
            if (depth > 0 || !dots && c != ',' && c != ';') continue;
            int end = i + (dots ? 2 : 1);
            if (i > start) parts.add(text.substring(start, i));
            parts.add(text.substring(i, end));
            start = end;
            i = end - 1;
        }
        if (start < text.length()) parts.add(text.substring(start));
        return parts;
    }

    /**
     * How a calculation written without its notation is written: {@code r*2} is {@code $calc($r*2)}. Null when it is no
     * calculation over the names of {@code scope}, so what this returns can always be filled.
     */
    public static String asCalculation(String expression, Scope scope, Formula formula) {
        StringBuilder fixed = new StringBuilder();
        int i = 0;
        while (i < expression.length()) {
            boolean place = expression.charAt(i) == '$';
            int end = place ? placeEnd(expression, i) : nameEnd(expression, i);
            if (end == i) {
                fixed.append(expression.charAt(i++));
                continue;
            }
            String word = expression.substring(i, end);
            String name = word.toLowerCase(Locale.ROOT);
            boolean named = !place && charAt(expression, end) != '(' && scope.value(name) != null;
            fixed.append(named ? "$" + name : word);
            i = end;
        }
        try {
            calculate(fixed.toString(), scope, formula);
            return "$calc(" + fixed + ")";
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The end of the {@code $name}, {@code $name.part}, {@code $name[0]} or {@code $(name)} at {@code at}. */
    private static int placeEnd(String text, int at) {
        int end = charAt(text, at + 1) == '(' ? closing(text, at + 1) + 1 : nameEnd(text, at + 1);
        if (charAt(text, at + 1) != '(' && itemEnd(text, end) > end) return itemEnd(text, end) + 1;
        return Math.max(charAt(text, end) == '.' ? partEnd(text, end + 1) : end, at + 1);
    }

    /** A number as a template writes it: a whole one without a point ({@code 3.0} would be a double tag in SNBT), others short. */
    public static String number(double value) {
        if (value == Math.rint(value)) return new BigDecimal(value).toBigInteger().toString();
        // ten digits: 0.1 + 0.2 is 0.3
        BigDecimal shortened = new BigDecimal(value).round(new MathContext(10));
        return shortened.signum() == 0 ? "0" : shortened.stripTrailingZeros().toPlainString();
    }

    /** {@code text} written so that filling it gives {@code text} back. */
    public static String escape(String text) {
        if (text.indexOf('$') < 0) return text;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            int end = Math.max(QuotedLiteral.end(text, i), i + 1);
            if (end > i + 1 && QuotedLiteral.isTemplate(text, i)) end = QuotedLiteral.callEnd(text, end);
            if (text.charAt(i) == '$') out.append('$');
            out.append(text, i, end);
            i = end;
        }
        return out.toString();
    }

    /**
     * {@link #combinations(Map, String, Scope, Formula)} of what is written: {@code name=range} texts and at most one
     * {@code where=formula}, wherever it stands among them.
     */
    public static List<Scope> combinations(List<String> declared, Scope scope, Formula formula) {
        Map<String, String> ranges = new LinkedHashMap<>();
        String where = null;
        for (String each : declared) {
            int eq = each.indexOf('=');
            String name = eq < 0 ? "" : each.substring(0, eq).trim();
            String value = each.substring(eq + 1).trim();
            if (name.isEmpty() || value.isEmpty()) {
                throw new InputException("msg.parse.template.bad_declaration",
                    "Not name=first..last: " + each.trim(), "text", each.trim());
            }
            boolean condition = name.equals("where");
            if (condition ? where != null : ranges.containsKey(name)) {
                throw new InputException("msg.parse.template.taken_name",
                    "The name " + name + " already has a meaning", "name", name);
            }
            if (condition) where = value;
            else ranges.put(name, value);
        }
        if (ranges.isEmpty()) {
            throw new InputException("msg.parse.template.bad_declaration",
                "Not name=first..last: " + String.join(",", declared), "text", String.join(",", declared));
        }
        return combinations(ranges, where, scope, formula);
    }

    /**
     * One scope for each whole number of each range ({@code 1..20}, both ends included, in order), in which the range's
     * name is that number, for each line of a list ({@code list(names)}, {@code list(names,3..5)}), or for each item of a
     * value ({@code $wall}: always its items as they are, also when one reads like a range). With several ranges every combination is given, the last one changing fastest; a range may
     * use the names before it ({@code r=1..$f}). The names must be free to declare ({@link #requireFree}).
     *
     * @param where a formula over the names that keeps a combination when it is not 0, or null to keep all
     */
    public static List<Scope> combinations(Map<String, String> ranges, String where, Scope scope, Formula formula) {
        List<Scope> scopes = Collections.singletonList(scope);
        for (Map.Entry<String, String> r : ranges.entrySet()) {
            requireFree(r.getKey());
            boolean fixed = r.getValue().indexOf('$') < 0;
            Matcher list = LIST.matcher(r.getValue().trim());
            List<String> lines = list.matches() ? lists.lines(list.group(1).trim()) : null;
            String listed = soleName(r.getValue().trim());
            List<Scope> deeper = new ArrayList<>();
            for (Scope outer : scopes) {
                List<String> items = listed == null ? null : itemsOf(listed, outer);
                int[] ends = items != null ? new int[]{0, items.size() - 1} : lines == null ? ends(r.getValue(), outer, formula, !fixed) : lineEnds(list.group(2), lines.size(), outer, formula);
                if (deeper.size() + (long) ends[1] - ends[0] + 1 > MAX_EXPANSIONS) {
                    String shown = ranges.size() == 1 ? r.getValue() : shown(ranges);
                    throw new InputException("msg.parse.template.range_too_long",
                        "The range " + shown + " gives more than " + MAX_EXPANSIONS + " texts", "range", shown, "max", MAX_EXPANSIONS);
                }
                for (int i = ends[0]; i <= ends[1]; i++) deeper.add(inside(outer, r.getKey(), items != null ? items.get(i)
                    : lines == null ? String.valueOf(i) : lines.get(i)));
            }
            scopes = deeper;
        }
        List<Scope> kept = new ArrayList<>();
        for (Scope each : scopes) {
            if (where == null || holds(where, each, formula)) kept.add(each);
        }
        if (kept.isEmpty()) {
            String shown = shown(ranges) + (where == null ? "" : ",where=" + where);
            throw new InputException("msg.parse.template.nothing_left", "Nothing is left of " + shown, "ranges", shown);
        }
        return kept;
    }

    private static List<String> itemsOf(String name, Scope scope) {
        valueOf(name, 0, scope);
        List<String> items = scope.items(name);
        if (items != null) return items;
        throw new InputException("msg.parse.template.no_items", "$" + name + " has no items here", "name", name, "written", "0");
    }

    private static boolean holds(String where, Scope scope, Formula formula) {
        try {
            return !calculate(where, scope, formula).equals("0");
        } catch (RuntimeException e) {
            String fixed = asCalculation(where, scope, formula);
            if (fixed != null) throw writeAs(0, "where=" + fixed.substring("$calc(".length(), fixed.length() - 1));
            if (e instanceof TemplateException) throw e;
            TemplateException failure = new TemplateException(0, "msg.parse.template.where",
                "where=" + where + ": " + e.getMessage(), "condition", where, "error", e);
            failure.initCause(e);
            throw failure;
        }
    }

    /** Which lines, counted from 0, {@code written} asks for, those past the last left out: a range, one number, or all when it is null. */
    private static int[] lineEnds(String written, int count, Scope scope, Formula formula) {
        if (written == null) return new int[]{0, count - 1};
        int[] ends = ends(written.contains("..") ? written : written + ".." + written, scope, formula, written.indexOf('$') >= 0);
        if (ends[0] < 0) {
            throw new InputException("msg.parse.template.first_line", "Lines count from 0, not " + ends[0], "line", ends[0]);
        }
        return new int[]{ends[0], Math.min(ends[1], count - 1)};
    }

    /** The first and the last number of {@code 1..20}; {@code mayBeEmpty} allows a last below the first. */
    private static int[] ends(String written, Scope scope, Formula formula, boolean mayBeEmpty) {
        String range;
        try {
            range = numbers(written.trim(), scope, formula);
        } catch (RuntimeException e) {
            if (written.indexOf('$') >= 0) throw e;
            range = written;
        }
        int dots = range.indexOf("..");
        String first = dots < 0 ? "" : range.substring(0, dots).trim();
        String last = dots < 0 ? "" : range.substring(dots + 2).trim();
        if (!WHOLE.matcher(first).matches() || !WHOLE.matcher(last).matches()) {
            throw new InputException("msg.parse.template.bad_range", "Not a range like 1..20: " + range, "range", range);
        }
        int from = Integer.parseInt(first);
        int to = Integer.parseInt(last);
        if (to < from) {
            if (mayBeEmpty) return new int[]{from, from - 1};
            throw new InputException("msg.parse.template.reversed_range",
                "A range goes up, lowest first: " + to + ".." + from, "range", to + ".." + from);
        }
        return new int[]{from, to};
    }

    private static String shown(Map<String, String> ranges) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> r : ranges.entrySet()) {
            if (out.length() > 0) out.append(',');
            out.append(r.getKey()).append('=').append(r.getValue());
        }
        return out.toString();
    }

    /** {@code outer} with one more name, which hides an outer one of the same name. */
    public static Scope inside(Scope outer, String name, String value) {
        return new Scope() {
            @Override
            public String value(String asked) {
                return asked.equals(name) ? value : outer.value(asked);
            }

            @Override
            public String part(String asked, String part) {
                return asked.equals(name) ? null : outer.part(asked, part);
            }

            @Override
            public Collection<String> parts(String asked) {
                return asked.equals(name) ? Collections.<String>emptyList() : outer.parts(asked);
            }

            /** A line of a list may hold several values: {@code Kim,101}. */
            @Override
            public List<String> items(String asked) {
                if (!asked.equals(name)) return outer.items(asked);
                List<String> items = new ArrayList<>();
                if (value.trim().isEmpty()) return items;
                for (String each : value.split(",", -1)) items.add(each.trim());
                return items;
            }

            @Override
            public Collection<String> names() {
                Set<String> all = new LinkedHashSet<>(outer.names());
                all.add(name);
                return all;
            }

            @Override
            public boolean optionalPlaces() {
                return outer.optionalPlaces();
            }

            @Override
            public String rest() {
                return outer.rest();
            }

            @Override
            public boolean passesNames() {
                return outer.passesNames();
            }

            @Override
            public boolean keepsEscapes() {
                return outer.keepsEscapes();
            }
        };
    }

    /** Whether {@code name} has the shape of a name: {@code [a-z_][a-z0-9_]*}. */
    public static boolean isName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    /**
     * Refuses to declare {@code name}: it is no name, or it already means something in every template ({@code calc}, a
     * value of the situation). A name of the formula language is free: {@code $x} has its {@code $} and {@code x} has none.
     */
    public static void requireFree(String name) {
        if (!isName(name)) {
            String small = name == null ? null : name.toLowerCase(Locale.ROOT);
            if (isName(small)) throw writeAs(0, small);
            throw new InputException("msg.parse.template.bad_name",
                "Not a name (small letters, digits and _, no digit first): " + name, "name", String.valueOf(name));
        }
        if (TAKEN.contains(name)) {
            throw new InputException("msg.parse.template.taken_name", "The name " + name + " already has a meaning", "name", name);
        }
    }

    /** The name in a text that is only {@code $name} or {@code $(name)}, else null. */
    public static String soleName(String text) {
        if (text.length() < 2 || text.charAt(0) != '$') return null;
        boolean wrapped = text.charAt(1) == '(' && text.endsWith(")");
        String name = wrapped ? text.substring(2, text.length() - 1).trim() : text.substring(1);
        return isName(name) ? name : null;
    }

    private static char charAt(String text, int i) {
        return i < text.length() ? text.charAt(i) : 0;
    }

    private static boolean isNameChar(char c, boolean first) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_' || (!first && c >= '0' && c <= '9');
    }

    /** Capitals are read as part of a name, so that {@code $myWall} is reported as a whole instead of filling {@code $my}. */
    private static int nameEnd(String text, int from) {
        int i = from;
        while (i < text.length() && isNameChar(text.charAt(i), i == from)) i++;
        return i;
    }

    /** The end of a part: a number or a name. */
    private static int partEnd(String text, int from) {
        int i = from;
        while (i < text.length() && text.charAt(i) >= '0' && text.charAt(i) <= '9') i++;
        return i > from ? i : nameEnd(text, from);
    }

    /** Where the bracket opened at {@code open} closes, or -1. */
    private static int closing(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') depth++;
            else if (c == ')' && --depth == 0) return i;
        }
        return -1;
    }
}
