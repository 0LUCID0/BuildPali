package dev.buildpali.core.logic.command.syntax;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reads the options at the end of any /bp command in one way: {@code name=value} words, and one-letter flags that the
 * {@link FlagDictionary} expands to them, in any order or bundle ({@code -eb} = {@code -b -e}).
 *
 * <p>A command declares its option names and kinds; anything else is refused with the word at fault.
 */
public final class CommandOptions {

    /**
     * What an option takes: true or false; a text; a number; whole numbers, one or several ({@code x,y,z},
     * {@code x,y,z..x,y,z}). A number may be written as a calculation, {@link CommandVariables} puts the result in.
     */
    public enum Kind { BOOLEAN, VALUE, NUMBER, WHOLE }

    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern FLAGS = Pattern.compile("-[a-z]+");

    private final Map<String, String> values;

    private CommandOptions(Map<String, String> values) {
        this.values = values;
    }

    /** No options given. */
    public static CommandOptions none() {
        return new CommandOptions(Collections.<String, String>emptyMap());
    }

    /**
     * Reads {@code text} against the options {@code declared} by a command.
     *
     * @param owner whose own flags apply (player UUID), or null for built-in flags only
     * @throws OptionException naming the word, letter or name that is wrong
     */
    public static CommandOptions parse(String text, Map<String, Kind> declared, FlagDictionary flags, String owner)
            throws OptionException {
        Map<String, String> got = new LinkedHashMap<>();
        if (text == null || text.trim().isEmpty()) return new CommandOptions(got);
        for (String word : splitWords(text)) {
            if (FLAGS.matcher(word).matches()) {
                for (int i = 1; i < word.length(); i++) {
                    char letter = word.charAt(i);
                    String expansion = flags == null ? null : flags.expansion(owner, letter);
                    if (expansion == null) throw new OptionException("unknown_flag", "-" + letter);
                    for (String[] pair : pairs(expansion)) put(got, declared, pair, "-" + letter);
                }
            } else {
                for (String[] pair : pairs(word)) put(got, declared, pair, null);
            }
        }
        Map<String, String> ordered = new LinkedHashMap<>();
        for (String name : declared.keySet()) if (got.containsKey(name)) ordered.put(name, got.get(name));
        return new CommandOptions(ordered);
    }

    /** Splits {@code text} into name=value pairs; every word must be one. */
    static List<String[]> pairs(String text) throws OptionException {
        List<String[]> out = new ArrayList<>();
        if (text == null) return out;
        for (String word : splitWords(text)) {
            if (word.isEmpty()) continue;
            int eq = word.indexOf('=');
            if (eq <= 0 || eq == word.length() - 1 || !NAME.matcher(word.substring(0, eq)).matches()) {
                throw new OptionException("not_an_option", word);
            }
            out.add(new String[]{word.substring(0, eq), word.substring(eq + 1)});
        }
        return out;
    }

    /** Splits {@code text} on whitespace outside {@code ( )} and {@code [ ]}, so {@code mask=touching(stone, 1..3)} stays one word. */
    static List<String> splitWords(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        int depth = 0;
        int start = -1;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '(' || ch == '[') {
                if (start < 0) start = i;
                depth++;
            } else if (ch == ')' || ch == ']') {
                if (start < 0) start = i;
                if (depth > 0) depth--;
            } else if (Character.isWhitespace(ch) && depth == 0) {
                if (start >= 0) {
                    out.add(text.substring(start, i));
                    start = -1;
                }
            } else if (start < 0) {
                start = i;
            }
        }
        if (start >= 0) out.add(text.substring(start));
        return out;
    }

    /**
     * Index in {@code text} where the final word begins, keeping spaces inside balanced {@code ( )} or {@code [ ]}
     * part of the current token; returns {@code text.length()} when {@code text} ends with top-level whitespace.
     */
    public static int lastWordStart(String text) {
        if (text == null || text.isEmpty()) return 0;
        int depth = 0;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '(' || ch == '[') {
                depth++;
            } else if ((ch == ')' || ch == ']') && depth > 0) {
                depth--;
            } else if (Character.isWhitespace(ch) && depth == 0) {
                start = i + 1;
            }
        }
        return start;
    }

    /**
     * Option names already specified in {@code text} (including via expanded flags), ignoring incomplete or unknown
     * tokens so completion can filter out duplicates mid-typing without throwing.
     */
    public static Set<String> specifiedNames(String text, FlagDictionary flags, String owner) {
        Set<String> names = new LinkedHashSet<>();
        if (text == null || text.trim().isEmpty()) return names;
        for (String word : splitWords(text)) {
            if (FLAGS.matcher(word).matches()) {
                for (int i = 1; i < word.length(); i++) {
                    String expansion = flags == null ? null : flags.expansion(owner, word.charAt(i));
                    if (expansion == null) continue;
                    for (String part : splitWords(expansion)) addOptionName(names, part);
                }
            } else {
                addOptionName(names, word);
            }
        }
        return names;
    }

    private static void addOptionName(Set<String> names, String token) {
        int eq = token.indexOf('=');
        if (eq > 0 && eq < token.length() - 1) {
            String name = token.substring(0, eq);
            if (NAME.matcher(name).matches()) names.add(name);
        }
    }

    private static void put(Map<String, String> got, Map<String, Kind> declared, String[] pair, String fromFlag)
            throws OptionException {
        String name = pair[0];
        String value = pair[1];
        Kind kind = declared.get(name);
        if (kind == null) throw new OptionException("unknown_name", fromFlag == null ? name : fromFlag + " (" + name + ")");
        if (kind == Kind.BOOLEAN) {
            value = value.toLowerCase(java.util.Locale.ROOT);
            if (!value.equals("true") && !value.equals("false")) throw new OptionException("not_boolean", name + "=" + pair[1]);
        }
        String before = got.get(name);
        if (before != null && !before.equals(value)) throw new OptionException("twice", name);
        got.put(name, value);
    }

    /** True when a BOOLEAN option is on. */
    public boolean flag(String name) {
        return "true".equals(values.get(name));
    }

    /** A VALUE option, or {@code fallback} when not given. */
    public String value(String name, String fallback) {
        String v = values.get(name);
        return v == null ? fallback : v;
    }

    /** Resolves each supplied value in its own field, keeping the option names and their declaration order. */
    public CommandOptions mapValues(java.util.function.BiFunction<String, String, String> resolve) {
        Map<String, String> resolved = new LinkedHashMap<>(values);
        resolved.replaceAll(resolve);
        return new CommandOptions(resolved);
    }

    /** Whether the option was given at all. */
    public boolean has(String name) {
        return values.containsKey(name);
    }

    /** The given options in declaration order. */
    public Map<String, String> values() {
        return Collections.unmodifiableMap(values);
    }

    /** The options as their full form ("hollow=true algo=prim"), what GUI and the command log show. */
    public String canonical() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }
}
