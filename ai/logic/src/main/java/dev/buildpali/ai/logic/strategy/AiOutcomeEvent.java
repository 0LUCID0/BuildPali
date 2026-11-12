package dev.buildpali.ai.logic.strategy;

import java.util.Objects;
import dev.buildpali.api.math.MathUtil;


/**
 * Immutable event describing one AI generation outcome.
 */
public final class AiOutcomeEvent {
    private final String playerId;
    private final String strategyId;
    private final boolean success;
    private final int latencyMs;
    private final int qualityScore;
    private final int satisfactionScore;
    private final long timestampMs;

    public AiOutcomeEvent(
            String playerId,
            String strategyId,
            boolean success,
            int latencyMs,
            int qualityScore,
            int satisfactionScore,
            long timestampMs
    ) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.strategyId = Objects.requireNonNull(strategyId, "strategyId");
        this.success = success;
        this.latencyMs = Math.max(0, latencyMs);
        this.qualityScore = clamp(qualityScore, 0, 100);
        this.satisfactionScore = clamp(satisfactionScore, 1, 5);
        this.timestampMs = timestampMs;
    }

    public String getPlayerId() {
        return playerId;
    }

    public String getStrategyId() {
        return strategyId;
    }

    public boolean isSuccess() {
        return success;
    }

    public int getLatencyMs() {
        return latencyMs;
    }

    public int getQualityScore() {
        return qualityScore;
    }

    public int getSatisfactionScore() {
        return satisfactionScore;
    }

    public long getTimestampMs() {
        return timestampMs;
    }

    private static int clamp(int value, int min, int max) {
        return MathUtil.clamp(value, min, max);
    }
}

