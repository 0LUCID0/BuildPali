package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Encapsulates a batch operation queued for execution.
 */
class QueuedBatch {
    final BatchOperation batch;
    final CompletableFuture<BatchQueue.BatchResult> future;
    final long[] packedPositions;
    final int[] blockIds;
    final int totalBlocks;
    final AtomicInteger warmupTicks = new AtomicInteger(0);
    final AtomicInteger ticksElapsed = new AtomicInteger(0);
    volatile long progressStartMillis = 0L;
    volatile long lastDisplayMillis = 0L;
    volatile boolean warmupDone = false;
    final AtomicReference<Double> emaBps = new AtomicReference<>(0.0);
    // the pump's place in it
    volatile int next;
    volatile long startTime;
    volatile BatchStatsTracker.SourceStats stats;
    final AtomicInteger success = new AtomicInteger();
    final AtomicInteger failure = new AtomicInteger();

    QueuedBatch(BatchOperation batch, long[] positions, int[] blockIds) {
        this.batch = batch;
        this.future = new CompletableFuture<>();
        this.packedPositions = positions;
        this.blockIds = blockIds;
        this.totalBlocks = positions != null ? positions.length : 0;
    }

    int size() {
        return packedPositions != null ? packedPositions.length : 0;
    }

    void complete(boolean cancelled, int success, int failure, long time) {
        future.complete(new BatchResultImpl(batch.getBatchId(), success, failure, time, cancelled));
    }
}
