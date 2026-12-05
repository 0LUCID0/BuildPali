package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads FAWE's bracketed arguments ({@code [stone][1][3]}), which only the conversion of FAWE masks and patterns into
 * BuildPali's spelling needs ({@link WorldEditMasks}, the pattern syntax); /bp masks call functions instead.
 */
public final class FaweMaskSyntax {

    private FaweMaskSyntax() {}

    /**
     * FAWE's bracketed arguments: "[stone][1][3]" gives stone, 1, 3; text without brackets is one argument.
     */
    public static List<String> richArgs(String s) {
        List<String> out = new ArrayList<>();
        String t = s == null ? "" : s.trim();
        if (!t.startsWith("[")) {
            if (!t.isEmpty()) out.add(t);
            return out;
        }
        int depth = 0;
        int start = 0;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch == '[') {
                if (depth == 0) start = i + 1;
                depth++;
            } else if (ch == ']') {
                depth--;
                if (depth < 0) throw new InputException("msg.parse.mask.stray", "Stray ] in " + s, "value", s);
                if (depth == 0) out.add(t.substring(start, i).trim());
            } else if (depth == 0 && !Character.isWhitespace(ch)) {
                throw new InputException("msg.parse.mask.arguments_go_brackets_b", "Arguments go in brackets, [a][b]: " + s, "value", s);
            }
        }
        if (depth != 0) throw new InputException("msg.parse.mask.unclosed", "Unclosed [ in " + s, "value", s);
        return out;
    }
}
