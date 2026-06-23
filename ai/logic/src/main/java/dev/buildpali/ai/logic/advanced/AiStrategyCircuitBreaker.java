package dev.buildpali.ai.logic.advanced;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-strategy circuit breaker used to isolate repeated failures.
 *
 * <p>State transitions:
 * <ul>
 *   <li>CLOSED -> OPEN when consecutive failures reach `failureThreshold`.</li>
 *   <li>OPEN -> HALF_OPEN after `cooldownMs` elapses.</li>
 *   <li>HALF_OPEN -> CLOSED on success.</li>
 *   <li>HALF_OPEN -> OPEN on failure (cooldown timer resets).</li>
 * </ul>
 */
public final class AiStrategyCircuitBreaker {

    /** Circuit breaker state. */
    public enum State {
        /** Normal operation. */
        CLOSED,
        /** Blocked while waiting for cooldown. */
        OPEN,
        /** Probe state: allow trial requests and transition by outcome. */
        HALF_OPEN
    }

    private static final int DEFAULT_FAILURE_THRESHOLD = 5;
    private static final long DEFAULT_COOLDOWN_MS = 30_000L; // 30s

    private final int failureThreshold;
    private final long cooldownMs;
    private final Map<String, StrategyCircuit> circuits = new ConcurrentHashMap<>();

    public AiStrategyCircuitBreaker() {
        this(DEFAULT_FAILURE_THRESHOLD, DEFAULT_COOLDOWN_MS);
    }

    public AiStrategyCircuitBreaker(int failureThreshold, long cooldownMs) {
        if (failureThreshold < 1) {
            throw new IllegalArgumentException("failureThreshold must be >= 1");
        }
        if (cooldownMs < 0) {
            throw new IllegalArgumentException("cooldownMs must be >= 0");
        }
        this.failureThreshold = failureThreshold;
        this.cooldownMs = cooldownMs;
    }

    /**
     * Returns whether the strategy is currently allowed to execute.
     */
    public boolean isAllowed(String strategyId) {
        StrategyCircuit circuit = circuits.get(strategyId);
        if (circuit == null) {
            return true;
        }
        return circuit.isAllowed(cooldownMs);
    }

    /**
     * Records a successful outcome.
     */
    public void recordSuccess(String strategyId) {
        getOrCreate(strategyId).onSuccess();
    }

    /**
     * Records a failed outcome.
     */
    public void recordFailure(String strategyId) {
        getOrCreate(strategyId).onFailure(failureThreshold, cooldownMs);
    }

    /**
     * Returns the current circuit state for a strategy.
     */
    public State getState(String strategyId) {
        StrategyCircuit circuit = circuits.get(strategyId);
        if (circuit == null) {
            return State.CLOSED;
        }
        return circuit.getState(cooldownMs);
    }

    /**
     * Returns IDs of strategies that are still blocked (OPEN state).
     */
    public List<String> getOpenStrategies() {
        List<String> open = new ArrayList<>();
        for (Map.Entry<String, StrategyCircuit> entry : circuits.entrySet()) {
            if (!entry.getValue().isAllowed(cooldownMs)) {
                open.add(entry.getKey());
            }
        }
        return open;
    }

    /**
     * Resets the circuit for a strategy to initial CLOSED state.
     */
    public void reset(String strategyId) {
        StrategyCircuit circuit = circuits.get(strategyId);
        if (circuit != null) {
            circuit.reset();
        }
    }

    /**
     * Resets all strategy circuits.
     */
    public void resetAll() {
        for (StrategyCircuit c : circuits.values()) {
            c.reset();
        }
    }

    /**
     * Returns the configured failure threshold.
     */
    public int getFailureThreshold() {
        return failureThreshold;
    }

    /**
     * Returns the configured cooldown in milliseconds.
     */
    public long getCooldownMs() {
        return cooldownMs;
    }

    private StrategyCircuit getOrCreate(String strategyId) {
        return circuits.computeIfAbsent(strategyId, k -> new StrategyCircuit());
    }

    private static final class StrategyCircuit {
        private int consecutiveFailures = 0;
        private long openedAtMs = 0L;
        private boolean isOpen = false;

        synchronized void onSuccess() {
            consecutiveFailures = 0;
            isOpen = false;
        }

        synchronized void onFailure(int threshold, long cooldownMs) {
            consecutiveFailures++;
            if (!isOpen && consecutiveFailures >= threshold) {
                // CLOSED -> OPEN
                isOpen = true;
                openedAtMs = System.currentTimeMillis();
            } else if (isOpen && System.currentTimeMillis() - openedAtMs >= cooldownMs) {
                // HALF_OPEN failure -> OPEN again, reset cooldown timer
                openedAtMs = System.currentTimeMillis();
            }
        }

        synchronized boolean isAllowed(long cooldownMs) {
            if (!isOpen) {
                return true;
            }
            // Cooldown elapsed -> HALF_OPEN probe is allowed
            return System.currentTimeMillis() - openedAtMs >= cooldownMs;
        }

        synchronized State getState(long cooldownMs) {
            if (!isOpen) {
                return State.CLOSED;
            }
            if (System.currentTimeMillis() - openedAtMs >= cooldownMs) {
                return State.HALF_OPEN;
            }
            return State.OPEN;
        }

        synchronized int getConsecutiveFailures() {
            return consecutiveFailures;
        }

        synchronized void reset() {
            consecutiveFailures = 0;
            isOpen = false;
            openedAtMs = 0L;
        }
    }
}


