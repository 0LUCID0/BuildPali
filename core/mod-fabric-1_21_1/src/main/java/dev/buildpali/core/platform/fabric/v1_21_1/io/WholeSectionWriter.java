package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.edit.operation.ChunkUpdatePacer;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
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
 * Handles whole-section uniform replacement, prepared mixed-section swapping, and live-section palette scanning.
 */
final class WholeSectionWriter {

    private WholeSectionWriter() {}

    static int fillWholeSection(FabricBulkPlacementHelper h, WorldChunk chunk, int si, BlockPos.Mutable bp,
                                BlockState st, Block block, int baseX, int baseY, int baseZ,
                                Heightmap[] heightmaps, LightChecks lightChecks, SideEffects.State lighting,
                                BulkBlockWriter.ChangeSink changes, boolean updateHeightmaps,
                                boolean markClientUpdate, IntArrayList deferredClearSys) {
        ChunkSection old = chunk.getSection(si);
        boolean oldEmpty = old.isEmpty();
        boolean keep = changes != null && changes.wantsKept(baseX, baseY, baseZ, baseX + 15, baseY + 15, baseZ + 15);
        Block there = keep ? FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(st, FabricWorldAccess::blockOf) : null;
        if (oldEmpty && st.isAir()) {
            if (keep) changes.keptBox(baseX, baseY, baseZ, baseX + 15, baseY + 15, baseZ + 15, there);
            return 0;
        }
        if (!oldEmpty && old.hasAny(BlockState::hasBlockEntity)) return -1;

        var chunks = h.world.getChunkManager();
        boolean poiTarget = PointOfInterestTypes.isPointOfInterest(st);

        BlockState first = oldEmpty ? Blocks.AIR.getDefaultState() : old.getBlockState(0, 0, 0);
        if (oldEmpty || !old.hasAny(s -> s != first)) {
            if (first == st) {
                if (keep) changes.keptBox(baseX, baseY, baseZ, baseX + 15, baseY + 15, baseZ + 15, there);
                return 0;
            }
            boolean deferSectionStatus = false;
            if (lighting != SideEffects.State.OFF) {
                bp.set(baseX, baseY, baseZ);
                boolean anyLightDiff = ChunkLightProvider.needsLightUpdate(chunk, bp, first, st);
                if (h.useStarlightRelight(lighting)) {
                    if (anyLightDiff) lightChecks.relightAll();
                } else {
                    LightingProvider lp = chunks.getLightingProvider();
                    boolean internalLight = anyLightDiff && h.sectionHasInternalLight(lp, baseX, baseY, baseZ);
                    SectionLightPlan.LightKind targetKind = SectionLightAnalysis.lightKindOf(chunk, bp, st);
                    deferSectionStatus = h.scheduleUniformLight(lp, chunk, bp, first, targetKind, anyLightDiff,
                        internalLight, deferredClearSys != null, lightChecks, lighting);
                    if (deferSectionStatus && targetKind == SectionLightPlan.LightKind.CLEAR_DARK) {
                        deferredClearSys.add(baseY >> 4);
                    }
                }
            }
            if (poiTarget || PointOfInterestTypes.isPointOfInterest(first)) {
                h.notifyPoiSectionUniform(baseX, baseY, baseZ, first, st, bp);
            }
            if (markClientUpdate) {
                h.markSectionForUpdate(si, baseX, baseZ);
            }
            if (changes != null) {
                Block oldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(first, FabricWorldAccess::blockOf);
                changes.sectionChanged(baseX >> 4, baseY >> 4, baseZ >> 4,
                    new Block[]{ oldBlock }, null, block, 4096);
            }
            h.finishFilledSection(chunk, si, old, st, heightmaps, lightChecks, lighting, bp, updateHeightmaps, deferSectionStatus);
            EditEvents.sectionReplaced(h.worldAccess.getWorldName(), baseX >> 4, baseY >> 4, baseZ >> 4, 4096);
            return 4096;
        }

        int[] changedCount = new int[1];
        int palSize = scanLiveSection(h, old, st, null, null, changedCount);
        int changed = changedCount[0];
        if (changed == 0) {   // one block after all, only its palette still names others
            if (keep) changes.keptBox(baseX, baseY, baseZ, baseX + 15, baseY + 15, baseZ + 15, there);
            return 0;
        }
        if (keep && changed < 4096) {
            for (int i = 0; i < 4096; i++) {
                if (h.localPaletteScratch[h.sectionIndexScratch[i] & 0xFFFF] != st) continue;
                changes.kept(PackedPos.pack(baseX + (i & 15), baseY + (i >> 8), baseZ + (i >> 4 & 15)), there);
            }
        }

        boolean poi = poiTarget || old.hasAny(PointOfInterestTypes::isPointOfInterest);
        if (changed >= FabricBulkPlacementHelper.SECTION_BULK_THRESHOLD) {
            SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.NONE;
            boolean skipBlock = false;
            boolean[] palLightDirty = null;
            boolean deferSectionStatus = false;
            if (lighting != SideEffects.State.OFF) {
                bp.set(baseX, baseY, baseZ);
                if (h.useStarlightRelight(lighting)) {
                    for (int k = 0; k < palSize; k++) {
                        if (ChunkLightProvider.needsLightUpdate(chunk, bp, h.localPaletteScratch[k], st)) {
                            lightChecks.relightChanged((x, y, z) -> old.getBlockState(x, y, z) != st);
                            break;
                        }
                    }
                } else {
                    palLightDirty = new boolean[palSize];
                    boolean anyLightDirty = false;
                    for (int k = 0; k < palSize; k++) {
                        boolean dirty = ChunkLightProvider.needsLightUpdate(chunk, bp, h.localPaletteScratch[k], st);
                        palLightDirty[k] = dirty;
                        if (dirty) anyLightDirty = true;
                    }
                    LightingProvider lp = chunks.getLightingProvider();
                    boolean internalLight = anyLightDirty && h.sectionHasInternalLight(lp, baseX, baseY, baseZ);
                    SectionLightPlan.LightKind targetKind = SectionLightAnalysis.lightKindOf(chunk, bp, st);
                    SectionLightPlan.LightKind oldCommon = SectionLightAnalysis.commonLightKind(chunk, bp, h.localPaletteScratch, palSize);
                    lightMode = SectionLightPlan.planSection(targetKind, oldCommon, anyLightDirty, internalLight);
                    skipBlock = lightMode != SectionLightPlan.Mode.NONE
                        && st.getLuminance() == 0
                        && !SectionLightAnalysis.hasAnyLuminance(h.localPaletteScratch, palSize)
                        && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(lp, baseX >> 4, baseY >> 4, baseZ >> 4);
                    if (skipBlock && VanillaBulkRelighter.isEligible(h.world, lighting)) {
                        if (targetKind == SectionLightPlan.LightKind.OPAQUE_DARK) {
                            VanillaBulkRelighter.markOpaqueZero(h.world, baseX >> 4, baseY >> 4, baseZ >> 4);
                            lightMode = SectionLightPlan.Mode.NONE;
                            deferSectionStatus = true;
                        } else if (targetKind == SectionLightPlan.LightKind.CLEAR_DARK
                                && lightMode == SectionLightPlan.Mode.SHELL_ONLY
                                && deferredClearSys != null) {
                            deferredClearSys.add(baseY >> 4);
                            lightMode = SectionLightPlan.Mode.NONE;
                            deferSectionStatus = true;
                        }
                    }
                }
            }
            int idx = 0;
            if (poi || lightMode != SectionLightPlan.Mode.NONE) {
                FabricBulkPlacementHelper.SkyChange[] skyChanges = new FabricBulkPlacementHelper.SkyChange[palSize];
                for (int k = 0; k < palSize; k++) {
                    skyChanges[k] = SectionLightAnalysis.skyChange(chunk, bp.set(baseX, baseY, baseZ), h.localPaletteScratch[k], st);
                }
                for (int ly = 0; ly < 16; ly++) {
                    int y = baseY + ly;
                    for (int lz = 0; lz < 16; lz++) {
                        int z = baseZ + lz;
                        for (int lx = 0; lx < 16; lx++) {
                            int pid = h.sectionIndexScratch[idx++] & 0xFFFF;
                            BlockState was = h.localPaletteScratch[pid];
                            if (was == st) continue;
                            bp.set(baseX + lx, y, z);
                            if (lightMode != SectionLightPlan.Mode.NONE
                                    && SectionLightPlan.shouldCheckCell(lightMode, lx, ly, lz, palLightDirty[pid])) {
                                h.queueLightCheck(bp.asLong(), lightChecks, lighting, skipBlock, skyChanges[pid]);
                            }
                            if (poi) h.world.onBlockChanged(bp.toImmutable(), was, st);
                        }
                    }
                }
            }
            if (markClientUpdate) {
                h.markSectionForUpdate(si, baseX, baseZ);
            }
            if (changes != null) {
                Block[] beforeBlocks = new Block[palSize];
                for (int k = 0; k < palSize; k++) {
                    beforeBlocks[k] = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(
                        h.localPaletteScratch[k], FabricWorldAccess::blockOf);
                }
                changes.sectionChanged(baseX >> 4, baseY >> 4, baseZ >> 4,
                    beforeBlocks, h.sectionIndexScratch, block, changed);
            }
            h.finishFilledSection(chunk, si, old, st, heightmaps, lightChecks, lighting, bp, updateHeightmaps, deferSectionStatus);
            EditEvents.sectionReplaced(h.worldAccess.getWorldName(), baseX >> 4, baseY >> 4, baseZ >> 4, changed);
            return changed;
        }

        // Sparse edit (< 50% changed): mutate only changed cells and log only changed cells.
        boolean[] counts = new boolean[FabricBulkPlacementHelper.HEIGHTMAPS.length];
        for (int hIdx = 0; hIdx < FabricBulkPlacementHelper.HEIGHTMAPS.length; hIdx++) {
            counts[hIdx] = FabricBulkPlacementHelper.HEIGHTMAPS[hIdx].getBlockPredicate().test(st);
        }
        var light = h.world.getChunkManager().getLightingProvider();
        Block[] beforeBlocks = changes != null ? new Block[palSize] : null;
        int idx = 0;
        for (int ly = 0; ly < 16; ly++) {
            int y = baseY + ly;
            for (int lz = 0; lz < 16; lz++) {
                int z = baseZ + lz;
                for (int lx = 0; lx < 16; lx++) {
                    int pid = h.sectionIndexScratch[idx++] & 0xFFFF;
                    BlockState was = h.localPaletteScratch[pid];
                    if (was == st) continue;
                    int x = baseX + lx;
                    h.mutateCellInSection(chunk, old, si, light, heightmaps, counts,
                        bp, x, y, z, was, st, poi, lightChecks, lighting, true);
                    if (changes != null) {
                        Block oldBlock = beforeBlocks[pid];
                        if (oldBlock == null) {
                            oldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(was, FabricWorldAccess::blockOf);
                            beforeBlocks[pid] = oldBlock;
                        }
                        changes.changed(PackedPos.pack(x, y, z), oldBlock, block);
                    }
                }
            }
        }
        return changed;
    }

    static int scanLiveSection(FabricBulkPlacementHelper h, ChunkSection live, BlockState uniformTarget,
                               BlockState[] mixedTargets, short[] mixedIndices, int[] changedOut) {
        int changed = 0;
        int palSize = 0;
        BlockState r1 = null, r2 = null;
        int r1Idx = -1, r2Idx = -1;
        IdentityHashMap<BlockState, Integer> overflowMap = null;
        int idx = 0;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    BlockState was = live.getBlockState(lx, ly, lz);
                    BlockState target = mixedTargets == null ? uniformTarget : mixedTargets[mixedIndices[idx] & 0xFFFF];
                    if (was != target) changed++;
                    int pid;
                    if (was == r1) {
                        pid = r1Idx;
                    } else if (was == r2) {
                        pid = r2Idx;
                        r2 = r1; r2Idx = r1Idx;
                        r1 = was; r1Idx = pid;
                    } else {
                        pid = -1;
                        if (overflowMap != null) {
                            Integer existing = overflowMap.get(was);
                            if (existing != null) pid = existing;
                        } else {
                            for (int k = 0; k < palSize; k++) {
                                if (h.localPaletteScratch[k] == was) {
                                    pid = k;
                                    break;
                                }
                            }
                        }
                        if (pid < 0) {
                            if (palSize == h.localPaletteScratch.length) {
                                h.localPaletteScratch = Arrays.copyOf(h.localPaletteScratch, palSize * 2);
                            }
                            if (overflowMap == null && palSize == 16) {
                                overflowMap = new IdentityHashMap<>(32);
                                for (int k = 0; k < palSize; k++) overflowMap.put(h.localPaletteScratch[k], k);
                            }
                            pid = palSize++;
                            h.localPaletteScratch[pid] = was;
                            if (overflowMap != null) overflowMap.put(was, pid);
                        }
                        r2 = r1; r2Idx = r1Idx;
                        r1 = was; r1Idx = pid;
                    }
                    h.sectionIndexScratch[idx++] = (short) pid;
                }
            }
        }
        changedOut[0] = changed;
        return palSize;
    }

    static int applyPreparedMixedSection(FabricBulkPlacementHelper h, WorldChunk chunk, int si,
                                         FabricMixedSectionBuilder.PreparedSection prep,
                                         LightChecks lightChecks,
                                         SideEffects.State lighting, BulkBlockWriter.ChangeSink changes) {
        ChunkSection live = chunk.getSection(si);
        if (live.hasAny(BlockState::hasBlockEntity)) return -1;
        long liveVersion = (live instanceof SectionVersioned v) ? v.buildpali$getSectionVersion() : -1L;
        if (!SectionVersioned.versionMatches(prep.expectedLiveSection, prep.expectedSectionVersion, live, liveVersion)) {
            return -1;
        }

        // A single old state needs no 4096-entry reverse palette or per-cell world lookup.
        BlockState first = live.getBlockState(0, 0, 0);
        boolean uniform = !live.hasAny(state -> state != first);
        int palSize;
        int changed;
        if (uniform) {
            h.localPaletteScratch[0] = first;
            palSize = 1;
            changed = 4096;
            for (int k = 0; k < prep.afterStates.length; k++) {
                if (prep.afterStates[k] == first) changed -= prep.frequencies[k];
            }
        } else {
            int[] changedCount = new int[1];
            palSize = scanLiveSection(h, live, null, prep.afterStates, prep.afterIndices, changedCount);
            changed = changedCount[0];
        }
        int bx = prep.sectionX << 4, by = prep.sectionY << 4, bz = prep.sectionZ << 4;
        if (changed > 0 && changed < FabricBulkPlacementHelper.SECTION_BULK_THRESHOLD) return -1;
        if (changed < 4096 && changes != null && changes.wantsKept(bx, by, bz, bx + 15, by + 15, bz + 15)) {
            for (int i = 0; i < 4096; i++) {
                BlockState was = uniform ? first : h.localPaletteScratch[h.sectionIndexScratch[i] & 0xFFFF];
                if (was != prep.afterStates[prep.afterIndices == null ? 0 : prep.afterIndices[i] & 0xFFFF]) continue;
                changes.kept(PackedPos.pack(bx + (i & 15), by + (i >> 8), bz + (i >> 4 & 15)),
                    FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(was, FabricWorldAccess::blockOf));
            }
        }
        if (changed == 0) return 0;
        var chunks = h.world.getChunkManager();
        var light = chunks.getLightingProvider();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        boolean poi = prep.hasPoi || live.hasAny(PointOfInterestTypes::isPointOfInterest);

        SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.NONE;
        boolean skipBlock = false;
        boolean opaqueBulk = false;
        if (lighting != SideEffects.State.OFF) {
            bp.set(bx, by, bz);
            SectionLightPlan.LightKind oldCommon = SectionLightAnalysis.commonLightKind(chunk, bp, h.localPaletteScratch, palSize);
            SectionLightPlan.LightKind targetCommon = SectionLightAnalysis.commonLightKind(chunk, bp, prep.afterStates, prep.afterStates.length);
            boolean anyLightDiff = !(targetCommon == oldCommon && targetCommon != SectionLightPlan.LightKind.OTHER);
            if (h.useStarlightRelight(lighting)) {
                if (anyLightDiff) {
                    lightChecks.relightChanged((x, y, z) -> live.getBlockState(x, y, z)
                        != prep.afterStates[prep.afterIndices == null ? 0 : prep.afterIndices[y << 8 | z << 4 | x] & 0xFFFF]);
                }
            } else {
                boolean internalLight = anyLightDiff && h.sectionHasInternalLight(light, bx, by, bz);
                lightMode = SectionLightPlan.planSection(targetCommon, oldCommon, anyLightDiff, internalLight);
                skipBlock = lightMode != SectionLightPlan.Mode.NONE
                    && !SectionLightAnalysis.hasAnyLuminance(h.localPaletteScratch, palSize)
                    && !SectionLightAnalysis.hasAnyLuminance(prep.afterStates, prep.afterStates.length)
                    && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light, bx >> 4, by >> 4, bz >> 4);
                opaqueBulk = skipBlock && targetCommon == SectionLightPlan.LightKind.OPAQUE_DARK
                    && VanillaBulkRelighter.isEligible(h.world, lighting);
                if (opaqueBulk) lightMode = SectionLightPlan.Mode.NONE;
            }
        }

        boolean partial = prep.runLen < 4096;
        ChunkUpdatePacer.SectionDelta sectionUpdates = partial ? h.tryAcquireSectionUpdateSet(chunk, si) : null;
        if (partial || poi || (lighting != SideEffects.State.OFF && lightMode != SectionLightPlan.Mode.NONE)) {
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                int y = by + ly;
                for (int lz = 0; lz < 16; lz++) {
                    int z = bz + lz;
                    for (int lx = 0; lx < 16; lx++) {
                        BlockState was = uniform ? first : h.localPaletteScratch[h.sectionIndexScratch[idx] & 0xFFFF];
                        int tid = prep.afterIndices[idx++] & 0xFFFF;
                        BlockState target = prep.afterStates[tid];
                        if (was == target) continue;
                        if (sectionUpdates != null) h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                        if (poi || (lighting != SideEffects.State.OFF && lightMode != SectionLightPlan.Mode.NONE)) {
                            bp.set(bx + lx, y, z);
                            if (lighting != SideEffects.State.OFF && lightMode != SectionLightPlan.Mode.NONE
                                    && (lightMode == SectionLightPlan.Mode.ALL_DIRTY || SectionLightPlan.isShellCell(lx, ly, lz))
                                    && ChunkLightProvider.needsLightUpdate(chunk, bp, was, target)) {
                                h.queueLightCheck(bp.asLong(), lightChecks, lighting, skipBlock);
                            }
                            if (poi) h.world.onBlockChanged(bp.toImmutable(), was, target);
                        }
                    }
                }
            }
        }

        ChunkSection built = new ChunkSection(prep.container, live.getBiomeContainer());
        chunk.getSectionArray()[si] = built;
        if (!partial) {
            h.markSectionForUpdate(si, bx, bz);
        }
        if (opaqueBulk) {
            VanillaBulkRelighter.markOpaqueZero(h.world, prep.sectionX, prep.sectionY, prep.sectionZ);
        } else if (live.isEmpty() != built.isEmpty()) {
            h.sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(bx, by, bz), built.isEmpty());
        }
        h.heightmapsDropped = true;
        h.skyDropped = true;

        if (changes != null) {
            Block[] beforeBlocks = new Block[palSize];
            for (int k = 0; k < palSize; k++) {
                beforeBlocks[k] = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(
                    h.localPaletteScratch[k], FabricWorldAccess::blockOf);
            }
            if (partial && !uniform) {
                // Keep per-cell history on non-uniform partial sections so undo sends delta packets instead of
                // triggering full-section resends via restoreSectionNow.
                int idx = 0;
                for (int ly = 0; ly < 16; ly++) {
                    int y = by + ly;
                    for (int lz = 0; lz < 16; lz++) {
                        int z = bz + lz;
                        for (int lx = 0; lx < 16; lx++, idx++) {
                            int fid = h.sectionIndexScratch[idx] & 0xFFFF;
                            int tid = prep.afterIndices[idx] & 0xFFFF;
                            Block before = beforeBlocks[fid];
                            Block after = prep.afterPalette[tid];
                            if (before != after && !BulkBlockWriter.sameBlock(before, after)) {
                                changes.changed(PackedPos.pack(bx + lx, y, z), before, after);
                            }
                        }
                    }
                }
            } else {
                changes.sectionChangedMixed(prep.sectionX, prep.sectionY, prep.sectionZ,
                    beforeBlocks, uniform ? null : h.sectionIndexScratch, prep.afterPalette, prep.afterIndices, changed);
            }
        }
        EditEvents.sectionReplaced(h.worldAccess.getWorldName(), prep.sectionX, prep.sectionY, prep.sectionZ, changed);
        return changed;
    }
}
