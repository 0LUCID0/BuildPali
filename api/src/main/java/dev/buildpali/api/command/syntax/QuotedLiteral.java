package dev.buildpali.api.command.syntax;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides where the quoted text of a function such as {@code regex('...')} or {@code nbt(chest,'...')} ends, so that every reader of a line skips what is in it.
 *
 * <p>Only an apostrophe that starts an argument of one of these functions opens such a text; a doubled one inside is
 * literal, and a backslash has no meaning here.</p>
 */
public final class QuotedLiteral {

    /** Functions whose quoted text is a template with names of its own: {@code nbt(chest,'... $i ...',i=1..3)}. */
    private static final Set<String> TEMPLATES =
        Collections.unmodifiableSet(new HashSet<>(Arrays.asList("nbt", "sign")));

    private QuotedLiteral() {}

    /** The exclusive end of the quote opened at {@code opening} (a doubled apostrophe is literal), or -1 when it is not closed. */
    public static int quotedEnd(String text, int opening) {
        for (int i = opening + 1; i < text.length(); i++) {
            if (text.charAt(i) != '\'') continue;
            if (i + 1 == text.length() || text.charAt(i + 1) != '\'') return i + 1;
            i++;
        }
        return -1;
    }

    /** Returns the exclusive end of the literal that opens at this apostrophe, or the original index outside one. */
    public static int end(String text, int index) {
        if (text.charAt(index) != '\'' || function(text, index) == null) return index;
        int end = quotedEnd(text, index);
        // While reading an unfinished command, keep the remaining text in the literal.
        // The function reports a missing closing quote once the argument is evaluated.
        return end < 0 ? text.length() : end;
    }

    /**
     * Exclusive end of a balanced SNBT compound {@code {...}} starting at {@code opening} (respecting single/double
     * quotes and backslash escapes inside it), or {@code text.length()} when unclosed. Returns {@code opening} if
     * {@code text.charAt(opening) != '{'}.
     */
    public static int snbtEnd(String text, int opening) {
        if (opening >= text.length() || text.charAt(opening) != '{') return opening;
        int braces = 1;
        char quote = 0;
        for (int i = opening + 1; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == '\\' && i + 1 < text.length()) i++;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '{') {
                braces++;
            } else if (c == '}' && --braces == 0) {
                return i + 1;
            }
        }
        return text.length();
    }

    /** Whether the literal that opens at {@code index} is a template with names of its own (else it is kept as written). */
    static boolean isTemplate(String text, int index) {
        return TEMPLATES.contains(function(text, index));
    }

    /**
     * The names the call around the literal that ends at {@code end} declares after it: {@code i} in {@code ',i=1..3)}.
     * Its condition ({@code where=...}) is no name.
     */
    static Set<String> declaredAfter(String text, int end) {
        Set<String> names = new LinkedHashSet<>();
        scanCall(text, end, names);
        names.remove("where");
        return names;
    }

    /** Where the call around the literal that ends at {@code end} closes, or the end of an unfinished text. */
    static int callEnd(String text, int end) {
        return scanCall(text, end, new LinkedHashSet<>());
    }

    private static int scanCall(String text, int end, Set<String> names) {
        int depth = 0;
        int start = end;
        for (int i = end; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\'') {
                int close = quotedEnd(text, i);
                if (close < 0) break;
                i = close - 1;
            } else if (c == '(' || c == '[') {
                depth++;
            } else if (c == ')' || c == ']') {
                if (depth-- == 0) return i;
            } else if (c == ',' && depth == 0) {
                start = i + 1;
            } else if (c == '=' && depth == 0) {
                String name = text.substring(start, i).trim();
                if (ValueTemplate.isName(name)) names.add(name);
            }
        }
        return text.length();
    }

    /** The function whose argument the apostrophe at {@code index} opens, or null when it opens no literal. */
    private static String function(String text, int index) {
        int before = index - 1;
        while (before >= 0 && Character.isWhitespace(text.charAt(before))) before--;
        if (before < 0) return null;
        char c = text.charAt(before);
        if (c == '(') return literalFunction(nameBefore(text, before), true);
        if (c != ',') return null;
        // an argument further on: what encloses it can only be told from the start, past the literals before it
        List<String> open = new ArrayList<>();
        for (int i = 0; i < before; i++) {
            char at = text.charAt(i);
            if (at == '(') open.add(nameBefore(text, i));
            else if (at == '[') open.add("");
            else if ((at == ')' || at == ']') && !open.isEmpty()) open.remove(open.size() - 1);
            else if (at == '\'' && !open.isEmpty() && opensArgument(text, i, open.get(open.size() - 1))) {
                int end = quotedEnd(text, i);
                if (end < 0 || end > before) return null;
                i = end - 1;
            }
        }
        return open.isEmpty() ? null : literalFunction(open.get(open.size() - 1), false);
    }

    private static boolean opensArgument(String text, int index, String function) {
        int before = index - 1;
        while (before >= 0 && Character.isWhitespace(text.charAt(before))) before--;
        char c = text.charAt(before);
        return (c == '(' || c == ',') && literalFunction(function, c == '(') != null;
    }

    /** {@code regex} takes one text, the templates any argument. */
    private static String literalFunction(String name, boolean first) {
        return TEMPLATES.contains(name) || (first && name.equals("regex")) ? name : null;
    }

    private static String nameBefore(String text, int bracket) {
        int start = bracket;
        while (start > 0 && Character.isLetterOrDigit(text.charAt(start - 1)) || start > 0 && text.charAt(start - 1) == '_') start--;
        return text.substring(start, bracket).toLowerCase(java.util.Locale.ROOT);
    }
}
