package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writes the block changes of one batch to the world on the scheduler, stopping early when the batch is cancelled.
 */
public class BatchProcessor {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-edit");

    private final Scheduler scheduler;
    private final WorldAccess worldAccess;

    public BatchProcessor(Scheduler scheduler, WorldAccess worldAccess) {
        this.scheduler = scheduler;
        this.worldAccess = worldAccess;
    }

    public CompletableFuture<Void> processBatch(BatchOperation batch) {
        if (batch == null || batch.isCancelled()) {
            return CompletableFuture.completedFuture(null);
        }
        Runnable task = () -> {
            for (BatchOperation.BlockChange change : batch.getBlockChanges()) {
                if (batch.isCancelled()) {
                    break;
                }
                if (change == null || change.getPosition() == null || change.getBlock() == null) {
                    continue;
                }
                BlockPos3i pos = change.getPosition();
                Block before = worldAccess != null ? worldAccess.getBlock(pos) : null;
                Block after = change.getBlock();
                if (worldAccess != null) {
                    worldAccess.setBlock(pos, after);
                }
                onBlockChange(batch.getBatchId(), pos, before, after);
            }
            if (worldAccess != null) {
                worldAccess.flush();
            }
        };
        if (scheduler != null) {
            CompletableFuture<Void> scheduled = scheduler.runAsync(task);
            return scheduled != null ? scheduled : CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(task);
    }

    protected void onBlockChange(String batchId, BlockPos3i pos, Block before, Block after) {
        if (LOG.isTraceEnabled()) LOG.trace("Block changed in batch {} at {}: {} -> {}", batchId, pos, before, after);
    }
}
