package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Local opt-in recorder capturing sanitized MCP tool interactions (no PII, server host, or chat logs).
 */
public final class McpTraceRecorder {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-mcp");

    private final boolean enabled;
    private final Path traceFile;

    public McpTraceRecorder(boolean enabled, Path traceFile) {
        this.enabled = enabled;
        this.traceFile = traceFile;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public synchronized void record(
            String sessionId,
            String requestSummary,
            String contextSummary,
            String toolName,
            String outcome,
            String userResolution) {
        if (!enabled || traceFile == null) {
            return;
        }
        JsonObject entry = new JsonObject();
        entry.addProperty("timestamp", System.currentTimeMillis());
        entry.addProperty("sessionId", sessionId != null ? sessionId : "");
        entry.addProperty("requestSummary", requestSummary != null ? requestSummary : "");
        entry.addProperty("contextSummary", contextSummary != null ? contextSummary : "");
        entry.addProperty("toolName", toolName != null ? toolName : "");
        entry.addProperty("outcome", outcome != null ? outcome : "");
        entry.addProperty("userResolution", userResolution != null ? userResolution : "none");

        try {
            Path parent = traceFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            byte[] line = (entry.toString() + "\n").getBytes(StandardCharsets.UTF_8);
            Files.write(traceFile, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.warn("Failed to append MCP trace record to {}: {}", traceFile, e.getMessage());
        }
    }
}
