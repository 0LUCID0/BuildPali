package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.CompletableFuture;

/**
 * Example demonstrating how to use the async edit system.
 *
 * This shows the three main approaches:
 * 1. Direct BatchQueue usage for fine control
 * 2. AsyncEditSession for automatic buffering
 * 3. Operation-based editing for complex operations
 */
public class AsyncEditExample {

    /**
     * Example 1: Using BatchQueue directly for batch operations.
     */
    public static CompletableFuture<BatchQueue.BatchResult> exampleDirectBatch(
            BatchQueue batchQueue,
            WorldAccess world,
            Block stoneBlock) {

        // Create a batch operation
        SimpleBatchOperation.Builder builder = new SimpleBatchOperation.Builder(
            "example-batch-1",
            "player-123"
        ).priority(10);

        // Add block changes
        for (int x = 0; x < 100; x++) {
            for (int z = 0; z < 100; z++) {
                BlockPos3i pos = BlockPos3i.of(x, 64, z);
                builder.addChange(pos, stoneBlock);
            }
        }

        // Submit and wait for result
        return batchQueue.submit(builder.build());
    }

    /**
     * Example 2: Using AsyncEditSession for automatic batching and buffering.
     */
    public static CompletableFuture<AsyncEditSession.EditResult> exampleAsyncSession(
            Scheduler scheduler,
            BatchQueue batchQueue,
            WorldAccess world,
            Block grassBlock) {

        // Create an async edit session
        AsyncEditSession session = new AsyncEditSession("player-456", batchQueue);

        // Configure session
        session.setBufferSize(5000)        // Auto-flush every 5000 blocks
               .setPriority(5)              // Medium priority
               .setChunkBatching(true);     // Optimize by chunk

        // Queue many block changes - they will be automatically batched
        for (int x = 0; x < 200; x++) {
            for (int z = 0; z < 200; z++) {
                for (int y = 60; y < 65; y++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    session.setBlock(pos, grassBlock);
                }
            }
        }

        // Commit all changes and wait for completion
        return session.commit();
    }

    /**
     * Example 3: Using ChunkBatcher for optimized batching.
     */
    public static void exampleChunkBatching(
            BatchQueue batchQueue,
            Block dirtBlock) {

        // Create a simple batch operation
        SimpleBatchOperation batch = new SimpleBatchOperation(
            "chunk-example",
            "system",
            0
        );

        // Add changes across multiple chunks
        for (int x = 0; x < 256; x += 4) {
            for (int z = 0; z < 256; z += 4) {
                BlockPos3i pos = BlockPos3i.of(x, 70, z);
                batch.addBlockChange(pos, dirtBlock);
            }
        }

        // Split into chunk-optimized batches
        java.util.List<dev.buildpali.api.edit.operation.BatchOperation> optimizedBatches = ChunkBatcher.batchByChunk(
            batch.getBlockChanges(),
            "system",
            0
        );

        // Submit each batch
        for (dev.buildpali.api.edit.operation.BatchOperation optimizedBatch : optimizedBatches) {
            batchQueue.submit(optimizedBatch)
                .thenAccept(result -> {
                    System.out.println("Batch " + result.getBatchId() + " completed: " +
                        result.getSuccessCount() + " blocks in " +
                        result.getProcessingTimeMs() + "ms");
                });
        }
    }

    /**
     * Example 4: Monitoring batch queue statistics.
     */
    public static void exampleMonitoring(BatchQueue batchQueue) {
        String playerId = "player-789";

        // Get statistics for a specific player
        BatchQueue.BatchStats stats = batchQueue.getStatsForSource(playerId);

        System.out.println("Player " + playerId + " queue stats:");
        System.out.println("  Queued batches: " + stats.getQueuedCount());
        System.out.println("  Active batches: " + stats.getActiveCount());
        System.out.println("  Total blocks queued: " + stats.getTotalBlocksQueued());
        System.out.println("  Estimated time remaining: " + stats.getEstimatedSecondsRemaining() + "s");

        // Get global queue statistics
        System.out.println("\nGlobal queue stats:");
        System.out.println("  Queue size: " + batchQueue.getQueueSize());
        System.out.println("  Active batches: " + batchQueue.getActiveCount());
    }

    /**
     * Example 5: Cancelling batches.
     */
    public static void exampleCancellation(BatchQueue batchQueue) {
        String playerId = "player-999";

        // Cancel all batches for a specific player
        int cancelled = batchQueue.cancelAllForSource(playerId);
        System.out.println("Cancelled " + cancelled + " batches for player " + playerId);

        // Cancel a specific batch by ID
        boolean success = batchQueue.cancelBatch("specific-batch-id");
        if (success) {
            System.out.println("Successfully cancelled batch");
        }
    }

    /**
     * Example 6: Configuring batch queue settings.
     */
    public static void exampleConfiguration(BatchQueue batchQueue) {
        // Set maximum concurrent batches (default: 4)
        batchQueue.setMaxConcurrent(8);

        // Set rate limit to 100,000 blocks per second (0 = unlimited)
        batchQueue.setRateLimit(100000);

        System.out.println("Batch queue configured for high throughput");
    }

    /**
     * Example 7: Error handling with async edits.
     */
    public static CompletableFuture<Void> exampleErrorHandling(
            AsyncEditSession session,
            Block block) {

        // Queue some changes
        for (int i = 0; i < 1000; i++) {
            session.setBlock(BlockPos3i.of(i, 64, 0), block);
        }

        // Commit with error handling
        return session.commit()
            .thenAccept(result -> {
                if (result.isSuccess()) {
                    System.out.println("All " + result.getSuccessCount() + " blocks placed successfully!");
                } else {
                    System.err.println("Edit completed with " + result.getFailureCount() +
                        " failures out of " + result.getTotalCount() + " blocks");
                }
            })
            .exceptionally(ex -> {
                System.err.println("Edit session failed: " + ex.getMessage());
                return null;
            });
    }
}

