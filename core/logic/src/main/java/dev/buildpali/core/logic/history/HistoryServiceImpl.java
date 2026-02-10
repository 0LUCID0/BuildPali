package dev.buildpali.core.logic.history;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import java.util.Deque;
import java.util.Map;
import java.util.Objects;

@SPI
public class HistoryServiceImpl implements HistoryService {

    private static final class SourceHistory {
        final Deque<ChangeSet> undo = new java.util.concurrent.ConcurrentLinkedDeque<>();
        final Deque<ChangeSet> redo = new java.util.concurrent.ConcurrentLinkedDeque<>();
        final Object lock = new Object();
    }

    private final Map<String, SourceHistory> histories = new java.util.concurrent.ConcurrentHashMap<>();
    private final int maxHistorySize;

    public HistoryServiceImpl(int maxHistorySize) {
        if (maxHistorySize < 1) {
            throw new IllegalArgumentException("maxHistorySize must be >= 1");
        }
        this.maxHistorySize = maxHistorySize;
    }

    private SourceHistory historyFor(String sourceId) {
        return histories.computeIfAbsent(sourceId, id -> new SourceHistory());
    }

    private static final java.util.logging.Logger LOGGER =
        java.util.logging.Logger.getLogger(HistoryServiceImpl.class.getSimpleName());

    private static final boolean DEBUG = Boolean.parseBoolean(
        System.getProperty("buildpali.history.debug", "false")
    );

    private static void logInfo(String message) {
        if (DEBUG) {
            LOGGER.log(java.util.logging.Level.FINE, message);
        }
    }

    private static String actionLabel(boolean undo) {
        return undo ? "undo" : "redo";
    }

    @Override
    public void record(String sourceId, ChangeSet changeSet) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(changeSet, "changeSet");
        logInfo("record: sourceId=" + sourceId + " changeSetSize=" + changeSet.size());
        SourceHistory history = historyFor(sourceId);
        synchronized (history.lock) {
            history.undo.push(changeSet);
            history.redo.clear();
            while (history.undo.size() > maxHistorySize) {
                history.undo.removeLast();
            }
            logInfo("record: After push, undoStackSize=" + history.undo.size());
        }
    }

    @Override
    public int undo(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(world, "world");
        return executeHistorySteps(sourceId, times, world, true);
    }

    @Override
    public int redo(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(world, "world");
        return executeHistorySteps(sourceId, times, world, false);
    }

    @Override
    public void clearHistory(String sourceId) {
        Objects.requireNonNull(sourceId, "sourceId");
        histories.remove(sourceId);
    }

    @Override
    public java.util.List<ChangeSet> popForUndo(String sourceId, int times) {
        Objects.requireNonNull(sourceId, "sourceId");
        return popHistory(sourceId, times, true);
    }

    @Override
    public java.util.List<ChangeSet> popForRedo(String sourceId, int times) {
        Objects.requireNonNull(sourceId, "sourceId");
        return popHistory(sourceId, times, false);
    }

    @Override
    public void pushToRedo(String sourceId, ChangeSet changeSet) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(changeSet, "changeSet");
        SourceHistory history = historyFor(sourceId);
        synchronized (history.lock) {
            history.redo.push(changeSet);
            logInfo("pushToRedo: Pushed changeset to redo stack for sourceId: " + sourceId);
        }
    }

    @Override
    public void pushToUndo(String sourceId, ChangeSet changeSet) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(changeSet, "changeSet");
        SourceHistory history = historyFor(sourceId);
        synchronized (history.lock) {
            history.undo.push(changeSet);
            logInfo("pushToUndo: Pushed changeset to undo stack for sourceId: " + sourceId);
        }
    }

    private int executeHistorySteps(String sourceId, int times, WorldAccess world, boolean undo) {
        String action = actionLabel(undo);
        if (times < 1) {
            return 0;
        }
        SourceHistory history = histories.get(sourceId);
        if (history == null) {
            logInfo(action + ": No history found for sourceId: " + sourceId);
            return 0;
        }
        synchronized (history.lock) {
            logInfo(action + ": sourceId=" + sourceId +
                " undoStackSize=" + history.undo.size() +
                " redoStackSize=" + history.redo.size() +
                " requestedTimes=" + times);
            int completed = 0;
            while (completed < times) {
                ChangeSet changeSet = undo ? history.undo.poll() : history.redo.poll();
                if (changeSet == null) {
                    break;
                }
                logInfo(action + ": " +
                    (undo ? "Reverting" : "Applying") + " changeSet with " + changeSet.size() + " blocks");
                if (undo) {
                    changeSet.revert(world);
                    history.redo.push(changeSet);
                } else {
                    changeSet.apply(world);
                    history.undo.push(changeSet);
                }
                completed++;
            }
            logInfo(action + ": Completed, count=" + completed);
            return completed;
        }
    }

    private java.util.List<ChangeSet> popHistory(String sourceId, int times, boolean undo) {
        String action = undo ? "popForUndo" : "popForRedo";
        if (times < 1) {
            return java.util.Collections.emptyList();
        }
        SourceHistory history = histories.get(sourceId);
        if (history == null) {
            logInfo(action + ": No history found for sourceId: " + sourceId);
            return java.util.Collections.emptyList();
        }
        synchronized (history.lock) {
            java.util.List<ChangeSet> result = new java.util.ArrayList<>();
            int popped = 0;
            while (popped < times) {
                ChangeSet changeSet = undo ? history.undo.poll() : history.redo.poll();
                if (changeSet == null) {
                    break;
                }
                result.add(changeSet);
                popped++;
            }
            logInfo(action + ": Popped " + popped + " changeset(s) for sourceId: " + sourceId);
            return result;
        }
    }
}
