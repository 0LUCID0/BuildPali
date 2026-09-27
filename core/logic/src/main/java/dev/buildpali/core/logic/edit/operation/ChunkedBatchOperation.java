package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;

/**
 * Sub-slice representation of a larger {@link BatchOperation}.
 */
class ChunkedBatchOperation implements BatchOperation {
    final BatchOperation parent;
    private final int startIndex;
    private final int endIndex;

    ChunkedBatchOperation(BatchOperation parent, int start, int end) {
        this.parent = parent;
        this.startIndex = start;
        this.endIndex = end;
    }

    @Override
    public String getBatchId() {
        return parent.getBatchId() + "-" + startIndex;
    }

    @Override
    public String getSourceId() {
        return parent.getSourceId();
    }

    @Override
    public int getPriority() {
        return parent.getPriority();
    }

    @Override
    public int getBlockCount() {
        return Math.max(0, endIndex - startIndex);
    }

    @Override
    public Iterable<BlockChange> getBlockChanges() {
        return Collections.emptyList();
    }

    @Override
    public void addBlockChange(BlockPos3i pos, Block block) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void cancel() {
        parent.cancel();
    }

    @Override
    public boolean isCancelled() {
        return parent.isCancelled();
    }
}
