package dev.buildpali.core.logic.command.worldedit.selection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads inclusive Y ranges paired with block patterns, stopping before trailing command options. */
public final class LayerBands {
    private static final Pattern RANGE = Pattern.compile("(-?\\d+)\\.\\.(-?\\d+)(?=\\s|$)");

    public static final class Band {
        public final int low;
        public final int high;
        public final String pattern;

        private Band(int low, int high, String pattern) {
            this.low = low;
            this.high = high;
            this.pattern = pattern;
        }
    }

    public final List<Band> bands;
    public final int end;

    private LayerBands(List<Band> bands, int end) {
        this.bands = Collections.unmodifiableList(bands);
        this.end = end;
    }

    public static LayerBands read(String input, int start) {
        List<Band> bands = new ArrayList<>();
        Matcher range = RANGE.matcher(input);
        int end = start;
        while (true) {
            int next = skipSpaces(input, end);
            if (!range.region(next, input.length()).lookingAt()) {
                if (bands.isEmpty()) throw new IllegalArgumentException(input.substring(start));
                return new LayerBands(bands, end);
            }
            int low = Integer.parseInt(range.group(1));
            int high = Integer.parseInt(range.group(2));
            if (high < low) throw new IllegalArgumentException(range.group());
            int patternStart = skipSpaces(input, range.end());
            end = patternStart;
            int depth = 0;
            while (end < input.length()) {
                char c = input.charAt(end);
                if (depth == 0 && Character.isWhitespace(c)) break;
                if (depth == 0 && c == '=' && end > patternStart && Character.isLetter(input.charAt(patternStart))) throw new IllegalArgumentException(input.substring(patternStart));
                if (c == '(' || c == '[') depth++;
                if (c == ')' || c == ']') depth--;
                if (depth < 0) throw new IllegalArgumentException(input.substring(patternStart));
                end++;
            }
            if (end == patternStart || depth != 0 || RANGE.matcher(input.substring(patternStart, end)).matches()) {
                throw new IllegalArgumentException(input.substring(next));
            }
            bands.add(new Band(low, high, input.substring(patternStart, end)));
        }
    }

    private static int skipSpaces(String input, int cursor) {
        while (cursor < input.length() && Character.isWhitespace(input.charAt(cursor))) cursor++;
        return cursor;
    }
}
