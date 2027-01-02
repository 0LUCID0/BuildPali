package dev.buildpali.core.logic.command.alias;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * WorldEdit's and FAWE's brush names, as {@code /brush} takes them, in the words of {@code /bp tool brush}.
 * Used by the {@code webrush} places of an alias; a brush of the same name in both passes as it is.
 */
final class WorldEditBrushes {

    private WorldEditBrushes() {}

    private static final Map<String, String> NAMES;
    static {
        Map<String, String> m = new HashMap<>();
        m.put("butcher", "removemobs");
        m.put("dilate", "fillgaps");
        m.put("populateschematic", "scatterclipboard");
        NAMES = Collections.unmodifiableMap(m);
    }

    /** {@code butcher 10} as {@code removemobs 10}; {@code splatter} as a scatter over every cell, fading from the middle. */
    static String convert(String line) {
        int end = line.indexOf(' ');
        String name = end < 0 ? line : line.substring(0, end);
        if (name.equalsIgnoreCase("splatter")) return splatter(AliasArgs.split(line));
        String ours = NAMES.get(name.toLowerCase(Locale.ROOT));
        return ours == null ? line : ours + line.substring(name.length());
    }

    /** {@code splatter <pattern> <radius> [density, 0.5] ...}. */
    private static String splatter(List<String> words) {
        StringBuilder sb = new StringBuilder("scatter");
        for (int i = 1; i < words.size() && i < 3; i++) sb.append(' ').append(AliasArgs.requote(words.get(i)));
        if (words.size() < 3) return sb.toString();   // still being typed: the command says what is missing
        boolean density = words.size() > 3 && words.get(3).indexOf('=') < 0;
        sb.append(' ').append(density ? words.get(3) : "0.5").append(" cells=all edge=").append(words.get(2));
        for (int i = density ? 4 : 3; i < words.size(); i++) sb.append(' ').append(AliasArgs.requote(words.get(i)));
        return sb.toString();
    }
}
