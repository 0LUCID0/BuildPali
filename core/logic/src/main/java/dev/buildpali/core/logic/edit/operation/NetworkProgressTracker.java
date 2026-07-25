package dev.buildpali.core.logic.edit.operation;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.io.WorldAccess;
import java.util.concurrent.CompletableFuture;
import dev.buildpali.api.math.MathUtil;



import dev.buildpali.api.edit.operation.BatchQueue;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks and broadcasts batch queue progress to network clients.
 * Supports real-time progress updates for UI rendering.
 */
public class NetworkProgressTracker {

    private final BatchQueue batchQueue;
    private final Map<String, ProgressListener> listeners = new ConcurrentHashMap<>();
    private final Map<String, ProgressSnapshot> snapshots = new ConcurrentHashMap<>();

    // Update throttling
    private final long updateIntervalMs;
    private final Map<String, Long> lastUpdateTime = new ConcurrentHashMap<>();

    public NetworkProgressTracker(BatchQueue batchQueue) {
        this(batchQueue, 100); // Default 100ms update interval
    }

    public NetworkProgressTracker(BatchQueue batchQueue, long updateIntervalMs) {
        this.batchQueue = Objects.requireNonNull(batchQueue, "batchQueue");
        this.updateIntervalMs = updateIntervalMs;
    }

    /**
     * Registers a progress listener for a specific player/client.
     */
    public void registerListener(String sourceId, ProgressListener listener) {
        listeners.put(sourceId, listener);
        sendInitialSnapshot(sourceId);
    }

    /**
     * Unregisters a progress listener.
     */
    public void unregisterListener(String sourceId) {
        listeners.remove(sourceId);
        snapshots.remove(sourceId);
        lastUpdateTime.remove(sourceId);
    }

    /**
     * Updates progress for a source and broadcasts to client if needed.
     */
    public void updateProgress(String sourceId, ProgressUpdate update) {
        long now = System.currentTimeMillis();
        Long lastUpdate = lastUpdateTime.get(sourceId);

        // Throttle updates
        if (lastUpdate != null && now - lastUpdate < updateIntervalMs) {
            return;
        }

        lastUpdateTime.put(sourceId, now);

        // Create snapshot
        ProgressSnapshot snapshot = createSnapshot(sourceId, update);
        snapshots.put(sourceId, snapshot);

        // Broadcast to listener
        ProgressListener listener = listeners.get(sourceId);
        if (listener != null) {
            listener.onProgressUpdate(snapshot);
        }
    }

    /**
     * Gets the current progress snapshot for a source.
     */
    public ProgressSnapshot getSnapshot(String sourceId) {
        return snapshots.get(sourceId);
    }

    /**
     * Gets statistics for all active sources.
     */
    public Map<String, ProgressSnapshot> getAllSnapshots() {
        return new HashMap<>(snapshots);
    }

    private void sendInitialSnapshot(String sourceId) {
        ProgressSnapshot snapshot = createSnapshot(sourceId, null);
        snapshots.put(sourceId, snapshot);

        ProgressListener listener = listeners.get(sourceId);
        if (listener != null) {
            listener.onProgressUpdate(snapshot);
        }
    }

    private ProgressSnapshot createSnapshot(String sourceId, ProgressUpdate update) {
        BatchQueue.BatchStats stats = batchQueue.getStatsForSource(sourceId);

        return new ProgressSnapshot(
            sourceId,
            stats.getQueuedCount(),
            stats.getActiveCount(),
            stats.getTotalBlocksQueued(),
            stats.getEstimatedSecondsRemaining(),
            update != null ? update.currentBatchId : null,
            update != null ? update.completedBlocks : 0,
            update != null ? update.totalBlocks : 0,
            System.currentTimeMillis()
        );
    }

    /**
     * Progress listener interface for network broadcasting.
     */
    public interface ProgressListener {
        /**
         * Called when progress is updated.
         * Implementation should send this to the client via network packet.
         */
        void onProgressUpdate(ProgressSnapshot snapshot);
    }

    /**
     * Progress update from batch processor.
     */
    public static class ProgressUpdate {
        public final String currentBatchId;
        public final int completedBlocks;
        public final int totalBlocks;

        public ProgressUpdate(String currentBatchId, int completedBlocks, int totalBlocks) {
            this.currentBatchId = currentBatchId;
            this.completedBlocks = completedBlocks;
            this.totalBlocks = totalBlocks;
        }
    }

    /**
     * Immutable snapshot of progress at a point in time.
     * This can be serialized and sent over the network.
     */
    public static class ProgressSnapshot {
        public final String sourceId;
        public final int queuedBatches;
        public final int activeBatches;
        public final int totalBlocksQueued;
        public final double estimatedSecondsRemaining;
        public final String currentBatchId;
        public final int currentBatchCompleted;
        public final int currentBatchTotal;
        public final long timestampMs;

        public ProgressSnapshot(
                String sourceId,
                int queuedBatches,
                int activeBatches,
                int totalBlocksQueued,
                double estimatedSecondsRemaining,
                String currentBatchId,
                int currentBatchCompleted,
                int currentBatchTotal,
                long timestampMs) {
            this.sourceId = sourceId;
            this.queuedBatches = queuedBatches;
            this.activeBatches = activeBatches;
            this.totalBlocksQueued = totalBlocksQueued;
            this.estimatedSecondsRemaining = estimatedSecondsRemaining;
            this.currentBatchId = currentBatchId;
            this.currentBatchCompleted = currentBatchCompleted;
            this.currentBatchTotal = currentBatchTotal;
            this.timestampMs = timestampMs;
        }

        /**
         * Calculates overall progress percentage (0-100).
         */
        public double getOverallProgressPercent() {
            if (totalBlocksQueued == 0) {
                return 100.0;
            }

            int remainingBlocks = totalBlocksQueued;
            if (currentBatchId != null && currentBatchTotal > 0) {
                remainingBlocks -= currentBatchCompleted;
            }

            return MathUtil.clamp(
                ((totalBlocksQueued - remainingBlocks) * 100.0) / totalBlocksQueued,
                0.0,
                100.0
            );
        }

        /**
         * Calculates current batch progress percentage (0-100).
         */
        public double getCurrentBatchProgressPercent() {
            if (currentBatchId == null || currentBatchTotal == 0) {
                return 0.0;
            }
            return (currentBatchCompleted * 100.0) / currentBatchTotal;
        }

        /**
         * Converts to a compact network packet format.
         */
        public byte[] toNetworkPacket() {
            // This would be implemented based on your network protocol
            // Example: use Protocol Buffers, JSON, or custom binary format
            return String.format(
                "PROGRESS|%s|%d|%d|%d|%.2f|%s|%d|%d",
                sourceId,
                queuedBatches,
                activeBatches,
                totalBlocksQueued,
                estimatedSecondsRemaining,
                currentBatchId != null ? currentBatchId : "null",
                currentBatchCompleted,
                currentBatchTotal
            ).getBytes();
        }

        /**
         * Creates a human-readable description.
         */
        public String getDescription() {
            if (queuedBatches == 0 && activeBatches == 0) {
                return "No active operations";
            }

            StringBuilder sb = new StringBuilder();
            sb.append(String.format("Queued: %d batch(es), ", queuedBatches));
            sb.append(String.format("Active: %d, ", activeBatches));
            sb.append(String.format("Blocks: %d, ", totalBlocksQueued));

            if (estimatedSecondsRemaining > 0) {
                sb.append(String.format("ETA: %.1fs", estimatedSecondsRemaining));
            }

            if (currentBatchId != null) {
                sb.append(String.format(" | Current: %.1f%%", getCurrentBatchProgressPercent()));
            }

            return sb.toString();
        }
    }

    /**
     * Creates a progress-aware batch queue wrapper.
     */
    public static class ProgressAwareBatchQueue extends BatchQueueImpl {
        private final NetworkProgressTracker progressTracker;

        public ProgressAwareBatchQueue(
                Scheduler scheduler,
                WorldAccess worldAccess,
                NetworkProgressTracker progressTracker) {
            super(scheduler, worldAccess);
            this.progressTracker = progressTracker;
        }

        @Override
        public CompletableFuture<BatchResult> submit(
                BatchOperation batch) {

            // Notify progress tracker of new batch
            progressTracker.updateProgress(
                batch.getSourceId(),
                new ProgressUpdate(batch.getBatchId(), 0, batch.getBlockCount())
            );

            return super.submit(batch).whenComplete((result, error) -> {
                if (result != null) {
                    // Update with completion
                    progressTracker.updateProgress(
                        batch.getSourceId(),
                        new ProgressUpdate(
                            batch.getBatchId(),
                            result.getSuccessCount(),
                            batch.getBlockCount()
                        )
                    );
                }
            });
        }
    }
}

