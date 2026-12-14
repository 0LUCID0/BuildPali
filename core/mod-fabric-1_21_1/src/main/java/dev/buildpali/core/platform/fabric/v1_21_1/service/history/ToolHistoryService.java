package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Per-player undo/redo stack for tool and brush changes: bound brushes and their attributes, tool bindings,
 * target/range/tracemask settings, symmetry planes, and pinned seeds. Mouse-wheel scroll steps are excluded.
 */
public final class ToolHistoryService {

    /** Maximum tool history entries kept per player. */
    public static final int MAX_HISTORY_SIZE = 20;

    /** One recorded tool change with closures to revert and replay it. */
    public record Entry(String description, Runnable undoAction, Runnable redoAction) {}

    private static final class PlayerHistory {
        final Deque<Entry> undoStack = new ArrayDeque<>();
        final Deque<Entry> redoStack = new ArrayDeque<>();
    }

    private static final Map<String, PlayerHistory> HISTORIES = new ConcurrentHashMap<>();
    private static final Map<String, AtomicInteger> SUPPRESSED = new ConcurrentHashMap<>();

    private ToolHistoryService() {}

    /** Temporarily suppresses recording for {@code playerId} while composing a compound action. */
    public static void beginSuppress(String playerId) {
        if (playerId == null) return;
        SUPPRESSED.computeIfAbsent(playerId, k -> new AtomicInteger()).incrementAndGet();
    }

    /** Ends a suppression block started by {@link #beginSuppress(String)}. */
    public static void endSuppress(String playerId) {
        if (playerId == null) return;
        AtomicInteger count = SUPPRESSED.get(playerId);
        if (count != null && count.decrementAndGet() <= 0) {
            SUPPRESSED.remove(playerId, count);
        }
    }

    private static boolean isSuppressed(String playerId) {
        AtomicInteger count = SUPPRESSED.get(playerId);
        return count != null && count.get() > 0;
    }

    /** Records a tool change unless recording is suppressed for {@code playerId}. */
    public static void record(String playerId, String description, Runnable undoAction, Runnable redoAction) {
        if (playerId == null || undoAction == null || redoAction == null || isSuppressed(playerId)) return;
        PlayerHistory history = HISTORIES.computeIfAbsent(playerId, k -> new PlayerHistory());
        synchronized (history) {
            history.undoStack.push(new Entry(description == null ? "" : description, undoAction, redoAction));
            while (history.undoStack.size() > MAX_HISTORY_SIZE) {
                history.undoStack.removeLast();
            }
            history.redoStack.clear();
        }
    }

    /** Undoes the most recent tool change for {@code playerId}, or returns null when empty. */
    public static Entry undo(String playerId) {
        if (playerId == null) return null;
        PlayerHistory history = HISTORIES.get(playerId);
        if (history == null) return null;
        Entry entry;
        synchronized (history) {
            if (history.undoStack.isEmpty()) return null;
            entry = history.undoStack.pop();
            history.redoStack.push(entry);
        }
        entry.undoAction().run();
        return entry;
    }

    /** Redoes the most recently undone tool change for {@code playerId}, or returns null when empty. */
    public static Entry redo(String playerId) {
        if (playerId == null) return null;
        PlayerHistory history = HISTORIES.get(playerId);
        if (history == null) return null;
        Entry entry;
        synchronized (history) {
            if (history.redoStack.isEmpty()) return null;
            entry = history.redoStack.pop();
            history.undoStack.push(entry);
        }
        entry.redoAction().run();
        return entry;
    }

    /** Clears all recorded tool undo/redo entries for {@code playerId}. */
    public static void clearHistory(String playerId) {
        if (playerId != null) HISTORIES.remove(playerId);
    }

    public static int getUndoCount(String playerId) {
        if (playerId == null) return 0;
        PlayerHistory history = HISTORIES.get(playerId);
        if (history == null) return 0;
        synchronized (history) {
            return history.undoStack.size();
        }
    }

    public static int getRedoCount(String playerId) {
        if (playerId == null) return 0;
        PlayerHistory history = HISTORIES.get(playerId);
        if (history == null) return 0;
        synchronized (history) {
            return history.redoStack.size();
        }
    }
}
