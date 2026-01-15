package dev.buildpali.core.platform.fabric.v1_21_1.command;

/**
 * Adaptive speed estimator using exponential moving average.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public final class SpeedEstimator {
    private final double alpha;
    private double emaBps;
    private long lastTimeMs;
    private int lastCompleted;

    public SpeedEstimator(double alpha, double initialBps) {
        this.alpha = alpha;
        this.emaBps = initialBps > 0 ? initialBps : 0.0;
        this.lastTimeMs = System.currentTimeMillis();
        this.lastCompleted = 0;
    }

    public synchronized double updateAndGet(int completed) {
        long now = System.currentTimeMillis();
        long dt = now - lastTimeMs;
        int delta = completed - lastCompleted;
        if (dt > 0 && delta >= 0) {
            double instBps = (delta * 1000.0) / (double) dt;
            if (emaBps <= 0) emaBps = instBps;
            else emaBps = alpha * instBps + (1.0 - alpha) * emaBps;
            lastTimeMs = now;
            lastCompleted = completed;
        }
        return emaBps <= 0 ? 0.0 : emaBps;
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

    public static String formatEta(long remainingBlocks, double emaBps) {
        if (remainingBlocks <= 0) return "00:00";
        if (emaBps <= 0) return "--:--";
        double seconds = remainingBlocks / emaBps;
        int s = (int) Math.max(0, Math.round(seconds));
        int mm = s / 60;
        int ss = s % 60;
        return String.format("%02d:%02d", mm, ss);
    }
}

