package dev.buildpali.core.logic.edit.operation;

import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps a smoothed blocks-per-second rate for a running edit and logs its percent done at trace level.
 */
public class ProgressTracker {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-edit");

    private static final double EMA_ALPHA = 0.25;
    private final AtomicReference<Double> emaBps = new AtomicReference<>(0.0);

    public void updateProgress(int processed, int totalBlocks, long startTime) {
        long elapsedMs = Math.max(1L, System.currentTimeMillis() - startTime);
        double instantBps = processed * 1000.0 / elapsedMs;
        double prev = emaBps.get();
        double next = prev <= 0 ? instantBps : prev * (1.0 - EMA_ALPHA) + instantBps * EMA_ALPHA;
        emaBps.set(next);

        int percent = totalBlocks > 0 ? (int) ((processed * 100L) / totalBlocks) : 0;
        LOG.trace("Progress: {}%", percent);
    }
}
