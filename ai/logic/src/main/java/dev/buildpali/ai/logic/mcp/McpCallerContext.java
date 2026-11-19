package dev.buildpali.ai.logic.mcp;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Per-session caller identity and permission context for MCP tool calls.
 *
 * <p>Every history entry recorded for an MCP session uses {@link #historySourceId()}
 * ({@code mcp:<sessionId>}) so AI edits can be listed and undone separately from manual edits.</p>
 */
public final class McpCallerContext {

    public static final String MCP_SOURCE_PREFIX = "mcp:";

    private final String playerId;
    private final String sessionId;
    private final Set<String> permissions;
    private final boolean operator;

    public McpCallerContext(String playerId, String sessionId, Collection<String> permissions, boolean operator) {
        if (playerId == null || playerId.trim().isEmpty()) {
            throw new IllegalArgumentException("playerId must not be empty");
        }
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new IllegalArgumentException("sessionId must not be empty");
        }
        this.playerId = playerId;
        this.sessionId = sessionId;
        this.permissions = permissions == null
                ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(permissions));
        this.operator = operator;
    }

    public static McpCallerContext operator(String playerId, String sessionId) {
        return new McpCallerContext(playerId, sessionId, Collections.<String>emptySet(), true);
    }

    public static McpCallerContext withPermissions(String playerId, String sessionId, Collection<String> permissions) {
        return new McpCallerContext(playerId, sessionId, permissions, false);
    }

    public String getPlayerId() {
        return playerId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public Set<String> getPermissions() {
        return permissions;
    }

    public boolean isOperator() {
        return operator;
    }

    public String historySourceId() {
        return MCP_SOURCE_PREFIX + sessionId;
    }

    public boolean hasPermission(String node) {
        if (node == null || node.isEmpty()) {
            return true;
        }
        if (operator || permissions.contains("buildpali.*") || permissions.contains("*")) {
            return true;
        }
        return permissions.contains(node);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof McpCallerContext)) return false;
        McpCallerContext that = (McpCallerContext) o;
        return operator == that.operator
                && Objects.equals(playerId, that.playerId)
                && Objects.equals(sessionId, that.sessionId)
                && Objects.equals(permissions, that.permissions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerId, sessionId, permissions, operator);
    }
}
