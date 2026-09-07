package dev.buildpali.core.logic.examples.edit;

import dev.buildpali.core.logic.edit.operation.*;
import dev.buildpali.api.edit.operation.BatchOperation;


import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.examples.util.ExampleLogger;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.concurrent.CompletableFuture;

/**
 * Examples demonstrating the advanced async edit features:
 * - History integration (Undo/Redo)
 * - Compression (Memory optimization)
 * - Network progress (Client updates)
 * - Persistence (Server restart recovery)
 * - Metrics (Prometheus/Grafana)
 */
public class AdvancedAsyncEditExample {

    /**
     * Example 1: History-aware batch queue with automatic undo/redo support.
     */
    public static HistoryAwareBatchQueue createHistoryAwareBatchQueue(
            Scheduler scheduler,
            WorldAccess world,
            HistoryService historyService) {

        return new HistoryAwareBatchQueue(
            scheduler,
            world,
            historyService,
            true  // Enable history tracking
        );
    }

    /**
     * Example 2: Using compression to reduce memory usage.
     */
    public static void exampleCompression(BatchQueue batchQueue, Block stoneBlock) throws IOException {
        // Create a regular batch
        SimpleBatchOperation.Builder builder = new SimpleBatchOperation.Builder(
            "large-batch",
            "player-123"
        );

        // Add many blocks (100,000)
        for (int x = 0; x < 100; x++) {
            for (int y = 0; y < 100; y++) {
                for (int z = 0; z < 10; z++) {
                    builder.addChange(BlockPos3i.of(x, y, z), stoneBlock);
                }
            }
        }

        SimpleBatchOperation original = builder.build();

        // Compress the batch
        CompressedBatchOperation compressed = CompressedBatchOperation.compress(original);

        ExampleLogger.info("Original block count: " + original.getBlockCount());
        ExampleLogger.info("Compressed size: " + compressed.getCompressedSize() + " bytes");
        ExampleLogger.info("Compression ratio: " + compressed.getCompressionRatio() + "x");

        // Submit compressed batch
        batchQueue.submit(compressed).thenAccept(result -> {
            ExampleLogger.info("Compressed batch completed: " + result.getSuccessCount() + " blocks");

            // Release cached data to save memory
            compressed.releaseCache();
        });
    }

    /**
     * Example 3: Network progress tracking for client UI.
     */
    public static void exampleNetworkProgress(
            Scheduler scheduler,
            WorldAccess world,
            String playerId) {

        // Create standard batch queue
        BatchQueueImpl baseBatchQueue = new BatchQueueImpl(scheduler, world);

        // Wrap with network progress tracker
        NetworkProgressTracker progressTracker = new NetworkProgressTracker(baseBatchQueue);

        // Register progress listener for a player
        progressTracker.registerListener(playerId, snapshot -> {
            // This would send a network packet to the client
            ExampleLogger.info("Progress update for " + playerId + ":");
            ExampleLogger.info("  " + snapshot.getDescription());
            ExampleLogger.info("  Overall: " + snapshot.getOverallProgressPercent() + "%");

            // Example: Send packet to client
            // PacketHandler.send(playerId, new ProgressUpdatePacket(snapshot));
        });

        // Now all batches will automatically send progress updates
        ExampleLogger.info("Network progress tracking enabled for " + playerId);
    }

    /**
     * Example 4: Persistent batch queue that survives server restarts.
     */
    public static PersistentBatchQueue createPersistentBatchQueue(
            Scheduler scheduler,
            WorldAccess world,
            String serverDataPath) {

        PersistentBatchQueue persistentQueue = new PersistentBatchQueue(
            scheduler,
            world,
            Paths.get(serverDataPath, "buildpali", "batch-queue"),
            true  // Enable persistence
        );

        // Register shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            ExampleLogger.info("Server shutting down, saving batch queue...");
            persistentQueue.onServerShutdown();
        }));

        // Get persistence stats
        PersistentBatchQueue.PersistenceStats stats = persistentQueue.getPersistenceStats();
        ExampleLogger.info(String.valueOf(stats));

        return persistentQueue;
    }

    /**
     * Example 5: Metrics collection for Prometheus/Grafana.
     */
    public static void exampleMetrics(BatchQueue batchQueue) {
        BatchQueueMetrics metrics = new BatchQueueMetrics();

        // Expose metrics endpoint
        ExampleLogger.info("Metrics Summary:");
        ExampleLogger.info(String.valueOf(metrics.getSummary()));

        ExampleLogger.info("\nPrometheus format:");
        ExampleLogger.info(metrics.exportPrometheusMetrics());
    }

    /**
     * Example 6: Complete integration - All features combined.
     */
    public static CompleteBatchQueueSystem createCompleteBatchQueueSystem(
            Scheduler scheduler,
            WorldAccess world,
            HistoryService historyService,
            String serverDataPath,
            String playerId) {

        // 1. Start with persistent queue
        PersistentBatchQueue persistentQueue = new PersistentBatchQueue(
            scheduler,
            world,
            Paths.get(serverDataPath, "buildpali", "batch-queue"),
            true
        );

        // 2. Add history tracking
        HistoryAwareBatchQueue historyQueue = new HistoryAwareBatchQueue(
            scheduler,
            world,
            historyService,
            true
        );

        // 3. Add network progress
        NetworkProgressTracker progressTracker = new NetworkProgressTracker(historyQueue);

        // 4. Add metrics
        BatchQueueMetrics metrics = new BatchQueueMetrics();

        return new CompleteBatchQueueSystem(
            historyQueue,
            progressTracker,
            metrics,
            persistentQueue
        );
    }

    /**
     * Complete batch queue system with all features.
     */
    public static class CompleteBatchQueueSystem {
        public final HistoryAwareBatchQueue batchQueue;
        public final NetworkProgressTracker progressTracker;
        public final BatchQueueMetrics metrics;
        public final PersistentBatchQueue persistentQueue;

        CompleteBatchQueueSystem(
                HistoryAwareBatchQueue batchQueue,
                NetworkProgressTracker progressTracker,
                BatchQueueMetrics metrics,
                PersistentBatchQueue persistentQueue) {
            this.batchQueue = batchQueue;
            this.progressTracker = progressTracker;
            this.metrics = metrics;
            this.persistentQueue = persistentQueue;
        }

        /**
         * Submits a batch with all features enabled.
         */
        public CompletableFuture<BatchQueue.BatchResult> submitBatch(
                BatchOperation batch) {

            // Record metrics
            metrics.recordBatchSubmitted(batch);

            // Submit to queue
            return batchQueue.submit(batch).whenComplete((result, error) -> {
                if (error != null) {
                    metrics.recordBatchFailed(batch.getBatchId(), batch.getBlockCount());
                } else if (result.wasCancelled()) {
                    metrics.recordBatchCancelled(batch.getBatchId(), batch.getBlockCount());
                } else {
                    metrics.recordBatchCompleted(result);
                }

                // History is automatically tracked by HistoryAwareBatchQueue
                // Network progress is automatically sent by NetworkProgressTracker
                // Persistence is automatically handled by PersistentBatchQueue
            });
        }

        /**
         * Gets comprehensive status of the system.
         */
        public SystemStatus getStatus() {
            return new SystemStatus(
                batchQueue.getQueueSize(),
                batchQueue.getActiveCount(),
                metrics.getSummary(),
                persistentQueue.getPersistenceStats()
            );
        }

        /**
         * Shutdown hook - saves state gracefully.
         */
        public void shutdown() {
            persistentQueue.onServerShutdown();
            ExampleLogger.info("Batch queue system shut down gracefully");
        }
    }

    /**
     * Complete system status.
     */
    public static class SystemStatus {
        public final int queueSize;
        public final int activeCount;
        public final BatchQueueMetrics.MetricsSummary metrics;
        public final PersistentBatchQueue.PersistenceStats persistence;

        SystemStatus(int queueSize, int activeCount,
                    BatchQueueMetrics.MetricsSummary metrics,
                    PersistentBatchQueue.PersistenceStats persistence) {
            this.queueSize = queueSize;
            this.activeCount = activeCount;
            this.metrics = metrics;
            this.persistence = persistence;
        }

        @Override
        public String toString() {
            return "System Status:\n" +
                   "  Queue: " + queueSize + " batches\n" +
                   "  Active: " + activeCount + " batches\n" +
                   "  " + metrics + "\n" +
                   "  " + persistence;
        }
    }
}



