package dev.buildpali.core.logic.edit.operation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies remaining-tick-time budgeting, minimum floor, vanilla backlog yielding, and rolling overhead clamping.
 */
class TickBudgetTrackerTest {

    private static final long MS = 1_000_000L;

    @Test
    void idleTickUsesConfiguredCap() {
        TickBudgetTracker tracker = new TickBudgetTracker();
        long t0 = 100_000_000L;
        tracker.onTickStart(t0);

        long dedicated = tracker.availableBudgetNanos(t0 + 1 * MS, 40, 0, false);
        assertEquals(40 * MS, dedicated);

        long integrated = tracker.availableBudgetNanos(t0 + 1 * MS, 40, 0, true);
        assertEquals(40 * MS, integrated);
    }

    @Test
    void busyTickShrinksBudgetToStayWithin50msTick() {
        TickBudgetTracker tracker = new TickBudgetTracker();
        long t0 = 100_000_000L;
        tracker.onTickStart(t0);

        // 25 ms already spent in tick before edits; integrated safety margin is 6 ms -> 50 - 25 - 6 = 19 ms.
        long integrated = tracker.availableBudgetNanos(t0 + 25 * MS, 40, 0, true);
        assertEquals(19 * MS, integrated);

        // Dedicated safety margin is 4 ms -> 50 - 25 - 4 = 21 ms.
        TickBudgetTracker ded = new TickBudgetTracker();
        ded.onTickStart(t0);
        assertEquals(21 * MS, ded.availableBudgetNanos(t0 + 25 * MS, 40, 0, false));
    }

    @Test
    void overloadedTickGrantsFloorOnceThenStopsForThatTick() {
        TickBudgetTracker tracker = new TickBudgetTracker();
        long t0 = 100_000_000L;
        tracker.onTickStart(t0);

        // 60 ms elapsed (> 50 ms): still grants MIN_FLOOR_MS (2 ms) so progress never stalls.
        long first = tracker.availableBudgetNanos(t0 + 60 * MS, 40, 0, true);
        assertEquals(TickBudgetTracker.MIN_FLOOR_NS, first);

        // Once the 2 ms floor is spent in this tick, no more budget is granted until next tick.
        tracker.recordEditSpent(TickBudgetTracker.MIN_FLOOR_NS);
        long second = tracker.availableBudgetNanos(t0 + 62 * MS, 40, 0, true);
        assertEquals(0L, second);
    }

    @Test
    void vanillaBacklogYieldsHeadroom() {
        TickBudgetTracker tracker = new TickBudgetTracker();
        long t0 = 100_000_000L;
        tracker.onTickStart(t0);

        // Elapsed 20 ms, dedicated margin 4 ms -> raw remaining = 26 ms.
        // backlog >= 8 halves headroom above 2 ms floor: 2 + (26 - 2) / 2 = 14 ms.
        assertEquals(14 * MS, tracker.availableBudgetNanos(t0 + 20 * MS, 40, 8, false));

        // backlog >= 32 drops straight to 2 ms floor.
        assertEquals(TickBudgetTracker.MIN_FLOOR_NS, tracker.availableBudgetNanos(t0 + 20 * MS, 40, 32, false));
    }

    @Test
    void rollingOverheadReducesNextTickAndDecaysOverQuietTicks() {
        TickBudgetTracker tracker = new TickBudgetTracker();
        long t0 = 100_000_000L;
        tracker.onTickStart(t0);

        long allowed = tracker.availableBudgetNanos(t0 + 10 * MS, 40, 0, false);
        assertEquals(36 * MS, allowed); // 50 - 10 - 4 = 36 ms
        // Indivisible section overrun: spent 46 ms (10 ms over allowed 36 ms) and total tick ran 56 ms (6 ms over 50 ms).
        tracker.recordEditSpent(46 * MS);

        long t1 = t0 + 56 * MS;
        tracker.onTickStart(t1);
        assertEquals(10 * MS, tracker.averageOverheadNanos());
        // With 10 ms average overhead and 10 ms elapsed: 50 - 10 - 4 - 10 = 26 ms.
        assertEquals(26 * MS, tracker.availableBudgetNanos(t1 + 10 * MS, 40, 0, false));

        // Quiet ticks with no edit work fill the 8-tick window and decay average overhead back to 0.
        for (int i = 0; i < TickBudgetTracker.OVERHEAD_WINDOW; i++) {
            t1 += 50 * MS;
            tracker.onTickStart(t1);
        }
        assertEquals(0L, tracker.averageOverheadNanos());
        assertEquals(36 * MS, tracker.availableBudgetNanos(t1 + 10 * MS, 40, 0, false));
    }
}
