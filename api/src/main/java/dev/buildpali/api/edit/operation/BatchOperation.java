package dev.buildpali.api.edit.operation;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Block;

/**
 * Represents a batch of block changes that can be processed together
 * for better performance in async world editing.
 */
public interface BatchOperation {

    /**
     * Gets the unique identifier for this batch.
     *
     * @return batch ID
     */
    String getBatchId();

    /**
     * Gets the number of block changes in this batch.
     *
     * @return block count
     */
    int getBlockCount();

    /**
     * Gets the priority of this batch (higher = more urgent).
     *
     * @return priority value
     */
    int getPriority();

    /**
     * Checks if this batch has been cancelled.
     *
     * @return true if cancelled
     */
    boolean isCancelled();

    /**
     * Cancels this batch operation.
     */
    void cancel();

    /**
     * Gets the source ID (player/system) that created this batch.
     *
     * @return source ID
     */
    String getSourceId();

    /**
     * Adds a block change to this batch.
     *
     * @param pos target position
     * @param block new block
     */
    void addBlockChange(BlockPos3i pos, Block block);

    /**
     * Gets all block changes in this batch.
     *
     * @return iterable of block changes
     */
    Iterable<BlockChange> getBlockChanges();

    /**
     * Represents a single block change within a batch.
     */
    interface BlockChange {
        BlockPos3i getPosition();
        Block getBlock();
    }
}

