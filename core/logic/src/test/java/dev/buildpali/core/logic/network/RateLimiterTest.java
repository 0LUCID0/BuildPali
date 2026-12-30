package dev.buildpali.core.logic.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A flood gets the burst and then the rate, whatever it sends; a normal sender is never refused. */
class RateLimiterTest {

    private static int passed(RateLimiter limit, Object sender, int requests, int cost, long from, long everyMs) {
        int ok = 0;
        for (int i = 0; i < requests; i++) if (limit.take(sender, cost, from + i * everyMs)) ok++;
        return ok;
    }

    @Test
    void aFloodGetsTheBurstThenTheRate() {
        RateLimiter limit = new RateLimiter(40, 20);
        assertEquals(40, passed(limit, "a", 1000, 1, 0, 0));
        assertEquals(20, passed(limit, "a", 1000, 1, 1000, 0));
        assertFalse(limit.take("a", 1, 1010));
    }

    @Test
    void sendersDoNotShare() {
        RateLimiter limit = new RateLimiter(5, 1);
        passed(limit, "a", 100, 1, 0, 0);
        assertTrue(limit.take("b", 1, 0));
    }

    @Test
    void aHeavyRequestTakesMoreAndOneAboveTheBurstIsNotStuckForEver() {
        RateLimiter limit = new RateLimiter(100, 10);
        assertEquals(2, passed(limit, "a", 10, 40, 0, 0));
        assertTrue(limit.take("b", 5000, 0));
        assertFalse(limit.take("b", 1, 0));
    }

    @Test
    void atTheRateNothingIsRefused() {
        assertEquals(500, passed(new RateLimiter(5, 20), "a", 500, 1, 0, 50));
    }
}
