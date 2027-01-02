package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.logic.protection.ProtectedWorldAccess;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles physical block writing to WorldAccess for queued batches.
 */
class BatchBlockWriter {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-edit");

    @FunctionalInterface
    interface BlockChangeCallback {
        void onBlockChange(String batchId, BlockPos3i pos, Block before, Block after);
    }

    /**
     * The palette a bulk write indexes, with every id in {@code ids[start, end)} filled.
     */
    static Block[] paletteFor(int[] ids, int start, int end) {
        Block[] palette = GlobalBlockPalette.blocks();
        Block[] filled = palette;
        for (int i = start; i < end; i++) {
            int id = ids[i];
            if (id >= 0 && id < filled.length && filled[id] != null) continue;
            if (filled == palette) filled = Arrays.copyOf(palette, Math.max(palette.length, id + 1));
            if (id >= filled.length) filled = Arrays.copyOf(filled, id + 1);
            if (id >= 0) filled[id] = GlobalBlockPalette.getBlock(id);
        }
        return filled;
    }

    static int processBlockRange(WorldAccess worldAccess, QueuedBatch qb, int start, int end,
                                 long deadlineNs,
                                 AtomicInteger success, AtomicInteger failure,
                                 AtomicLong blocksWritten, BatchStatsTracker.SourceStats stats,
                                 BulkBlockWriter.ChangeSink changeSink,
                                 BlockChangeCallback callback) {
        long[] positions = qb.packedPositions;
        int[] blockIds = qb.blockIds;

        if (positions == null || blockIds == null) return end;

        String batchId = qb.batch instanceof ChunkedBatchOperation
            ? ((ChunkedBatchOperation) qb.batch).parent.getBatchId() : qb.batch.getBatchId();
        int successCount = 0;
        int failureCount = 0;

        if (worldAccess instanceof BulkBlockWriter && ((BulkBlockWriter) worldAccess).writesInBulk()) {
            try {
                Block[] pal = qb.preparedPalette != null ? qb.preparedPalette : paletteFor(blockIds, start, end);
                successCount = ((BulkBlockWriter) worldAccess).writeBulkPrepared(
                    positions, blockIds, pal, start, end, changeSink, qb.preparedBulk);
            } catch (Exception e) {
                LOG.error("Bulk write of {} blocks failed", end - start, e);
            }
            failureCount = (end - start) - successCount;
            success.addAndGet(successCount);
            blocksWritten.addAndGet(successCount);
            failure.addAndGet(failureCount);
            if (stats != null && successCount > 0) stats.addCompletedBatch(successCount);
            return end;
        }

        int i = start;
        for (; i < end; i++) {
            if (i > start && ((i - start) & 31) == 0 && deadlineNs != Long.MAX_VALUE && System.nanoTime() >= deadlineNs) {
                break;
            }
            long packedPos = positions[i];
            int blockId = blockIds[i];

            try {
                int x = PackedPos.unpackX(packedPos);
                int y = PackedPos.unpackY(packedPos);
                int z = PackedPos.unpackZ(packedPos);
                if (worldAccess instanceof ProtectedWorldAccess) {
                    ProtectedWorldAccess pwa = (ProtectedWorldAccess) worldAccess;
                    if (pwa.isProtectionActive() && !pwa.canWriteBlock(x, y, z)) {
                        continue;
                    }
                }
                BlockPos3i pos = new BlockPos3i(x, y, z);

                Block before = worldAccess.getBlock(pos);
                Block blockToPlace = GlobalBlockPalette.getBlock(blockId);
                if (blockToPlace == null) {   // an id the palette does not know: writing air would lose the block there
                    failureCount++;
                    continue;
                }
                worldAccess.setBlock(pos, blockToPlace);

                if (callback != null) {
                    callback.onBlockChange(batchId, pos, before, blockToPlace);
                }
                successCount++;
            } catch (Exception e) {
                failureCount++;
            }
        }

        success.addAndGet(successCount);
        blocksWritten.addAndGet(successCount);
        failure.addAndGet(failureCount);
        if (stats != null && successCount > 0) {
            stats.addCompletedBatch(successCount);
        }
        return i;
    }

    static int processBoxFill(WorldAccess worldAccess, QueuedBatch qb,
                              int startIndex, long deadlineNs,
                              AtomicInteger success, AtomicInteger failure,
                              AtomicLong blocksWritten, BatchStatsTracker.SourceStats stats,
                              BulkBlockWriter.ChangeSink changeSink,
                              BlockChangeCallback callback) {
        BoxFillBatchOperation box = qb.boxFill;
        if (box == null) return startIndex;
        final int total = box.getBlockCount();
        if (startIndex >= total) return total;
        String batchId = qb.batch instanceof ChunkedBatchOperation
            ? ((ChunkedBatchOperation) qb.batch).parent.getBatchId() : qb.batch.getBatchId();
        int successCount = 0;
        int failureCount = 0;
        int nextIndex = total;

        if (worldAccess instanceof BulkBlockWriter && ((BulkBlockWriter) worldAccess).writesInBulk()) {
            BulkBlockWriter bulk = (BulkBlockWriter) worldAccess;
            try {
                int written = box.fromBlockId != null
                    ? bulk.replaceBoxBulk(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
                        box.fromBlockId, box.block, changeSink)
                    : bulk.fillBoxBulk(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
                        box.block, changeSink);
                if (written >= 0) {
                    successCount = written;
                } else if (box.fromBlockId != null) {
                    int matched = 0;
                    for (int x = box.minX; x <= box.maxX; x++) {
                        for (int y = box.minY; y <= box.maxY; y++) {
                            for (int z = box.minZ; z <= box.maxZ; z++) {
                                BlockPos3i pos = BlockPos3i.of(x, y, z);
                                Block cur = worldAccess.getBlock(pos);
                                if (cur != null && box.fromBlockId.equals(cur.getId())) {
                                    worldAccess.setBlock(pos, box.block);
                                    if (changeSink == null) {
                                        matched++;
                                        continue;
                                    }
                                    long packed = PackedPos.pack(x, y, z);
                                    if (!BulkBlockWriter.sameBlock(cur, box.block)) changeSink.changed(packed, cur, box.block);
                                    else if (changeSink.wantsKept(x, y, z, x, y, z)) changeSink.kept(packed, cur);
                                    matched++;
                                }
                            }
                        }
                    }
                    successCount = matched;
                } else {
                    final long[] positions = new long[total];
                    final int[] blockIds = new int[total];
                    final int[] idx = {0};
                    final int id = GlobalBlockPalette.getOrCreateId(box.block);
                    PackedPos.forEachBySection(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
                        (x, y, z) -> {
                            int k = idx[0]++;
                            positions[k] = PackedPos.pack(x, y, z);
                            blockIds[k] = id;
                        });
                    successCount = bulk.writeBulk(positions, blockIds, paletteFor(blockIds, 0, total),
                        0, total, changeSink);
                }
            } catch (Exception e) {
                LOG.error("Bulk box fill of {} blocks failed", total, e);
            }
            failureCount = Math.max(0, total - successCount);
        } else if (startIndex == 0 && callback == null && !(worldAccess instanceof BulkBlockWriter)
                && !(worldAccess instanceof ProtectedWorldAccess
                && ((ProtectedWorldAccess) worldAccess).isProtectionActive())) {
            try {
                successCount = worldAccess.fillBox(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, box.block);
            } catch (Exception e) {
                LOG.error("Box fill of {} blocks failed", total, e);
            }
            failureCount = Math.max(0, total - successCount);
        } else {
            ProtectedWorldAccess pwa = (worldAccess instanceof ProtectedWorldAccess
                && ((ProtectedWorldAccess) worldAccess).isProtectionActive())
                ? (ProtectedWorldAccess) worldAccess : null;
            int sizeY = box.maxY - box.minY + 1;
            int sizeZ = box.maxZ - box.minZ + 1;
            int yz = sizeY * sizeZ;
            int x = box.minX + startIndex / yz;
            int rem = startIndex % yz;
            int y = box.minY + rem / sizeZ;
            int z = box.minZ + rem % sizeZ;
            int idx = startIndex;
            for (; idx < total; idx++) {
                if (idx > startIndex && ((idx - startIndex) & 31) == 0
                        && deadlineNs != Long.MAX_VALUE && System.nanoTime() >= deadlineNs) {
                    break;
                }
                if (pwa == null || pwa.canWriteBlock(x, y, z)) {
                    try {
                        BlockPos3i pos = new BlockPos3i(x, y, z);
                        Block before = callback != null ? worldAccess.getBlock(pos) : null;
                        worldAccess.setBlock(pos, box.block);
                        if (callback != null) callback.onBlockChange(batchId, pos, before, box.block);
                        successCount++;
                    } catch (Exception ignored) {
                        failureCount++;
                    }
                }
                if (++z > box.maxZ) {
                    z = box.minZ;
                    if (++y > box.maxY) {
                        y = box.minY;
                        x++;
                    }
                }
            }
            nextIndex = idx;
        }

        success.addAndGet(successCount);
        blocksWritten.addAndGet(successCount);
        failure.addAndGet(failureCount);
        if (stats != null && successCount > 0) {
            stats.addCompletedBatch(successCount);
        }
        return nextIndex;
    }
}
