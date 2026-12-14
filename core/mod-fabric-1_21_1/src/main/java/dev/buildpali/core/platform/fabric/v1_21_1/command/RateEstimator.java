package dev.buildpali.core.platform.fabric.v1_21_1.command;

import java.util.ArrayDeque;

/**
 * A job's write rate: blocks placed per second over the last few seconds of its writes, for its ETA.
 * <p>
 * It was an average that started at a made-up 1.6M blocks/s and moved a fifth of the way to each 100 ms reading:
 * the first seconds of every job said it was nearly done, and a reading between two bursts of batches (the edit's
 * blocks come in 50k at a time) threw it the other way. The window starts at the first block placed, so the
 * time an edit takes to work out its blocks isn't counted as slowness; until it has lasted half a second there is
 * no rate reading, and the ETA says so.
 */
public final class RateEstimator {
    /** Readings this far back make the rate. */
    static final long WINDOW_MS = 3000;
    /** Less than this measured: no rate yet. */
    static final long MIN_SPAN_MS = 500;

    private final ArrayDeque<long[]> samples = new ArrayDeque<>();   // {time ms, blocks placed}

    public synchronized double updateAndGet(long completed) {
        return updateAndGet(completed, System.currentTimeMillis());
    }

    /** Takes a reading of blocks placed so far; returns blocks per second, 0 while not known. */
    public synchronized double updateAndGet(long completed, long nowMs) {
        if (completed <= 0) return 0.0;   // nothing placed yet: the edit is still working out its blocks
        long[] last = samples.peekLast();
        if (last == null || completed != last[1] || nowMs - last[0] >= WINDOW_MS / 2) {
            samples.addLast(new long[]{nowMs, completed});
        }
        while (samples.size() > 2 && nowMs - samples.peekFirst()[0] > WINDOW_MS) samples.pollFirst();
        long[] first = samples.peekFirst();
        long span = nowMs - first[0];
        if (span < MIN_SPAN_MS) return 0.0;
        return Math.max(0, completed - first[1]) * 1000.0 / span;
    }

    public static double computeDesiredBps(double emaBps, int tickTimeBudgetMs, int fallbackBps) {
        if (emaBps <= 0) return Math.max(1, fallbackBps);
        double processingFraction = tickTimeBudgetMs / 50.0;
        double desiredBps = emaBps * processingFraction;
        if (Double.isNaN(desiredBps) || Double.isInfinite(desiredBps) || desiredBps < 1) {
            return Math.max(1, fallbackBps);
        }
        return desiredBps;
    }

    public static String formatEta(long remainingBlocks, double bps) {
        if (remainingBlocks <= 0) return "00:00";
        if (bps <= 0) return "--:--";
        long s = Math.max(0, Math.round(remainingBlocks / bps));
        if (s >= 3600) return String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    /** 152k, 1.2M: a rate for the action bar. */
    public static String formatRate(double bps) {
        if (bps <= 0) return "-";
        if (bps >= 1_000_000) return String.format("%.1fM", bps / 1_000_000);
        if (bps >= 1_000) return String.format("%.0fk", bps / 1_000);
        return String.valueOf(Math.round(bps));
    }
}
