package dev.buildpali.core.logic.edit.operation;
import java.util.Arrays;


import java.util.concurrent.atomic.AtomicLong;

/**
 * Performance monitor for tracking block placement metrics.
 * Provides real-time and historical performance data.
 */
public class PerformanceMonitor {

    private static final PerformanceMonitor INSTANCE = new PerformanceMonitor();

    // Rolling average window (last N samples)
    private static final int SAMPLE_WINDOW = 100;

    // Current session statistics
    private final AtomicLong totalBlocksPlaced = new AtomicLong(0);
    private final AtomicLong totalTimeMs = new AtomicLong(0);
    private final AtomicLong peakBlocksPerSecond = new AtomicLong(0);

    // Rolling average data
    private final long[] recentBPS = new long[SAMPLE_WINDOW];
    private int sampleIndex = 0;
    private int sampleCount = 0;

    // Memory tracking
    private long lastMemoryCheck = 0;
    private long lastUsedMemory = 0;

    private PerformanceMonitor() {}

    public static PerformanceMonitor getInstance() {
        return INSTANCE;
    }

    /**
     * Record a batch of blocks placed.
     */
    public synchronized void recordBatch(int blockCount, long elapsedMs) {
        if (blockCount <= 0 || elapsedMs <= 0) return;

        totalBlocksPlaced.addAndGet(blockCount);
        totalTimeMs.addAndGet(elapsedMs);

        // Calculate blocks per second for this batch
        long bps = (blockCount * 1000L) / elapsedMs;

        // Update peak
        long currentPeak = peakBlocksPerSecond.get();
        while (bps > currentPeak) {
            if (peakBlocksPerSecond.compareAndSet(currentPeak, bps)) break;
            currentPeak = peakBlocksPerSecond.get();
        }

        // Add to rolling average
        recentBPS[sampleIndex] = bps;
        sampleIndex = (sampleIndex + 1) % SAMPLE_WINDOW;
        if (sampleCount < SAMPLE_WINDOW) sampleCount++;
    }

    /**
     * Get average blocks per second over recent samples.
     */
    public synchronized long getAverageBlocksPerSecond() {
        if (sampleCount == 0) return 0;

        long sum = 0;
        for (int i = 0; i < sampleCount; i++) {
            sum += recentBPS[i];
        }
        return sum / sampleCount;
    }

    /**
     * Get estimated time to complete given blocks based on current performance.
     * Returns time with one decimal place for better accuracy.
     */
    public String getETA(int remainingBlocks) {
        long avgBPS = getAverageBlocksPerSecond();
        if (avgBPS <= 0) return "calculating...";

        double secondsRemaining = (double) remainingBlocks / avgBPS;

        if (secondsRemaining < 60) {
            return String.format("%.1fs", secondsRemaining);
        } else if (secondsRemaining < 3600) {
            int minutes = (int) (secondsRemaining / 60);
            double secs = secondsRemaining % 60;
            return String.format("%dm %.0fs", minutes, secs);
        } else {
            int hours = (int) (secondsRemaining / 3600);
            int minutes = (int) ((secondsRemaining % 3600) / 60);
            return String.format("%dh %dm", hours, minutes);
        }
    }

    /**
     * Get memory usage information.
     */
    public MemoryInfo getMemoryInfo() {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        long maxMemory = runtime.maxMemory();

        // Calculate memory delta since last check
        long memoryDelta = 0;
        long now = System.currentTimeMillis();
        if (lastMemoryCheck > 0 && now - lastMemoryCheck < 10000) {
            memoryDelta = usedMemory - lastUsedMemory;
        }
        lastMemoryCheck = now;
        lastUsedMemory = usedMemory;

        return new MemoryInfo(usedMemory, totalMemory, maxMemory, memoryDelta);
    }

    /**
     * Get full performance summary.
     */
    public PerformanceSummary getSummary() {
        return new PerformanceSummary(
            totalBlocksPlaced.get(),
            totalTimeMs.get(),
            getAverageBlocksPerSecond(),
            peakBlocksPerSecond.get(),
            getMemoryInfo()
        );
    }

    /**
     * Reset all statistics.
     */
    public synchronized void reset() {
        totalBlocksPlaced.set(0);
        totalTimeMs.set(0);
        peakBlocksPerSecond.set(0);
        sampleIndex = 0;
        sampleCount = 0;
        Arrays.fill(recentBPS, 0);
    }

    // Data classes
    public static class MemoryInfo {
        public final long usedBytes;
        public final long totalBytes;
        public final long maxBytes;
        public final long deltaBytes;

        public MemoryInfo(long usedBytes, long totalBytes, long maxBytes, long deltaBytes) {
            this.usedBytes = usedBytes;
            this.totalBytes = totalBytes;
            this.maxBytes = maxBytes;
            this.deltaBytes = deltaBytes;
        }

        public String getUsedMB() {
            return String.format("%.1f MB", usedBytes / 1024.0 / 1024.0);
        }

        public String getMaxMB() {
            return String.format("%.1f MB", maxBytes / 1024.0 / 1024.0);
        }

        public double getUsagePercent() {
            return (double) usedBytes / maxBytes * 100;
        }

        @Override
        public String toString() {
            return String.format("%s / %s (%.1f%%)", getUsedMB(), getMaxMB(), getUsagePercent());
        }
    }

    public static class PerformanceSummary {
        public final long totalBlocks;
        public final long totalTimeMs;
        public final long avgBlocksPerSecond;
        public final long peakBlocksPerSecond;
        public final MemoryInfo memory;

        public PerformanceSummary(long totalBlocks, long totalTimeMs, long avgBlocksPerSecond,
                                   long peakBlocksPerSecond, MemoryInfo memory) {
            this.totalBlocks = totalBlocks;
            this.totalTimeMs = totalTimeMs;
            this.avgBlocksPerSecond = avgBlocksPerSecond;
            this.peakBlocksPerSecond = peakBlocksPerSecond;
            this.memory = memory;
        }

        @Override
        public String toString() {
            double totalSeconds = totalTimeMs / 1000.0;
            return String.format(
                "Performance Summary:\n" +
                "  Total Blocks: %,d\n" +
                "  Total Time: %.2fs\n" +
                "  Avg Speed: %,d blocks/sec\n" +
                "  Peak Speed: %,d blocks/sec\n" +
                "  Memory: %s",
                totalBlocks, totalSeconds, avgBlocksPerSecond, peakBlocksPerSecond, memory
            );
        }
    }
}

