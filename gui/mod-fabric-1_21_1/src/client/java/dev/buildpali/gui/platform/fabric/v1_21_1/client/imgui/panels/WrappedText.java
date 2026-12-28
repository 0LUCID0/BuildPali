package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import java.util.function.ToDoubleFunction;

/** Breaks a control's text into lines as wide as its place, so a narrow dock shows all of it and hides nothing behind dots. */
final class WrappedText {

    /** A word too long for a line (a block id, a pattern) breaks after one of these when it can. */
    private static final String BREAKS = "_:/,=.-";

    private WrappedText() {}

    /** {@code text} with line breaks so that no line is wider than {@code width}; the text itself when it fits. */
    static String wrap(String text, double width, ToDoubleFunction<String> measure) {
        if (measure.applyAsDouble(text) <= width) return text;
        StringBuilder out = new StringBuilder();
        String line = "";
        for (String word : text.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (measure.applyAsDouble(longer) <= width) {
                line = longer;
                continue;
            }
            if (!line.isEmpty()) out.append(line).append('\n');
            line = word;
            while (measure.applyAsDouble(line) > width) {
                int end = breakAt(line, width, measure);
                if (end >= line.length()) break;
                out.append(line, 0, end).append('\n');
                line = line.substring(end);
            }
        }
        return out.append(line).toString();
    }

    /** How much of a too long word goes on this line: up to the last break character that fits, else all that fits, at least one. */
    private static int breakAt(String word, double width, ToDoubleFunction<String> measure) {
        int fits = 0, nice = 0;
        for (int end = word.offsetByCodePoints(0, 1); measure.applyAsDouble(word.substring(0, end)) <= width; ) {
            fits = end;
            if (BREAKS.indexOf(word.charAt(end - 1)) >= 0) nice = end;
            if (end == word.length()) break;
            end = word.offsetByCodePoints(end, 1);
        }
        return nice > 0 ? nice : Math.max(fits, word.offsetByCodePoints(0, 1));
    }
}
