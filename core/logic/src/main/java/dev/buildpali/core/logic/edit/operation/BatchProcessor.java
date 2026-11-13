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

public class BatchProcessor {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-edit");

    private final Scheduler scheduler;
    private final WorldAccess worldAccess;

    public BatchProcessor(Scheduler scheduler, WorldAccess worldAccess) {
        this.scheduler = scheduler;
        this.worldAccess = worldAccess;
    }

    public CompletableFuture<Void> processBatch(BatchOperation batch) {
        // 배치 처리 로직 구현
        return CompletableFuture.completedFuture(null);
    }

    protected void onBlockChange(String batchId, BlockPos3i pos, Block before, Block after) {
        if (LOG.isTraceEnabled()) LOG.trace("Block changed in batch {} at {}: {} -> {}", batchId, pos, before, after);
    }
}
