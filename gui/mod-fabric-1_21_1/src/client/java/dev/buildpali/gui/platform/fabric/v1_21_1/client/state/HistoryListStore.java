package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The history view's rows as the server last sent them (core's history-list receiver calls
 * {@link #set} by reflection): "time\twhat it did", the undo side first — most recent
 * first — then the redo side, next first.
 */
public final class HistoryListStore {

    private static List<String> entries = Collections.emptyList();
    private static int undoCount = 0;
    private static long version = 0;

    private HistoryListStore() {}

    public static synchronized void set(List<String> rows, int undo) {
        entries = rows == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(rows));
        undoCount = Math.max(0, Math.min(entries.size(), undo));
        version++;
    }

    public static synchronized List<String> undoRows() {
        return entries.subList(0, undoCount);
    }

    public static synchronized List<String> redoRows() {
        return entries.subList(undoCount, entries.size());
    }

    /** Bumps on every answer (the harness waits on it). */
    public static synchronized long version() {
        return version;
    }
}
