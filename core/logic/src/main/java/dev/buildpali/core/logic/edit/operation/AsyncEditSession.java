package dev.buildpali.core.logic.edit.operation;
import dev.buildpali.api.edit.pattern.Pattern;
import java.util.Map;


import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.api.edit.pattern.PatternContext;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Async edit session that buffers block changes and submits them
 * as optimized batches to the BatchQueue.
 * <p>
 * This provides a high-level API for async world editing with
 * automatic batching, throttling, and progress tracking.
 *
 * <p>Parts: what the edit reads, and holding its writes for that; queueing blocks and patterns; flushing, committing and
 * cancelling batches.</p>
 */
public class AsyncEditSession {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-edit");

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

    /** Most changes an edit that reads neighbours may hold before it is refused (see {@link #declareReads}). */
    public static final int DEFAULT_HELD_WRITES_LIMIT = 2_000_000;

    // > 0 while a mask or pattern of this edit reads neighbouring cells: writes are held until commit
    private volatile int readDistance;
    private int heldWritesLimit = DEFAULT_HELD_WRITES_LIMIT;
    // a mask of this edit read light: only blocks are remembered past the hold limit, so the edit is refused there
    private volatile boolean readsLight;
    // whether this edit already handed changes to the queue (a later neighbour read could no longer be pre-edit)
    private boolean flushedAny;
    // past the hold limit with a world to read: changes go to the queue, each cell's old block remembered first, and
    // reads through the pre-edit view answer with it
    private final PreEditValues preEdit = new PreEditValues();
    private volatile WorldAccess preEditWorld;
    private boolean spilling;
    // the most cells this edit may write (MAX_VALUE: any), how many it has, and its batches until commit
    private int blockLimit = Integer.MAX_VALUE;
    private long counted;
    private final List<BatchOperation> kept = new ArrayList<>();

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
    public void setWriteFilter(Predicate<BlockPos3i> filter) {
        this.writeFilter = filter;
    }

    private Predicate<BlockPos3i> writeFilter;

    /**
     * FastAsyncWorldEdit's //gtransform: where each write really goes — none, one or several
     * places (an offset, a spread, a scale about a pivot). Null writes where asked.
     */
    public void setWriteTransform(Function<BlockPos3i, List<BlockPos3i>> transform) {
        this.writeTransform = transform;
    }

    private Function<BlockPos3i, List<BlockPos3i>> writeTransform;

    /** The cells whose pattern waits for all of them ({@link Pattern#needsAllCells}); null without such a pattern. */
    private WholeAreaCells wholeArea;

    /**
     * Queues a block change for async processing.
     *
     * @param pos block position
     * @param block new block
     */
    public void setBlock(BlockPos3i pos, Block block) {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(block, "block");
        noteOverwritten(pos);
        if (writeTransform != null) {
            for (BlockPos3i p : writeTransform.apply(pos)) queue(p, block);
            return;
        }
        queue(pos, block);
    }

    public boolean hasWriteTransform() {
        return writeTransform != null;
    }

    public boolean hasWriteFilter() {
        return writeFilter != null;
    }

    public boolean isChunkBatching() {
        return chunkBatching;
    }

    /** Creates a box-fill batch stamped with this session's identity and priority for pre-decided streaming. */
    public BatchOperation createBoxBatch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block) {
        return new BoxFillBatchOperation(
            sourceId + "-halo-box-" + ChunkBatcher.nextSequence(),
            sourceId, basePriority, minX, minY, minZ, maxX, maxY, maxZ, block);
    }

    /** Creates a packed chunk batch stamped with this session's identity and priority for pre-decided streaming. */
    public BatchOperation createPackedBatch(int cx, int cz, long[] positions, int[] ids) {
        return new PackedBatchOperation(
            sourceId + "-halo-" + cx + "-" + cz + "-" + ChunkBatcher.nextSequence(),
            sourceId, basePriority, positions, ids);
    }

    /** Submits pre-decided batches directly to the queue without buffering or holding changes. */
    public void submitPreDecidedBatches(List<BatchOperation> batches) {
        if (batches == null || batches.isEmpty()) {
            return;
        }
        synchronized (buffer) {
            if (!buffer.isEmpty()) {
                flushInternal();
            }
            flushedAny = true;
            for (BatchOperation batch : batches) {
                count(batch.getBlockCount());
                submit(batch);
            }
        }
    }

    /**
     * Submits a single-block axis-aligned box directly to the queue without buffering per-block change objects.
     * Returns {@code false} when filters, transforms, neighbour reads, or non-chunk batching require per-cell handling.
     */
    public boolean fillBox(BlockPos3i pos1, BlockPos3i pos2, Block block) {
        if (pos1 == null || pos2 == null || block == null
                || writeFilter != null || writeTransform != null || readDistance > 0 || !chunkBatching) {
            return false;
        }
        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume <= 0 || volume > Integer.MAX_VALUE) {
            return false;
        }
        synchronized (buffer) {
            count(volume);
            flushInternal();
            flushedAny = true;
            if (batchQueue instanceof BatchQueueImpl) {
                String id = sourceId + "-box-" + (minX >> 4) + "-" + (minY >> 4) + "-" + (minZ >> 4)
                    + "-" + ChunkBatcher.nextSequence();
                BoxFillBatchOperation whole = new BoxFillBatchOperation(
                    id, sourceId, basePriority, minX, minY, minZ, maxX, maxY, maxZ, block);
                submit(whole);
            } else {
                List<BoxFillBatchOperation> slices = BoxFillBatchOperation.sliceByChunkAndSections(
                    sourceId, basePriority, minX, minY, minZ, maxX, maxY, maxZ, block);
                for (BoxFillBatchOperation slice : slices) submit(slice);
            }
        }
        return true;
    }

    /**
     * Submits a single-block axis-aligned replace ({@code fromBlockId -> toBlock}) directly to the bulk queue without
     * buffering per-cell arrays. Returns {@code false} when filters, transforms, or non-chunk batching apply.
     */
    public boolean replaceBox(BlockPos3i pos1, BlockPos3i pos2, String fromBlockId, Block toBlock) {
        if (pos1 == null || pos2 == null || fromBlockId == null || fromBlockId.isEmpty() || toBlock == null
                || writeFilter != null || writeTransform != null || readDistance > 0 || !chunkBatching
                || !(batchQueue instanceof BatchQueueImpl)) {
            return false;
        }
        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume <= 0 || volume > Integer.MAX_VALUE) {
            return false;
        }
        synchronized (buffer) {
            count(volume);
            flushInternal();
            flushedAny = true;
            String id = sourceId + "-rbox-" + (minX >> 4) + "-" + (minY >> 4) + "-" + (minZ >> 4)
                + "-" + ChunkBatcher.nextSequence();
            BoxFillBatchOperation whole = new BoxFillBatchOperation(
                id, sourceId, basePriority, minX, minY, minZ, maxX, maxY, maxZ, toBlock, fromBlockId);
            submit(whole);
        }
        return true;
    }

    private void queue(BlockPos3i pos, Block block) {
        if (writeFilter != null && !writeFilter.test(pos)) {
            return;
        }

        synchronized (buffer) {
            count(1);
            buffer.add(new EditSessionPendingChanges.PendingChange(pos, block));
            afterAdd(false);
        }
    }

    /**
     * After changes were buffered: hold them while something reads neighbours, past the hold limit go on remembering
     * old blocks (or refuse when no pre-edit view was made), else hand a full buffer to the queue. Holds the buffer lock.
     */
    private void afterAdd(boolean whole) {
        if (readDistance > 0 && !spilling) {
            if (buffer.size() > heldWritesLimit && preEditWorld != null && !readsLight) {
                spilling = true;
                LOGGER.debug("Edit {} holds more than {} changes; writing on, reads take remembered old blocks", sourceId, heldWritesLimit);
            } else if (buffer.size() > heldWritesLimit) {
                buffer.clear();   // nothing of this edit was written yet: refusing leaves the world as it was
                int limit = heldWritesLimit;
                readDistance = 0;
                flushedAny = false;
                throw new HeldWritesLimitException(limit);
            } else {
                return;
            }
        }
        if (buffer.size() >= bufferSize) {
            if (whole) flushInternal();
            else flushFull();
        }
    }

    /**
     * Declares that this edit's mask or pattern reads cells up to {@code distance} away from the one it decides
     * ({@link dev.buildpali.core.logic.edit.mask.ReadDistance}). Such reads must see the world as it was before
     * the edit, whatever order cells are processed in, so from then on the session holds every change until
     * {@link #commit} instead of handing full buffers to the queue. Past the limit it goes on writing when a
     * {@link #preEditView} was made (reads through it take the cells' remembered old blocks), and otherwise, or when
     * light was read (old light is not remembered), refuses the edit ({@link HeldWritesLimitException}). Distance 0 changes nothing.
     */
    public void declareReads(int distance) {
        if (distance <= readDistance) return;   // the common case, per cell: no lock
        synchronized (buffer) {
            if (flushedAny && readDistance == 0) {
                LOGGER.warn("Edit {} declared neighbour reads after it already wrote; earlier writes may be read back", sourceId);
            }
            readDistance = Math.max(readDistance, distance);
        }
    }

    /**
     * The world as this edit's masks and patterns should read it: past the hold limit, cells already handed to the
     * queue answer with their pre-edit block. Making it lets a neighbour-reading edit go past the limit instead of
     * being refused. Reads of {@code world} itself are not changed.
     */
    public WorldAccess preEditView(WorldAccess world) {
        if (world == null) return null;
        if (world instanceof PreEditWorldView) world = ((PreEditWorldView) world).world();
        preEditWorld = world;
        return new PreEditWorldView(world, preEdit, () -> readsLight = true);
    }

    /** Whether this edit holds its changes until commit because something in it reads neighbouring cells. */
    public boolean holdsWrites() {
        synchronized (buffer) {
            return readDistance > 0;
        }
    }

    /** The most changes a neighbour-reading edit may hold before it is refused. */
    public AsyncEditSession setHeldWritesLimit(int limit) {
        if (limit <= 0) throw new IllegalArgumentException("limit must be positive");
        this.heldWritesLimit = limit;
        return this;
    }

    /**
     * Refuses this edit when it writes more than {@code max} cells. Until then nothing may reach the world, so every
     * batch is kept until {@link #commit}; the write that is one too many drops them all and throws
     * {@link BlockLimitException}, as does any later one: an edit is done whole or not at all.
     */
    public AsyncEditSession setBlockLimit(int max) {
        if (max <= 0) throw new IllegalArgumentException("max must be positive");
        blockLimit = max;
        return this;
    }

    /** Counts {@code cells} more writes against the limit. Holds the buffer lock. */
    private void count(long cells) {
        if (blockLimit == Integer.MAX_VALUE) return;
        counted += cells;
        if (counted <= blockLimit) return;
        buffer.clear();
        kept.clear();
        wholeArea = null;
        throw new BlockLimitException(blockLimit);
    }

    /** Hands a batch to the queue, or keeps it until commit while a block limit may still refuse the edit. */
    private void submit(BatchOperation batch) {
        if (blockLimit != Integer.MAX_VALUE) {
            kept.add(batch);
            return;
        }
        pendingBatches.add(batchQueue.submit(batch));
        totalQueued.addAndGet(batch.getBlockCount());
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
                noteOverwritten(entry.getKey());
                if (writeFilter != null && !writeFilter.test(entry.getKey())) continue;
                count(1);
                buffer.add(new EditSessionPendingChanges.PendingChange(entry.getKey(), entry.getValue()));
            }
            afterAdd(true);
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
        declareReads(pattern == null ? 0 : pattern.readDistance());
        if (pattern != null && pattern.needsAllCells()) {
            waitForAllCells(pos, pattern, pattern.readsCurrentBlock() ? patternApplier.currentAt(pos) : null);
            return;
        }
        patternApplier.apply(pos, pattern, writeFilter, this::setBlock);
    }

    /**
     * The block {@code pattern} would place at {@code pos}, without placing it: null when it keeps what is there, or can
     * only tell once every cell of the edit is known.
     */
    public Block patternBlock(BlockPos3i pos, Pattern pattern) {
        declareReads(pattern.readDistance());
        return pattern.needsAllCells() ? null : patternApplier.blockAt(pos, pattern);
    }

    /** Keeps the cell for {@link #commit}: its pattern can only place it once it knows every cell of the edit. */
    private void waitForAllCells(BlockPos3i pos, Pattern pattern, Block current) {
        Objects.requireNonNull(pos, "pos");
        if (writeFilter != null && !writeFilter.test(pos)) return;
        synchronized (buffer) {
            if (wholeArea == null) wholeArea = new WholeAreaCells();
            if (writeTransform != null || wholeArea.size() >= heldWritesLimit) {
                wholeArea = null;
                buffer.clear();
                throw writeTransform != null ? WholeAreaException.transformed() : WholeAreaException.tooLarge(heldWritesLimit);
            }
            wholeArea.add(pos, pattern, current);
        }
    }

    private void noteOverwritten(BlockPos3i pos) {
        synchronized (buffer) {
            if (wholeArea != null) wholeArea.overwritten(pos);
        }
    }

    private void placeWholeArea() {
        WholeAreaCells cells;
        synchronized (buffer) {
            cells = wholeArea;
            wholeArea = null;
        }
        if (cells != null) patternApplier.placeAll(cells, this::setBlock);
    }

    /**
     * As {@link #setBlockWithPattern(BlockPos3i, Pattern)}, with the block already read by the
     * caller (a replace tests its mask on it) — no second read of the world.
     */
    public void setBlockWithPattern(BlockPos3i pos, Pattern pattern, Block currentBlock) {
        declareReads(pattern == null ? 0 : pattern.readDistance());
        if (pattern != null && pattern.needsAllCells()) {
            waitForAllCells(pos, pattern, currentBlock);
            return;
        }
        patternApplier.applyWithCurrent(pos, pattern, currentBlock, writeFilter, this::setBlock);
    }

    /**
     * What patterns see when applied through {@link #setBlockWithPattern}: the block being
     * replaced and a context with the player. The platform sets this when it makes the session.
     */
    public AsyncEditSession setPatternEnvironment(Function<BlockPos3i, Block> currentBlocks,
                                                  PatternContext context) {
        patternApplier.setEnvironment(currentBlocks, context);
        return this;
    }

    /** The seed of the pattern context this session's patterns see (0 without one): masks of the same edit bind it. */
    public long seed() {
        return patternApplier.seed();
    }

    /**
     * Flushes all buffered changes to the batch queue.
     *
     * @return future that completes when all batches are submitted
     */
    public CompletableFuture<Void> flush() {
        synchronized (buffer) {
            LOGGER.trace("AsyncEditSession.flush() - buffer size: " + buffer.size());
            return flushInternal();
        }
    }

    /**
     * Waits for all batches to complete processing.
     *
     * @return future that completes when all batches finish; of an edit that was cancelled, with a
     *         {@link CancellationException} once its blocks are as before
     */
    public CompletableFuture<EditResult> commit() {
        LOGGER.trace("AsyncEditSession.commit() called - pending batches: " + pendingBatches.size());
        // Don't clear pendingBatches - they may already contain batches from auto-flush

        placeWholeArea();
        CompletableFuture<Void> flushed;
        synchronized (buffer) {
            flushed = flushInternal();
            for (BatchOperation batch : kept) {   // within its limit: now it may write
                pendingBatches.add(batchQueue.submit(batch));
                totalQueued.addAndGet(batch.getBlockCount());
            }
            kept.clear();
            counted = 0;
            // the next edit through this session starts over: it declares its own reads
            readDistance = 0;
            flushedAny = false;
            spilling = false;
            preEdit.clear();
            preEditWorld = null;
            readsLight = false;
        }
        return flushed.thenCompose(v -> {
            LOGGER.trace("AsyncEditSession flush complete, waiting for " + pendingBatches.size() + " batches");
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
            LOGGER.debug("AsyncEditSession.commit() - {} batches to wait for", batchCount);

            if (batchCount == 0) {
                LOGGER.debug("AsyncEditSession.commit() - no batches");
                return unlessCancelled(new EditResult(0, 0, 0));
            }

            CompletableFuture<?>[] futures = batchesCopy.toArray(new CompletableFuture<?>[0]);

            return CompletableFuture.allOf(futures)
                .thenApply(ignored -> {
                    LOGGER.debug("AsyncEditSession - all {} batches completed", batchCount);
                    return EditSessionBatchCollector.collectResults(batchesCopy);
                })
                .exceptionally(ex -> {
                    LOGGER.error("Exception in AsyncEditSession.commit", ex);
                    return EditSessionBatchCollector.collectResults(batchesCopy);
                })
                .thenCompose(this::unlessCancelled);
        });
    }

    /** {@code result}; of a cancelled edit a {@link CancellationException}, once what it had written is taken back. */
    private CompletableFuture<EditResult> unlessCancelled(EditResult result) {
        CompletableFuture<Integer> takenBack = batchQueue.takenBack();
        if (takenBack == null) return CompletableFuture.completedFuture(result);
        return takenBack.handle((blocks, e) -> {
            throw new CancellationException();
        });
    }

    /**
     * Gives the edit up: nothing more is written, and what it has written is taken back.
     *
     * @return done once it is, with how many blocks that were
     */
    public CompletableFuture<Integer> cancel() {
        synchronized (buffer) {
            buffer.clear();
            kept.clear();
            wholeArea = null;
        }
        batchQueue.cancel();
        CompletableFuture<Integer> takenBack = batchQueue.takenBack();
        return takenBack != null ? takenBack : CompletableFuture.completedFuture(0);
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

    private CompletableFuture<Void> flushInternal() {
        if (buffer.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        List<EditSessionPendingChanges.PendingChange> toFlush = new ArrayList<>(buffer);
        buffer.clear();
        flushedAny = true;
        WorldAccess world = preEditWorld;
        if (spilling && world != null) {
            // before the queue can write them: what these cells hold now is what they held before this edit
            for (EditSessionPendingChanges.PendingChange c : toFlush) preEdit.remember(c.getPosition(), world.getBlock(c.getPosition()));
        }

        EditSessionBatchSubmitter.submitBatches(
            toFlush,
            sourceId,
            basePriority,
            bufferSize,
            chunkBatching,
            this::submit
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
