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
    private final AiService service = new AiService();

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
}
