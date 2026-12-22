package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.AbstractList;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A batch already in the form the queue runs: positions as PackedPos longs, blocks as GlobalBlockPalette ids, one chunk's
 * worth, made straight from an edit's changes ({@link ChunkBatcher#packByChunk}). A SimpleBatchOperation copied every
 * change into an object of its own, and the queue then copied them into a list and packed them one by one (a palette
 * key string per block, and a debug line built per block even with debug off): most of an edit's time off the server.
 * <p>
 * Fixed once made: {@link #addBlockChange} refuses. {@link #getBlockChanges} makes the changes as objects when asked.
 */
public final class PackedBatchOperation implements BatchOperation {

    private final String batchId;
    private final String sourceId;
    private final int priority;
    final long[] positions;
    final int[] ids;
    final int count;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    /** {@code positions} and {@code ids} of the same length, owned by the batch from here on. */
    public PackedBatchOperation(String batchId, String sourceId, int priority, long[] positions, int[] ids) {
        this(batchId, sourceId, priority, positions, ids, positions.length);
    }

    /** First {@code count} entries of {@code positions} and {@code ids}, owned by the batch from here on. */
    PackedBatchOperation(String batchId, String sourceId, int priority, long[] positions, int[] ids, int count) {
        this.batchId = Objects.requireNonNull(batchId, "batchId");
        this.sourceId = Objects.requireNonNull(sourceId, "sourceId");
        this.priority = priority;
        if (positions.length != ids.length) throw new IllegalArgumentException("positions and ids differ in length");
        if (count < 0 || count > positions.length) throw new IllegalArgumentException("count out of range: " + count);
        this.positions = positions;
        this.ids = ids;
        this.count = count;
    }

    @Override
    public String getBatchId() {
        return batchId;
    }

    @Override
    public int getBlockCount() {
        return count;
    }

    @Override
    public int getPriority() {
        return priority;
    }

    @Override
    public boolean isCancelled() {
        return cancelled.get();
    }

    @Override
    public void cancel() {
        cancelled.set(true);
    }

    @Override
    public String getSourceId() {
        return sourceId;
    }

    @Override
    public void addBlockChange(BlockPos3i pos, Block block) {
        throw new UnsupportedOperationException("a packed batch is fixed once made");
    }

    @Override
    public Iterable<BlockChange> getBlockChanges() {
        return new AbstractList<BlockChange>() {
            @Override
            public BlockChange get(int i) {
                final long p = positions[i];
                final int id = ids[i];
                return new BlockChange() {
                    @Override
                    public BlockPos3i getPosition() {
                        return new BlockPos3i(PackedPos.unpackX(p), PackedPos.unpackY(p), PackedPos.unpackZ(p));
                    }

                    @Override
                    public Block getBlock() {
                        return GlobalBlockPalette.getBlock(id);
                    }
                };
            }

            @Override
            public int size() {
                return count;
            }
        };
    }
}
