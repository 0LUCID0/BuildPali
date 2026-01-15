package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Simple implementation of BatchOperation for grouping block changes.
 */
public class SimpleBatchOperation implements BatchOperation {

    private final String batchId;
    private final String sourceId;
    private final int priority;
    private final List<BlockChangeImpl> changes;
    private final AtomicBoolean cancelled;

    public SimpleBatchOperation(String batchId, String sourceId, int priority) {
        this.batchId = Objects.requireNonNull(batchId, "batchId");
        this.sourceId = Objects.requireNonNull(sourceId, "sourceId");
        this.priority = priority;
        this.changes = new ArrayList<>();
        this.cancelled = new AtomicBoolean(false);
    }

    @Override
    public String getBatchId() {
        return batchId;
    }

    @Override
    public int getBlockCount() {
        return changes.size();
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
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(block, "block");
        changes.add(new BlockChangeImpl(pos, block));
    }

    @Override
    public Iterable<BlockChange> getBlockChanges() {
        return Collections.unmodifiableList(changes);
    }

    private static class BlockChangeImpl implements BlockChange {
        private final BlockPos3i position;
        private final Block block;

        BlockChangeImpl(BlockPos3i position, Block block) {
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
     * Builder for creating batch operations with fluent API.
     */
    public static class Builder {
        private final String batchId;
        private final String sourceId;
        private int priority = 0;
        private final List<BlockChangeImpl> changes = new ArrayList<>();

        public Builder(String batchId, String sourceId) {
            this.batchId = Objects.requireNonNull(batchId, "batchId");
            this.sourceId = Objects.requireNonNull(sourceId, "sourceId");
        }

        public Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        public Builder addChange(BlockPos3i pos, Block block) {
            Objects.requireNonNull(pos, "pos");
            Objects.requireNonNull(block, "block");
            changes.add(new BlockChangeImpl(pos, block));
            return this;
        }

        public Builder addChanges(Iterable<BlockChange> blockChanges) {
            for (BlockChange change : blockChanges) {
                changes.add(new BlockChangeImpl(change.getPosition(), change.getBlock()));
            }
            return this;
        }

        public SimpleBatchOperation build() {
            SimpleBatchOperation batch = new SimpleBatchOperation(batchId, sourceId, priority);
            batch.changes.addAll(changes);
            return batch;
        }
    }
}

