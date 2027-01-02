package dev.buildpali.api.edit.operation;

import java.util.concurrent.CompletableFuture;

/**
 * Queue system for managing batch operations in async world editing.
 * Handles prioritization, throttling, and cancellation of batch operations.
 */
public interface BatchQueue {

    /**
     * Submits a batch operation to the queue for processing.
     *
     * @param batch the batch to process
     * @return future completed when batch finishes or fails
     */
    CompletableFuture<BatchResult> submit(BatchOperation batch);

    /**
     * Ends the edit this queue serves for good: nothing more is written, and what it has written is taken back (see
     * {@link #takenBack}).
     *
     * @return false when the edit was over already
     */
    boolean cancel();

    /**
     * Ends the edit this queue serves for good, keeping what it has written. To call on the thread that writes.
     *
     * @return the blocks it has changed, or -1 when the edit was over already
     */
    int stop();

    /** Whether {@link #stop} ended the edit. */
    default boolean isStopped() {
        return false;
    }

    /** Done once the blocks of an edit ended by {@link #cancel} are as before it, with how many they were; null otherwise. */
    default CompletableFuture<Integer> takenBack() {
        return null;
    }

    /**
     * Cancels a specific batch by ID.
     *
     * @param batchId the batch ID
     * @return true if the batch was found and cancelled
     */
    boolean cancelBatch(String batchId);

    /**
     * Gets the number of batches currently queued.
     *
     * @return queue size
     */
    int getQueueSize();

    /**
     * Gets the number of batches currently processing.
     *
     * @return active batch count
     */
    int getActiveCount();

    /**
     * Gets statistics for a specific source.
     *
     * @param sourceId the source ID
     * @return batch statistics
     */
    BatchStats getStatsForSource(String sourceId);

    /**
     * Sets the maximum number of batches that can be processed concurrently.
     *
     * @param maxConcurrent maximum concurrent batches
     */
    void setMaxConcurrent(int maxConcurrent);

    /**
     * Sets the maximum blocks per second rate limit (0 = unlimited).
     *
     * @param blocksPerSecond rate limit
     */
    void setRateLimit(int blocksPerSecond);


    /**
     * Result of a batch operation.
     */
    interface BatchResult {
        /**
         * Gets the batch ID.
         *
         * @return batch ID
         */
        String getBatchId();

        /**
         * Gets the number of blocks successfully changed.
         *
         * @return success count
         */
        int getSuccessCount();

        /**
         * Gets the number of blocks that failed to change.
         *
         * @return failure count
         */
        int getFailureCount();

        /**
         * Gets the time taken to process in milliseconds.
         *
         * @return processing time
         */
        long getProcessingTimeMs();

        /**
         * Checks if the batch was cancelled.
         *
         * @return true if cancelled
         */
        boolean wasCancelled();
    }

    /**
     * Statistics for batch operations.
     */
    interface BatchStats {
        /**
         * Gets the number of batches queued for this source.
         *
         * @return queued count
         */
        int getQueuedCount();

        /**
         * Gets the number of batches currently processing for this source.
         *
         * @return active count
         */
        int getActiveCount();

        /**
         * Gets the total number of blocks queued for this source.
         *
         * @return total blocks
         */
        int getTotalBlocksQueued();

        /**
         * Gets the total number of blocks completed for this source.
         *
         * @return completed blocks
         */
        int getCompletedBlocks();

        /**
         * Gets the original total number of blocks submitted (never decreases).
         * This is useful for progress tracking.
         *
         * @return original total blocks
         */
        default int getOriginalTotalBlocks() {
            return getTotalBlocksQueued() + getCompletedBlocks();
        }

        /**
         * Gets the estimated time until completion in seconds.
         *
         * @return estimated seconds
         */
        double getEstimatedSecondsRemaining();
    }
}

