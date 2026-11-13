package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Hybrid persistence store that keeps most recent ChangeSets in memory and spills older ones to disk.
 */
final class HistoryStore {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-history");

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
        return popFromStack(sourceId, true);
    }

    synchronized ChangeSet popRedo(String sourceId) {
        return popFromStack(sourceId, false);
    }

    synchronized void pushRedo(String sourceId, ChangeSet changeSet) {
        pushToStack(sourceId, changeSet, false);
    }

    synchronized void pushUndo(String sourceId, ChangeSet changeSet) {
        pushToStack(sourceId, changeSet, true);
    }

    synchronized void clear(String sourceId) {
        histories.remove(sourceId);
        deleteDiskFile(sourceId);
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
            serializer.append(diskFile(sourceId), changeSet, undo);
        } catch (IOException failure) {
            LOG.error("Could not write the undo history of {} to disk; those steps cannot be undone", sourceId, failure);
        }
    }

    private ChangeSet loadFromDisk(String sourceId, SourceHistory history, boolean undo) {
        try {
            Path file = diskFile(sourceId);
            if (Files.exists(file)) {
                return serializer.poll(file, undo);
            }
        } catch (IOException failure) {
            LOG.error("Could not read the undo history of {} from disk", sourceId, failure);
        }
        return null;
    }

    private ChangeSet popFromStack(String sourceId, boolean undo) {
        SourceHistory history = histories.get(sourceId);
        if (history == null) {
            return loadFromDisk(sourceId, null, undo);
        }
        Deque<ChangeSet> stack = undo ? history.undo : history.redo;
        if (stack.isEmpty()) {
            return loadFromDisk(sourceId, history, undo);
        }
        return stack.pop();
    }

    private void pushToStack(String sourceId, ChangeSet changeSet, boolean undo) {
        SourceHistory history = histories.computeIfAbsent(sourceId, id -> new SourceHistory());
        Deque<ChangeSet> stack = undo ? history.undo : history.redo;
        stack.push(changeSet);
        if (undo) {
            enforceInMemoryLimit(sourceId, history);
        }
    }

    private void deleteDiskFile(String sourceId) {
        try {
            Files.deleteIfExists(diskFile(sourceId));
        } catch (IOException failure) {
            LOG.debug("Could not delete the history file of {}", sourceId, failure);
        }
    }

    private Path diskFile(String sourceId) {
        return diskPath.resolve("history-" + sourceId + ".json");
    }
}
