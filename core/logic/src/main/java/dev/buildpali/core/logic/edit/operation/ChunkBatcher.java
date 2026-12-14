package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;
import java.util.concurrent.atomic.AtomicLong;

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
    private static final AtomicLong SEQUENCE = new AtomicLong();

    static long nextSequence() {
        return SEQUENCE.getAndIncrement();
    }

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
     * As {@link #batchByChunk}, into {@link PackedBatchOperation}s: each chunk's positions and palette ids go straight into
     * arrays, chunks in the order they first came. No object per change (batchByChunk made a chunk key and a copy of each
     * change, and the queue then packed them again), and a block's palette id is looked up once per run of it (a set's
     * stone), not once per change. In a chunk the changes go a section at a time, from the bottom up, each section's in
     * the order they came: a bulk writer then gets a section's blocks together, and replaces a whole one at once.
     */
    public static List<BatchOperation> packByChunk(
            List<? extends BatchOperation.BlockChange> changes,
            String sourceId,
            int basePriority) {

        Objects.requireNonNull(changes, "changes");
        Objects.requireNonNull(sourceId, "sourceId");

        Map<Long, Packing> chunks = new LinkedHashMap<>();
        long lastKey = Long.MIN_VALUE;
        Packing last = null;
        Block lastBlock = null;
        int lastId = 0;
        for (BatchOperation.BlockChange change : changes) {
            BlockPos3i p = change.getPosition();
            int cx = p.getX() >> 4, cz = p.getZ() >> 4;
            long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
            if (last == null || key != lastKey) {
                last = chunks.get(key);
                if (last == null) {
                    last = new Packing(cx, cz);
                    chunks.put(key, last);
                }
                lastKey = key;
            }
            Block block = change.getBlock();
            if (block != lastBlock || lastBlock == null) {
                lastBlock = block;
                lastId = GlobalBlockPalette.getOrCreateId(block);
            }
            last.add(PackedPos.pack(p.getX(), p.getY(), p.getZ()), lastId);
        }

        List<BatchOperation> batches = new ArrayList<>(chunks.size());
        for (Packing c : chunks.values()) {
            String batchId = sourceId + "-chunk-" + c.cx + "-" + c.cz + "-" + SEQUENCE.getAndIncrement();
            c.bySection();
            batches.add(new PackedBatchOperation(batchId, sourceId, basePriority, c.positions, c.ids));
        }
        return batches;
    }

    /** One chunk's changes being packed. */
    private static final class Packing {
        final int cx, cz;
        long[] positions = new long[256];
        int[] ids = new int[256];
        int size;

        Packing(int cx, int cz) {
            this.cx = cx;
            this.cz = cz;
        }

        void add(long pos, int id) {
            if (size == positions.length) {
                positions = Arrays.copyOf(positions, size * 2);
                ids = Arrays.copyOf(ids, size * 2);
            }
            positions[size] = pos;
            ids[size] = id;
            size++;
        }

        /** Trims the arrays and puts the changes in section order (bottom up; a stable sort: repeats keep their order). */
        void bySection() {
            int[] start = new int[257];   // a section's y (-128..127, PackedPos' 12-bit y) + 128, then where it starts
            boolean inOrder = true;
            int last = 0;
            for (int i = 0; i < size; i++) {
                int s = (PackedPos.unpackY(positions[i]) >> 4) + 128;
                start[s + 1]++;
                if (s < last) inOrder = false;
                last = s;
            }
            if (inOrder) {
                positions = Arrays.copyOf(positions, size);
                ids = Arrays.copyOf(ids, size);
                return;
            }
            for (int s = 0; s < 256; s++) start[s + 1] += start[s];
            long[] p = new long[size];
            int[] d = new int[size];
            for (int i = 0; i < size; i++) {
                int at = start[(PackedPos.unpackY(positions[i]) >> 4) + 128]++;
                p[at] = positions[i];
                d[at] = ids[i];
            }
            positions = p;
            ids = d;
        }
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

