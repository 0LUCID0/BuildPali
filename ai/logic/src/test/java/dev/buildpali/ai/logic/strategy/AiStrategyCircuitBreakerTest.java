package dev.buildpali.ai.logic.strategy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for strategy circuit breaker behavior.
 */
class AiStrategyCircuitBreakerTest {

    @Test
    void closedByDefault() {
        AiStrategyCircuitBreaker cb = new AiStrategyCircuitBreaker(3, 1000L);
        assertEquals(AiStrategyCircuitBreaker.State.CLOSED, cb.getState("baseline"));
        assertTrue(cb.isAllowed("baseline"));
    }

    @Test
    void opensAfterThresholdFailures() {
        AiStrategyCircuitBreaker cb = new AiStrategyCircuitBreaker(3, 60_000L);

        cb.recordFailure("baseline");
        cb.recordFailure("baseline");
        assertEquals(AiStrategyCircuitBreaker.State.CLOSED, cb.getState("baseline")); // threshold not reached yet

        cb.recordFailure("baseline");
        assertEquals(AiStrategyCircuitBreaker.State.OPEN, cb.getState("baseline")); // threshold reached
        assertFalse(cb.isAllowed("baseline"));
    }

    @Test
    void closesOnSuccessAfterHalfOpen() throws InterruptedException {
        AiStrategyCircuitBreaker cb = new AiStrategyCircuitBreaker(1, 50L); // 50ms cooldown

        cb.recordFailure("cot");
        assertEquals(AiStrategyCircuitBreaker.State.OPEN, cb.getState("cot"));

        Thread.sleep(60L); // cooldown elapsed -> HALF_OPEN
        assertEquals(AiStrategyCircuitBreaker.State.HALF_OPEN, cb.getState("cot"));
        assertTrue(cb.isAllowed("cot")); // probe call allowed

        cb.recordSuccess("cot");
        assertEquals(AiStrategyCircuitBreaker.State.CLOSED, cb.getState("cot")); // success -> CLOSED
    }

    @Test
    void reopensOnFailureInHalfOpen() throws InterruptedException {
        AiStrategyCircuitBreaker cb = new AiStrategyCircuitBreaker(1, 50L);

        cb.recordFailure("fewshot");
        Thread.sleep(60L);
        assertEquals(AiStrategyCircuitBreaker.State.HALF_OPEN, cb.getState("fewshot"));

        cb.recordFailure("fewshot"); // HALF_OPEN failure -> OPEN again
        assertEquals(AiStrategyCircuitBreaker.State.OPEN, cb.getState("fewshot"));
    }

    @Test
    void resetAllClearsAllCircuits() {
        AiStrategyCircuitBreaker cb = new AiStrategyCircuitBreaker(1, 60_000L);
        cb.recordFailure("baseline");
        cb.recordFailure("cot");

        assertEquals(AiStrategyCircuitBreaker.State.OPEN, cb.getState("baseline"));
        assertEquals(AiStrategyCircuitBreaker.State.OPEN, cb.getState("cot"));

        cb.resetAll();

        assertEquals(AiStrategyCircuitBreaker.State.CLOSED, cb.getState("baseline"));
        assertEquals(AiStrategyCircuitBreaker.State.CLOSED, cb.getState("cot"));
        assertTrue(cb.getOpenStrategies().isEmpty());
    }

    @Test
    void getOpenStrategiesReturnsBlockedOnly() {
        AiStrategyCircuitBreaker cb = new AiStrategyCircuitBreaker(1, 60_000L);
        cb.recordFailure("baseline");

        List<String> open = cb.getOpenStrategies();
        assertEquals(1, open.size());
        assertEquals("baseline", open.get(0));
    }
}


