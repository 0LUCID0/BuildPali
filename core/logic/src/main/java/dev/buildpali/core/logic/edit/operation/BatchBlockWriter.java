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

    static void processBlockRange(WorldAccess worldAccess, QueuedBatch qb, int start, int end,
                                  AtomicInteger success, AtomicInteger failure,
                                  AtomicLong blocksWritten, BatchStatsTracker.SourceStats stats,
                                  BulkBlockWriter.ChangeSink changeSink,
                                  BlockChangeCallback callback) {
        long[] positions = qb.packedPositions;
        int[] blockIds = qb.blockIds;

        if (positions == null || blockIds == null) return;

        String batchId = qb.batch instanceof ChunkedBatchOperation
            ? ((ChunkedBatchOperation) qb.batch).parent.getBatchId() : qb.batch.getBatchId();
        int successCount = 0;
        int failureCount = 0;

        if (worldAccess instanceof BulkBlockWriter && ((BulkBlockWriter) worldAccess).writesInBulk()) {
            try {
                successCount = ((BulkBlockWriter) worldAccess).writeBulk(positions, blockIds, paletteFor(blockIds, start, end),
                    start, end, changeSink);
            } catch (Exception e) {
                LOG.error("Bulk write of {} blocks failed", end - start, e);
            }
            failureCount = (end - start) - successCount;
            success.addAndGet(successCount);
            blocksWritten.addAndGet(successCount);
            failure.addAndGet(failureCount);
            if (stats != null && successCount > 0) stats.addCompletedBatch(successCount);
            return;
        }

        for (int i = start; i < end; i++) {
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
                if (blockToPlace != null) {
                    worldAccess.setBlock(pos, blockToPlace);
                } else {
                    worldAccess.setBlockPacked(packedPos, blockId);
                }
                Block after = GlobalBlockPalette.getBlock(blockId);

                if (callback != null) {
                    callback.onBlockChange(batchId, pos, before, after);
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
    }
}
