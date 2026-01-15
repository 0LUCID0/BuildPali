package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.Map;

/**
 * Hybrid persistence store that keeps most recent ChangeSets in memory and spills older ones to disk.
 */
final class HistoryStore {

    private final int maxInMemory;
    private final Path diskPath;
    private final ChangeSetSerializer serializer;
    private final Map<String, SourceHistory> histories = new LinkedHashMap<>();

    static final class SourceHistory {
        final Deque<ChangeSet> undo = new LinkedList<>();
        final Deque<ChangeSet> redo = new LinkedList<>();
    }

    HistoryStore(int maxInMemory, Path diskPath, ChangeSetSerializer serializer) {
        this.maxInMemory = Math.max(1, maxInMemory);
        this.diskPath = diskPath;
        this.serializer = serializer;
    }

    synchronized void record(String sourceId, ChangeSet changeSet) {
        SourceHistory history = histories.computeIfAbsent(sourceId, id -> new SourceHistory());
        history.undo.push(changeSet);
        history.redo.clear();
        enforceInMemoryLimit(sourceId, history);
    }

    synchronized ChangeSet popUndo(String sourceId) {
        SourceHistory history = histories.get(sourceId);
        if (history == null || history.undo.isEmpty()) {
            return loadFromDisk(sourceId, history, true);
        }
        return history.undo.pop();
    }

    synchronized ChangeSet popRedo(String sourceId) {
        SourceHistory history = histories.get(sourceId);
        if (history == null || history.redo.isEmpty()) {
            return loadFromDisk(sourceId, history, false);
        }
        return history.redo.pop();
    }

    synchronized void pushRedo(String sourceId, ChangeSet changeSet) {
        histories.computeIfAbsent(sourceId, id -> new SourceHistory()).redo.push(changeSet);
    }

    synchronized void pushUndo(String sourceId, ChangeSet changeSet) {
        histories.computeIfAbsent(sourceId, id -> new SourceHistory()).undo.push(changeSet);
        enforceInMemoryLimit(sourceId, histories.get(sourceId));
    }

    synchronized void clear(String sourceId) {
        histories.remove(sourceId);
        try {
            Files.deleteIfExists(diskFile(sourceId));
        } catch (IOException ignored) {
        }
    }

    private void enforceInMemoryLimit(String sourceId, SourceHistory history) {
        while (history.undo.size() > maxInMemory) {
            ChangeSet evicted = history.undo.removeLast();
            spillToDisk(sourceId, evicted, true);
        }
        while (history.redo.size() > maxInMemory) {
            ChangeSet evicted = history.redo.removeLast();
            spillToDisk(sourceId, evicted, false);
        }
    }

    private void spillToDisk(String sourceId, ChangeSet changeSet, boolean undo) {
        try {
            Files.createDirectories(diskPath);
            Path file = diskFile(sourceId);
            serializer.append(file, changeSet, undo);
        } catch (IOException ignored) {
        }
    }

    private ChangeSet loadFromDisk(String sourceId, SourceHistory history, boolean undo) {
        try {
            Path file = diskFile(sourceId);
            if (Files.exists(file)) {
                return serializer.poll(file, undo);
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private Path diskFile(String sourceId) {
        return diskPath.resolve("history-" + sourceId + ".json");
    }
}
