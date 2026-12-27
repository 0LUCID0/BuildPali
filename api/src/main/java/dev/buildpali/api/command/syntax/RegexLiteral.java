package dev.buildpali.api.command.syntax;

/**
 * Decides where the quoted text of {@code regex('...')} ends, so that every reader of a command line leaves the Java regex in it alone.
 */
public final class RegexLiteral {

    private RegexLiteral() {}

    /** The exclusive end of the quote opened at {@code opening} (a doubled apostrophe is literal), or -1 when it is not closed. */
    public static int quotedEnd(String text, int opening) {
        // Backslashes belong to the Java regex.
        for (int i = opening + 1; i < text.length(); i++) {
            if (text.charAt(i) != '\'') continue;
            if (i + 1 == text.length() || text.charAt(i + 1) != '\'') return i + 1;
            i++;
        }
        return -1;
    }

    /** Returns the exclusive end of a regex literal at this apostrophe, or the original index outside one. */
    public static int end(String text, int index) {
        if (text.charAt(index) != '\'') return index;
        int p = index - 1;
        while (p >= 0 && Character.isWhitespace(text.charAt(p))) p--;
        if (p < 5 || text.charAt(p) != '(' || !text.regionMatches(true, p - 5, "regex", 0, 5)) return index;
        int end = quotedEnd(text, index);
        // While reading an unfinished command, keep the remaining text in the literal.
        // The mask reports a missing closing quote once the argument is evaluated.
        return end < 0 ? text.length() : end;
    }
}
