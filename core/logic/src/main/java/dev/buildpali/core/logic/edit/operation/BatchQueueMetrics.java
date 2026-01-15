package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Collects metrics for batch queue operations.
 * Compatible with Prometheus/Grafana monitoring systems.
 */
public class BatchQueueMetrics {

    // Counters
    private final AtomicLong totalBatchesSubmitted = new AtomicLong(0);
    private final AtomicLong totalBatchesCompleted = new AtomicLong(0);
    private final AtomicLong totalBatchesCancelled = new AtomicLong(0);
    private final AtomicLong totalBatchesFailed = new AtomicLong(0);
    private final AtomicLong totalBlocksProcessed = new AtomicLong(0);
    private final AtomicLong totalBlocksFailed = new AtomicLong(0);

    // Gauges
    private final AtomicInteger currentQueueSize = new AtomicInteger(0);
    private final AtomicInteger currentActiveBatches = new AtomicInteger(0);
    private final AtomicInteger currentTotalBlocksQueued = new AtomicInteger(0);

    // Histograms (simplified - buckets for latency)
    private final Map<String, LatencyHistogram> latencyHistograms = new ConcurrentHashMap<>();
    private final Map<String, SizeHistogram> sizeHistograms = new ConcurrentHashMap<>();

    // Per-source metrics
    private final Map<String, SourceMetrics> sourceMetrics = new ConcurrentHashMap<>();

    // Timing
    private final Map<String, Long> batchStartTimes = new ConcurrentHashMap<>();

    /**
     * Records a batch submission.
     */
    public void recordBatchSubmitted(BatchOperation batch) {
        totalBatchesSubmitted.incrementAndGet();
        currentQueueSize.incrementAndGet();
        currentTotalBlocksQueued.addAndGet(batch.getBlockCount());

        batchStartTimes.put(batch.getBatchId(), System.currentTimeMillis());

        getSourceMetrics(batch.getSourceId()).recordSubmission(batch.getBlockCount());
        getSizeHistogram("batch_size").record(batch.getBlockCount());
    }

    /**
     * Records a batch starting execution.
     */
    public void recordBatchStarted(String batchId) {
        currentQueueSize.decrementAndGet();
        currentActiveBatches.incrementAndGet();
    }

    /**
     * Records a batch completion.
     */
    public void recordBatchCompleted(BatchQueue.BatchResult result) {
        totalBatchesCompleted.incrementAndGet();
        currentActiveBatches.decrementAndGet();

        int totalBlocks = result.getSuccessCount() + result.getFailureCount();
        currentTotalBlocksQueued.addAndGet(-totalBlocks);
        totalBlocksProcessed.addAndGet(result.getSuccessCount());
        totalBlocksFailed.addAndGet(result.getFailureCount());

        // Record latency
        Long startTime = batchStartTimes.remove(result.getBatchId());
        if (startTime != null) {
            long latency = System.currentTimeMillis() - startTime;
            getLatencyHistogram("batch_processing_time").record(latency);
        }

        // Record processing time from result
        getLatencyHistogram("batch_execution_time").record(result.getProcessingTimeMs());
    }

    /**
     * Records a batch cancellation.
     */
    public void recordBatchCancelled(String batchId, int blockCount) {
        totalBatchesCancelled.incrementAndGet();
        currentActiveBatches.decrementAndGet();
        currentTotalBlocksQueued.addAndGet(-blockCount);
        batchStartTimes.remove(batchId);
    }

    /**
     * Records a batch failure.
     */
    public void recordBatchFailed(String batchId, int blockCount) {
        totalBatchesFailed.incrementAndGet();
        currentActiveBatches.decrementAndGet();
        currentTotalBlocksQueued.addAndGet(-blockCount);
        batchStartTimes.remove(batchId);
    }

    /**
     * Exports metrics in Prometheus text format.
     */
    public String exportPrometheusMetrics() {
        StringBuilder sb = new StringBuilder();

        // Counters
        sb.append("# HELP buildpali_batches_submitted_total Total number of batches submitted\n");
        sb.append("# TYPE buildpali_batches_submitted_total counter\n");
        sb.append("buildpali_batches_submitted_total ").append(totalBatchesSubmitted.get()).append("\n");

        sb.append("# HELP buildpali_batches_completed_total Total number of batches completed\n");
        sb.append("# TYPE buildpali_batches_completed_total counter\n");
        sb.append("buildpali_batches_completed_total ").append(totalBatchesCompleted.get()).append("\n");

        sb.append("# HELP buildpali_batches_cancelled_total Total number of batches cancelled\n");
        sb.append("# TYPE buildpali_batches_cancelled_total counter\n");
        sb.append("buildpali_batches_cancelled_total ").append(totalBatchesCancelled.get()).append("\n");

        sb.append("# HELP buildpali_batches_failed_total Total number of batches failed\n");
        sb.append("# TYPE buildpali_batches_failed_total counter\n");
        sb.append("buildpali_batches_failed_total ").append(totalBatchesFailed.get()).append("\n");

        sb.append("# HELP buildpali_blocks_processed_total Total number of blocks processed\n");
        sb.append("# TYPE buildpali_blocks_processed_total counter\n");
        sb.append("buildpali_blocks_processed_total ").append(totalBlocksProcessed.get()).append("\n");

        sb.append("# HELP buildpali_blocks_failed_total Total number of blocks failed\n");
        sb.append("# TYPE buildpali_blocks_failed_total counter\n");
        sb.append("buildpali_blocks_failed_total ").append(totalBlocksFailed.get()).append("\n");

        // Gauges
        sb.append("# HELP buildpali_queue_size Current queue size\n");
        sb.append("# TYPE buildpali_queue_size gauge\n");
        sb.append("buildpali_queue_size ").append(currentQueueSize.get()).append("\n");

        sb.append("# HELP buildpali_active_batches Current number of active batches\n");
        sb.append("# TYPE buildpali_active_batches gauge\n");
        sb.append("buildpali_active_batches ").append(currentActiveBatches.get()).append("\n");

        sb.append("# HELP buildpali_blocks_queued Current number of blocks queued\n");
        sb.append("# TYPE buildpali_blocks_queued gauge\n");
        sb.append("buildpali_blocks_queued ").append(currentTotalBlocksQueued.get()).append("\n");

        // Histograms
        for (Map.Entry<String, LatencyHistogram> entry : latencyHistograms.entrySet()) {
            sb.append(entry.getValue().exportPrometheus(entry.getKey()));
        }

        for (Map.Entry<String, SizeHistogram> entry : sizeHistograms.entrySet()) {
            sb.append(entry.getValue().exportPrometheus(entry.getKey()));
        }

        // Per-source metrics
        for (Map.Entry<String, SourceMetrics> entry : sourceMetrics.entrySet()) {
            sb.append(entry.getValue().exportPrometheus(entry.getKey()));
        }

        return sb.toString();
    }

    /**
     * Gets a summary of all metrics.
     */
    public MetricsSummary getSummary() {
        return new MetricsSummary(
            totalBatchesSubmitted.get(),
            totalBatchesCompleted.get(),
            totalBatchesCancelled.get(),
            totalBatchesFailed.get(),
            totalBlocksProcessed.get(),
            totalBlocksFailed.get(),
            currentQueueSize.get(),
            currentActiveBatches.get(),
            currentTotalBlocksQueued.get(),
            getLatencyHistogram("batch_processing_time").getPercentile(0.95),
            getLatencyHistogram("batch_processing_time").getPercentile(0.99)
        );
    }

    private SourceMetrics getSourceMetrics(String sourceId) {
        return sourceMetrics.computeIfAbsent(sourceId, k -> new SourceMetrics());
    }

    private LatencyHistogram getLatencyHistogram(String name) {
        return latencyHistograms.computeIfAbsent(name, k -> new LatencyHistogram());
    }

    private SizeHistogram getSizeHistogram(String name) {
        return sizeHistograms.computeIfAbsent(name, k -> new SizeHistogram());
    }

    /**
     * Latency histogram with percentile tracking.
     */
    private static class LatencyHistogram {
        private final List<Long> samples = new ArrayList<>();
        private final int[] buckets = {10, 50, 100, 250, 500, 1000, 2500, 5000, 10000};
        private final AtomicLong[] bucketCounts = new AtomicLong[buckets.length + 1];

        LatencyHistogram() {
            for (int i = 0; i < bucketCounts.length; i++) {
                bucketCounts[i] = new AtomicLong(0);
            }
        }

        synchronized void record(long latencyMs) {
            samples.add(latencyMs);

            // Update bucket
            int bucket = buckets.length;
            for (int i = 0; i < buckets.length; i++) {
                if (latencyMs <= buckets[i]) {
                    bucket = i;
                    break;
                }
            }
            bucketCounts[bucket].incrementAndGet();
        }

        synchronized double getPercentile(double p) {
            if (samples.isEmpty()) return 0;

            List<Long> sorted = new ArrayList<>(samples);
            Collections.sort(sorted);
            int index = (int) Math.ceil(p * sorted.size()) - 1;
            return sorted.get(Math.max(0, index));
        }

        String exportPrometheus(String name) {
            StringBuilder sb = new StringBuilder();
            sb.append("# HELP buildpali_").append(name).append("_ms Latency histogram\n");
            sb.append("# TYPE buildpali_").append(name).append("_ms histogram\n");

            long cumulative = 0;
            for (int i = 0; i < buckets.length; i++) {
                cumulative += bucketCounts[i].get();
                sb.append("buildpali_").append(name).append("_ms_bucket{le=\"")
                  .append(buckets[i]).append("\"} ").append(cumulative).append("\n");
            }

            cumulative += bucketCounts[buckets.length].get();
            sb.append("buildpali_").append(name).append("_ms_bucket{le=\"+Inf\"} ")
              .append(cumulative).append("\n");
            sb.append("buildpali_").append(name).append("_ms_count ").append(cumulative).append("\n");

            return sb.toString();
        }
    }

    /**
     * Size histogram for batch sizes.
     */
    private static class SizeHistogram {
        private final int[] buckets = {10, 100, 1000, 10000, 100000};
        private final AtomicLong[] bucketCounts = new AtomicLong[buckets.length + 1];

        SizeHistogram() {
            for (int i = 0; i < bucketCounts.length; i++) {
                bucketCounts[i] = new AtomicLong(0);
            }
        }

        void record(int size) {
            int bucket = buckets.length;
            for (int i = 0; i < buckets.length; i++) {
                if (size <= buckets[i]) {
                    bucket = i;
                    break;
                }
            }
            bucketCounts[bucket].incrementAndGet();
        }

        String exportPrometheus(String name) {
            StringBuilder sb = new StringBuilder();
            sb.append("# HELP buildpali_").append(name).append(" Batch size histogram\n");
            sb.append("# TYPE buildpali_").append(name).append(" histogram\n");

            long cumulative = 0;
            for (int i = 0; i < buckets.length; i++) {
                cumulative += bucketCounts[i].get();
                sb.append("buildpali_").append(name).append("_bucket{le=\"")
                  .append(buckets[i]).append("\"} ").append(cumulative).append("\n");
            }

            cumulative += bucketCounts[buckets.length].get();
            sb.append("buildpali_").append(name).append("_bucket{le=\"+Inf\"} ")
              .append(cumulative).append("\n");

            return sb.toString();
        }
    }

    /**
     * Per-source metrics tracking.
     */
    private static class SourceMetrics {
        private final AtomicLong submittedBatches = new AtomicLong(0);
        private final AtomicLong submittedBlocks = new AtomicLong(0);

        void recordSubmission(int blockCount) {
            submittedBatches.incrementAndGet();
            submittedBlocks.addAndGet(blockCount);
        }

        String exportPrometheus(String sourceId) {
            StringBuilder sb = new StringBuilder();
            sb.append("buildpali_source_batches_total{source=\"").append(sourceId)
              .append("\"} ").append(submittedBatches.get()).append("\n");
            sb.append("buildpali_source_blocks_total{source=\"").append(sourceId)
              .append("\"} ").append(submittedBlocks.get()).append("\n");
            return sb.toString();
        }
    }

    /**
     * Summary of all metrics.
     */
    public static class MetricsSummary {
        public final long totalBatchesSubmitted;
        public final long totalBatchesCompleted;
        public final long totalBatchesCancelled;
        public final long totalBatchesFailed;
        public final long totalBlocksProcessed;
        public final long totalBlocksFailed;
        public final int currentQueueSize;
        public final int currentActiveBatches;
        public final int currentTotalBlocksQueued;
        public final double p95LatencyMs;
        public final double p99LatencyMs;

        MetricsSummary(long totalBatchesSubmitted, long totalBatchesCompleted,
                      long totalBatchesCancelled, long totalBatchesFailed,
                      long totalBlocksProcessed, long totalBlocksFailed,
                      int currentQueueSize, int currentActiveBatches,
                      int currentTotalBlocksQueued,
                      double p95LatencyMs, double p99LatencyMs) {
            this.totalBatchesSubmitted = totalBatchesSubmitted;
            this.totalBatchesCompleted = totalBatchesCompleted;
            this.totalBatchesCancelled = totalBatchesCancelled;
            this.totalBatchesFailed = totalBatchesFailed;
            this.totalBlocksProcessed = totalBlocksProcessed;
            this.totalBlocksFailed = totalBlocksFailed;
            this.currentQueueSize = currentQueueSize;
            this.currentActiveBatches = currentActiveBatches;
            this.currentTotalBlocksQueued = currentTotalBlocksQueued;
            this.p95LatencyMs = p95LatencyMs;
            this.p99LatencyMs = p99LatencyMs;
        }

        @Override
        public String toString() {
            return String.format(
                "Metrics Summary:\n" +
                "  Submitted: %d batches (%d blocks)\n" +
                "  Completed: %d | Cancelled: %d | Failed: %d\n" +
                "  Queue: %d batches (%d blocks)\n" +
                "  Active: %d batches\n" +
                "  Latency: p95=%.2fms, p99=%.2fms",
                totalBatchesSubmitted, totalBlocksProcessed,
                totalBatchesCompleted, totalBatchesCancelled, totalBatchesFailed,
                currentQueueSize, currentTotalBlocksQueued,
                currentActiveBatches,
                p95LatencyMs, p99LatencyMs
            );
        }
    }
}

