package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import dev.buildpali.core.logic.edit.mask.MaskParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Reads and changes the {@code [name=value]} part of one block written as text, leaving the rest as it was typed. */
public final class BlockStateText {

    private static final Pattern BLOCK = Pattern.compile("[a-z0-9_.-]+(:[a-z0-9_./-]+)?(\\[[^\\[\\]]*])?(\\{.*})?", Pattern.DOTALL);

    private BlockStateText() {}

    /** Whether {@code text} is one block (with or without states and data), not a pattern function, tag or preset. */
    public static boolean isBlock(String text) {
        return text != null && BLOCK.matcher(text.trim()).matches();
    }

    /** The block's id without {@code minecraft:}, states and data. */
    public static String id(String text) {
        String s = text == null ? "" : text.trim();
        int end = head(s);
        s = s.substring(0, end);
        return s.startsWith("minecraft:") ? s.substring("minecraft:".length()) : s;
    }

    /** The states written out, in their order; those not written have the block's default. */
    public static Map<String, String> states(String text) {
        Map<String, String> out = new LinkedHashMap<>();
        String s = text == null ? "" : text.trim();
        int open = head(s);
        if (open >= s.length() || s.charAt(open) != '[') return out;
        int close = s.indexOf(']', open);
        if (close < 0) return out;
        for (String pair : s.substring(open + 1, close).split(",")) {
            int eq = pair.indexOf('=');
            if (eq > 0) out.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
        }
        return out;
    }

    /** {@code text} with state {@code name} set to {@code value}, or left to the block's default when null. */
    public static String with(String text, String name, String value) {
        Map<String, String> states = states(text);
        if (value == null) states.remove(name);
        else states.put(name, value);
        String s = text.trim();
        int open = head(s);
        String tail = s.substring(open);
        if (tail.startsWith("[")) tail = tail.substring(tail.indexOf(']') + 1);
        if (states.isEmpty()) return s.substring(0, open) + tail;
        StringBuilder out = new StringBuilder(s.substring(0, open)).append('[');
        states.forEach((k, v) -> out.append(out.charAt(out.length() - 1) == '[' ? "" : ",").append(k).append('=').append(v));
        return out.append(']').append(tail).toString();
    }

    /** The blocks of a list written with {@code between} ('|' in a mask, ',' in a pattern) between them; none for empty text. */
    public static List<String> listed(String text, char between) {
        if (text == null || text.isBlank()) return List.of();
        return MaskParser.splitTop(text, between, false).stream().map(String::trim).toList();
    }

    /** The list with {@code block} added at its end; one already there is taken out, unless it is the only one. */
    public static String toggled(String text, String block, char between) {
        List<String> there = new ArrayList<>(listed(text, between));
        if (there.size() > 1 && there.remove(block)) return String.join(String.valueOf(between), there);
        if (!there.contains(block)) there.add(block);
        return String.join(String.valueOf(between), there);
    }

    /** Where the id ends. */
    private static int head(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) != '[' && s.charAt(i) != '{') i++;
        return i;
    }
}
