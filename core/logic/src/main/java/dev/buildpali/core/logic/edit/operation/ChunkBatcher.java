package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * Groups block changes by chunk for optimal batch processing.
 * This improves cache locality and reduces chunk loading overhead.
 */
public class ChunkBatcher {

    /**
     * Every batch's number, across flushes and sessions. It counted from 0 in each call, so a session's flushes
     * named their batches alike (batch-0 every time, or the same chunk at the same place), and history — which
     * follows an edit's batches by name — closed the edit when the first of a name finished and dropped the rest.
     */
    private static final java.util.concurrent.atomic.AtomicLong SEQUENCE = new java.util.concurrent.atomic.AtomicLong();

    /**
     * Groups block changes into chunk-aligned batches for better performance.
     *
     * @param changes input block changes
     * @param sourceId source identifier
     * @param basePriority base priority for generated batches
     * @return list of chunk-optimized batches
     */
    public static List<BatchOperation> batchByChunk(
            Iterable<? extends BatchOperation.BlockChange> changes,
            String sourceId,
            int basePriority) {

        Objects.requireNonNull(changes, "changes");
        Objects.requireNonNull(sourceId, "sourceId");

        // Group by chunk coordinates
        Map<ChunkCoord, List<BatchOperation.BlockChange>> chunkMap = new HashMap<>();

        for (BatchOperation.BlockChange change : changes) {
            ChunkCoord coord = getChunkCoord(change.getPosition());
            chunkMap.computeIfAbsent(coord, k -> new ArrayList<>()).add(change);
        }

        // Create batches
        List<BatchOperation> batches = new ArrayList<>();

        for (Map.Entry<ChunkCoord, List<BatchOperation.BlockChange>> entry : chunkMap.entrySet()) {
            String batchId = String.format("%s-chunk-%d-%d-%d",
                sourceId,
                entry.getKey().x,
                entry.getKey().z,
                SEQUENCE.getAndIncrement());

            SimpleBatchOperation.Builder builder = new SimpleBatchOperation.Builder(batchId, sourceId)
                .priority(basePriority);

            for (BatchOperation.BlockChange change : entry.getValue()) {
                builder.addChange(change.getPosition(), change.getBlock());
            }

            batches.add(builder.build());
        }

        return batches;
    }

    /**
     * Groups block changes into fixed-size batches.
     *
     * @param changes input block changes
     * @param sourceId source identifier
     * @param basePriority base priority
     * @param maxBatchSize maximum number of blocks per batch
     * @return list of size-limited batches
     */
    public static List<BatchOperation> batchBySize(
            Iterable<? extends BatchOperation.BlockChange> changes,
            String sourceId,
            int basePriority,
            int maxBatchSize) {

        Objects.requireNonNull(changes, "changes");
        Objects.requireNonNull(sourceId, "sourceId");

        if (maxBatchSize <= 0) {
            throw new IllegalArgumentException("maxBatchSize must be positive");
        }

        List<BatchOperation> batches = new ArrayList<>();
        SimpleBatchOperation.Builder currentBuilder = null;
        int currentSize = 0;

        for (BatchOperation.BlockChange change : changes) {
            if (currentBuilder == null || currentSize >= maxBatchSize) {
                if (currentBuilder != null) {
                    batches.add(currentBuilder.build());
                }

                String batchId = String.format("%s-batch-%d", sourceId, SEQUENCE.getAndIncrement());
                currentBuilder = new SimpleBatchOperation.Builder(batchId, sourceId)
                    .priority(basePriority);
                currentSize = 0;
            }

            currentBuilder.addChange(change.getPosition(), change.getBlock());
            currentSize++;
        }

        // Add final batch
        if (currentBuilder != null && currentSize > 0) {
            batches.add(currentBuilder.build());
        }

        return batches;
    }

    /**
     * Creates a single batch from all changes (no grouping).
     *
     * @param changes input block changes
     * @param batchId batch identifier
     * @param sourceId source identifier
     * @param priority priority value
     * @return single batch operation
     */
    public static BatchOperation createBatch(
            Iterable<? extends BatchOperation.BlockChange> changes,
            String batchId,
            String sourceId,
            int priority) {

        SimpleBatchOperation.Builder builder = new SimpleBatchOperation.Builder(batchId, sourceId)
            .priority(priority);

        for (BatchOperation.BlockChange change : changes) {
            builder.addChange(change.getPosition(), change.getBlock());
        }

        return builder.build();
    }

    private static ChunkCoord getChunkCoord(BlockPos3i pos) {
        // Minecraft chunks are only on XZ plane (Y is not chunked)
        return new ChunkCoord(
            pos.getX() >> 4,  // Divide by 16
            pos.getZ() >> 4   // Divide by 16
        );
    }

    private static class ChunkCoord {
        final int x;
        final int z;

        ChunkCoord(int x, int z) {
            this.x = x;
            this.z = z;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ChunkCoord)) return false;
            ChunkCoord that = (ChunkCoord) o;
            return x == that.x && z == that.z;
        }

        @Override
        public int hashCode() {
            return 31 * x + z;
        }
    }
}

