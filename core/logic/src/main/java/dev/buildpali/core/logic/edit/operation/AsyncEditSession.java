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
    private final List<PendingChange> buffer = new ArrayList<>();
    private final AtomicInteger totalQueued = new AtomicInteger(0);
    private final List<CompletableFuture<BatchQueue.BatchResult>> pendingBatches = new ArrayList<>();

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
            buffer.add(new PendingChange(pos, block));


            if (buffer.size() >= bufferSize) {
                flushFull();
            }
        }
    }

    /**
     * A full buffer's flush: all but the changes at its end that are in one section, which wait for the rest of that
     * section. An edit that goes a section at a time (PackedPos.forEachBySection) then hands each section over whole,
     * and a whole section is written in one go.
     */
    private void flushFull() {
        int n = buffer.size();
        BlockPos3i last = buffer.get(n - 1).getPosition();
        int sx = last.getX() >> 4, sy = last.getY() >> 4, sz = last.getZ() >> 4;
        int from = n - 1;
        while (from > 0) {
            BlockPos3i p = buffer.get(from - 1).getPosition();
            if (p.getX() >> 4 != sx || p.getY() >> 4 != sy || p.getZ() >> 4 != sz) break;
            from--;
        }
        if (from == 0) {   // one section, all of it: nothing to wait for
            flushInternal();
            return;
        }
        List<PendingChange> rest = new ArrayList<>(buffer.subList(from, n));
        buffer.subList(from, n).clear();
        flushInternal();
        buffer.addAll(rest);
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
                buffer.add(new PendingChange(entry.getKey(), entry.getValue()));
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
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(pattern, "pattern");
        if (writeFilter != null && !writeFilter.test(pos)) {
            return;
        }

        // Patterns that change what is there (^type) get the current block; every pattern gets
        // the player. A "keep" answer (null, or the current block) writes nothing.
        Block current = currentBlocks != null && pattern.readsCurrentBlock() ? currentBlocks.apply(pos) : null;
        applyPattern(pos, pattern, current);
    }

    /**
     * As {@link #setBlockWithPattern(BlockPos3i, Pattern)}, with the block already read by the
     * caller (a replace tests its mask on it) — no second read of the world.
     */
    public void setBlockWithPattern(BlockPos3i pos, Pattern pattern, Block currentBlock) {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(pattern, "pattern");
        if (writeFilter != null && !writeFilter.test(pos)) {
            return;
        }
        applyPattern(pos, pattern, currentBlock);
    }

    private void applyPattern(BlockPos3i pos, Pattern pattern, Block current) {
        Block block = pattern.apply(patternContext, pos, current);
        if (block == null || block == current) {
            return;   // the pattern keeps what is there: nothing to write
        }
        setBlock(pos, block);
    }

    /** Reads the block a pattern is about to replace; null = patterns see no current block. */
    private java.util.function.Function<BlockPos3i, Block> currentBlocks;
    /** Handed to every pattern (player, random); may be null. */
    private PatternContext patternContext;

    /**
     * What patterns see when applied through {@link #setBlockWithPattern}: the block being
     * replaced and a context with the player. The platform sets this when it makes the session.
     */
    public AsyncEditSession setPatternEnvironment(java.util.function.Function<BlockPos3i, Block> currentBlocks,
                                                  PatternContext context) {
        this.currentBlocks = currentBlocks;
        this.patternContext = context;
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
                    return collectResults(batchesCopy);
                })
                .exceptionally(ex -> {
                    LOGGER.log(Level.SEVERE, "Exception in AsyncEditSession.commit: {0}", ex.getMessage());
                    return collectResults(batchesCopy);
                });
        });
    }

    private EditResult collectResults(List<CompletableFuture<BatchQueue.BatchResult>> batches) {
        int totalSuccess = 0;
        int totalFailure = 0;
        long totalTime = 0;

        for (CompletableFuture<BatchQueue.BatchResult> future : batches) {
            try {
                BatchQueue.BatchResult result = future.getNow(null);
                if (result != null) {
                    totalSuccess += result.getSuccessCount();
                    totalFailure += result.getFailureCount();
                    totalTime += result.getProcessingTimeMs();
                }
            } catch (Exception e) {
                // Batch failed or not completed
            }
        }

        return new EditResult(totalSuccess, totalFailure, totalTime);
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
            for (PendingChange change : buffer) {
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
     * block1이 있는 위치에 block2로, block2가 있는 위치에 block1로 교환.
     *
     * Note: 실제 swap은 BatchQueue에서 현재 블록을 읽어야 함.
     * 이 메서드는 swap 작업을 마킹만 함.
     *
     * @param block1 첫 번째 블록
     * @param block2 두 번째 블록
     * @param pos1 선택 영역 시작
     * @param pos2 선택 영역 끝
     */
    public void swapBlocks(Block block1, Block block2, BlockPos3i pos1, BlockPos3i pos2) {
        Objects.requireNonNull(block1, "block1");
        Objects.requireNonNull(block2, "block2");
        Objects.requireNonNull(pos1, "pos1");
        Objects.requireNonNull(pos2, "pos2");

        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        // Swap은 특수 작업 - SwapPendingChange로 마킹
        synchronized (buffer) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        buffer.add(new SwapPendingChange(pos, block1, block2));
                    }
                }
            }

            if (buffer.size() >= bufferSize) {
                flushInternal();
            }
        }
    }

    /**
     * Remaps blocks based on material mapping.
     * 예: oak→spruce 시 oak_log→spruce_log, oak_planks→spruce_planks 등
     *
     * @param remapTable 블록 ID 매핑 테이블 (fromBlock → toBlock)
     * @param pos1 선택 영역 시작
     * @param pos2 선택 영역 끝
     */
    public void remapBlocks(Map<String, String> remapTable, BlockPos3i pos1, BlockPos3i pos2) {
        Objects.requireNonNull(remapTable, "remapTable");
        Objects.requireNonNull(pos1, "pos1");
        Objects.requireNonNull(pos2, "pos2");

        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        synchronized (buffer) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        buffer.add(new RemapPendingChange(pos, remapTable));
                    }
                }
            }

            if (buffer.size() >= bufferSize) {
                flushInternal();
            }
        }
    }

    private CompletableFuture<Void> flushInternal() {
        if (buffer.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        List<PendingChange> toFlush = new ArrayList<>(buffer);
        buffer.clear();

        // Create batches synchronously to avoid race condition
        List<BatchOperation> batches;
        if (chunkBatching) {
            // packed per chunk as the queue runs them: no object per change on the way
            batches = ChunkBatcher.packByChunk(
                toFlush,
                sourceId,
                basePriority
            );
        } else {
            batches = ChunkBatcher.batchBySize(
                toFlush,
                sourceId,
                basePriority,
                bufferSize
            );
        }

        // Submit batches and collect futures synchronously
        for (BatchOperation batch : batches) {
            CompletableFuture<BatchQueue.BatchResult> future = batchQueue.submit(batch);
            pendingBatches.add(future);
            totalQueued.addAndGet(batch.getBlockCount());
        }

        // Return completed future since batching is done synchronously
        return CompletableFuture.completedFuture(null);
    }

    private static class PendingChange implements BatchOperation.BlockChange {
        private final BlockPos3i position;
        private final Block block;

        PendingChange(BlockPos3i position, Block block) {
            this.position = position;
            this.block = block;
        }

        @Override
        public BlockPos3i getPosition() {
            return position;
        }

        @Override
        public Block getBlock() {
            return block;
        }
    }

    /**
     * Swap 작업을 위한 PendingChange.
     * 실제 블록 교환은 BatchQueue에서 현재 블록을 읽어 처리함.
     */
    private static class SwapPendingChange extends PendingChange {
        SwapPendingChange(BlockPos3i position, Block block1, Block block2) {
            super(position, block1); // 기본 블록은 block1
        }
    }

    /**
     * Remap 작업을 위한 PendingChange.
     * 재질 매핑 테이블을 기반으로 블록 교체.
     */
    private static class RemapPendingChange extends PendingChange {
        RemapPendingChange(BlockPos3i position, Map<String, String> remapTable) {
            super(position, null); // 블록은 나중에 결정
        }
    }

    /**
     * Result of an edit session commit.
     */
    public static class EditResult {
        private final int successCount;
        private final int failureCount;
        private final long totalTimeMs;

        EditResult(int successCount, int failureCount, long totalTimeMs) {
            this.successCount = successCount;
            this.failureCount = failureCount;
            this.totalTimeMs = totalTimeMs;
        }

        public int getSuccessCount() {
            return successCount;
        }

        public int getFailureCount() {
            return failureCount;
        }

        long getTotalTimeMs() {
            return totalTimeMs;
        }

        public int getTotalCount() {
            return successCount + failureCount;
        }

        public boolean isSuccess() {
            return failureCount == 0;
        }
    }
}
