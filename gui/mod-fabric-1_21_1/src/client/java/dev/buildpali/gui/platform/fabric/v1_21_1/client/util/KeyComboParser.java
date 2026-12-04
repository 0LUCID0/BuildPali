package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses human-readable keybind combo strings (e.g. {@code "Tab / Shift + Tab"}) into structured chord groups.
 */
public final class KeyComboParser {

    private KeyComboParser() {}

    public static List<List<String>> parseKeyComboGroups(String combo) {
        List<List<String>> groups = new ArrayList<>();
        if (combo == null || combo.isBlank()) return groups;
        for (String alt : combo.split(" / ")) {
            List<String> chord = new ArrayList<>();
            for (String part : alt.split("\\s*\\+\\s*")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) chord.add(trimmed);
            }
            if (!chord.isEmpty()) groups.add(chord);
        }
        return groups;
    }
}
