package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.core.logic.edit.pattern.PatternCompletion;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What Tab offers inside a mask: where the word being typed starts (after an operator, a bracket or a comma) and the
 * mask functions whose names start with it, spelled as {@link MaskParser} reads them.
 */
public final class MaskCompletion {

    /** Characters a new word starts after: the logic operators, a function's bracket and its argument comma. */
    static final String CUTS = "|&!^(,";

    private MaskCompletion() {}

    /** The text before the word being typed and the word itself ({@code #solid&!st} gives {@code #solid&!} and {@code st}). */
    public static PatternCompletion.Point at(String input) {
        return PatternCompletion.at(input, CUTS);
    }

    /** The functions starting with {@code word}: {@code name()} for those without arguments, else {@code name(}. */
    public static List<String> functions(String word) {
        String w = word == null ? "" : word.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : MaskFunctions.USAGE.entrySet()) {
            if (!e.getKey().startsWith(w)) continue;
            out.add(e.getValue().endsWith("()") ? e.getKey() + "()" : e.getKey() + "(");
        }
        return out;
    }
}
