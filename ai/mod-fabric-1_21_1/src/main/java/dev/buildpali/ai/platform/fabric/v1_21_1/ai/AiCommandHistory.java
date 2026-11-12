package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * AI-specific command history manager.
 * Tracks commands executed by AI so users can undo/redo AI changes.
 */
public final class AiCommandHistory {
    private static final int MAX_HISTORY_SIZE = 100;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * Represents a single AI command entry in history.
     */
    public static class HistoryEntry {
        public final String command;
        public final LocalDateTime timestamp;
        public final String description;

        public HistoryEntry(String command, String description) {
            this.command = command;
            this.timestamp = LocalDateTime.now();
            this.description = description != null ? description : command;
        }

        public String getFormattedTime() {
            return timestamp.format(TIME_FORMATTER);
        }

        @Override
        public String toString() {
            return String.format("[%s] %s (%s)", getFormattedTime(), description, command);
        }
    }

    // Store history per player (UUID -> history)
    private final Map<String, PlayerHistory> playerHistories = new HashMap<>();

    private static class PlayerHistory {
        final Deque<HistoryEntry> undoStack = new LinkedList<>();
        final Deque<HistoryEntry> redoStack = new LinkedList<>();
        final Deque<BuildSessionRecord> sessionStack = new LinkedList<>();
    }

    /**
     * Record a command that was executed by AI
     */
    public static class BuildSessionRecord {
        public final String prompt;
        public final List<String> commands;
        public final LocalDateTime timestamp;
        public BuildSessionRecord(String prompt, List<String> commands) {
            this.prompt = prompt != null ? prompt : "AI Build";
            this.commands = Collections.unmodifiableList(new ArrayList<>(commands));
            this.timestamp = LocalDateTime.now();
        }
    }

    public synchronized void recordBuildSession(String playerId, String prompt, List<String> commands) {
        if (commands == null || commands.isEmpty()) return;
        PlayerHistory history = playerHistories.computeIfAbsent(playerId, id -> new PlayerHistory());
        history.sessionStack.push(new BuildSessionRecord(prompt, commands));
        while (history.sessionStack.size() > 20) {
            history.sessionStack.removeLast();
        }
    }

    public synchronized BuildSessionRecord popBuildSession(String playerId) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history == null || history.sessionStack.isEmpty()) {
            return null;
        }
        return history.sessionStack.pop();
    }

    public synchronized void record(String playerId, String command, String description) {
        PlayerHistory history = playerHistories.computeIfAbsent(playerId, id -> new PlayerHistory());

        // Add new entry to undo stack
        history.undoStack.push(new HistoryEntry(command, description));

        // Clear redo stack (new action invalidates redo history)
        history.redoStack.clear();

        // Trim history if it exceeds max size
        while (history.undoStack.size() > MAX_HISTORY_SIZE) {
            history.undoStack.removeLast();
        }
    }

    /**
     * Get the next command to undo
     */
    public synchronized HistoryEntry peekUndo(String playerId) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history == null || history.undoStack.isEmpty()) {
            return null;
        }
        return history.undoStack.peek();
    }

    /**
     * Pop and move to redo stack
     */
    public synchronized HistoryEntry popUndo(String playerId) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history == null || history.undoStack.isEmpty()) {
            return null;
        }
        HistoryEntry entry = history.undoStack.pop();
        history.redoStack.push(entry);
        return entry;
    }

    /**
     * Get the next command to redo
     */
    public synchronized HistoryEntry peekRedo(String playerId) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history == null || history.redoStack.isEmpty()) {
            return null;
        }
        return history.redoStack.peek();
    }

    /**
     * Pop and move back to undo stack
     */
    public synchronized HistoryEntry popRedo(String playerId) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history == null || history.redoStack.isEmpty()) {
            return null;
        }
        HistoryEntry entry = history.redoStack.pop();
        history.undoStack.push(entry);
        return entry;
    }

    /**
     * Get list of all undo entries for display
     */
    public synchronized List<HistoryEntry> getUndoHistory(String playerId, int limit) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history == null) {
            return List.of();
        }

        List<HistoryEntry> result = new ArrayList<>();
        int count = 0;
        for (HistoryEntry entry : history.undoStack) {
            if (count >= limit) break;
            result.add(entry);
            count++;
        }
        return result;
    }

    /**
     * Get list of all redo entries for display
     */
    public synchronized List<HistoryEntry> getRedoHistory(String playerId, int limit) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history == null) {
            return List.of();
        }

        List<HistoryEntry> result = new ArrayList<>();
        int count = 0;
        for (HistoryEntry entry : history.redoStack) {
            if (count >= limit) break;
            result.add(entry);
            count++;
        }
        return result;
    }

    /**
     * Clear all history for a player
     */
    public synchronized void clear(String playerId) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history != null) {
            history.undoStack.clear();
            history.redoStack.clear();
        }
    }

    /**
     * Get history statistics
     */
    public synchronized String getStats(String playerId) {
        PlayerHistory history = playerHistories.get(playerId);
        if (history == null) {
            return "No history";
        }
        return String.format("Undo: %d | Redo: %d", history.undoStack.size(), history.redoStack.size());
    }
}
