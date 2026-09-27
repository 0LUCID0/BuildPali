package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles serialization/packing of {@link BatchOperation} changes into flattened primitive arrays.
 */
class BatchDataPacker {

    static class PackedBatchData {
        final long[] positions;
        final int[] blockIds;
        final int total;

        PackedBatchData(long[] positions, int[] blockIds, int total) {
            this.positions = positions;
            this.blockIds = blockIds;
            this.total = total;
        }
    }

    static PackedBatchData pack(BatchOperation batch) {
        if (batch instanceof PackedBatchOperation) {
            PackedBatchOperation p = (PackedBatchOperation) batch;
            return new PackedBatchData(p.positions, p.ids, p.positions.length);
        }
        List<BatchOperation.BlockChange> changes = new ArrayList<>(Math.max(16, batch.getBlockCount()));
        batch.getBlockChanges().forEach(changes::add);

        int total = changes.size();
        long[] packedPositions = new long[total];
        int[] blockIds = new int[total];

        Block last = null;
        int lastId = 0;
        for (int i = 0; i < total; i++) {
            BatchOperation.BlockChange ch = changes.get(i);
            BlockPos3i pos = ch.getPosition();
            packedPositions[i] = PackedPos.pack(pos.getX(), pos.getY(), pos.getZ());
            Block b = ch.getBlock();
            if (b != last || last == null) {
                last = b;
                lastId = GlobalBlockPalette.getOrCreateId(b);
            }
            blockIds[i] = lastId;
        }
        return new PackedBatchData(packedPositions, blockIds, total);
    }

    static java.util.concurrent.CompletableFuture<dev.buildpali.api.edit.operation.BatchQueue.BatchResult> aggregateFutures(
            String batchId, List<java.util.concurrent.CompletableFuture<dev.buildpali.api.edit.operation.BatchQueue.BatchResult>> futures) {
        java.util.concurrent.CompletableFuture<dev.buildpali.api.edit.operation.BatchQueue.BatchResult> result = new java.util.concurrent.CompletableFuture<>();
        java.util.concurrent.CompletableFuture.allOf(futures.toArray(new java.util.concurrent.CompletableFuture<?>[0]))
            .whenComplete((v, ex) -> {
                int success = 0, failure = 0;
                long time = 0;
                boolean cancelled = false;
                for (java.util.concurrent.CompletableFuture<dev.buildpali.api.edit.operation.BatchQueue.BatchResult> f : futures) {
                    try {
                        dev.buildpali.api.edit.operation.BatchQueue.BatchResult r = f.get();
                        success += r.getSuccessCount();
                        failure += r.getFailureCount();
                        time += r.getProcessingTimeMs();
                        cancelled = cancelled || r.wasCancelled();
                    } catch (Exception e) {
                        cancelled = true;
                    }
                }
                result.complete(new BatchResultImpl(batchId, success, failure, time, cancelled));
            });
        return result;
    }
}
