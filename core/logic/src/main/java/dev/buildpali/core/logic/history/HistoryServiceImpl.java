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

    @Override
    public void record(String sourceId, ChangeSet changeSet) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(changeSet, "changeSet");
        System.out.println("[HistoryServiceImpl] record: sourceId=" + sourceId +
            " changeSetSize=" + changeSet.size());
        SourceHistory history = historyFor(sourceId);
        synchronized (history.lock) {
            history.undo.push(changeSet);
            history.redo.clear();
            while (history.undo.size() > maxHistorySize) {
                history.undo.removeLast();
            }
            System.out.println("[HistoryServiceImpl] record: After push, undoStackSize=" + history.undo.size());
        }
    }

    @Override
    public int undo(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(world, "world");
        if (times < 1) {
            return 0;
        }
        SourceHistory history = histories.get(sourceId);
        if (history == null) {
            System.out.println("[HistoryServiceImpl] undo: No history found for sourceId: " + sourceId);
            return 0;
        }
        synchronized (history.lock) {
            System.out.println("[HistoryServiceImpl] undo: sourceId=" + sourceId +
                " undoStackSize=" + history.undo.size() +
                " redoStackSize=" + history.redo.size() +
                " requestedTimes=" + times);
            int undone = 0;
            while (undone < times && !history.undo.isEmpty()) {
                ChangeSet changeSet = history.undo.pop();
                System.out.println("[HistoryServiceImpl] undo: Reverting changeSet with " + changeSet.size() + " blocks");
                changeSet.revert(world);
                history.redo.push(changeSet);
                undone++;
            }
            System.out.println("[HistoryServiceImpl] undo: Completed, undone=" + undone);
            return undone;
        }
    }

    @Override
    public int redo(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(world, "world");
        if (times < 1) {
            return 0;
        }
        SourceHistory history = histories.get(sourceId);
        if (history == null) {
            System.out.println("[HistoryServiceImpl] redo: No history found for sourceId: " + sourceId);
            return 0;
        }
        synchronized (history.lock) {
            System.out.println("[HistoryServiceImpl] redo: sourceId=" + sourceId +
                " undoStackSize=" + history.undo.size() +
                " redoStackSize=" + history.redo.size() +
                " requestedTimes=" + times);
            int redone = 0;
            while (redone < times && !history.redo.isEmpty()) {
                ChangeSet changeSet = history.redo.pop();
                System.out.println("[HistoryServiceImpl] redo: Applying changeSet with " + changeSet.size() + " blocks");
                changeSet.apply(world);
                history.undo.push(changeSet);
                redone++;
            }
            System.out.println("[HistoryServiceImpl] redo: Completed, redone=" + redone);
            return redone;
        }
    }

    @Override
    public void clearHistory(String sourceId) {
        Objects.requireNonNull(sourceId, "sourceId");
        histories.remove(sourceId);
    }

    @Override
    public java.util.List<ChangeSet> popForUndo(String sourceId, int times) {
        Objects.requireNonNull(sourceId, "sourceId");
        if (times < 1) {
            return java.util.Collections.emptyList();
        }
        SourceHistory history = histories.get(sourceId);
        if (history == null) {
            System.out.println("[HistoryServiceImpl] popForUndo: No history found for sourceId: " + sourceId);
            return java.util.Collections.emptyList();
        }
        synchronized (history.lock) {
            java.util.List<ChangeSet> result = new java.util.ArrayList<>();
            int popped = 0;
            while (popped < times && !history.undo.isEmpty()) {
                ChangeSet changeSet = history.undo.pop();
                result.add(changeSet);
                popped++;
            }
            System.out.println("[HistoryServiceImpl] popForUndo: Popped " + popped + " changeset(s) for sourceId: " + sourceId);
            return result;
        }
    }

    @Override
    public java.util.List<ChangeSet> popForRedo(String sourceId, int times) {
        Objects.requireNonNull(sourceId, "sourceId");
        if (times < 1) {
            return java.util.Collections.emptyList();
        }
        SourceHistory history = histories.get(sourceId);
        if (history == null) {
            System.out.println("[HistoryServiceImpl] popForRedo: No history found for sourceId: " + sourceId);
            return java.util.Collections.emptyList();
        }
        synchronized (history.lock) {
            java.util.List<ChangeSet> result = new java.util.ArrayList<>();
            int popped = 0;
            while (popped < times && !history.redo.isEmpty()) {
                ChangeSet changeSet = history.redo.pop();
                result.add(changeSet);
                popped++;
            }
            System.out.println("[HistoryServiceImpl] popForRedo: Popped " + popped + " changeset(s) for sourceId: " + sourceId);
            return result;
        }
    }

    @Override
    public void pushToRedo(String sourceId, ChangeSet changeSet) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(changeSet, "changeSet");
        SourceHistory history = historyFor(sourceId);
        synchronized (history.lock) {
            history.redo.push(changeSet);
            System.out.println("[HistoryServiceImpl] pushToRedo: Pushed changeset to redo stack for sourceId: " + sourceId);
        }
    }

    @Override
    public void pushToUndo(String sourceId, ChangeSet changeSet) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(changeSet, "changeSet");
        SourceHistory history = historyFor(sourceId);
        synchronized (history.lock) {
            history.undo.push(changeSet);
            System.out.println("[HistoryServiceImpl] pushToUndo: Pushed changeset to undo stack for sourceId: " + sourceId);
        }
    }
}
