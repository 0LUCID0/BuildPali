package dev.buildpali.core.logic.command.alias;

import java.util.Collections;
import java.util.HashMap;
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

    /** {@code butcher 10} as {@code removemobs 10}. */
    static String convert(String line) {
        int end = line.indexOf(' ');
        String name = end < 0 ? line : line.substring(0, end);
        String ours = NAMES.get(name.toLowerCase(Locale.ROOT));
        return ours == null ? line : ours + line.substring(name.length());
    }
}
