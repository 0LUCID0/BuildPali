package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.edit.operation.ChunkUpdatePacer;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.LightingProvider;
import net.minecraft.world.poi.PointOfInterestTypes;

import java.util.Arrays;
import java.util.IdentityHashMap;

/**
 * Writes section-grouped runs of packed block positions via a lock-batched fast path or vanilla fallback.
 */
final class SectionRunWriter {

    private SectionRunWriter() {}

    static long writeSectionRun(FabricBulkPlacementHelper h, WorldChunk chunk, ChunkSection section, int si,
                                LightingProvider light, Heightmap[] heightmaps, int minHmY,
                                LightChecks lightChecks, SideEffects.State lighting, long[] positions, int[] ids,
                                Block[] palette, BlockState[] states, boolean[] carriesData, boolean[] poi,
                                boolean[][] counts, int runStart, int runEnd, int bx, int by, int bz,
                                int bottom, int top, boolean sectionProtected, BulkBlockWriter.ChangeSink changes,
                                BlockEntityActor actor, BlockPos.Mutable bp, int[] bounds) {
        boolean runHasBe = sectionProtected || section.hasAny(BlockState::hasBlockEntity);
        boolean runHasPoi = section.hasAny(PointOfInterestTypes::isPointOfInterest);
        int lastId = -1;
        int clampedBy = Math.max(bottom, Math.min(top - 1, by));
        for (int k = runStart; k < runEnd; k++) {
            int id = ids[k];
            if (id == lastId) continue;
            lastId = id;
            Block block = id >= 0 && id < palette.length ? palette[id] : null;
            if (block == null) continue;
            BlockState st = FabricBulkPlacementHelper.resolveBlockMeta(id, block, bx, clampedBy, bz,
                states, carriesData, poi, counts);
            if (carriesData[id] || st.hasBlockEntity()) runHasBe = true;
            if (poi[id]) runHasPoi = true;
        }
        if (!runHasBe && !runHasPoi && by >= bottom && by + 15 < top) {
            return writeSectionRunFast(h, chunk, section, si, light, heightmaps, minHmY, lightChecks, lighting,
                positions, ids, palette, states, counts, runStart, runEnd, bx, by, bz, changes, bp, bounds);
        }
        return writeSectionRunFallback(h, chunk, section, si, light, heightmaps, lightChecks, lighting,
            positions, ids, palette, states, carriesData, poi, counts, runStart, runEnd, bottom, top, changes, actor,
            bp, bounds);
    }

    private static long writeSectionRunFast(FabricBulkPlacementHelper h, WorldChunk chunk, ChunkSection section, int si,
                                            LightingProvider light, Heightmap[] heightmaps, int minHmY,
                                            LightChecks lightChecks, SideEffects.State lighting, long[] positions, int[] ids,
                                            Block[] palette, BlockState[] states, boolean[][] counts, int runStart, int runEnd,
                                            int bx, int by, int bz, BulkBlockWriter.ChangeSink changes, BlockPos.Mutable bp,
                                            int[] bounds) {
        int runLen = runEnd - runStart;
        boolean wasEmpty = section.isEmpty();
        boolean trackDenseHistory = false;
        Block oldUniformBlock = null;
        BlockState uniformFirst = null;
        Block[] densePalette = null;
        int densePalSize = 1;
        IdentityHashMap<Block, Integer> denseMap = null;
        int distinctChanged = 0;

        if (changes != null && runLen >= FabricBulkPlacementHelper.SECTION_BULK_THRESHOLD) {
            BlockState first = section.getBlockState(0, 0, 0);
            if (!section.hasAny(s -> s != first)) {
                trackDenseHistory = true;
                uniformFirst = first;
                oldUniformBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(first, FabricWorldAccess::blockOf);
                Arrays.fill(h.sectionIndexScratch, (short) 0);
                densePalette = new Block[16];
                densePalette[0] = oldUniformBlock;
            }
        }

        ChunkUpdatePacer.SectionDelta sectionUpdates = null;
        BlockState lastLightOld = null, lastLightNew = null, lastOld = null;
        boolean lastLightDirty = false, lastSkipBlock = false;
        FabricBulkPlacementHelper.SkyChange lastSkyChange = FabricBulkPlacementHelper.SkyChange.OTHER;
        boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !h.useStarlightRelight(lighting)
            && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light, bx >> 4, by >> 4, bz >> 4);
        Block lastOldBlock = null;
        boolean anyLightDirty = false;
        int changed = 0, wrote = 0;
        int lastHmId = -1;
        boolean lastAllCounts = false;

        boolean keep = changes != null && changes.wantsKept(bx, by, bz, bx + 15, by + 15, bz + 15);
        section.lock();
        try {
            for (int k = runStart; k < runEnd; k++) {
                int id = ids[k];
                Block block = id >= 0 && id < palette.length ? palette[id] : null;
                if (block == null) continue;
                long p = positions[k];
                int x = PackedPos.unpackX(p), y = PackedPos.unpackY(p), z = PackedPos.unpackZ(p);
                int lx = x & 15, ly = y & 15, lz = z & 15;
                BlockState st = states[id];
                // Single PalettedContainer access instead of getBlockState() + setBlockState().
                BlockState old = section.setBlockState(lx, ly, lz, st, false);
                if (old == st) {
                    wrote++;
                    if (keep) changes.kept(p, FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(st, FabricWorldAccess::blockOf));
                    continue;
                }
                if (id != lastHmId) {
                    lastHmId = id;
                    lastAllCounts = BulkSectionUtils.allHeightmapsCount(counts[id]);
                }
                if (!h.heightmapsDropped && !(lastAllCounts && y < minHmY - 1)) {
                    h.trackCellHeightmaps(heightmaps, counts[id], lx, y, lz, st);
                }
                if (lighting != SideEffects.State.OFF) {
                    boolean dirty;
                    if (old == lastLightOld && st == lastLightNew) {
                        dirty = lastLightDirty;
                    } else {
                        dirty = ChunkLightProvider.needsLightUpdate(chunk, bp.set(x, y, z), old, st);
                        lastLightOld = old;
                        lastLightNew = st;
                        lastLightDirty = dirty;
                        lastSkipBlock = sectionNoBlockLight && old.getLuminance() == 0 && st.getLuminance() == 0;
                        lastSkyChange = dirty ? SectionLightAnalysis.skyChange(chunk, bp, old, st) : FabricBulkPlacementHelper.SkyChange.OTHER;
                    }
                    if (dirty) {
                        anyLightDirty = true;
                        h.queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, lastSkipBlock, lastSkyChange);
                    }
                }
                if (sectionUpdates == null) {
                    sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
                }
                h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                if (trackDenseHistory) {
                    int slot = (ly << 8) | (lz << 4) | lx;
                    int prevIdx = h.sectionIndexScratch[slot] & 0xFFFF;
                    if (st == uniformFirst) {
                        if (prevIdx != 0) {
                            h.sectionIndexScratch[slot] = 0;
                            distinctChanged--;
                        }
                    } else {
                        int lid = -1;
                        if (denseMap != null) {
                            Integer found = denseMap.get(block);
                            if (found != null) lid = found;
                        } else {
                            for (int j = 1; j < densePalSize; j++) {
                                if (densePalette[j] == block) {
                                    lid = j;
                                    break;
                                }
                            }
                        }
                        if (lid < 0) {
                            if (densePalSize == densePalette.length) {
                                densePalette = Arrays.copyOf(densePalette, densePalSize * 2);
                            }
                            if (denseMap == null && densePalSize == 16) {
                                denseMap = new IdentityHashMap<>(32);
                                for (int j = 1; j < densePalSize; j++) denseMap.put(densePalette[j], j);
                            }
                            lid = densePalSize++;
                            densePalette[lid] = block;
                            if (denseMap != null) denseMap.put(block, lid);
                        }
                        if (prevIdx == 0) distinctChanged++;
                        h.sectionIndexScratch[slot] = (short) lid;
                    }
                } else if (changes != null) {
                    if (old != lastOld) {
                        lastOld = old;
                        lastOldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
                    }
                    changes.changed(p, lastOldBlock, block);
                }
                changed++;
                wrote++;
                BulkSectionUtils.expandBounds(bounds, x, y, z, x, y, z);
            }
        } finally {
            section.unlock();
        }
        if (anyLightDirty && chunk.getChunkSkyLight() != null) {
            h.skyDropped = true;
        }
        if (changed > 0 && wasEmpty != section.isEmpty()) {
            h.sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(bx, by, bz), section.isEmpty());
        }
        if (trackDenseHistory) {
            emitDenseUniformRunHistory(h, changes, bx, by, bz, oldUniformBlock, densePalette, densePalSize, distinctChanged);
        }
        return ((long) changed << 32) | (wrote & 0xFFFFFFFFL);
    }

    private static void emitDenseUniformRunHistory(FabricBulkPlacementHelper h, BulkBlockWriter.ChangeSink changes,
                                                   int bx, int by, int bz, Block oldUniformBlock,
                                                   Block[] densePalette, int densePalSize, int distinctChanged) {
        if (distinctChanged <= 0) return;
        if (distinctChanged >= FabricBulkPlacementHelper.SECTION_BULK_THRESHOLD) {
            changes.sectionChangedMixed(bx >> 4, by >> 4, bz >> 4,
                new Block[]{ oldUniformBlock }, null, Arrays.copyOf(densePalette, densePalSize),
                h.sectionIndexScratch, distinctChanged);
            EditEvents.sectionReplaced(h.worldAccess.getWorldName(), bx >> 4, by >> 4, bz >> 4, distinctChanged);
            return;
        }
        for (int slot = 0; slot < 4096; slot++) {
            int pid = h.sectionIndexScratch[slot] & 0xFFFF;
            if (pid == 0) continue;
            int ly = slot >>> 8;
            int lz = (slot >>> 4) & 15;
            int lx = slot & 15;
            changes.changed(PackedPos.pack(bx + lx, by + ly, bz + lz), oldUniformBlock, densePalette[pid]);
        }
    }

    private static long writeSectionRunFallback(FabricBulkPlacementHelper h, WorldChunk chunk, ChunkSection section, int si,
                                                LightingProvider light, Heightmap[] heightmaps,
                                                LightChecks lightChecks, SideEffects.State lighting, long[] positions, int[] ids,
                                                Block[] palette, BlockState[] states, boolean[] carriesData, boolean[] poi,
                                                boolean[][] counts, int runStart, int runEnd, int bottom, int top,
                                                BulkBlockWriter.ChangeSink changes, BlockEntityActor actor,
                                                BlockPos.Mutable bp, int[] bounds) {
        boolean wasEmpty = section.isEmpty();
        boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !h.useStarlightRelight(lighting)
            && runStart < runEnd
            && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light,
                PackedPos.unpackX(positions[runStart]) >> 4,
                PackedPos.unpackY(positions[runStart]) >> 4,
                PackedPos.unpackZ(positions[runStart]) >> 4);
        ChunkUpdatePacer.SectionDelta sectionUpdates = null;
        BlockState lastOldPoi = null, lastOld = null;
        boolean oldIsPoi = false;
        Block lastOldBlock = null;
        int changed = 0, wrote = 0;
        int firstX = 0, firstY = 0, firstZ = 0;
        int ax = runStart < runEnd ? PackedPos.unpackX(positions[runStart]) & ~15 : 0;
        int ay = runStart < runEnd ? PackedPos.unpackY(positions[runStart]) & ~15 : 0;
        int az = runStart < runEnd ? PackedPos.unpackZ(positions[runStart]) & ~15 : 0;
        boolean keep = changes != null && changes.wantsKept(ax, ay, az, ax + 15, ay + 15, az + 15);
        for (int k = runStart; k < runEnd; k++) {
            long p = positions[k];
            int id = ids[k];
            Block block = id >= 0 && id < palette.length ? palette[id] : null;
            if (block == null) continue;
            int x = PackedPos.unpackX(p), y = PackedPos.unpackY(p), z = PackedPos.unpackZ(p);
            if (y < bottom || y >= top) continue;
            if (h.protectionGuard.isActive() && !h.protectionGuard.canModifyAndCount(x, y, z)) continue;
            if (carriesData[id]) {
                h.writeOneVanilla(p, x, y, z, block, changes, actor);
                continue;
            }
            int lx = x & 15, ly = y & 15, lz = z & 15;
            BlockState st = states[id];
            BlockState old = section.getBlockState(lx, ly, lz);
            if (old == st) {
                wrote++;
                if (keep) changes.kept(p, FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(st, FabricWorldAccess::blockOf));
                continue;
            }
            if (old.hasBlockEntity() || st.hasBlockEntity()) {
                h.writeOneVanilla(p, x, y, z, block, changes, actor);
                continue;
            }
            section.setBlockState(lx, ly, lz, st);
            h.trackCellHeightmaps(heightmaps, counts[id], lx, y, lz, st);
            bp.set(x, y, z);
            h.trackCellLight(chunk, bp, old, st, lightChecks, lighting,
                sectionNoBlockLight && old.getLuminance() == 0 && st.getLuminance() == 0);
            if (sectionUpdates == null) {
                sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
            }
            h.markLocalUpdate(sectionUpdates, lx, ly, lz);
            if (old != lastOldPoi) {
                lastOldPoi = old;
                oldIsPoi = PointOfInterestTypes.isPointOfInterest(old);
            }
            if (oldIsPoi || poi[id]) {
                h.world.onBlockChanged(bp.toImmutable(), old, st);
            }
            if (changed == 0) {
                firstX = x; firstY = y; firstZ = z;
            }
            changed++;
            wrote++;
            if (changes != null) {
                if (old != lastOld) {
                    lastOld = old;
                    lastOldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
                }
                changes.changed(p, lastOldBlock, block);
            }
            BulkSectionUtils.expandBounds(bounds, x, y, z, x, y, z);
        }
        if (changed > 0 && wasEmpty != section.isEmpty()) {
            h.sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(firstX, firstY, firstZ), section.isEmpty());
        }
        return ((long) changed << 32) | (wrote & 0xFFFFFFFFL);
    }
}
