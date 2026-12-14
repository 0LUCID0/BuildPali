package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchQueue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks batch throughput metrics, per-source statistics, and global running average blocks-per-second.
 */
public final class BatchStatsTracker {

    public static final long FALLBACK_BPS = 50_000L;
    private static final AtomicLong globalAverageBps = new AtomicLong(0);
    private static final AtomicLong globalSampleCount = new AtomicLong(0);

    private BatchStatsTracker() {}

    public static long getGlobalAverageBps() {
        return globalAverageBps.get();
    }

    public static void updateGlobalBps(long processedBlocks, long processingTimeMs) {
        long observedBps = processingTimeMs > 0 ? Math.round((processedBlocks * 1000.0) / (double) processingTimeMs) : 0L;

        while (true) {
            long samples = globalSampleCount.get();
            long currentAvg = globalAverageBps.get();
            long newSamples = samples + 1;
            long newAvg = (currentAvg * samples + observedBps) / newSamples;
            if (globalAverageBps.compareAndSet(currentAvg, newAvg)) {
                globalSampleCount.compareAndSet(samples, newSamples);
                break;
            }
        }
    }

    public static class SourceStats implements BatchQueue.BatchStats {
        private final AtomicInteger queuedCount = new AtomicInteger(0);
        private final AtomicInteger activeCount = new AtomicInteger(0);
        private final AtomicInteger totalBlocksQueued = new AtomicInteger(0);
        private final AtomicInteger completedBlocks = new AtomicInteger(0);
        private final AtomicInteger originalTotalBlocks = new AtomicInteger(0);
        private volatile long startTimeMs = 0;
        private volatile double measuredBlocksPerSecond = 0;

        public void incrementQueued(int blockCount) {
            queuedCount.incrementAndGet();
            totalBlocksQueued.addAndGet(blockCount);
            originalTotalBlocks.addAndGet(blockCount);
            if (startTimeMs == 0) startTimeMs = System.currentTimeMillis();
        }

        public void decrementQueued(int blockCount) {
            queuedCount.decrementAndGet();
            totalBlocksQueued.addAndGet(-blockCount);
        }

        public void incrementActive() { activeCount.incrementAndGet(); }
        public void decrementActive() { activeCount.decrementAndGet(); }

        public void incrementDirectActive(int blockCount) {
            originalTotalBlocks.addAndGet(blockCount);
            if (startTimeMs == 0) startTimeMs = System.currentTimeMillis();
            activeCount.incrementAndGet();
        }

        public void addCompletedBatch(int count) {
            completedBlocks.addAndGet(count);
            long elapsed = System.currentTimeMillis() - startTimeMs;
            if (elapsed > 500) {
                measuredBlocksPerSecond = (completedBlocks.get() * 1000.0) / elapsed;
            }
        }

        @Override public int getQueuedCount() { return queuedCount.get(); }
        @Override public int getActiveCount() { return activeCount.get(); }
        @Override public int getTotalBlocksQueued() { return totalBlocksQueued.get(); }
        @Override public int getCompletedBlocks() { return completedBlocks.get(); }
        @Override public int getOriginalTotalBlocks() { return originalTotalBlocks.get(); }

        @Override
        public double getEstimatedSecondsRemaining() {
            int remaining = totalBlocksQueued.get();
            if (remaining <= 0) return 0.0;
            if (measuredBlocksPerSecond > 100) return remaining / measuredBlocksPerSecond;
            long gAvg = globalAverageBps.get();
            if (gAvg > 0) return remaining / (double) gAvg;
            return remaining / (double) FALLBACK_BPS;
        }
    }

    public static class EmptyBatchStats implements BatchQueue.BatchStats {
        public static final EmptyBatchStats INSTANCE = new EmptyBatchStats();
        @Override public int getQueuedCount() { return 0; }
        @Override public int getActiveCount() { return 0; }
        @Override public int getTotalBlocksQueued() { return 0; }
        @Override public int getCompletedBlocks() { return 0; }
        @Override public int getOriginalTotalBlocks() { return 0; }
        @Override public double getEstimatedSecondsRemaining() { return 0.0; }
    }
}