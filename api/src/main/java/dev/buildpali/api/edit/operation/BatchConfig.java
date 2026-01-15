package dev.buildpali.api.edit.operation;

/**
 * Configuration for batch processing behavior.
 */
public interface BatchConfig {

    /**
     * Gets the target batch size (number of blocks per batch).
     *
     * @return batch size
     */
    int getBatchSize();

    /**
     * Gets the maximum number of concurrent batches.
     *
     * @return max concurrent
     */
    int getMaxConcurrent();

    /**
     * Gets the rate limit in blocks per second (0 = unlimited).
     *
     * @return blocks per second
     */
    int getBlocksPerSecond();

    /**
     * Gets the chunk loading radius for batch operations.
     *
     * @return chunk radius
     */
    int getChunkLoadRadius();

    /**
     * Checks if batches should wait for chunk loading.
     *
     * @return true if should wait
     */
    boolean shouldWaitForChunks();

    /**
     * Gets the timeout for chunk loading in milliseconds.
     *
     * @return chunk load timeout
     */
    long getChunkLoadTimeoutMs();

    /**
     * Checks if batches should be grouped by chunk.
     *
     * @return true if should group
     */
    boolean shouldGroupByChunk();

    /**
     * Gets the priority boost for batches from the same source.
     *
     * @return priority boost
     */
    int getSameSourcePriorityBoost();
}

