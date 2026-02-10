package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds AI config, sessions, and pending executions.
 */
public final class AiRuntime {
    private final AiConfigLoader loader;
    private volatile AiConfig config;
    private final Map<String, AiSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, List<String>> pendingCommands = new ConcurrentHashMap<>();
    private final Map<String, Boolean> joinGuideShown = new ConcurrentHashMap<>();
    private final AiService service = new AiService();
    private final AiCommandHistory commandHistory = new AiCommandHistory();

    public AiRuntime(Path configRoot) {
        this.loader = new AiConfigLoader(configRoot);
        this.config = loader.load();
    }

    public AiConfig getConfig() {
        return config;
    }

    public void reload() {
        this.config = loader.load();
    }

    public void saveConfig() {
        loader.save(config);
    }

    public AiConfigLoader getLoader() {
        return loader;
    }

    public AiSession getSession(String playerId) {
        return sessions.computeIfAbsent(playerId, id -> new AiSession());
    }

    public void resetSession(String playerId) {
        AiSession session = sessions.get(playerId);
        if (session != null) session.clear();
        pendingCommands.remove(playerId);
    }

    public void setPending(String playerId, List<String> commands) {
        if (commands == null || commands.isEmpty()) {
            pendingCommands.remove(playerId);
            return;
        }
        pendingCommands.put(playerId, List.copyOf(commands));
    }

    public List<String> consumePending(String playerId) {
        return pendingCommands.remove(playerId);
    }

    public List<String> peekPending(String playerId) {
        return pendingCommands.get(playerId);
    }

    public AiService getService() {
        return service;
    }

    public boolean markJoinGuideShown(String playerId) {
        return joinGuideShown.putIfAbsent(playerId, Boolean.TRUE) == null;
    }

    // ========== AI Command History ==========

    /**
     * Record a command that was executed by AI
     */
    public void recordAiCommand(String playerId, String command, String description) {
        commandHistory.record(playerId, command, description);
    }

    /**
     * Get the next command to undo
     */
    public AiCommandHistory.HistoryEntry peekAiUndo(String playerId) {
        return commandHistory.peekUndo(playerId);
    }

    /**
     * Undo the last AI command
     */
    public AiCommandHistory.HistoryEntry undoAiCommand(String playerId) {
        return commandHistory.popUndo(playerId);
    }

    /**
     * Get the next command to redo
     */
    public AiCommandHistory.HistoryEntry peekAiRedo(String playerId) {
        return commandHistory.peekRedo(playerId);
    }

    /**
     * Redo the last undone AI command
     */
    public AiCommandHistory.HistoryEntry redoAiCommand(String playerId) {
        return commandHistory.popRedo(playerId);
    }

    /**
     * Get list of recent AI commands
     */
    public List<AiCommandHistory.HistoryEntry> getAiCommandHistory(String playerId, int limit) {
        return commandHistory.getUndoHistory(playerId, limit);
    }

    /**
     * Clear AI command history for a player
     */
    public void clearAiCommandHistory(String playerId) {
        commandHistory.clear(playerId);
    }

    /**
     * Get history statistics
     */
    public String getAiHistoryStats(String playerId) {
        return commandHistory.getStats(playerId);
    }
}
