package dev.buildpali.ai.logic.mcp;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** How much an outside program may do by itself for the player who let it in; never more than that player may. */
public enum AccessLevel {
    /** Reads the world and keeps a selection of its own. */
    LOOK,
    /** Suggests edits; each waits for the owner's approval. */
    PROPOSE,
    /** Edits by itself inside what the owner has selected; the rest waits for approval. */
    SELECTION,
    /** Edits by itself wherever the owner may. */
    OWNER;

    /** /bp categories that change nothing in the world. */
    private static final Set<String> LOOKS = new HashSet<>(Arrays.asList("help", "selection", "mask"));
    private static final Set<String> SYSTEM_LOOKS = new HashSet<>(Arrays.asList("info", "calculate", "searchitem", "tips"));
    private static final Set<String> HISTORY_LOOKS = new HashSet<>(Arrays.asList("list", "find", "info"));
    /** /bp categories whose every write asks where the builder may write. */
    private static final Set<String> STAYS_INSIDE = new HashSet<>(Arrays.asList("edit", "generate", "clipboard"));

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The level a command names, or null. */
    public static AccessLevel of(String word) {
        for (AccessLevel l : values()) if (l.word().equals(word)) return l;
        return null;
    }

    /** Whether the command line only looks: anything not known to is taken for an edit. */
    public static boolean onlyLooks(String line) {
        String[] w = words(line);
        if (w.length < 2 || !w[0].equals("bp")) return false;
        if (w[1].equals("system")) return w.length > 2 && SYSTEM_LOOKS.contains(w[2]);
        if (w[1].equals("history")) return w.length > 2 && HISTORY_LOOKS.contains(w[2]);
        return LOOKS.contains(w[1]);
    }

    /** Whether a program at this level may run the line without asking its owner. */
    public boolean runsAlone(String line) {
        if (this == OWNER || onlyLooks(line)) return true;
        if (this != SELECTION) return false;
        String[] w = words(line);
        if (w.length < 2 || !w[0].equals("bp")) return false;
        return STAYS_INSIDE.contains(w[1]);   // a step may lie outside: history.undo looks where, the command does not
    }

    private static String[] words(String line) {
        String clean = line == null ? "" : line.trim();
        if (clean.startsWith("/")) clean = clean.substring(1).trim();
        return clean.toLowerCase(Locale.ROOT).split("\\s+");
    }
}
