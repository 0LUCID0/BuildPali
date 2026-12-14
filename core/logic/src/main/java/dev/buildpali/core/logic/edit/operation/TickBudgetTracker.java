package dev.buildpali.core.logic.edit.operation;

/**
 * Tracks the remaining server-tick time (50 ms minus elapsed tick work, safety margin, and rolling side-effect
 * overhead) within a configured upper bound and minimum floor so edits yield automatically on busy ticks.
 */
public final class TickBudgetTracker {

    public static final long TICK_PERIOD_NS = 50_000_000L;
    public static final int MIN_FLOOR_MS = 2;
    public static final long MIN_FLOOR_NS = MIN_FLOOR_MS * 1_000_000L;
    public static final long SAFETY_MARGIN_DEDICATED_NS = 4_000_000L;
    public static final long SAFETY_MARGIN_INTEGRATED_NS = 6_000_000L;
    public static final int BACKLOG_YIELD_THRESHOLD = 8;
    public static final int BACKLOG_HEAVY_THRESHOLD = 32;
    public static final int OVERHEAD_WINDOW = 8;
    public static final long MAX_OVERHEAD_NS = 15_000_000L;

    private final long[] overheadSamples = new long[OVERHEAD_WINDOW];
    private int overheadIndex;
    private int overheadCount;

    private boolean tickActive;
    private long tickStartNs;
    private long editSpentThisTickNs;
    private long lastAllowedThisTickNs;

    public synchronized void onTickStart(long nowNs) {
        if (tickActive) {
            long sample = 0L;
            if (editSpentThisTickNs > 0L) {
                long tickOverrun = Math.max(0L, (nowNs - tickStartNs) - TICK_PERIOD_NS);
                long budgetOverrun = Math.max(0L, editSpentThisTickNs - lastAllowedThisTickNs);
                sample = Math.min(MAX_OVERHEAD_NS, Math.max(tickOverrun, budgetOverrun));
            }
            overheadSamples[overheadIndex] = sample;
            overheadIndex = (overheadIndex + 1) % OVERHEAD_WINDOW;
            if (overheadCount < OVERHEAD_WINDOW) {
                overheadCount++;
            }
        }
        tickStartNs = nowNs;
        editSpentThisTickNs = 0L;
        lastAllowedThisTickNs = 0L;
        tickActive = true;
    }

    public synchronized long availableBudgetNanos(long nowNs, int capMs, int pendingVanillaTasks, boolean integrated) {
        long capNs = EditTickBudget.clamp(capMs) * 1_000_000L;
        long floorNs = Math.min(MIN_FLOOR_NS, capNs);
        long floorLeftNs = Math.max(0L, floorNs - editSpentThisTickNs);
        long capLeftNs = Math.max(0L, capNs - editSpentThisTickNs);
        if (capLeftNs <= 0L) {
            return 0L;
        }
        if (!tickActive) {
            return capLeftNs;
        }
        long elapsedNs = Math.max(0L, nowNs - tickStartNs);
        long marginNs = integrated ? SAFETY_MARGIN_INTEGRATED_NS : SAFETY_MARGIN_DEDICATED_NS;
        long remainingNs = TICK_PERIOD_NS - elapsedNs - marginNs - averageOverheadNanos();
        if (pendingVanillaTasks >= BACKLOG_HEAVY_THRESHOLD) {
            remainingNs = floorLeftNs;
        } else if (pendingVanillaTasks >= BACKLOG_YIELD_THRESHOLD && remainingNs > floorLeftNs) {
            remainingNs = floorLeftNs + (remainingNs - floorLeftNs) / 2L;
        }
        long allowed = Math.max(floorLeftNs, Math.min(capLeftNs, remainingNs));
        lastAllowedThisTickNs = Math.max(lastAllowedThisTickNs, editSpentThisTickNs + allowed);
        return allowed;
    }

    public synchronized void recordEditSpent(long spentNs) {
        if (spentNs > 0L) {
            editSpentThisTickNs += spentNs;
        }
    }

    public synchronized long averageOverheadNanos() {
        if (overheadCount == 0) {
            return 0L;
        }
        long sum = 0L;
        for (int i = 0; i < overheadCount; i++) {
            sum += overheadSamples[i];
        }
        return sum / overheadCount;
    }

    public synchronized void reset() {
        for (int i = 0; i < overheadSamples.length; i++) {
            overheadSamples[i] = 0L;
        }
        overheadIndex = 0;
        overheadCount = 0;
        tickActive = false;
        tickStartNs = 0L;
        editSpentThisTickNs = 0L;
        lastAllowedThisTickNs = 0L;
    }
}
