package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Zero-allocation batch representing an inclusive single-block axis-aligned box ({@code min..max}), sliced along
 * chunk columns and two-section Y bands so interior 16x16x16 sections stay aligned and whole for bulk placement.
 */
public final class BoxFillBatchOperation implements BatchOperation {

    final String batchId;
    final String sourceId;
    final int priority;
    final int minX;
    final int minY;
    final int minZ;
    final int maxX;
    final int maxY;
    final int maxZ;
    final Block block;
    /** Non-null when this box represents a single-block replace ({@code fromBlockId -> block}) instead of a fill. */
    final String fromBlockId;
    final int blockCount;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    public BoxFillBatchOperation(
            String batchId,
            String sourceId,
            int priority,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            Block block) {
        this(batchId, sourceId, priority, minX, minY, minZ, maxX, maxY, maxZ, block, null);
    }

    public BoxFillBatchOperation(
            String batchId,
            String sourceId,
            int priority,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            Block block,
            String fromBlockId) {
        this.batchId = Objects.requireNonNull(batchId, "batchId");
        this.sourceId = Objects.requireNonNull(sourceId, "sourceId");
        this.priority = priority;
        this.block = Objects.requireNonNull(block, "block");
        this.fromBlockId = fromBlockId;
        this.minX = Math.min(minX, maxX);
        this.maxX = Math.max(minX, maxX);
        this.minY = Math.min(minY, maxY);
        this.maxY = Math.max(minY, maxY);
        this.minZ = Math.min(minZ, maxZ);
        this.maxZ = Math.max(minZ, maxZ);
        long volume = (long) (this.maxX - this.minX + 1)
            * (this.maxY - this.minY + 1)
            * (this.maxZ - this.minZ + 1);
        if (volume <= 0 || volume > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Box volume out of range: " + volume);
        }
        this.blockCount = (int) volume;
    }

    /**
     * Splits an axis-aligned box by chunk column ({@code cx, cz}) and aligned two-section Y bands (at most 32 blocks
     * tall, i.e. at most 8,192 blocks per slice) so every interior 16x16x16 section arrives intact in one slice.
     */
    static List<BoxFillBatchOperation> sliceByChunkAndSections(
            String sourceId,
            int priority,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            Block block) {
        return sliceByChunkAndSections(sourceId, priority, minX, minY, minZ, maxX, maxY, maxZ, block, null);
    }

    static List<BoxFillBatchOperation> sliceByChunkAndSections(
            String sourceId,
            int priority,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            Block block,
            String fromBlockId) {
        int loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);

        int minCx = loX >> 4, maxCx = hiX >> 4;
        int minCz = loZ >> 4, maxCz = hiZ >> 4;
        int minSy = loY >> 4, maxSy = hiY >> 4;

        List<BoxFillBatchOperation> slices = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            int sx0 = Math.max(loX, cx << 4);
            int sx1 = Math.min(hiX, (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int sz0 = Math.max(loZ, cz << 4);
                int sz1 = Math.min(hiZ, (cz << 4) + 15);
                for (int sy = minSy; sy <= maxSy; sy += 2) {
                    int sy0 = Math.max(loY, sy << 4);
                    int sy1 = Math.min(hiY, ((sy + 1) << 4) + 15);
                    String id = sourceId + "-box-" + cx + "-" + sy + "-" + cz + "-" + ChunkBatcher.nextSequence();
                    slices.add(new BoxFillBatchOperation(
                        id, sourceId, priority, sx0, sy0, sz0, sx1, sy1, sz1, block, fromBlockId));
                }
            }
        }
        return slices;
    }

    /**
     * Splits an axis-aligned box by chunk column ({@code cx, cz}) into slices of up to 65,536 blocks (and at most
     * 256 blocks tall), aligned to section boundaries when splitting tall columns so bulk edits finish in fewer batches.
     */
    static List<BoxFillBatchOperation> sliceByChunkColumns(
            String sourceId,
            int priority,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            Block block) {
        return sliceByChunkColumns(sourceId, priority, minX, minY, minZ, maxX, maxY, maxZ, block, null);
    }

    static List<BoxFillBatchOperation> sliceByChunkColumns(
            String sourceId,
            int priority,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            Block block,
            String fromBlockId) {
        int loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);

        int minCx = loX >> 4, maxCx = hiX >> 4;
        int minCz = loZ >> 4, maxCz = hiZ >> 4;

        List<BoxFillBatchOperation> slices = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            int sx0 = Math.max(loX, cx << 4);
            int sx1 = Math.min(hiX, (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int sz0 = Math.max(loZ, cz << 4);
                int sz1 = Math.min(hiZ, (cz << 4) + 15);
                int area = (sx1 - sx0 + 1) * (sz1 - sz0 + 1);
                int maxH = Math.min(256, Math.max(1, 65_536 / area));
                for (int y = loY; y <= hiY; ) {
                    int end = Math.min(hiY, y + maxH - 1);
                    if (end < hiY && maxH >= 16 && (end & 15) != 15) {
                        int aligned = ((end >> 4) << 4) - 1;
                        if (aligned >= y) {
                            end = aligned;
                        }
                    }
                    String id = sourceId + "-box-" + cx + "-" + (y >> 4) + "-" + cz + "-" + ChunkBatcher.nextSequence();
                    slices.add(new BoxFillBatchOperation(id, sourceId, priority, sx0, y, sz0, sx1, end, sz1, block, fromBlockId));
                    y = end + 1;
                }
            }
        }
        return slices;
    }

    @Override
    public String getBatchId() {
        return batchId;
    }

    @Override
    public String getSourceId() {
        return sourceId;
    }

    @Override
    public int getPriority() {
        return priority;
    }

    @Override
    public int getBlockCount() {
        return blockCount;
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
    public void addBlockChange(BlockPos3i pos, Block block) {
        throw new UnsupportedOperationException("a box fill batch is fixed once made");
    }

    @Override
    public Iterable<BlockChange> getBlockChanges() {
        final int dy = maxY - minY + 1;
        final int dz = maxZ - minZ + 1;
        final int planeYZ = dy * dz;
        return new AbstractList<BlockChange>() {
            @Override
            public BlockChange get(int i) {
                final int x = minX + i / planeYZ;
                final int rem = i % planeYZ;
                final int y = minY + rem / dz;
                final int z = minZ + rem % dz;
                final BlockPos3i pos = new BlockPos3i(x, y, z);
                return new BlockChange() {
                    @Override public BlockPos3i getPosition() { return pos; }
                    @Override public Block getBlock() { return block; }
                };
            }

            @Override
            public int size() {
                return blockCount;
            }
        };
    }
}
