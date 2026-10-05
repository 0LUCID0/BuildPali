package dev.buildpali.ai.logic.advanced;

import java.util.Map;

/**
 * Tiny runner to smoke-test policy learning outside Minecraft runtime.
 */
public final class AiStrategyDemoRunner {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");
    private AiStrategyDemoRunner() {
    }

    public static void main(String[] args) {
        PolicyBanditOptimizer optimizer = new PolicyBanditOptimizer(0.15, 42L);
        optimizer.registerStrategy("baseline");
        optimizer.registerStrategy("cot");
        optimizer.registerStrategy("fewshot");

        AiStrategyLearningOrchestrator orchestrator = new AiStrategyLearningOrchestrator(optimizer, 200);

        long now = System.currentTimeMillis();
        for (int i = 0; i < 300; i++) {
            String strategy = orchestrator.recommendNextStrategy();
            AiOutcomeEvent event = synthesizeEvent("demo-player", strategy, now + i);
            orchestrator.ingestOutcome(event);
        }

        LOG.info("=== Phase 10 Demo Result ===");
        LOG.info("{}", "Recommended best strategy: " + orchestrator.recommendNextStrategy());
        LOG.info("{}", String.format("Rolling success rate: %.2f%%", orchestrator.rollingSuccessRate() * 100.0));
        for (Map.Entry<String, PolicyBanditOptimizer.StrategyStatsSnapshot> entry : optimizer.snapshot().entrySet()) {
            PolicyBanditOptimizer.StrategyStatsSnapshot stats = entry.getValue();
            LOG.info("{}", String.format("%s -> impressions=%d success=%d avgReward=%.4f",
                    entry.getKey(),
                    stats.getImpressions(),
                    stats.getSuccessCount(),
                    stats.getAverageReward()));
        }
    }

    private static AiOutcomeEvent synthesizeEvent(String playerId, String strategyId, long timestampMs) {
        if ("fewshot".equals(strategyId)) {
            return new AiOutcomeEvent(playerId, strategyId, true, 320, 92, 5, timestampMs);
        }
        if ("cot".equals(strategyId)) {
            return new AiOutcomeEvent(playerId, strategyId, true, 520, 84, 4, timestampMs);
        }
        return new AiOutcomeEvent(playerId, strategyId, false, 1500, 58, 2, timestampMs);
    }
}


