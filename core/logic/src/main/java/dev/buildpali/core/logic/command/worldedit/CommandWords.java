package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.command.syntax.QuotedLiteral;
import java.util.regex.Pattern;

/** Decides what one word of an engine command line is: text in quotes, such as a sign's, keeps its spaces and its case. */
public final class CommandWords {

    /** Characters other than spaces, and whole quoted texts (a doubled apostrophe is literal) with the spaces in them. */
    private static final String WORD =
        "(?>[^\\s'\"]++|'[^']*+(?:''[^']*+)*+'|\"(?:[^\"\\\\]++|\\\\.)*+\"|['\"])+";

    private CommandWords() {}

    /** A command's grammar, where {@code \\S+} stands for a word. */
    public static Pattern grammar(String regex) {
        return Pattern.compile(regex.replace("\\S+", WORD));
    }

    /** {@code text} with what is in quoted literals blanked out, every other character at its place: for finding option words. */
    static String withoutLiterals(String text) {
        StringBuilder out = new StringBuilder(text);
        for (int i = 0; i < text.length(); i++) {
            int end = QuotedLiteral.end(text, i);
            if (end == i) continue;
            for (int k = i; k < end; k++) out.setCharAt(k, '\'');
            i = end - 1;
        }
        return out.toString();
    }
}
