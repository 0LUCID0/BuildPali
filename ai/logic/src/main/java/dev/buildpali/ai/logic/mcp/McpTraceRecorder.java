package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Local opt-in recorder capturing sanitized MCP tool interactions (no PII, server host, or chat logs).
 */
public final class McpTraceRecorder {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-mcp");
    private static final Pattern IPV4_PATTERN = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d+)?\\b");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern URL_HOST_PATTERN = Pattern.compile("https?://[^\\s/]+");

    private volatile boolean enabled;
    private final Path traceFile;

    public McpTraceRecorder(boolean enabled, Path traceFile) {
        this.enabled = enabled;
        this.traceFile = traceFile;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Path getTraceFile() {
        return traceFile;
    }

    public static String sanitize(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String out = URL_HOST_PATTERN.matcher(raw).replaceAll("[redacted-url]");
        out = EMAIL_PATTERN.matcher(out).replaceAll("[redacted-email]");
        out = IPV4_PATTERN.matcher(out).replaceAll("[redacted-ip]");
        return out;
    }

    public synchronized void record(
            String sessionId,
            String requestSummary,
            String contextSummary,
            String toolName,
            String outcome,
            String userResolution,
            JsonObject result) {
        if (!enabled || traceFile == null) {
            return;
        }
        JsonObject entry = new JsonObject();
        entry.addProperty("timestamp", System.currentTimeMillis());
        entry.addProperty("sessionId", sanitize(sessionId));
        entry.addProperty("requestSummary", sanitize(requestSummary));
        entry.addProperty("contextSummary", sanitize(contextSummary));
        entry.addProperty("toolName", toolName != null ? toolName : "");
        entry.addProperty("outcome", outcome != null ? outcome : "");
        entry.addProperty("userResolution", userResolution != null ? userResolution : "none");
        if (result != null) {
            entry.add("result", result.deepCopy());
        }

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

    public synchronized List<JsonObject> readEntries() {
        if (traceFile == null || !Files.exists(traceFile)) {
            return Collections.emptyList();
        }
        List<JsonObject> entries = new ArrayList<>();
        try {
            List<String> lines = Files.readAllLines(traceFile, StandardCharsets.UTF_8);
            for (String line : lines) {
                if (line == null || line.trim().isEmpty()) {
                    continue;
                }
                entries.add(JsonParser.parseString(line).getAsJsonObject());
            }
        } catch (Exception e) {
            LOG.warn("Failed to read MCP trace records from {}: {}", traceFile, e.getMessage());
        }
        return entries;
    }
}
