package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Phase 11 전략 스냅샷을 JSONL 파일로 적재한다.
 */
public final class Phase11SnapshotSink {
    private static final Logger LOG = LoggerFactory.getLogger(Phase11SnapshotSink.class);

    private final Path outputFile;

    public Phase11SnapshotSink(Path outputFile) {
        this.outputFile = outputFile;
        try {
            Path parent = outputFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            LOG.warn("Failed to create snapshot directory: {}", e.getMessage());
        }
    }

    public Path getOutputFile() {
        return outputFile;
    }

    public synchronized void appendSnapshot(long outcomes,
                                            int strategyCount,
                                            double successRate,
                                            double averageReward,
                                            double p95LatencyMs,
                                            String bestId,
                                            double bestReward,
                                            String lastStrategyId,
                                            double lastReward,
                                            boolean lastSuccess,
                                            long timestampMs) {
        String line = toJsonLine(outcomes, strategyCount, successRate, averageReward, p95LatencyMs,
                bestId, bestReward, lastStrategyId, lastReward, lastSuccess, timestampMs);
        try {
            Files.writeString(
                    outputFile,
                    line + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND,
                    StandardOpenOption.WRITE
            );
        } catch (IOException e) {
            LOG.warn("Failed to append Phase11 snapshot: {}", e.getMessage());
        }
    }

    private static String toJsonLine(long outcomes,
                                     int strategyCount,
                                     double successRate,
                                     double averageReward,
                                     double p95LatencyMs,
                                     String bestId,
                                     double bestReward,
                                     String lastStrategyId,
                                     double lastReward,
                                     boolean lastSuccess,
                                     long timestampMs) {
        return "{"
                + "\"timestampMs\":" + timestampMs + ","
                + "\"outcomes\":" + outcomes + ","
                + "\"strategyCount\":" + strategyCount + ","
                + "\"successRate\":" + formatDouble(successRate) + ","
                + "\"averageReward\":" + formatDouble(averageReward) + ","
                + "\"p95LatencyMs\":" + formatDouble(p95LatencyMs) + ","
                + "\"bestId\":\"" + escape(bestId) + "\","
                + "\"bestReward\":" + formatDouble(bestReward) + ","
                + "\"lastStrategyId\":\"" + escape(lastStrategyId) + "\","
                + "\"lastReward\":" + formatDouble(lastReward) + ","
                + "\"lastSuccess\":" + lastSuccess
                + "}";
    }

    private static String formatDouble(double value) {
        return String.format(java.util.Locale.ROOT, "%.6f", value);
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}

