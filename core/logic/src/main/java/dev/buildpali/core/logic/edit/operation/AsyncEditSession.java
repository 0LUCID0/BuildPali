package dev.buildpali.core.logic.edit.operation;
import dev.buildpali.api.edit.pattern.Pattern;
import java.util.Map;


import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import dev.buildpali.api.edit.pattern.PatternContext;

/**
 * Async edit session that buffers block changes and submits them
 * as optimized batches to the BatchQueue.
 * <p>
 * This provides a high-level API for async world editing with
 * automatic batching, throttling, and progress tracking.
 */
public class AsyncEditSession {

    private static final Logger LOGGER = Logger.getLogger(AsyncEditSession.class.getName());

    private final String sourceId;
    private final BatchQueue batchQueue;

    // Buffering configuration
    private int bufferSize = 50000; // Increased from 10000 to reduce batch count
    private int basePriority = 0;
    private boolean chunkBatching = true;

    // Current buffer
    private final List<EditSessionPendingChanges.PendingChange> buffer = new ArrayList<>();
    private final AtomicInteger totalQueued = new AtomicInteger(0);
    private final List<CompletableFuture<BatchQueue.BatchResult>> pendingBatches = new ArrayList<>();
    private final EditSessionPatternApplier patternApplier = new EditSessionPatternApplier();

    public AsyncEditSession(String sourceId,
                           BatchQueue batchQueue) {
        this.sourceId = Objects.requireNonNull(sourceId, "sourceId");
        this.batchQueue = Objects.requireNonNull(batchQueue, "batchQueue");
    }

    /**
     * Sets the buffer size before auto-flush.
     *
     * @param bufferSize buffer size
     * @return this session for chaining
     */
    public AsyncEditSession setBufferSize(int bufferSize) {
        if (bufferSize <= 0) {
            throw new IllegalArgumentException("bufferSize must be positive");
        }
        this.bufferSize = bufferSize;
        return this;
    }

    /**
     * Sets the base priority for batches created by this session.
     *
     * @param priority priority value (higher = more urgent)
     * @return this session for chaining
     */
    public AsyncEditSession setPriority(int priority) {
        this.basePriority = priority;
        return this;
    }

    /**
     * Enables or disables chunk-based batching optimization.
     *
     * Note: this method does not return the session (void) - keep usage explicit
     * to avoid unused-return-value warnings from static analysis.
     *
     * @param enabled true to enable chunk batching
     */
    public void setChunkBatching(boolean enabled) {
        this.chunkBatching = enabled;
    }

    /**
     * Gets the source ID for this session.
     * @return source ID (typically player UUID)
     */
    public String getSourceId() {
        return sourceId;
    }

    /**
     * Restricts this session's writes to positions the filter accepts — a non-cuboid
     * selection (union / intersection / difference of boxes), where commands still
     * iterate the bounding box. Null writes everywhere.
     */
    public void setWriteFilter(java.util.function.Predicate<BlockPos3i> filter) {
        this.writeFilter = filter;
    }

    private java.util.function.Predicate<BlockPos3i> writeFilter;

    /**
     * FastAsyncWorldEdit's //gtransform: where each write really goes — none, one or several
     * places (an offset, a spread, a scale about a pivot). Null writes where asked.
     */
    public void setWriteTransform(java.util.function.Function<BlockPos3i, java.util.List<BlockPos3i>> transform) {
        this.writeTransform = transform;
    }

    private java.util.function.Function<BlockPos3i, java.util.List<BlockPos3i>> writeTransform;

    /**
     * Queues a block change for async processing.
     *
     * @param pos block position
     * @param block new block
     */
    public void setBlock(BlockPos3i pos, Block block) {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(block, "block");
        if (writeTransform != null) {
            for (BlockPos3i p : writeTransform.apply(pos)) queue(p, block);
            return;
        }
        queue(pos, block);
    }

    private void queue(BlockPos3i pos, Block block) {
        if (writeFilter != null && !writeFilter.test(pos)) {
            return;
        }

        synchronized (buffer) {
            buffer.add(new EditSessionPendingChanges.PendingChange(pos, block));

            if (buffer.size() >= bufferSize) {
                flushFull();
            }
        }
    }

    /**
     * A full buffer's flush: all but the changes at its end that are in one section, which wait for the rest of that
     * section. Delegated to {@link EditSessionSectionFlusher}.
     */
    private void flushFull() {
        EditSessionSectionFlusher.flushFull(buffer, this::flushInternal);
    }

    /**
     * Queues multiple block changes for async processing.
     *
     * @param changes map of positions to blocks
     */
    public void setBlocks(Map<BlockPos3i, Block> changes) {
        Objects.requireNonNull(changes, "changes");
        if (writeTransform != null) {
            for (Map.Entry<BlockPos3i, Block> entry : changes.entrySet()) setBlock(entry.getKey(), entry.getValue());
            return;
        }

        synchronized (buffer) {
            for (Map.Entry<BlockPos3i, Block> entry : changes.entrySet()) {
                if (writeFilter != null && !writeFilter.test(entry.getKey())) continue;
                buffer.add(new EditSessionPendingChanges.PendingChange(entry.getKey(), entry.getValue()));
            }

            if (buffer.size() >= bufferSize) {
                flushInternal();
            }
        }
    }

    /**
     * Queues a block change using a pattern for async processing.
     * The pattern will be evaluated for each position.
     *
     * @param pos block position
     * @param pattern pattern to apply
     */
    public void setBlockWithPattern(BlockPos3i pos, Pattern pattern) {
        patternApplier.apply(pos, pattern, writeFilter, this::setBlock);
    }

    /**
     * As {@link #setBlockWithPattern(BlockPos3i, Pattern)}, with the block already read by the
     * caller (a replace tests its mask on it) — no second read of the world.
     */
    public void setBlockWithPattern(BlockPos3i pos, Pattern pattern, Block currentBlock) {
        patternApplier.applyWithCurrent(pos, pattern, currentBlock, writeFilter, this::setBlock);
    }

    /**
     * What patterns see when applied through {@link #setBlockWithPattern}: the block being
     * replaced and a context with the player. The platform sets this when it makes the session.
     */
    public AsyncEditSession setPatternEnvironment(java.util.function.Function<BlockPos3i, Block> currentBlocks,
                                                  PatternContext context) {
        patternApplier.setEnvironment(currentBlocks, context);
        return this;
    }

    /**
     * Flushes all buffered changes to the batch queue.
     *
     * @return future that completes when all batches are submitted
     */
    public CompletableFuture<Void> flush() {
        synchronized (buffer) {
            LOGGER.log(Level.INFO, "AsyncEditSession.flush() - buffer size: " + buffer.size());
            return flushInternal();
        }
    }

    /**
     * Waits for all batches to complete processing.
     *
     * @return future that completes when all batches finish
     */
    public CompletableFuture<EditResult> commit() {
        LOGGER.log(Level.INFO, "AsyncEditSession.commit() called - pending batches: " + pendingBatches.size());
        // Don't clear pendingBatches - they may already contain batches from auto-flush

        return flush().thenCompose(v -> {
            LOGGER.log(Level.INFO, "AsyncEditSession flush complete, waiting for " + pendingBatches.size() + " batches");
            // its progress counts to what was handed over, not the command's guess (a replace writes what matched)
            if (batchQueue instanceof BatchQueueImpl) {
                ((BatchQueueImpl) batchQueue).markSubmissionComplete();
            }
            // Mark registration complete now that all batches are submitted
            // This prevents race condition in HistoryAwareBatchQueue
            if (batchQueue instanceof HistoryAwareBatchQueue) {
                ((HistoryAwareBatchQueue) batchQueue).markRegistrationComplete(sourceId);
            }

            // Copy to avoid concurrent modification
            List<CompletableFuture<BatchQueue.BatchResult>> batchesCopy = new ArrayList<>(pendingBatches);
            pendingBatches.clear(); // Clear after copying

            int batchCount = batchesCopy.size();
            LOGGER.log(Level.FINE, "AsyncEditSession.commit() - {0} batches to wait for", batchCount);

            if (batchCount == 0) {
                LOGGER.fine("AsyncEditSession.commit() - no batches");
                return CompletableFuture.completedFuture(new EditResult(0, 0, 0));
            }

            CompletableFuture<?>[] futures = batchesCopy.toArray(new CompletableFuture<?>[0]);

            return CompletableFuture.allOf(futures)
                .thenApply(ignored -> {
                    LOGGER.log(Level.FINE, "AsyncEditSession - all {0} batches completed", batchCount);
                    return EditSessionBatchCollector.collectResults(batchesCopy);
                })
                .exceptionally(ex -> {
                    LOGGER.log(Level.SEVERE, "Exception in AsyncEditSession.commit: {0}", ex.getMessage());
                    return EditSessionBatchCollector.collectResults(batchesCopy);
                });
        });
    }

    /**
     * Cancels all pending batches for this session.
     *
     * @return number of batches cancelled
     */
    public int cancel() {
        synchronized (buffer) {
            buffer.clear();
        }
        return batchQueue.cancelAllForSource(sourceId);
    }

    /**
     * Gets the number of blocks currently queued.
     *
     * @return queued block count
     */
    int getQueuedCount() {
        return totalQueued.get();
    }

    /**
     * Gets all pending changes in the buffer without flushing to batch queue.
     * This allows the platform-specific code to handle the actual block placement.
     *
     * @return list of block changes (position -> block)
     */
    List<BlockChange> getAllPendingChanges() {
        synchronized (buffer) {
            List<BlockChange> changes = new ArrayList<>(buffer.size());
            for (EditSessionPendingChanges.PendingChange change : buffer) {
                changes.add(new BlockChange(change.getPosition(), change.getBlock()));
            }
            buffer.clear();
            return changes;
        }
    }

    /**
     * Simple block change data class for platform-specific processing.
     */
    public static class BlockChange {
        private final BlockPos3i position;
        private final Block block;

        public BlockChange(BlockPos3i position, Block block) {
            this.position = position;
            this.block = block;
        }

        public BlockPos3i getPosition() { return position; }
        public Block getBlock() { return block; }
    }

    /**
     * Swaps two block types in the selection region.
     */
    public void swapBlocks(Block block1, Block block2, BlockPos3i pos1, BlockPos3i pos2) {
        EditSessionBoxIterator.swapBlocks(block1, block2, pos1, pos2, buffer, bufferSize, this::flushInternal);
    }

    /**
     * Remaps blocks based on material mapping.
     */
    public void remapBlocks(Map<String, String> remapTable, BlockPos3i pos1, BlockPos3i pos2) {
        EditSessionBoxIterator.remapBlocks(remapTable, pos1, pos2, buffer, bufferSize, this::flushInternal);
    }

    private CompletableFuture<Void> flushInternal() {
        if (buffer.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        List<EditSessionPendingChanges.PendingChange> toFlush = new ArrayList<>(buffer);
        buffer.clear();

        EditSessionBatchSubmitter.submitBatches(
            toFlush,
            sourceId,
            basePriority,
            bufferSize,
            chunkBatching,
            batchQueue,
            pendingBatches,
            totalQueued
        );

        return CompletableFuture.completedFuture(null);
    }

    /**
     * Backward-compatible alias for EditResult (extracted to EditResult.java).
     */
    public static class EditResult extends dev.buildpali.core.logic.edit.operation.EditResult {
        public EditResult(int successCount, int failureCount, long totalTimeMs) {
            super(successCount, failureCount, totalTimeMs);
        }
    }
}
