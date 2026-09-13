package dev.buildpali.core.platform.fabric.v1_21_1.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A job's speed for its ETA: measured from its writes, never guessed. */
class SpeedEstimatorTest {

    @Test
    void noSpeedUntilHalfASecondOfWrites() {
        SpeedEstimator s = new SpeedEstimator();
        assertEquals(0.0, s.updateAndGet(0, 0));
        assertEquals(0.0, s.updateAndGet(0, 2000), "still working out its blocks: nothing placed");
        assertEquals(0.0, s.updateAndGet(10_000, 2100));
        assertEquals(0.0, s.updateAndGet(40_000, 2400));
        assertEquals("--:--", SpeedEstimator.formatEta(1_000_000, s.updateAndGet(55_000, 2500)));
        // it used to start at 1.6M blocks/s: a 1M-block job said 00:01 as it began
    }

    @Test
    void theTimeBeforeTheFirstBlockIsNotSlowness() {
        SpeedEstimator s = new SpeedEstimator();
        for (long t = 0; t <= 2000; t += 100) s.updateAndGet(0, t);   // 2 s to work out a replace's blocks
        double bps = 0;
        for (long t = 2100; t <= 3100; t += 100) bps = s.updateAndGet((t - 2000) * 150, t);   // then 150k/s
        assertEquals(150_000, bps, 1_000);
        assertEquals("00:06", SpeedEstimator.formatEta(1_000_000 - 165_000, bps));
    }

    @Test
    void burstsBetweenQuietSpellsReadAsTheirAverage() {
        // the edit hands over 50k blocks at a time: placed jumps, then sits
        SpeedEstimator s = new SpeedEstimator();
        double bps = 0;
        for (long t = 0; t <= 6000; t += 100) {
            long placed = 50_000 * (1 + t / 400);
            bps = s.updateAndGet(placed, t);
            if (t >= 1500) assertTrue(bps > 90_000 && bps < 170_000, "at " + t + " ms: " + bps);
        }
        assertEquals(125_000, bps, 25_000);
    }

    @Test
    void aJobThatStopsPlacingLosesItsSpeed() {
        SpeedEstimator s = new SpeedEstimator();
        for (long t = 0; t <= 3000; t += 100) s.updateAndGet(1 + t * 100, t);
        double bps = 0;
        for (long t = 3100; t <= 9000; t += 100) bps = s.updateAndGet(300_001, t);
        assertEquals(0.0, bps, 1e-9);
        assertEquals("--:--", SpeedEstimator.formatEta(10, bps));
    }

    @Test
    void etaAndSpeedRead() {
        assertEquals("00:00", SpeedEstimator.formatEta(0, 0));
        assertEquals("01:40", SpeedEstimator.formatEta(10_000, 100));
        assertEquals("1:00:00", SpeedEstimator.formatEta(360_000, 100));
        assertEquals("-", SpeedEstimator.formatSpeed(0));
        assertEquals("950", SpeedEstimator.formatSpeed(950));
        assertEquals("152k", SpeedEstimator.formatSpeed(152_340));
        assertEquals("1.2M", SpeedEstimator.formatSpeed(1_234_000));
    }
}
