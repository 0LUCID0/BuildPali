package dev.buildpali.core.logic.edit.pattern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Finds where pattern Tab completion is typing and what canonical text to offer for a number, so completion only
 * suggests forms the pattern parser accepts ({@code weight(60,stone)}, never the refused {@code 60%stone}).
 */
public final class PatternCompletion {

    private PatternCompletion() {}

    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?");

    /** The typed text split into what stays ({@code head}) and the word being completed ({@code word}). */
    public static final class Point {
        public final String head;
        public final String word;

        public Point(String head, String word) {
            this.head = head;
            this.word = word;
        }
    }

    /**
     * Splits after the last {@code ,} or {@code (} that is outside block states {@code [...]}, NBT {@code {...}}
     * and quotes, so completion works for a list item and inside a function ({@code weight(60,} or {@code noise(simplex,}).
     */
    public static Point at(String input) {
        return at(input, ",(");
    }

    /** As {@link #at(String)}, cutting after any of {@code cuts} (masks also cut after their operators). */
    public static Point at(String input, String cuts) {
        String text = input == null ? "" : input;
        int depth = 0, cut = -1;
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\'' || c == '"') quoted = !quoted;
            else if (quoted) continue;
            else if (c == '[' || c == '{') depth++;
            else if ((c == ']' || c == '}') && depth > 0) depth--;
            else if (depth == 0 && cuts.indexOf(c) >= 0) cut = i;
        }
        return new Point(text.substring(0, cut + 1), text.substring(cut + 1));
    }

    /**
     * For a bare number typed as a list item, the start of a weighted entry ({@code 60} → {@code weight(60,}); nothing
     * inside a function, where a number is already an argument ({@code weight(60}).
     */
    public static List<String> numberTemplates(Point point) {
        if (point.head.endsWith("(") || !NUMBER.matcher(point.word).matches()) return Collections.emptyList();
        return Collections.singletonList("weight(" + point.word + ",");
    }

    /** The functions starting with {@code word}: {@code name()} for those without arguments, else {@code name(}. */
    public static List<String> functions(String word) {
        String w = word == null ? "" : word.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : PatternFunctions.USAGE.entrySet()) {
            if (!e.getKey().startsWith(w)) continue;
            out.add(e.getValue().endsWith("()") ? e.getKey() + "()" : e.getKey() + "(");
        }
        return out;
    }
}
