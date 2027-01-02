package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.edit.operation.ChunkUpdatePacer;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.LightingProvider;
import net.minecraft.world.poi.PointOfInterestTypes;

import java.util.Arrays;

/**
 * Fills partial sub-section boxes via uniform container swap, mixed lock-batched writes, or vanilla fallback.
 */
final class PartialSectionFiller {

    private PartialSectionFiller() {}

    static long fillPartialSectionBox(FabricBulkPlacementHelper h, WorldChunk chunk, ChunkSection section, int si,
                                      LightingProvider light, Heightmap[] heightmaps,
                                      LightChecks lightChecks, SideEffects.State lighting, Block block, BlockState st,
                                      boolean poiTarget, boolean[] counts, int cx, int sy, int cz,
                                      int cxLo, int cxHi, int syLo, int syHi, int czLo, int czHi,
                                      BulkBlockWriter.ChangeSink changes, BlockEntityActor actor,
                                      BlockPos.Mutable bp, int[] bounds) {
        int subVolume = (cxHi - cxLo + 1) * (syHi - syLo + 1) * (czHi - czLo + 1);
        boolean sectionProtected = h.protectionGuard.isActive()
            && h.protectionGuard.mayProtectBox(cxLo, syLo, czLo, cxHi, syHi, czHi);
        BlockState first = section.getBlockState(0, 0, 0);
        boolean uniformOld = !section.hasAny(s -> s != first);
        boolean keep = changes != null && changes.wantsKept(cxLo, syLo, czLo, cxHi, syHi, czHi);
        Block there = keep ? FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(st, FabricWorldAccess::blockOf) : null;
        if (uniformOld && first == st && !sectionProtected) {
            if (keep) changes.keptBox(cxLo, syLo, czLo, cxHi, syHi, czHi, there);
            return subVolume;
        }
        boolean sectionHasBe = uniformOld ? first.hasBlockEntity() : section.hasAny(BlockState::hasBlockEntity);
        boolean sectionHasPoi = poiTarget || (uniformOld
            ? PointOfInterestTypes.isPointOfInterest(first)
            : section.hasAny(PointOfInterestTypes::isPointOfInterest));

        if (uniformOld && !sectionProtected && !sectionHasBe) {
            return fillPartialUniform(h, chunk, section, si, light, heightmaps, lightChecks, lighting,
                block, st, first, counts, cx, sy, cz, cxLo, cxHi, syLo, syHi, czLo, czHi, subVolume, sectionHasPoi,
                changes, bp, bounds);
        }
        if (!sectionProtected && !sectionHasBe && !sectionHasPoi) {
            return fillPartialMixedFast(h, chunk, section, si, light, heightmaps, lightChecks, lighting,
                block, st, there, counts, sy, cxLo, cxHi, syLo, syHi, czLo, czHi, changes, bp, bounds);
        }
        return fillPartialFallback(h, chunk, section, si, light, heightmaps, lightChecks, lighting,
            block, st, there, counts, sectionHasPoi, cxLo, cxHi, syLo, syHi, czLo, czHi, changes, actor, bp, bounds);
    }

    private static ChunkSection copyPartialSection(ChunkSection section, BlockState first, BlockState target,
                                                   int x0, int y0, int z0, int x1, int y1, int z1) {
        return new ChunkSection(partialContainer(first, target, x0, y0, z0, x1, y1, z1), section.getBiomeContainer());
    }

    /**
     * A section's blocks: {@code first} everywhere, {@code target} in the box. Built new for every section, never copied
     * from a shared one: a container's {@code copy()} keeps the original as its palette's resize listener, so the
     * copy's 17th block kind would resize the original and be stored as the wrong block.
     */
    static PalettedContainer<BlockState> partialContainer(BlockState first, BlockState target,
                                                          int x0, int y0, int z0, int x1, int y1, int z1) {
        PalettedContainer<BlockState> c = new PalettedContainer<>(net.minecraft.block.Block.STATE_IDS, first,
            PalettedContainer.PaletteProvider.BLOCK_STATE);
        for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) c.swapUnsafe(x, y, z, target);
            }
        }
        return c;
    }

    private static long fillPartialUniform(FabricBulkPlacementHelper h, WorldChunk chunk, ChunkSection section, int si,
                                           LightingProvider light, Heightmap[] heightmaps,
                                           LightChecks lightChecks, SideEffects.State lighting, Block block, BlockState st,
                                           BlockState first, boolean[] counts, int cx, int sy, int cz,
                                           int cxLo, int cxHi, int syLo, int syHi, int czLo, int czHi,
                                           int subVolume, boolean sectionHasPoi, BulkBlockWriter.ChangeSink changes,
                                           BlockPos.Mutable bp, int[] bounds) {
        if (first == st) {
            return subVolume;
        }
        boolean wasEmpty = section.isEmpty();
        boolean needsLight = lighting != SideEffects.State.OFF
            && ChunkLightProvider.needsLightUpdate(chunk, bp.set(cxLo, syLo, czLo), first, st);
        ChunkUpdatePacer.SectionDelta sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
        if (!sectionHasPoi) {
            // A bulk backend relights this chunk once, regardless of how many cells the fill touched.
            boolean bulkLight = needsLight && h.useStarlightRelight(lighting);
            boolean checkCells = needsLight && !bulkLight;
            boolean skyOnly = checkCells && lighting == SideEffects.State.ON
                && SectionLightAnalysis.lightKindOf(chunk, bp, first) != SectionLightPlan.LightKind.OTHER
                && SectionLightAnalysis.lightKindOf(chunk, bp, st) != SectionLightPlan.LightKind.OTHER
                && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light, cx, sy, cz);
            if (bulkLight) lightChecks.relight(cxLo & 15, czLo & 15, cxHi & 15, czHi & 15);
            boolean vanillaSky = skyOnly && VanillaBulkRelighter.isEligible(h.world, lighting);
            if ((vanillaSky || bulkLight) && subVolume >= 512) {
                section = copyPartialSection(section, first, st, cxLo & 15, syLo & 15, czLo & 15,
                    cxHi & 15, syHi & 15, czHi & 15);
                chunk.getSectionArray()[si] = section;
            } else {
                section.lock();
                try {
                    for (int y = syLo; y <= syHi; y++) {
                        int ly = y & 15;
                        for (int z = czLo; z <= czHi; z++) {
                            int lz = z & 15;
                            for (int x = cxLo; x <= cxHi; x++) {
                                section.setBlockState(x & 15, ly, lz, st, false);
                                if (checkCells && !skyOnly) {
                                    long pos = BlockPos.asLong(x, y, z);
                                    if (lighting == SideEffects.State.DELAYED) DeferredLighting.addLong(h.world, pos);
                                    else lightChecks.add(pos);
                                }
                            }
                        }
                    }
                } finally {
                    section.unlock();
                }
            }
            sectionUpdates.addBox(cxLo & 15, syLo & 15, czLo & 15, cxHi & 15, syHi & 15, czHi & 15);
            if (vanillaSky && first.isAir() && st.getOpacity(chunk, bp) == 15
                    && cxHi - cxLo > 1 && syHi - syLo > 1 && czHi - czLo > 1
                    && !h.sectionHasInternalLight(light, cxLo, syLo, czLo)) {
                // Direct skylight is removed down each column. Keep both ends of the new shadow,
                // but retain all six faces under a roof where light can enter laterally.
                VanillaBulkRelighter.markRoofChunk(h.world, cx, cz);
                if (BulkSectionUtils.chunkMaxSkySurfaceY(chunk) <= syLo
                        && h.world.getLightLevel(LightType.SKY, bp.set(cxLo, syLo, czLo)) == 15) {
                    lightChecks.addRoofBox(BlockPos.asLong(cxLo, syLo, czLo), BlockPos.asLong(cxHi, syLo, czHi));
                    lightChecks.addRoofBox(BlockPos.asLong(cxLo, syHi, czLo), BlockPos.asLong(cxHi, syHi, czHi));
                } else {
                    lightChecks.addSkyShell(cxLo, syLo, czLo, cxHi, syHi, czHi);
                }
            } else if (skyOnly
                    && ((first.getOpacity(chunk, bp) == 15 && st.getOpacity(chunk, bp) == 0)
                        || (first.getOpacity(chunk, bp) == 0 && st.getOpacity(chunk, bp) == 15))
                    && cxHi - cxLo > 1 && syHi - syLo > 1 && czHi - czLo > 1
                    && !h.sectionHasInternalLight(light, cxLo, syLo, czLo)) {
                // Interior cells of a uniform opaque/clear box receive new light only through its faces.
                lightChecks.addNonRoofSkyShell(cxLo, syLo, czLo, cxHi, syHi, czHi);
            } else if (skyOnly) {
                lightChecks.addSkyBox(BlockPos.asLong(cxLo, syLo, czLo), BlockPos.asLong(cxHi, syHi, czHi));
            }
        } else {
            for (int y = syLo; y <= syHi; y++) {
                int ly = y & 15;
                for (int z = czLo; z <= czHi; z++) {
                    int lz = z & 15;
                    for (int x = cxLo; x <= cxHi; x++) {
                        int lx = x & 15;
                        section.setBlockState(lx, ly, lz, st, true);
                        if (needsLight) h.queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, false);
                        h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                        h.world.onBlockChanged(bp.set(x, y, z).toImmutable(), first, st);
                    }
                }
            }
        }
        if (wasEmpty != section.isEmpty()) {
            h.sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(cxLo, syLo, czLo), section.isEmpty());
        }
        updatePartialColumnHeightmapsAndSky(h, chunk, heightmaps, st, counts, needsLight, cxLo, cxHi, syLo, syHi, czLo, czHi, bp);
        if (changes != null) {
            Block oldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(first, FabricWorldAccess::blockOf);
            if (subVolume >= FabricBulkPlacementHelper.UNIFORM_BOX_HISTORY_THRESHOLD) {
                Arrays.fill(h.sectionIndexScratch, (short) 0);
                int lx0 = cxLo & 15, lx1 = cxHi & 15;
                int ly0 = syLo & 15, ly1 = syHi & 15;
                int lz0 = czLo & 15, lz1 = czHi & 15;
                for (int ly = ly0; ly <= ly1; ly++) {
                    int rowBase = ly << 8;
                    for (int lz = lz0; lz <= lz1; lz++) {
                        Arrays.fill(h.sectionIndexScratch, rowBase + (lz << 4) + lx0, rowBase + (lz << 4) + lx1 + 1, (short) 1);
                    }
                }
                changes.sectionChangedMixed(cx, sy, cz, new Block[]{ oldBlock }, null,
                    new Block[]{ oldBlock, block }, h.sectionIndexScratch, subVolume);
            } else {
                for (int x = cxLo; x <= cxHi; x++) {
                    for (int y = syLo; y <= syHi; y++) {
                        for (int z = czLo; z <= czHi; z++) {
                            changes.changed(PackedPos.pack(x, y, z), oldBlock, block);
                        }
                    }
                }
            }
        }
        BulkSectionUtils.expandBounds(bounds, cxLo, syLo, czLo, cxHi, syHi, czHi);
        return ((long) subVolume << 32) | (subVolume & 0xFFFFFFFFL);
    }

    private static long fillPartialMixedFast(FabricBulkPlacementHelper h, WorldChunk chunk, ChunkSection section, int si,
                                             LightingProvider light, Heightmap[] heightmaps,
                                             LightChecks lightChecks, SideEffects.State lighting, Block block, BlockState st,
                                             Block there, boolean[] counts, int sy, int cxLo, int cxHi, int syLo, int syHi,
                                             int czLo, int czHi, BulkBlockWriter.ChangeSink changes,
                                             BlockPos.Mutable bp, int[] bounds) {
        boolean wasEmpty = section.isEmpty();
        ChunkUpdatePacer.SectionDelta sectionUpdates = null;
        BlockState lastLightOld = null, lastOld = null;
        boolean lastLightDirty = false, lastSkipBlock = false;
        boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !h.useStarlightRelight(lighting)
            && st.getLuminance() == 0 && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light, cxLo >> 4, sy, czLo >> 4);
        Block lastOldBlock = null;
        byte[] colMaxLy = h.partialColMaxLyScratch;
        Arrays.fill(colMaxLy, (byte) -1);
        int changed = 0, placed = 0;
        boolean anyLightDirty = false;

        section.lock();
        try {
            for (int y = syLo; y <= syHi; y++) {
                int ly = y & 15;
                for (int z = czLo; z <= czHi; z++) {
                    int lz = z & 15;
                    int colBase = lz << 4;
                    for (int x = cxLo; x <= cxHi; x++) {
                        int lx = x & 15;
                        // Single PalettedContainer access instead of getBlockState() + setBlockState().
                        BlockState old = section.setBlockState(lx, ly, lz, st, false);
                        placed++;
                        if (old == st) {
                            if (there != null) changes.kept(PackedPos.pack(x, y, z), there);
                            continue;
                        }
                        colMaxLy[colBase | lx] = (byte) ly;
                        if (lighting != SideEffects.State.OFF) {
                            boolean dirty;
                            if (old == lastLightOld) {
                                dirty = lastLightDirty;
                            } else {
                                dirty = ChunkLightProvider.needsLightUpdate(chunk, bp.set(x, y, z), old, st);
                                lastLightOld = old;
                                lastLightDirty = dirty;
                                lastSkipBlock = sectionNoBlockLight && old.getLuminance() == 0;
                            }
                            if (dirty) {
                                anyLightDirty = true;
                                h.queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, lastSkipBlock);
                            }
                        }
                        if (sectionUpdates == null) {
                            sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
                        }
                        h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                        if (changes != null) {
                            if (old != lastOld) {
                                lastOld = old;
                                lastOldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
                            }
                            changes.changed(PackedPos.pack(x, y, z), lastOldBlock, block);
                        }
                        changed++;
                    }
                }
            }
        } finally {
            section.unlock();
        }
        if (changed > 0) {
            if (wasEmpty != section.isEmpty()) {
                h.sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(cxLo, syLo, czLo), section.isEmpty());
            }
            int syBase = sy << 4;
            var sky = anyLightDirty ? chunk.getChunkSkyLight() : null;
            boolean transparentTarget = sky != null && (st.isAir() || (!st.hasSidedTransparency()
                && st.getOpacity(chunk, bp.set(cxLo, syLo, czLo)) == 0));
            for (int lz = czLo & 15; lz <= (czHi & 15); lz++) {
                int colBase = lz << 4;
                for (int lx = cxLo & 15; lx <= (cxHi & 15); lx++) {
                    int maxLy = colMaxLy[colBase | lx];
                    if (maxLy < 0) continue;
                    int maxY = syBase + maxLy;
                    for (int hIdx = 0; hIdx < heightmaps.length; hIdx++) {
                        Heightmap map = heightmaps[hIdx];
                        if (counts[hIdx]) {
                            map.trackUpdate(lx, maxY, lz, st);
                        } else if (!h.heightmapsDropped) {
                            int below = map.get(lx, lz) - 1;
                            if (below >= syLo && below <= maxY) h.heightmapsDropped = true;
                        }
                    }
                    if (sky != null) {
                        if (transparentTarget && maxY + 1 >= sky.get(lx, lz)) {
                            h.skyDropped = true;
                        } else {
                            sky.isSkyLightAccessible(chunk, lx, maxY, lz);
                        }
                    }
                }
            }
            BulkSectionUtils.expandBounds(bounds, cxLo, syLo, czLo, cxHi, syHi, czHi);
        }
        return ((long) changed << 32) | (placed & 0xFFFFFFFFL);
    }

    private static long fillPartialFallback(FabricBulkPlacementHelper h, WorldChunk chunk, ChunkSection section, int si,
                                            LightingProvider light, Heightmap[] heightmaps,
                                            LightChecks lightChecks, SideEffects.State lighting, Block block, BlockState st,
                                            Block there, boolean[] counts, boolean poiTarget, int cxLo, int cxHi, int syLo, int syHi,
                                            int czLo, int czHi, BulkBlockWriter.ChangeSink changes, BlockEntityActor actor,
                                            BlockPos.Mutable bp, int[] bounds) {
        boolean wasEmpty = section.isEmpty();
        boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !h.useStarlightRelight(lighting)
            && st.getLuminance() == 0 && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light, cxLo >> 4, syLo >> 4, czLo >> 4);
        ChunkUpdatePacer.SectionDelta sectionUpdates = null;
        BlockState lastOldPoi = null, lastOld = null;
        boolean oldIsPoi = false;
        Block lastOldBlock = null;
        int changed = 0, placed = 0;
        for (int x = cxLo; x <= cxHi; x++) {
            int lx = x & 15;
            for (int z = czLo; z <= czHi; z++) {
                int lz = z & 15;
                for (int y = syLo; y <= syHi; y++) {
                    if (h.protectionGuard.isActive() && !h.protectionGuard.canModifyAndCount(x, y, z)) continue;
                    int ly = y & 15;
                    BlockState old = section.getBlockState(lx, ly, lz);
                    if (old == st) {
                        placed++;
                        if (there != null) changes.kept(PackedPos.pack(x, y, z), there);
                        continue;
                    }
                    if (old.hasBlockEntity()) {
                        h.writeOneVanilla(PackedPos.pack(x, y, z), x, y, z, block, changes, actor);
                        continue;
                    }
                    section.setBlockState(lx, ly, lz, st);
                    h.trackCellHeightmaps(heightmaps, counts, lx, y, lz, st);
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
                    if (oldIsPoi || poiTarget) {
                        h.world.onBlockChanged(bp.toImmutable(), old, st);
                    }
                    changed++;
                    placed++;
                    if (changes != null) {
                        if (old != lastOld) {
                            lastOld = old;
                            lastOldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
                        }
                        changes.changed(PackedPos.pack(x, y, z), lastOldBlock, block);
                    }
                    BulkSectionUtils.expandBounds(bounds, x, y, z, x, y, z);
                }
            }
        }
        if (changed > 0 && wasEmpty != section.isEmpty()) {
            h.sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(cxLo, syLo, czLo), section.isEmpty());
        }
        return ((long) changed << 32) | (placed & 0xFFFFFFFFL);
    }

    private static void updatePartialColumnHeightmapsAndSky(FabricBulkPlacementHelper h, WorldChunk chunk,
                                                            Heightmap[] heightmaps, BlockState st, boolean[] counts,
                                                            boolean needsLight, int cxLo, int cxHi, int syLo, int syHi,
                                                            int czLo, int czHi, BlockPos.Mutable bp) {
        var sky = needsLight ? chunk.getChunkSkyLight() : null;
        boolean transparentTarget = sky != null && (st.isAir() || (!st.hasSidedTransparency()
            && st.getOpacity(chunk, bp.set(cxLo, syLo, czLo)) == 0));
        for (int x = cxLo; x <= cxHi; x++) {
            int lx = x & 15;
            for (int z = czLo; z <= czHi; z++) {
                int lz = z & 15;
                for (int hIdx = 0; hIdx < heightmaps.length; hIdx++) {
                    Heightmap map = heightmaps[hIdx];
                    if (counts[hIdx]) {
                        map.trackUpdate(lx, syHi, lz, st);
                    } else if (!h.heightmapsDropped) {
                        int below = map.get(lx, lz) - 1;
                        if (below >= syLo && below <= syHi) h.heightmapsDropped = true;
                    }
                }
                if (sky != null) {
                    if (transparentTarget) {
                        if (syHi + 1 >= sky.get(lx, lz)) h.skyDropped = true;
                    } else {
                        sky.isSkyLightAccessible(chunk, lx, syHi, lz);
                        int surface = sky.get(lx, lz);
                        if (surface < syHi) {
                            sky.isSkyLightAccessible(chunk, lx, surface <= syLo ? syLo : surface - 1, lz);
                        }
                    }
                }
            }
        }
    }
}
