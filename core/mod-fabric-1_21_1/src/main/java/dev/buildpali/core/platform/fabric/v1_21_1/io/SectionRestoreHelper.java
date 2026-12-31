package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.poi.PointOfInterestTypes;

import java.util.ArrayList;

/**
 * Performs optimistic whole-section undo/redo swaps with column-batched lighting and a cell-level fallback.
 */
final class SectionRestoreHelper {

    private SectionRestoreHelper() {}

    static void restoreSectionNow(FabricBulkPlacementHelper h, boolean revert,
                                  int sectionX, int sectionY, int sectionZ,
                                  Block[] beforePalette, short[] beforeIndicesOrNull,
                                  Block[] afterPalette, short[] afterIndicesOrNull,
                                  BlockEntityActor actor) {
        int bx = sectionX << 4, by = sectionY << 4, bz = sectionZ << 4;
        if (by < h.world.getBottomY() || by + 15 >= h.world.getTopY()) return;

        BlockPos3i origin = new BlockPos3i(bx, by, bz);
        Block[] fromPalette = revert ? afterPalette : beforePalette;
        short[] fromIndices = revert ? afterIndicesOrNull : beforeIndicesOrNull;
        Block[] toPalette = revert ? beforePalette : afterPalette;
        short[] toIndices = revert ? beforeIndicesOrNull : afterIndicesOrNull;

        BlockState[] fromStates = new BlockState[fromPalette.length];
        boolean[] fromBe = new boolean[fromPalette.length];
        BulkSectionUtils.resolvePaletteStates(fromPalette, fromStates, fromBe, origin);

        BlockState[] toStates = new BlockState[toPalette.length];
        boolean[] toBe = new boolean[toPalette.length];
        boolean toHasBe = BulkSectionUtils.resolvePaletteStates(toPalette, toStates, toBe, origin);

        long ck = ChunkPos.toLong(sectionX, sectionZ);
        if (h.pendingColumnChunk != null && ck != h.pendingColumnChunk.getPos().toLong()) h.finishSectionColumn();
        WorldChunk chunk = h.world.getChunk(sectionX, sectionZ);
        int si = chunk.getSectionIndex(by);
        ChunkSection live = chunk.getSection(si);
        var chunks = h.world.getChunkManager();
        var light = chunks.getLightingProvider();
        SideEffects.State lighting = h.effects.get(SideEffects.Effect.LIGHTING);
        Heightmap[] heightmaps = new Heightmap[FabricBulkPlacementHelper.HEIGHTMAPS.length];
        for (int hIdx = 0; hIdx < FabricBulkPlacementHelper.HEIGHTMAPS.length; hIdx++) {
            heightmaps[hIdx] = chunk.getHeightmap(FabricBulkPlacementHelper.HEIGHTMAPS[hIdx]);
        }
        BlockPos.Mutable bp = new BlockPos.Mutable();

        boolean sectionProtected = h.protectionGuard.isActive()
            && h.protectionGuard.mayProtectBox(bx, by, bz, bx + 15, by + 15, bz + 15);
        long changed = 0L;
        boolean deferredRestoreClear = false;
        boolean mixedAir = false;
        boolean wholeSection = !sectionProtected && !toHasBe && !live.hasAny(BlockState::hasBlockEntity)
            && BulkSectionUtils.sectionMatches(live, fromStates, fromIndices);
        // the cell path writes through vanilla, which must see this column's earlier sections finished
        if (!wholeSection) h.finishSectionColumn();
        LightChecks lightChecks = wholeSection ? h.pendingColumnLight : new LightChecks();

        if (wholeSection) {
            if (toIndices == null) {
                BlockState target = toStates[0];
                if (fromIndices == null) {
                    BlockState was = fromStates[0];
                    if (was == target) return;
                    changed = 4096;
                    boolean deferSectionStatus = false;
                    if (lighting != SideEffects.State.OFF) {
                        bp.set(bx, by, bz);
                        boolean anyLightDiff = ChunkLightProvider.needsLightUpdate(chunk, bp, was, target);
                        if (h.useStarlightRelight(lighting)) {
                            if (anyLightDiff) lightChecks.relightAll();
                        } else {
                            boolean internalLight = anyLightDiff && h.sectionHasInternalLight(light, bx, by, bz);
                            SectionLightPlan.LightKind targetKind = SectionLightAnalysis.lightKindOf(chunk, bp, target);
                            deferSectionStatus = h.scheduleUniformLight(light, chunk, bp, was, targetKind, anyLightDiff,
                                internalLight, true, lightChecks, lighting);
                            deferredRestoreClear = deferSectionStatus && targetKind == SectionLightPlan.LightKind.CLEAR_DARK;
                        }
                    }
                    if (PointOfInterestTypes.isPointOfInterest(target) || PointOfInterestTypes.isPointOfInterest(was)) {
                        h.notifyPoiSectionUniform(bx, by, bz, was, target, bp);
                    }
                    h.markSectionForUpdate(si, bx, bz);
                    h.finishFilledSection(chunk, si, live, target, heightmaps, lightChecks, lighting, bp, true, deferSectionStatus);
                } else {
                    boolean poi = PointOfInterestTypes.isPointOfInterest(target)
                        || live.hasAny(PointOfInterestTypes::isPointOfInterest);
                    SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.NONE;
                    boolean skipBlock = false;
                    boolean[] fromLightDirty = null;
                    boolean deferSectionStatus = false;
                    if (lighting != SideEffects.State.OFF) {
                        bp.set(bx, by, bz);
                        if (h.useStarlightRelight(lighting)) {
                            for (int k = 0; k < fromStates.length; k++) {
                                if (ChunkLightProvider.needsLightUpdate(chunk, bp, fromStates[k], target)) {
                                    lightChecks.relightChanged(
                                        (x, y, z) -> fromStates[fromIndices[y << 8 | z << 4 | x] & 0xFFFF] != target);
                                    break;
                                }
                            }
                        } else {
                            fromLightDirty = new boolean[fromStates.length];
                            boolean anyLightDirty = false;
                            for (int k = 0; k < fromStates.length; k++) {
                                boolean dirty = ChunkLightProvider.needsLightUpdate(chunk, bp, fromStates[k], target);
                                fromLightDirty[k] = dirty;
                                if (dirty) anyLightDirty = true;
                            }
                            boolean internalLight = anyLightDirty && h.sectionHasInternalLight(light, bx, by, bz);
                            SectionLightPlan.LightKind targetKind = SectionLightAnalysis.lightKindOf(chunk, bp, target);
                            SectionLightPlan.LightKind oldCommon = SectionLightAnalysis.commonLightKind(chunk, bp, fromStates, fromStates.length);
                            lightMode = SectionLightPlan.planSection(targetKind, oldCommon, anyLightDirty, internalLight);
                            skipBlock = lightMode != SectionLightPlan.Mode.NONE
                                && target.getLuminance() == 0
                                && !SectionLightAnalysis.hasAnyLuminance(fromStates, fromStates.length)
                                && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light, bx >> 4, by >> 4, bz >> 4);
                            if (skipBlock && VanillaBulkRelighter.isEligible(h.world, lighting)) {
                                if (targetKind == SectionLightPlan.LightKind.OPAQUE_DARK) {
                                    VanillaBulkRelighter.markOpaqueZero(h.world, sectionX, sectionY, sectionZ);
                                    lightMode = SectionLightPlan.Mode.NONE;
                                    deferSectionStatus = true;
                                } else if (target.isAir() && lightMode == SectionLightPlan.Mode.ALL_DIRTY
                                        && fromStates.length == 2 && (fromStates[0] == target || fromStates[1] == target)
                                        && SectionLightAnalysis.lightKindOf(chunk, bp, fromStates[fromStates[0] == target ? 1 : 0])
                                            == SectionLightPlan.LightKind.OPAQUE_DARK) {
                                    // A matched air/opaque section becomes all air. Recheck after rebuilding the column.
                                    mixedAir = true;
                                    lightMode = SectionLightPlan.Mode.NONE;
                                    deferSectionStatus = true;
                                } else if (targetKind == SectionLightPlan.LightKind.CLEAR_DARK
                                        && lightMode == SectionLightPlan.Mode.SHELL_ONLY) {
                                    deferredRestoreClear = true;
                                    lightMode = SectionLightPlan.Mode.NONE;
                                    deferSectionStatus = true;
                                }
                            }
                        }
                    }
                    int idx = 0;
                    for (int ly = 0; ly < 16; ly++) {
                        int y = by + ly;
                        for (int lz = 0; lz < 16; lz++) {
                            int z = bz + lz;
                            for (int lx = 0; lx < 16; lx++) {
                                int fid = fromIndices[idx++] & 0xFFFF;
                                BlockState was = fromStates[fid];
                                if (was == target) continue;
                                changed++;
                                if (poi || (lightMode != SectionLightPlan.Mode.NONE
                                        && SectionLightPlan.shouldCheckCell(lightMode, lx, ly, lz, fromLightDirty[fid]))) {
                                    bp.set(bx + lx, y, z);
                                    if (lightMode != SectionLightPlan.Mode.NONE
                                            && SectionLightPlan.shouldCheckCell(lightMode, lx, ly, lz, fromLightDirty[fid])) {
                                        h.queueLightCheck(bp.asLong(), lightChecks, lighting, skipBlock,
                                            SectionLightAnalysis.skyChange(chunk, bp, was, target));
                                    }
                                    if (poi) h.world.onBlockChanged(bp.toImmutable(), was, target);
                                }
                            }
                        }
                    }
                    if (changed > 0) {
                        h.markSectionForUpdate(si, bx, bz);
                        h.finishFilledSection(chunk, si, live, target, heightmaps, lightChecks, lighting, bp, true, deferSectionStatus);
                    }
                }
            } else {
                ChunkSection restored = new ChunkSection(
                    new PalettedContainer<>(net.minecraft.block.Block.STATE_IDS, Blocks.AIR.getDefaultState(),
                        PalettedContainer.PaletteProvider.BLOCK_STATE),
                    live.getBiomeContainer());
                boolean poiLive = live.hasAny(PointOfInterestTypes::isPointOfInterest);
                boolean anyToPoi = false;
                boolean[] toPoi = new boolean[toStates.length];
                for (int k = 0; k < toStates.length; k++) {
                    toPoi[k] = PointOfInterestTypes.isPointOfInterest(toStates[k]);
                    if (toPoi[k]) anyToPoi = true;
                }
                boolean checkPoi = poiLive || anyToPoi;
                boolean uniformFrom = fromIndices == null;
                boolean[] toLightDirtyUniform = null;
                SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.NONE;
                boolean skipBlock = false;
                boolean opaqueBulk = false;
                if (lighting != SideEffects.State.OFF) {
                    bp.set(bx, by, bz);
                    SectionLightPlan.LightKind oldCommon = SectionLightAnalysis.commonLightKind(chunk, bp, fromStates, fromStates.length);
                    SectionLightPlan.LightKind targetCommon = SectionLightAnalysis.commonLightKind(chunk, bp, toStates, toStates.length);
                    boolean anyLightDiff = !(oldCommon == targetCommon && oldCommon != SectionLightPlan.LightKind.OTHER);
                    if (uniformFrom) {
                        toLightDirtyUniform = new boolean[toStates.length];
                        anyLightDiff = false;
                        for (int k = 0; k < toStates.length; k++) {
                            boolean dirty = ChunkLightProvider.needsLightUpdate(chunk, bp, fromStates[0], toStates[k]);
                            toLightDirtyUniform[k] = dirty;
                            if (dirty) anyLightDiff = true;
                        }
                    }
                    if (h.useStarlightRelight(lighting)) {
                        if (anyLightDiff) {
                            lightChecks.relightChanged((x, y, z) -> {
                                int cell = y << 8 | z << 4 | x;
                                return fromStates[uniformFrom ? 0 : fromIndices[cell] & 0xFFFF]
                                    != toStates[toIndices[cell] & 0xFFFF];
                            });
                        }
                    } else {
                        boolean internalLight = anyLightDiff && h.sectionHasInternalLight(light, bx, by, bz);
                        lightMode = SectionLightPlan.planSection(targetCommon, oldCommon, anyLightDiff, internalLight);
                        skipBlock = lightMode != SectionLightPlan.Mode.NONE
                            && !SectionLightAnalysis.hasAnyLuminance(fromStates, fromStates.length)
                            && !SectionLightAnalysis.hasAnyLuminance(toStates, toStates.length)
                            && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light, bx >> 4, by >> 4, bz >> 4);
                        opaqueBulk = skipBlock && targetCommon == SectionLightPlan.LightKind.OPAQUE_DARK
                            && VanillaBulkRelighter.isEligible(h.world, lighting);
                        if (opaqueBulk) lightMode = SectionLightPlan.Mode.NONE;
                    }
                }
                BlockState lastWas = null, lastTarget = null;
                FabricBulkPlacementHelper.SkyChange lastSkyChange = FabricBulkPlacementHelper.SkyChange.OTHER;
                restored.lock();
                try {
                    int idx = 0;
                    for (int ly = 0; ly < 16; ly++) {
                        int y = by + ly;
                        for (int lz = 0; lz < 16; lz++) {
                            int z = bz + lz;
                            for (int lx = 0; lx < 16; lx++) {
                                int tid = toIndices[idx++] & 0xFFFF;
                                BlockState target = toStates[tid];
                                // only plain air is the new section's fill: cave and void air are air too, but other blocks
                                if (!target.isOf(Blocks.AIR)) {
                                    restored.setBlockState(lx, ly, lz, target, false);
                                }
                                BlockState was = uniformFrom ? fromStates[0] : fromStates[fromIndices[idx - 1] & 0xFFFF];
                                if (was == target) continue;
                                changed++;
                                if (lightMode != SectionLightPlan.Mode.NONE) {
                                    boolean cellDirty = uniformFrom ? toLightDirtyUniform[tid]
                                        : ChunkLightProvider.needsLightUpdate(chunk, bp.set(bx + lx, y, z), was, target);
                                    if (SectionLightPlan.shouldCheckCell(lightMode, lx, ly, lz, cellDirty)) {
                                        long packed = BlockPos.asLong(bx + lx, y, z);
                                        if (was != lastWas || target != lastTarget) {
                                            lastWas = was;
                                            lastTarget = target;
                                            lastSkyChange = SectionLightAnalysis.skyChange(chunk, bp.set(bx + lx, y, z), was, target);
                                        }
                                        h.queueLightCheck(packed, lightChecks, lighting, skipBlock, lastSkyChange);
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    restored.unlock();
                }
                if (changed > 0 && checkPoi) {
                    int pIdx = 0;
                    for (int ly = 0; ly < 16; ly++) {
                        int y = by + ly;
                        for (int lz = 0; lz < 16; lz++) {
                            int z = bz + lz;
                            for (int lx = 0; lx < 16; lx++, pIdx++) {
                                int tid = toIndices[pIdx] & 0xFFFF;
                                BlockState target = toStates[tid];
                                BlockState was = uniformFrom ? fromStates[0] : fromStates[fromIndices[pIdx] & 0xFFFF];
                                if (was != target && (poiLive || toPoi[tid])) {
                                    h.world.onBlockChanged(bp.set(bx + lx, y, z).toImmutable(), was, target);
                                }
                            }
                        }
                    }
                }
                if (changed > 0) {
                    chunk.getSectionArray()[si] = restored;
                    h.markSectionForUpdate(si, bx, bz);
                    if (opaqueBulk) {
                        VanillaBulkRelighter.markOpaqueZero(h.world, sectionX, sectionY, sectionZ);
                    } else if (live.isEmpty() != restored.isEmpty()) {
                        h.sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(bx, by, bz), restored.isEmpty());
                    }
                    h.heightmapsDropped = true;
                    h.skyDropped = true;
                }
            }
            if (changed > 0) {
                h.chunkHelper.recordChunkWritten(chunk, ck);
                // heightmaps, sky surface, deferred clear sections, light and mob paths wait for the column's end
                h.pendingColumnChunk = chunk;
                h.pendingColumnHeightmaps |= h.heightmapsDropped;
                h.pendingColumnSky |= h.skyDropped;
                h.heightmapsDropped = false;
                h.skyDropped = false;
                if (deferredRestoreClear) h.pendingColumnClearSys.add(sectionY);
                if (mixedAir) h.pendingMixedAir.add(sectionY);
                BulkSectionUtils.expandBounds(h.pendingColumnBounds, bx, by, bz, bx + 15, by + 15, bz + 15);
                h.worldAccess.addPlaced(changed);
                EditEvents.sectionReplaced(h.worldAccess.getWorldName(), sectionX, sectionY, sectionZ, (int) changed);
            }
            return;
        }

        // Cell-level fallback (section modified externally, protected, or holds block entities).
        // Collect block-entity restores and replay them after normal cells so the normal loop stays under one lock.
        boolean[] counts = new boolean[FabricBulkPlacementHelper.HEIGHTMAPS.length];
        boolean[] lastCountedTarget = null;
        BlockState lastToState = null;
        LongArrayList deferredBe = null;
        ArrayList<Block> deferredBeBlocks = null;
        ArrayList<BlockState> deferredBeStates = null;
        int yStart = revert ? 15 : 0, yEnd = revert ? -1 : 16, yStep = revert ? -1 : 1;
        live.lock();
        try {
            for (int ly = yStart; ly != yEnd; ly += yStep) {
                int y = by + ly;
                int rowBase = ly << 8;
                for (int lz = 0; lz < 16; lz++) {
                    int z = bz + lz;
                    int colBase = rowBase | (lz << 4);
                    for (int lx = 0; lx < 16; lx++) {
                        int idx = colBase | lx;
                        int fid = fromIndices == null ? 0 : (fromIndices[idx] & 0xFFFF);
                        int tid = toIndices == null ? 0 : (toIndices[idx] & 0xFFFF);
                        Block fromBlock = fromPalette[fid];
                        Block toBlock = toPalette[tid];
                        if (BulkBlockWriter.sameBlock(fromBlock, toBlock)) continue;
                        int x = bx + lx;
                        if (h.protectionGuard.isActive() && !h.protectionGuard.canModifyAndCount(x, y, z)) continue;
                        BlockState cur = live.getBlockState(lx, ly, lz);
                        BlockState expectedFrom = fromStates[fid];
                        BlockState target = toStates[tid];
                        if (revert) {
                            if (cur != expectedFrom) continue;
                        } else if (cur == target && !toBe[tid]) {
                            continue;
                        }
                        if (cur.hasBlockEntity() || toBe[tid]) {
                            if (deferredBe == null) {
                                deferredBe = new LongArrayList(8);
                                deferredBeBlocks = new ArrayList<>(8);
                                deferredBeStates = new ArrayList<>(8);
                            }
                            deferredBe.add(PackedPos.pack(x, y, z));
                            deferredBeBlocks.add(toBlock);
                            deferredBeStates.add(target);
                            continue;
                        }
                        if (target != lastToState) {
                            lastToState = target;
                            for (int hIdx = 0; hIdx < FabricBulkPlacementHelper.HEIGHTMAPS.length; hIdx++) {
                                counts[hIdx] = FabricBulkPlacementHelper.HEIGHTMAPS[hIdx].getBlockPredicate().test(target);
                            }
                            lastCountedTarget = counts;
                        }
                        boolean poi = PointOfInterestTypes.isPointOfInterest(cur) || PointOfInterestTypes.isPointOfInterest(target);
                        h.mutateCellInSection(chunk, live, si, light, heightmaps, lastCountedTarget,
                            bp, x, y, z, cur, target, poi, lightChecks, lighting, false);
                        changed++;
                    }
                }
            }
        } finally {
            live.unlock();
        }
        if (changed > 0) {
            h.chunkHelper.recordChunkWritten(chunk, ck);
            h.rebuildHeightmaps(chunk);
            h.checkLight(light, ck, lightChecks);
            h.worldAccess.addPlaced(changed);
            if (h.effects.on(SideEffects.Effect.ENTITY_AI)) h.repathMobs(bx, by, bz, bx + 15, by + 15, bz + 15);
        }
        if (deferredBe != null) {
            h.chunkHelper.recordChunkWritten(chunk, ck);
            BlockEntityActor resolvedActor = actor != null ? actor : h.worldAccess.writeActor();
            int beCount = deferredBe.size();
            for (int i = 0; i < beCount; i++) {
                long pk = deferredBe.getLong(i);
                Block beBlock = deferredBeBlocks.get(i);
                BlockState beState = deferredBeStates.get(i);
                NbtCompound beData = FabricBlockStates.blockEntityNbt(beBlock);
                BlockPos bePos = new BlockPos(PackedPos.unpackX(pk), PackedPos.unpackY(pk), PackedPos.unpackZ(pk));
                h.worldAccess.placeKnownStateBatched(bePos, beState, beData, beBlock.getId(), beData == null ? null : resolvedActor);
            }
            h.worldAccess.addPlaced(beCount);
        }
    }
}
