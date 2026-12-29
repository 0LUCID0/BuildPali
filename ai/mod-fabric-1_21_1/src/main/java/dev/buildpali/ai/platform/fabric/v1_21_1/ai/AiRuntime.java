package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import dev.buildpali.ai.platform.fabric.v1_21_1.mcp.FabricMcpService;
import net.minecraft.server.world.ServerWorld;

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
    private final Map<String, String> pendingTurnIds = new ConcurrentHashMap<>();
    private final Map<String, Boolean> joinGuideShown = new ConcurrentHashMap<>();
    private final AiService service = new AiService();
    private final AiCommandHistory commandHistory = new AiCommandHistory();
    private final FabricMcpService mcpService;

    public AiRuntime(Path configRoot) {
        this.loader = new AiConfigLoader(configRoot);
        this.config = loader.load();
        this.mcpService = new FabricMcpService(configRoot);
    }

    public FabricMcpService getMcpService() {
        return mcpService;
    }

    public void setActiveWorld(ServerWorld world) {
        mcpService.setActiveWorld(world);
    }

    public void shutdown() {
        mcpService.stop();
        mcpService.setActiveWorld(null);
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
        pendingTurnIds.remove(playerId);
    }

    public void setPending(String playerId, List<String> commands) {
        setPending(playerId, commands, null);
    }

    public void setPending(String playerId, List<String> commands, String turnId) {
        if (commands == null || commands.isEmpty()) {
            pendingCommands.remove(playerId);
            pendingTurnIds.remove(playerId);
            return;
        }
        pendingCommands.put(playerId, List.copyOf(commands));
        if (turnId != null && !turnId.isBlank()) {
            pendingTurnIds.put(playerId, turnId);
        } else {
            pendingTurnIds.remove(playerId);
        }
    }

    public List<String> consumePending(String playerId) {
        return pendingCommands.remove(playerId);
    }

    public String consumePendingTurnId(String playerId) {
        return pendingTurnIds.remove(playerId);
    }

    public List<String> peekPending(String playerId) {
        return pendingCommands.get(playerId);
    }

    public AiService getService() {
        return service;
    }



    public AiCommandHistory getHistory() {

        return commandHistory;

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
     * Undo the last AI command
     */
    public AiCommandHistory.HistoryEntry undoAiCommand(String playerId) {
        return commandHistory.popUndo(playerId);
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
