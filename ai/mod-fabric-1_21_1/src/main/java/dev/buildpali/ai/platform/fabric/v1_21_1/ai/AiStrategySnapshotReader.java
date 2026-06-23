package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Reads strategy snapshot JSONL data and computes recent trend metrics.
 */
public final class AiStrategySnapshotReader {
    private static final Logger LOG = LoggerFactory.getLogger(AiStrategySnapshotReader.class);

    private AiStrategySnapshotReader() {
    }

    public static RecentTrend readRecentTrend(Path file, int maxRows) {
        if (file == null || maxRows <= 0 || !Files.exists(file)) {
            return RecentTrend.empty();
        }

        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Failed to read snapshot file: {}", e.getMessage());
            return RecentTrend.empty();
        }

        if (lines.isEmpty()) {
            return RecentTrend.empty();
        }

        int start = Math.max(0, lines.size() - maxRows);
        int count = 0;
        double successRateSum = 0.0;
        double averageRewardSum = 0.0;
        double p95LatencySum = 0.0;
        long lastTimestampMs = 0L;
        double firstSuccessRate = 0.0;
        double firstAverageReward = 0.0;
        double firstP95Latency = 0.0;
        double lastSuccessRate = 0.0;
        double lastAverageReward = 0.0;
        double lastP95Latency = 0.0;
        boolean firstCaptured = false;

        for (int i = start; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line == null || line.isBlank()) {
                continue;
            }
            try {
                JsonObject obj = JsonParser.parseString(line).getAsJsonObject();
                double successRate = obj.has("successRate") ? obj.get("successRate").getAsDouble() : 0.0;
                double averageReward = obj.has("averageReward") ? obj.get("averageReward").getAsDouble() : 0.0;
                double p95LatencyMs = obj.has("p95LatencyMs") ? obj.get("p95LatencyMs").getAsDouble() : 0.0;
                long timestampMs = obj.has("timestampMs") ? obj.get("timestampMs").getAsLong() : 0L;

                successRateSum += successRate;
                averageRewardSum += averageReward;
                p95LatencySum += p95LatencyMs;

                if (!firstCaptured) {
                    firstSuccessRate = successRate;
                    firstAverageReward = averageReward;
                    firstP95Latency = p95LatencyMs;
                    firstCaptured = true;
                }
                lastSuccessRate = successRate;
                lastAverageReward = averageReward;
                lastP95Latency = p95LatencyMs;

                if (timestampMs > lastTimestampMs) {
                    lastTimestampMs = timestampMs;
                }
                count++;
            } catch (Exception e) {
                LOG.debug("Skip malformed snapshot row: {}", e.getMessage());
            }
        }

        if (count == 0) {
            return RecentTrend.empty();
        }

        return new RecentTrend(
                count,
                successRateSum / count,
                averageRewardSum / count,
                p95LatencySum / count,
                lastTimestampMs,
                lastSuccessRate - firstSuccessRate,
                lastAverageReward - firstAverageReward,
                lastP95Latency - firstP95Latency
        );
    }

    public static final class RecentTrend {
        public final int rows;
        public final double averageSuccessRate;
        public final double averageReward;
        public final double averageP95LatencyMs;
        public final long lastTimestampMs;
        public final double successRateDelta;
        public final double averageRewardDelta;
        public final double p95LatencyDelta;

        private RecentTrend(int rows,
                            double averageSuccessRate,
                            double averageReward,
                            double averageP95LatencyMs,
                            long lastTimestampMs,
                            double successRateDelta,
                            double averageRewardDelta,
                            double p95LatencyDelta) {
            this.rows = rows;
            this.averageSuccessRate = averageSuccessRate;
            this.averageReward = averageReward;
            this.averageP95LatencyMs = averageP95LatencyMs;
            this.lastTimestampMs = lastTimestampMs;
            this.successRateDelta = successRateDelta;
            this.averageRewardDelta = averageRewardDelta;
            this.p95LatencyDelta = p95LatencyDelta;
        }

        public static RecentTrend empty() {
            return new RecentTrend(0, 0.0, 0.0, 0.0, 0L, 0.0, 0.0, 0.0);
        }

        public boolean hasData() {
            return rows > 0;
        }
    }
}


