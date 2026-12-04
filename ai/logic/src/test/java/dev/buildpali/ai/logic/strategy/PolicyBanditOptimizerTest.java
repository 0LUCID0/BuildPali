package dev.buildpali.ai.logic.strategy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins strategy scoring rewarding good fast results, the bandit learning the better strategy, and the capped event window. */
class PolicyBanditOptimizerTest {

    @Test
    void scoreOutcome_shouldRewardHighQualitySuccessfulLowLatencyEvent() {
        AiOutcomeEvent strong = new AiOutcomeEvent("p1", "a", true, 250, 95, 5, 1L);
        AiOutcomeEvent weak = new AiOutcomeEvent("p1", "b", false, 1800, 40, 1, 2L);

        double strongScore = PolicyBanditOptimizer.scoreOutcome(strong);
        double weakScore = PolicyBanditOptimizer.scoreOutcome(weak);

        assertTrue(strongScore > weakScore);
        assertTrue(strongScore <= 1.0);
        assertTrue(weakScore >= 0.0);
    }

    @Test
    void optimizer_shouldLearnBetterStrategyFromOutcomes() {
        PolicyBanditOptimizer optimizer = new PolicyBanditOptimizer(0.10, 7L);
        optimizer.registerStrategy("good");
        optimizer.registerStrategy("bad");

        long ts = 1000L;
        for (int i = 0; i < 500; i++) {
            String selected = optimizer.selectStrategy();
            AiOutcomeEvent event;
            if ("good".equals(selected)) {
                event = new AiOutcomeEvent("p2", "good", true, 280, 90, 5, ts + i);
            } else {
                event = new AiOutcomeEvent("p2", "bad", false, 1700, 45, 2, ts + i);
            }
            optimizer.recordOutcome(event);
        }

        assertTrue(optimizer.getAverageReward("good") > optimizer.getAverageReward("bad"));
        assertTrue(optimizer.getSuccessRate("good") > optimizer.getSuccessRate("bad"));
    }

    @Test
    void orchestrator_shouldCapRecentEventsWindow() {
        PolicyBanditOptimizer optimizer = new PolicyBanditOptimizer(0.0, 9L);
        optimizer.registerStrategy("x");

        AiStrategyLearningOrchestrator orchestrator = new AiStrategyLearningOrchestrator(optimizer, 20);
        for (int i = 0; i < 50; i++) {
            orchestrator.ingestOutcome(new AiOutcomeEvent("p", "x", i % 2 == 0, 300, 80, 4, i));
        }

        assertEquals(20, orchestrator.recentEventCount());
        assertTrue(orchestrator.rollingSuccessRate() >= 0.0);
        assertTrue(orchestrator.rollingSuccessRate() <= 1.0);
    }
}

