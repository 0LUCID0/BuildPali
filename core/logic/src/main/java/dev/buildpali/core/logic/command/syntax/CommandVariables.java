package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.pattern.PositionChoices;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where {@code $name} counts in a {@code /bp} line: filled once before the line is read, and shown as valid while typed.
 *
 * <p>A place stands for one word: a value cannot add a word, close a bracket around it or bring an option along. Lines
 * that store a text for later ({@code custom}, a tool's command) keep it as written, and so does an alias call: the
 * command the alias becomes is a line of its own.</p>
 *
 * <p>Where only numbers can stand (a number argument, coordinates, a number option) a calculation is written as it is:
 * {@code $r*2}, {@code at=100+$r,64,0}. The command tree says which places these are ({@link NumberPlaces}).</p>
 *
 * <p>{@code for=(i=1..5)} in a line makes it one line for each number, with {@code $i} that number.</p>
 *
 * <p>Parts: filling a line, once or for each number; the texts kept as written; reading an unfinished line with places in it; completing a name.</p>
 */
public final class CommandVariables {

    /** Commands that keep a text for later, and how many words come before that text. */
    private static final Map<String, Integer> KEEPS = keeps();
    /** Numbers a place is read as while typing: a number argument's bounds take at least one of them. */
    private static final int[] STAND_INS = {1, 2, 4, 8, 16, 32, 64};
    /** Coordinates are one argument of three words. */
    private static final int MAX_WORDS_AT_ONCE = 3;
    /** The word that repeats the line. */
    private static final String REPEAT = "for=";

    /** Set while an unfinished line is read: keyword arguments take a place as it stands. */
    private static final ThreadLocal<Boolean> TYPING = new ThreadLocal<>();

    /** What the word that ends a line can be. */
    public interface NumberPlaces {
        /**
         * For a {@code line} from its {@code bp} on: {@link CommandOptions.Kind#NUMBER} or {@link CommandOptions.Kind#WHOLE} when the word of {@code line} that starts
         * at {@code from} is read as a number (for {@code name=value}, the value); any other kind when it is a text.
         */
        CommandOptions.Kind at(String line, int from);
    }

    private static final Pattern OPTION = Pattern.compile("([a-z][a-z0-9_]*=).*", Pattern.DOTALL);
    /** A calculation without a {@code $}: nothing but numbers and signs, so a text is never taken for one while typing. */
    private static final Pattern ONLY_NUMBERS = Pattern.compile("(?:[a-z][a-z0-9_]*=)?[-+*/%().,~^\\d]*\\d[-+*/%().,~^\\d]*");

    private CommandVariables() {}

    private static Map<String, Integer> keeps() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("custom", 0);
        m.put("ai", 0);
        m.put("help", 0);
        m.put("tool bind command", 0);
        m.put("tool brush command", 1);
        m.put("tool brush scattercommand", 3);
        return Collections.unmodifiableMap(m);
    }

    /**
     * The lines {@code line} stands for, their places filled: one, or with {@code for=(...)} one for each combination of
     * its numbers. A line that is no {@code /bp} command comes back as it is.
     *
     * @param category whether a word is a category of {@code /bp} (any other first word is an alias)
     * @throws InputException when a place has no value, or its value is more than one word
     */
    public static List<String> lines(String line, Predicate<String> category, ValueTemplate.Scope scope, ValueTemplate.Formula formula,
                                     NumberPlaces places) {
        int from = bodyStart(line);
        if (from < 0) return Collections.singletonList(line);
        int kept = keptFrom(line, from, category);
        List<String> words = words(line.substring(from, kept));
        String repeat = null;
        for (String word : words) {
            if (!word.startsWith(REPEAT)) continue;
            if (repeat != null) {
                throw new InputException("msg.option.twice", "Option for is given twice", "word", "for");
            }
            repeat = word;
        }
        if (repeat != null) words.remove(repeat);
        CommandOptions.Kind[] kinds = new CommandOptions.Kind[words.size()];   // the same in every repetition
        if (repeat == null) return Collections.singletonList(filled(line, from, kept, words, scope, formula, places, kinds));
        List<String> out = new ArrayList<>();
        for (ValueTemplate.Scope each : ValueTemplate.combinations(declared(repeat), scope, formula)) {
            out.add(filled(line, from, kept, words, each, formula, places, kinds));
        }
        return out;
    }

    /** What stands in the brackets of {@code for=(...)}. */
    private static List<String> declared(String repeat) {
        String value = repeat.substring(REPEAT.length());
        if (value.length() > 2 && value.startsWith("(") && value.endsWith(")")) {
            return MaskParser.splitTop(value.substring(1, value.length() - 1), ',', false);
        }
        String inside = value.replaceAll("^\\(|\\)$", "");
        String fixed = REPEAT + "(" + (inside.indexOf('=') > 0 ? inside : "i=1..5") + ")";
        throw new InputException("msg.parse.template.write_as", "Write it " + fixed, "fixed", fixed);
    }

    private static String filled(String line, int from, int kept, List<String> words, ValueTemplate.Scope scope,
                                 ValueTemplate.Formula formula, NumberPlaces places, CommandOptions.Kind[] kinds) {
        StringBuilder out = new StringBuilder(line.substring(0, from));
        boolean first = true;
        for (int i = 0; i < words.size(); i++) {
            String word = words.get(i);
            if (!first) out.append(' ');
            first = false;
            Matcher option = OPTION.matcher(word);
            int value = option.matches() ? option.end(1) : 0;
            // pick(...) is drawn by the command itself, at the place and with the seed it then knows
            if (ValueTemplate.hasCalculation(word.substring(value)) && !PositionChoices.isChoice(word.substring(value))) {
                String head = word.substring(0, value);
                String text = word.substring(value);
                if (kinds[i] == null) kinds[i] = kind("bp " + out.substring(from) + head, "bp ".length() + out.length() - from, text, scope, formula, places);
                if (kinds[i] == CommandOptions.Kind.NUMBER || kinds[i] == CommandOptions.Kind.WHOLE) {
                    out.append(head).append(number(text, kinds[i], scope, formula));
                    continue;
                }
            }
            String filled = ValueTemplate.fill(word, scope, formula);
            if (isOneWord(word) && !isOneWord(filled)) {
                throw new InputException("msg.parse.template.several_words",
                    word + " would become more than one word: " + filled, "place", word, "value", filled);
            }
            out.append(filled);
        }
        return out.append(line, kept, line.length()).toString();
    }

    /** What the place after {@code before} takes: asked with the calculated number, then with ones that fit narrow bounds. */
    private static CommandOptions.Kind kind(String before, int from, String text, ValueTemplate.Scope scope,
                                            ValueTemplate.Formula formula, NumberPlaces places) {
        List<String> tries = new ArrayList<>();
        try {
            tries.add(ValueTemplate.numbers(text, scope, formula));
        } catch (RuntimeException noNumber) {
            // told once it is known that a number has to stand here
        }
        for (int number : STAND_INS) tries.add(ValueTemplate.withoutCalculations(text, String.valueOf(number)));
        for (String each : tries) {
            CommandOptions.Kind kind = places.at(before + each, from);
            if (kind == CommandOptions.Kind.NUMBER || kind == CommandOptions.Kind.WHOLE) return kind;
        }
        return CommandOptions.Kind.VALUE;
    }

    private static String number(String text, CommandOptions.Kind kind, ValueTemplate.Scope scope, ValueTemplate.Formula formula) {
        String number;
        try {
            number = ValueTemplate.numbers(text, scope, formula);
        } catch (ValueTemplate.TemplateException told) {
            throw told;
        } catch (RuntimeException e) {
            throw new InputException("msg.parse.template.number_place", text + ": " + e.getMessage(), "text", text, "error", e);
        }
        if (kind == CommandOptions.Kind.WHOLE && number.replace("..", " ").indexOf('.') >= 0) {
            throw new InputException("msg.parse.template.whole_place",
                text + " is " + number + ": only a whole number here", "text", text, "value", number);
        }
        return number;
    }

    /** The {@code /bp} command in {@code line} (what an {@code execute ... run} runs), or null when it has none. */
    public static String command(String line) {
        int from = bodyStart(line);
        return from < 0 ? null : "bp " + line.substring(from);
    }

    /** Whether the words around {@code word} stay as they are when it is put between them. */
    private static boolean isOneWord(String word) {
        return words(word + " x").size() == 2;
    }

    /** The words as arguments read them: brackets hold spaces, and so does a word that starts with a quote. */
    private static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        int start = 0;
        while (true) {
            int bare = quoteEnd(text, start);
            int end = bare + MaskParser.splitTop(text.substring(bare), ' ', false).get(0).length();
            out.add(text.substring(start, end));
            if (end >= text.length()) return out;
            start = end + 1;
        }
    }

    /** The end of the quoted text that starts at {@code at}; {@code at} when none starts there or it is not closed. */
    private static int quoteEnd(String text, int at) {
        char quote = at < text.length() ? text.charAt(at) : 0;
        if (quote != '"' && quote != '\'') return at;
        for (int i = at + 1; i < text.length(); i++) {
            if (text.charAt(i) == '\\') i++;
            else if (text.charAt(i) == quote) return i + 1;
        }
        return at;
    }

    /** Where the words after {@code bp} start, or -1. */
    private static int bodyStart(String line) {
        int at = line.startsWith("/") ? 1 : 0;
        if (line.startsWith("execute ", at)) {
            int run = line.indexOf(" run bp ", at);
            return run < 0 ? -1 : run + " run bp ".length();
        }
        return line.startsWith("bp ", at) ? at + "bp ".length() : -1;
    }

    /** Where the text kept as written starts; the end of the line when there is none. */
    private static int keptFrom(String line, int from, Predicate<String> category) {
        List<String> words = words(line.substring(from));
        if (!category.test(words.get(0))) return from;
        for (Map.Entry<String, Integer> keep : KEEPS.entrySet()) {
            String[] path = keep.getKey().split(" ");
            if (words.size() < path.length || !words.subList(0, path.length).equals(Arrays.asList(path))) continue;
            int at = from;
            int before = Math.min(path.length + keep.getValue(), words.size());
            for (int i = 0; i < before; i++) at += words.get(i).length() + 1;
            return Math.min(at, line.length());
        }
        return line.length();
    }

    // ---- while typing ----

    /**
     * Reads an unfinished line so that places do not stop it: keyword arguments take them ({@link #takesPlace}), and a
     * word no argument takes is read as a number of the same length, so every position in the result fits {@code line}.
     *
     * @param read  the command tree's reading of a line
     * @param reach how far a reading got
     */
    public static <R> R read(String line, Predicate<String> category, Function<String, R> read, ToIntFunction<R> reach) {
        int from = bodyStart(line);
        int kept = from < 0 ? -1 : keptFrom(line, from, category);
        if (kept <= from) return read.apply(line);
        Boolean outer = TYPING.get();
        TYPING.set(Boolean.TRUE);
        try {
            String shown = line;
            R best = read.apply(shown);
            while (reach.applyAsInt(best) < kept) {
                int stopped = reach.applyAsInt(best);
                String next = null;
                R further = null;
                for (int n = 1; n <= MAX_WORDS_AT_ONCE && next == null; n++) {
                    for (int number : STAND_INS) {
                        String tried = withNumbers(shown, from, kept, stopped, n, number);
                        if (tried == null) break;
                        R got = read.apply(tried);
                        if (reach.applyAsInt(got) > stopped) {
                            next = tried;
                            further = got;
                            break;
                        }
                    }
                }
                if (next == null) return best;
                shown = next;
                best = further;
            }
            return best;
        } finally {
            if (outer == null) TYPING.remove();
            else TYPING.set(outer);
        }
    }

    /**
     * Where a {@code for=...} that ends the unfinished {@code line} starts, its space included; -1 without one. No argument
     * of the command takes that word.
     */
    public static int repeatStart(String line, Predicate<String> category) {
        int from = bodyStart(line);
        if (from < 0 || line.indexOf(" " + REPEAT, from) < 0) return -1;
        int kept = keptFrom(line, from, category);
        List<String> words = words(line.substring(from, kept));
        String last = words.get(words.size() - 1);
        return kept == line.length() && last.startsWith(REPEAT) ? line.length() - last.length() - 1 : -1;
    }

    /** {@code line} with the first {@code count} words from {@code at} on that hold a place read as {@code number}; null without them. */
    private static String withNumbers(String line, int from, int kept, int at, int count, int number) {
        StringBuilder out = new StringBuilder(line);
        int start = from;
        int done = 0;
        for (String word : words(line.substring(from, kept))) {
            int end = start + word.length();
            if (end > at && (word.indexOf('$') >= 0 || isCalculation(word))) {
                String digits = digits(number, word.length());
                if (digits == null) return null;
                out.replace(start, end, digits);
                if (++done == count) return out.toString();
            }
            start = end + 1;
        }
        return null;
    }

    private static boolean isCalculation(String word) {
        return ONLY_NUMBERS.matcher(word).matches() && ValueTemplate.hasCalculation(word.substring(word.indexOf('=') + 1));
    }

    private static String digits(int number, int length) {
        StringBuilder out = new StringBuilder(String.valueOf(number));
        if (out.length() > length) return null;
        while (out.length() < length) out.insert(0, '0');
        return out.toString();
    }

    /** The length of the place a keyword argument may take at the start of {@code rest}, or 0: only while a line is typed. */
    public static int takesPlace(String rest) {
        return TYPING.get() != null && rest.startsWith("$") ? words(rest).get(0).length() : 0;
    }

    // ---- completing a name ----

    /** A place being typed: its {@code $}, what is written so far, and what it is in. */
    public static final class Typed {
        /** Where the {@code $} is. */
        public final int start;
        private final String name;
        private final boolean brackets;
        private final boolean calculation;
        /** The digits of an item number typed so far ({@code $wall[1}), or null while the name is typed. */
        private final String item;

        private Typed(int start, String name, boolean brackets, boolean calculation, String item) {
            this.start = start;
            this.name = name;
            this.brackets = brackets;
            this.calculation = calculation;
            this.item = item;
        }

        /**
         * What can be written here: the names that start as typed, and {@code $calc(}; after {@code $wall[} its items.
         *
         * @param numbersOnly whether only a number fits; inside {@code $calc(...)} that is always so
         */
        public List<String> choices(ValueTemplate.Scope scope, boolean numbersOnly) {
            List<String> out = new ArrayList<>();
            if (item != null) {
                List<String> items = scope.value(name) == null ? null : scope.items(name);
                for (int i = 0; items != null && i < items.size(); i++) {
                    if (!String.valueOf(i).startsWith(item) || (numbersOnly || calculation) && !isNumber(items.get(i))) continue;
                    out.add("$" + name + "[" + i + "]");
                }
                return out;
            }
            for (String candidate : scope.names()) {
                if (!candidate.startsWith(name)) continue;
                if ((numbersOnly || calculation) && !isNumber(scope.value(candidate))) continue;
                out.add(brackets ? "$(" + candidate + ")" : "$" + candidate);
            }
            if (!brackets && !calculation && "calc".startsWith(name)) out.add("$calc(");
            return out;
        }

        private static boolean isNumber(String value) {
            return value != null && value.trim().matches("[-+]?(\\d+\\.?\\d*|\\.\\d+)");
        }
    }

    /** The place {@code line} (the text up to the cursor) ends in, or null when it ends in none. */
    public static Typed typed(String line, Predicate<String> category) {
        int from = bodyStart(line);
        if (from < 0) return null;
        int nameEnd = line.length();
        while (nameEnd > from && Character.isDigit(line.charAt(nameEnd - 1))) nameEnd--;
        boolean item = nameEnd > from && line.charAt(nameEnd - 1) == '[';
        nameEnd = item ? nameEnd - 1 : line.length();
        int nameStart = nameEnd;
        while (nameStart > from && isNameChar(line.charAt(nameStart - 1))) nameStart--;
        boolean brackets = !item && nameStart > from && line.charAt(nameStart - 1) == '(';
        int dollar = nameStart - (brackets ? 2 : 1);
        if (dollar < from || line.charAt(dollar) != '$' || dollar >= keptFrom(line, from, category)) return null;
        int run = dollar;
        while (run > from && line.charAt(run - 1) == '$') run--;
        if ((dollar - run) % 2 != 0) return null;   // $$ is a plain $
        if (item && nameStart == nameEnd) return null;
        return new Typed(dollar, line.substring(nameStart, nameEnd), brackets, insideCalculation(line, dollar),
            item ? line.substring(nameEnd + 1) : null);
    }

    /** Whether only a number can stand in the word {@code line} ends with. */
    public static <R> boolean needsNumber(String line, Function<String, R> read, ToIntFunction<R> reach) {
        int from = bodyStart(line);
        if (from < 0) return false;
        List<String> words = words(line.substring(from));
        String before = line.substring(0, line.length() - words.get(words.size() - 1).length());
        if (reach.applyAsInt(read.apply(before + "a")) > before.length()) return false;
        for (int number : STAND_INS) {
            if (reach.applyAsInt(read.apply(before + number)) > before.length()) return true;
        }
        return false;
    }

    private static boolean insideCalculation(String line, int at) {
        int open = line.lastIndexOf("$calc(", at - 1);
        if (open < 0) return false;
        int depth = 0;
        for (int i = open; i < at; i++) {
            if (line.charAt(i) == '(') depth++;
            else if (line.charAt(i) == ')' && --depth == 0) return false;
        }
        return true;
    }

    private static boolean isNameChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
    }
}
