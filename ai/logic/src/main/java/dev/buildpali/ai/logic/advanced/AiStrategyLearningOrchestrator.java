package dev.buildpali.ai.logic.advanced;

import java.util.*;
import java.util.Map;

/**
 * Phase 10 orchestrator: online learning loop over strategy outcomes.
 *
 * Tracks recent events, calculates rolling statistics, and exposes strategy performance metrics.
 * Integrates `AiStrategyCircuitBreaker` to temporarily block strategies with repeated failures.
 */
public final class AiStrategyLearningOrchestrator {
    private final PolicyBanditOptimizer optimizer;
    private final Deque<AiOutcomeEvent> recentEvents;
    private final int maxRecentEvents;
    private final AiStrategyCircuitBreaker circuitBreaker;

    public AiStrategyLearningOrchestrator(PolicyBanditOptimizer optimizer, int maxRecentEvents) {
        this.optimizer = Objects.requireNonNull(optimizer, "optimizer");
        this.maxRecentEvents = Math.max(10, maxRecentEvents);
        this.recentEvents = new ArrayDeque<>(this.maxRecentEvents);
        this.circuitBreaker = new AiStrategyCircuitBreaker();
    }

    /**
     * Recommends the next strategy, skipping blocked strategies when possible.
     */
    public String recommendNextStrategy() {
        String selected = optimizer.selectStrategy();

        if (circuitBreaker.isAllowed(selected)) {
            return selected;
        }

        // Fallback path: choose the highest-reward strategy that is currently allowed.
        Map<String, PolicyBanditOptimizer.StrategyStatsSnapshot> snap = optimizer.snapshot();
        String bestAllowed = null;
        double bestReward = Double.NEGATIVE_INFINITY;

        for (Map.Entry<String, PolicyBanditOptimizer.StrategyStatsSnapshot> entry : snap.entrySet()) {
            String id = entry.getKey();
            if (!circuitBreaker.isAllowed(id)) {
                continue;
            }
            double reward = entry.getValue().getAverageReward();
            if (bestAllowed == null || reward > bestReward) {
                bestAllowed = id;
                bestReward = reward;
            }
        }

        if (bestAllowed != null) {
            return bestAllowed;
        }

        // If all strategies are blocked, reset circuits and return the original selection.
        circuitBreaker.resetAll();
        return selected;
    }

    public double ingestOutcome(AiOutcomeEvent event) {
        double reward = optimizer.recordOutcome(event);
        recentEvents.addLast(event);
        while (recentEvents.size() > maxRecentEvents) {
            recentEvents.removeFirst();
        }

        // Update circuit breaker state from the latest outcome.
        if (event.isSuccess()) {
            circuitBreaker.recordSuccess(event.getStrategyId());
        } else {
            circuitBreaker.recordFailure(event.getStrategyId());
        }

        return reward;
    }

    public double rollingSuccessRate() {
        if (recentEvents.isEmpty()) {
            return 0.0;
        }

        long successCount = 0;
        for (AiOutcomeEvent event : recentEvents) {
            if (event.isSuccess()) {
                successCount++;
            }
        }
        return (double) successCount / recentEvents.size();
    }

    public int recentEventCount() {
        return recentEvents.size();
    }

    /**
     * Rolling p95 latency(ms) over recent events.
     * Returns 0 when no events are present.
     */
    public double rollingLatencyP95Ms() {
        if (recentEvents.isEmpty()) {
            return 0.0;
        }

        ArrayList<Integer> latencies = new ArrayList<>(recentEvents.size());
        for (AiOutcomeEvent event : recentEvents) {
            latencies.add(Math.max(0, event.getLatencyMs()));
        }
        Collections.sort(latencies);

        int n = latencies.size();
        int index = (int) Math.ceil(n * 0.95) - 1;
        if (index < 0) {
            index = 0;
        } else if (index >= n) {
            index = n - 1;
        }
        return latencies.get(index);
    }

    public PolicyBanditOptimizer getOptimizer() {
        return optimizer;
    }

    /**
     * Returns the circuit breaker instance for status checks and manual resets.
     */
    public AiStrategyCircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }

    /**
     * Get performance report for all strategies.
     * @return map of strategy ID -> performance metrics
     */
    public Map<String, StrategyPerformance> getStrategyPerformanceReport() {
        Map<String, StrategyPerformance> report = new LinkedHashMap<>();
        Map<String, PolicyBanditOptimizer.StrategyStatsSnapshot> snapshot = optimizer.snapshot();

        for (Map.Entry<String, PolicyBanditOptimizer.StrategyStatsSnapshot> entry : snapshot.entrySet()) {
            String strategyId = entry.getKey();
            PolicyBanditOptimizer.StrategyStatsSnapshot stats = entry.getValue();
            report.put(strategyId, new StrategyPerformance(
                    strategyId,
                    stats.getImpressions(),
                    stats.getSuccessCount(),
                    stats.getImpressions() == 0 ? 0.0 : (double) stats.getSuccessCount() / stats.getImpressions(),
                    stats.getAverageReward()
            ));
        }
        return report;
    }

    /**
     * Find the best-performing strategy.
     */
    public StrategyPerformance getBestStrategy() {
        Map<String, StrategyPerformance> report = getStrategyPerformanceReport();
        StrategyPerformance best = null;
        for (StrategyPerformance perf : report.values()) {
            if (best == null || perf.averageReward > best.averageReward) {
                best = perf;
            }
        }
        return best;
    }

    /**
     * Strategy performance metrics snapshot.
     */
    public static final class StrategyPerformance {
        public final String strategyId;
        public final long impressions;
        public final long successCount;
        public final double successRate;
        public final double averageReward;

        public StrategyPerformance(String strategyId, long impressions, long successCount, double successRate, double averageReward) {
            this.strategyId = strategyId;
            this.impressions = impressions;
            this.successCount = successCount;
            this.successRate = successRate;
            this.averageReward = averageReward;
        }

        @Override
        public String toString() {
            return String.format("%s: %d tries, %.1f%% success, avg reward=%.3f",
                    strategyId, impressions, successRate * 100, averageReward);
        }
    }
}


