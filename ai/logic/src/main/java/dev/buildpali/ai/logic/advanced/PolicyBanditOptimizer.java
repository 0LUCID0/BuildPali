package dev.buildpali.ai.logic.advanced;

import java.util.*;
import dev.buildpali.api.math.MathUtil;


/**
 * Epsilon-greedy bandit optimizer used to choose a prompt/model strategy.
 *
 * Reward weights:
 * - successWeight: 줄어든 생성 성공 (기본 40%)
 * - qualityWeight: 생성 품질 평가 (기본 30%)
 * - satisfactionWeight: 사용자 만족도 (기본 20%)
 * - latencyWeight: 응답 속도 (기본 10%)
 */
public final class PolicyBanditOptimizer {
    private final Map<String, StrategyStats> strategyStats = new LinkedHashMap<>();
    private final Random random;
    private final double epsilon;

    // Reward function weights (defaults: 0.40, 0.30, 0.20, 0.10)
    private double successWeight = 0.40;
    private double qualityWeight = 0.30;
    private double satisfactionWeight = 0.20;
    private double latencyWeight = 0.10;

    public PolicyBanditOptimizer(double epsilon, long seed) {
        if (epsilon < 0.0 || epsilon > 1.0) {
            throw new IllegalArgumentException("epsilon must be in [0.0, 1.0]");
        }
        this.epsilon = epsilon;
        this.random = new Random(seed);
    }

    public void registerStrategy(String strategyId) {
        Objects.requireNonNull(strategyId, "strategyId");
        strategyStats.computeIfAbsent(strategyId, ignored -> new StrategyStats());
    }

    // Reward weight configuration
    public void setRewardWeights(double success, double quality, double satisfaction, double latency) {
        double sum = success + quality + satisfaction + latency;
        if (sum <= 0.0) {
            throw new IllegalArgumentException("Sum of weights must be positive");
        }
        // Normalize to sum=1.0 for consistency
        this.successWeight = success / sum;
        this.qualityWeight = quality / sum;
        this.satisfactionWeight = satisfaction / sum;
        this.latencyWeight = latency / sum;
    }

    public void resetRewardWeightsToDefaults() {
        setRewardWeights(0.40, 0.30, 0.20, 0.10);
    }

    public double[] getRewardWeights() {
        return new double[]{successWeight, qualityWeight, satisfactionWeight, latencyWeight};
    }

    public String selectStrategy() {
        if (strategyStats.isEmpty()) {
            throw new IllegalStateException("No strategies registered");
        }

        List<String> unexplored = new ArrayList<>();
        for (Map.Entry<String, StrategyStats> entry : strategyStats.entrySet()) {
            if (entry.getValue().impressions == 0) {
                unexplored.add(entry.getKey());
            }
        }

        if (!unexplored.isEmpty()) {
            return unexplored.get(random.nextInt(unexplored.size()));
        }

        if (random.nextDouble() < epsilon) {
            List<String> ids = new ArrayList<>(strategyStats.keySet());
            return ids.get(random.nextInt(ids.size()));
        }

        return bestStrategyByReward();
    }

    public double recordOutcome(AiOutcomeEvent event) {
        Objects.requireNonNull(event, "event");
        registerStrategy(event.getStrategyId());

        // Calculate score using current reward weights
        double reward = scoreOutcomeWithWeights(event, successWeight, qualityWeight, satisfactionWeight, latencyWeight);
        StrategyStats stats = strategyStats.get(event.getStrategyId());
        stats.impressions++;
        if (event.isSuccess()) {
            stats.successCount++;
        }
        stats.totalReward += reward;
        return reward;
    }

    public double getAverageReward(String strategyId) {
        StrategyStats stats = strategyStats.get(strategyId);
        if (stats == null || stats.impressions == 0) {
            return 0.0;
        }
        return stats.totalReward / stats.impressions;
    }

    public double getSuccessRate(String strategyId) {
        StrategyStats stats = strategyStats.get(strategyId);
        if (stats == null || stats.impressions == 0) {
            return 0.0;
        }
        return (double) stats.successCount / stats.impressions;
    }

    public Map<String, StrategyStatsSnapshot> snapshot() {
        Map<String, StrategyStatsSnapshot> out = new LinkedHashMap<>();
        for (Map.Entry<String, StrategyStats> entry : strategyStats.entrySet()) {
            StrategyStats stats = entry.getValue();
            out.put(entry.getKey(), new StrategyStatsSnapshot(
                    stats.impressions,
                    stats.successCount,
                    stats.totalReward,
                    stats.impressions == 0 ? 0.0 : stats.totalReward / stats.impressions
            ));
        }
        return Collections.unmodifiableMap(out);
    }

    public static double scoreOutcome(AiOutcomeEvent event) {
        return scoreOutcomeWithWeights(event, 0.40, 0.30, 0.20, 0.10);
    }

    public static double scoreOutcomeWithWeights(AiOutcomeEvent event,
                                                   double successWeight,
                                                   double qualityWeight,
                                                   double satisfactionWeight,
                                                   double latencyWeight) {
        double successPart = event.isSuccess() ? 1.0 : 0.0;
        double qualityPart = event.getQualityScore() / 100.0;
        double satisfactionPart = (event.getSatisfactionScore() - 1) / 4.0;
        double latencyPart = clamp(1.0 - (event.getLatencyMs() / 2000.0), 0.0, 1.0);

        return successWeight * successPart
                + qualityWeight * qualityPart
                + satisfactionWeight * satisfactionPart
                + latencyWeight * latencyPart;
    }

    private String bestStrategyByReward() {
        String bestId = null;
        double best = Double.NEGATIVE_INFINITY;
        for (Map.Entry<String, StrategyStats> entry : strategyStats.entrySet()) {
            String strategyId = entry.getKey();
            StrategyStats stats = entry.getValue();
            double avg = stats.totalReward / stats.impressions;

            if (avg > best || (avg == best && (bestId == null || strategyId.compareTo(bestId) < 0))) {
                best = avg;
                bestId = strategyId;
            }
        }
        return bestId;
    }

    private static double clamp(double value, double min, double max) {
        return MathUtil.clamp(value, min, max);
    }

    private static final class StrategyStats {
        private long impressions;
        private long successCount;
        private double totalReward;
    }

    public static final class StrategyStatsSnapshot {
        private final long impressions;
        private final long successCount;
        private final double totalReward;
        private final double averageReward;

        public StrategyStatsSnapshot(long impressions, long successCount, double totalReward, double averageReward) {
            this.impressions = impressions;
            this.successCount = successCount;
            this.totalReward = totalReward;
            this.averageReward = averageReward;
        }

        public long getImpressions() {
            return impressions;
        }

        public long getSuccessCount() {
            return successCount;
        }

        public double getTotalReward() {
            return totalReward;
        }

        public double getAverageReward() {
            return averageReward;
        }
    }
}

