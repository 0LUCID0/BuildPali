package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.edit.operation.ChunkUpdatePacer;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.PaletteStorage;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.Palette;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.poi.PointOfInterestTypes;

/**
 * Replaces matching source blocks in a world box via whole-section swap, direct palette storage rewrite, or fallback.
 */
final class BoxReplaceHelper {

    private BoxReplaceHelper() {}

    static int replaceBoxNow(FabricBulkPlacementHelper h, int minX, int minY, int minZ,
                             int maxX, int maxY, int maxZ, String fromBlockId, Block toBlock,
                             BulkBlockWriter.ChangeSink changes, BlockEntityActor actor) {
        int loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);
        long volLong = (long) (hiX - loX + 1) * (hiY - loY + 1) * (hiZ - loZ + 1);
        if (volLong <= 0) return 0;
        int volume = (int) Math.min(Integer.MAX_VALUE, volLong);

        Identifier fromId = Identifier.tryParse(fromBlockId);
        if (fromId == null) return -1;
        net.minecraft.block.Block mcFromBlock = Registries.BLOCK.get(fromId);
        if (mcFromBlock == Blocks.AIR && !fromBlockId.equals("minecraft:air")) return -1;

        BlockState cachedTo = FabricWorldAccess.STATE_OF_BLOCK.get(toBlock);
        BlockState toSt = cachedTo != null ? cachedTo : FabricWorldAccess.stateOf(toBlock, new BlockPos3i(loX, loY, loZ));
        if (cachedTo == null) FabricWorldAccess.cacheBlockState(toBlock, toSt);
        if (toSt.hasBlockEntity()) return -1;

        h.finishSectionColumn();
        int bottom = h.world.getBottomY(), top = h.world.getTopY();
        int yLo = Math.max(bottom, loY), yHi = Math.min(top - 1, hiY);
        if (yLo > yHi) return volume;

        SideEffects.State lighting = h.effects.get(SideEffects.Effect.LIGHTING);
        var light = h.world.getChunkManager().getLightingProvider();
        boolean poiTarget = PointOfInterestTypes.isPointOfInterest(toSt);
        BlockState fromDefault = mcFromBlock.getDefaultState();
        boolean fromDefaultNoBe = !fromDefault.hasBlockEntity();
        boolean fromDefaultNoPoi = !PointOfInterestTypes.isPointOfInterest(fromDefault);
        Block fromDefaultBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(fromDefault, FabricWorldAccess::blockOf);
        boolean[] counts = new boolean[FabricBulkPlacementHelper.HEIGHTMAPS.length];
        for (int hIdx = 0; hIdx < FabricBulkPlacementHelper.HEIGHTMAPS.length; hIdx++) {
            counts[hIdx] = FabricBulkPlacementHelper.HEIGHTMAPS[hIdx].getBlockPredicate().test(toSt);
        }
        boolean allCounts = BulkSectionUtils.allHeightmapsCount(counts);
        boolean guardActive = h.protectionGuard.isActive();

        BlockPos.Mutable bp = new BlockPos.Mutable();
        Heightmap[] heightmaps = new Heightmap[FabricBulkPlacementHelper.HEIGHTMAPS.length];
        LightChecks lightChecks = new LightChecks();
        IntArrayList deferredClearSys = VanillaBulkRelighter.isEligible(h.world, lighting) ? new IntArrayList(8) : null;
        int[] bounds = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        long placedTotal = 0L;

        for (int cx = loX >> 4; cx <= hiX >> 4; cx++) {
            int cxLo = Math.max(loX, cx << 4), cxHi = Math.min(hiX, (cx << 4) + 15);
            for (int cz = loZ >> 4; cz <= hiZ >> 4; cz++) {
                int czLo = Math.max(loZ, cz << 4), czHi = Math.min(hiZ, (cz << 4) + 15);
                WorldChunk chunk = h.world.getChunk(cx, cz);
                long ck = ChunkPos.toLong(cx, cz);
                boolean chunkChanged = false;
                for (int hIdx = 0; hIdx < FabricBulkPlacementHelper.HEIGHTMAPS.length; hIdx++) {
                    heightmaps[hIdx] = chunk.getHeightmap(FabricBulkPlacementHelper.HEIGHTMAPS[hIdx]);
                }
                int minHmY = BulkSectionUtils.minHeightmapY(heightmaps);

                for (int sy = yLo >> 4; sy <= yHi >> 4; sy++) {
                    int syBase = sy << 4;
                    int syLo = Math.max(yLo, syBase), syHi = Math.min(yHi, syBase + 15);
                    int si = chunk.getSectionIndex(syLo);
                    ChunkSection section = chunk.getSection(si);
                    if (!section.hasAny(s -> s.getBlock() == mcFromBlock)) continue;

                    boolean sectionProtected = guardActive
                        && h.protectionGuard.mayProtectBox(cxLo, syLo, czLo, cxHi, syHi, czHi);
                    boolean fullSection = (cxHi - cxLo == 15) && (syHi - syLo == 15) && (czHi - czLo == 15);
                    if (!sectionProtected && fullSection && !poiTarget
                            && !section.hasAny(s -> s.getBlock() != mcFromBlock || s.hasBlockEntity() || PointOfInterestTypes.isPointOfInterest(s))) {
                        int changed = h.fillWholeSection(chunk, si, bp, toSt, toBlock, cxLo, syBase, czLo,
                            heightmaps, lightChecks, lighting, changes, false, false, deferredClearSys);
                        if (changed > 0) {
                            chunkChanged = true;
                            placedTotal += changed;
                            BulkSectionUtils.expandBounds(bounds, cxLo, syBase, czLo, cxHi, syBase + 15, czHi);
                        }
                        continue;
                    }

                    boolean wasEmpty = section.isEmpty();
                    boolean anyLightDirty = false;
                    ChunkUpdatePacer.SectionDelta sectionUpdates = null;
                    BlockState lastLightOld = null, lastOld = null;
                    boolean lastLightDirty = false, lastSkipBlock = false;
                    boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !h.useStarlightRelight(lighting)
                        && toSt.getLuminance() == 0 && FabricBulkPlacementHelper.sectionAndNeighborsBlockLightZero(light, cx, syBase >> 4, cz);
                    Block lastOldBlock = null;
                    int changedHere = 0;
                    LongArrayList deferredBe = null;

                    // blocks of the kind asked for that are the new one already: only a kind replaced by itself has any
                    boolean keep = toSt.getBlock() == mcFromBlock && changes != null
                        && changes.wantsKept(cxLo, syLo, czLo, cxHi, syHi, czHi);
                    boolean canSwapUnsafe = !keep && !sectionProtected && !poiTarget && fromDefaultNoBe && fromDefaultNoPoi
                        && fromDefault != toSt && section.getBlockStateContainer() instanceof PalettedContainer<?>;
                    if (canSwapUnsafe) {
                        PalettedContainer<BlockState> pc = section.getBlockStateContainer();
                        boolean defaultNeedsLight = lighting != SideEffects.State.OFF
                            && ChunkLightProvider.needsLightUpdate(chunk, bp.set(cxLo, syLo, czLo), fromDefault, toSt);
                        boolean defaultSkipBlock = sectionNoBlockLight && fromDefault.getLuminance() == 0;
                        boolean skipHm = !h.heightmapsDropped && allCounts && syHi < minHmY - 1;
                        int swapCount = 0;
                        section.lock();
                        try {
                            Palette<BlockState> pal = pc.data.palette();
                            int palSize = pal.getSize();
                            int fromPalId = -1;
                            int toPalId = -1;
                            boolean hasOtherFrom = false;
                            if (palSize <= 256) {
                                for (int i = 0; i < palSize; i++) {
                                    BlockState p = pal.get(i);
                                    if (p == fromDefault) {
                                        fromPalId = i;
                                    } else if (p == toSt) {
                                        toPalId = i;
                                    } else if (p.getBlock() == mcFromBlock) {
                                        hasOtherFrom = true;
                                    }
                                }
                            }
                            if (palSize <= 256 && fromPalId >= 0 && !hasOtherFrom) {
                                PaletteStorage storage = toPalId >= 0 ? pc.data.storage() : null;
                                for (int y = syLo; y <= syHi; y++) {
                                    int ly = y & 15;
                                    int yOff = ly << 8;
                                    boolean trackHm = !skipHm && !h.heightmapsDropped && !(allCounts && y < minHmY - 1);
                                    for (int z = czLo; z <= czHi; z++) {
                                        int lz = z & 15;
                                        int yzOff = yOff | (lz << 4);
                                        for (int x = cxLo; x <= cxHi; x++) {
                                            int lx = x & 15;
                                            if (storage != null) {
                                                int idx = yzOff | lx;
                                                if (storage.get(idx) == fromPalId) {
                                                    storage.set(idx, toPalId);
                                                    if (trackHm) h.trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
                                                    if (defaultNeedsLight) {
                                                        anyLightDirty = true;
                                                        h.queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, defaultSkipBlock);
                                                    }
                                                    if (sectionUpdates == null) sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
                                                    h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                                                    if (changes != null) changes.changed(PackedPos.pack(x, y, z), fromDefaultBlock, toBlock);
                                                    swapCount++;
                                                    changedHere++;
                                                }
                                            } else if (pc.get(lx, ly, lz) == fromDefault) {
                                                pc.swapUnsafe(lx, ly, lz, toSt);
                                                if (trackHm) h.trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
                                                if (defaultNeedsLight) {
                                                    anyLightDirty = true;
                                                    h.queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, defaultSkipBlock);
                                                }
                                                if (sectionUpdates == null) sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
                                                h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                                                if (changes != null) changes.changed(PackedPos.pack(x, y, z), fromDefaultBlock, toBlock);
                                                swapCount++;
                                                changedHere++;
                                                Palette<BlockState> newPal = pc.data.palette();
                                                int newSize = newPal.getSize();
                                                if (newSize <= 256) {
                                                    int nf = -1, nt = -1;
                                                    for (int i = 0; i < newSize; i++) {
                                                        BlockState p = newPal.get(i);
                                                        if (p == fromDefault) nf = i;
                                                        else if (p == toSt) nt = i;
                                                    }
                                                    if (nf >= 0 && nt >= 0) {
                                                        fromPalId = nf;
                                                        toPalId = nt;
                                                        storage = pc.data.storage();
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                for (int y = syLo; y <= syHi; y++) {
                                    int ly = y & 15;
                                    boolean trackHm = !skipHm && !h.heightmapsDropped && !(allCounts && y < minHmY - 1);
                                    for (int z = czLo; z <= czHi; z++) {
                                        int lz = z & 15;
                                        for (int x = cxLo; x <= cxHi; x++) {
                                            int lx = x & 15;
                                            BlockState old = pc.get(lx, ly, lz);
                                            if (old == fromDefault) {
                                                pc.swapUnsafe(lx, ly, lz, toSt);
                                                if (trackHm) h.trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
                                                if (defaultNeedsLight) {
                                                    anyLightDirty = true;
                                                    h.queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, defaultSkipBlock);
                                                }
                                                if (sectionUpdates == null) sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
                                                h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                                                if (changes != null) changes.changed(PackedPos.pack(x, y, z), fromDefaultBlock, toBlock);
                                                swapCount++;
                                                changedHere++;
                                            } else if (old.getBlock() == mcFromBlock && old != toSt) {
                                                if (old.hasBlockEntity()) {
                                                    if (deferredBe == null) deferredBe = new LongArrayList(8);
                                                    deferredBe.add(PackedPos.pack(x, y, z));
                                                    continue;
                                                }
                                                pc.swapUnsafe(lx, ly, lz, toSt);
                                                if (trackHm) h.trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
                                                if (lighting != SideEffects.State.OFF) {
                                                    boolean dirty;
                                                    if (old == lastLightOld) {
                                                        dirty = lastLightDirty;
                                                    } else {
                                                        dirty = ChunkLightProvider.needsLightUpdate(chunk, bp.set(x, y, z), old, toSt);
                                                        lastLightOld = old;
                                                        lastLightDirty = dirty;
                                                        lastSkipBlock = sectionNoBlockLight && old.getLuminance() == 0;
                                                    }
                                                    if (dirty) {
                                                        anyLightDirty = true;
                                                        h.queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, lastSkipBlock);
                                                    }
                                                }
                                                if (sectionUpdates == null) sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
                                                h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                                                if (PointOfInterestTypes.isPointOfInterest(old)) {
                                                    h.world.onBlockChanged(bp.set(x, y, z).toImmutable(), old, toSt);
                                                }
                                                if (changes != null) {
                                                    if (old != lastOld) {
                                                        lastOld = old;
                                                        lastOldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
                                                    }
                                                    changes.changed(PackedPos.pack(x, y, z), lastOldBlock, toBlock);
                                                }
                                                swapCount++;
                                                changedHere++;
                                            }
                                        }
                                    }
                                }
                            }
                        } finally {
                            section.unlock();
                        }
                        if (swapCount > 0) {
                            section.calculateCounts();
                            if (section instanceof SectionVersioned v) v.buildpali$bumpSectionVersion();
                        }
                    } else {
                        section.lock();
                        try {
                            for (int y = syLo; y <= syHi; y++) {
                                int ly = y & 15;
                                for (int z = czLo; z <= czHi; z++) {
                                    int lz = z & 15;
                                    for (int x = cxLo; x <= cxHi; x++) {
                                        if (sectionProtected && !h.protectionGuard.canModifyAndCount(x, y, z)) continue;
                                        int lx = x & 15;
                                        BlockState old = section.getBlockState(lx, ly, lz);
                                        if (old.getBlock() != mcFromBlock) continue;
                                        if (old == toSt) {
                                            if (keep) changes.kept(PackedPos.pack(x, y, z),
                                                FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(toSt, FabricWorldAccess::blockOf));
                                            continue;
                                        }
                                        if (old.hasBlockEntity()) {
                                            if (deferredBe == null) deferredBe = new LongArrayList(8);
                                            deferredBe.add(PackedPos.pack(x, y, z));
                                            continue;
                                        }
                                        section.setBlockState(lx, ly, lz, toSt, false);
                                        if (!h.heightmapsDropped && !(allCounts && y < minHmY - 1)) {
                                            h.trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
                                        }
                                        if (lighting != SideEffects.State.OFF) {
                                            boolean dirty;
                                            if (old == lastLightOld) {
                                                dirty = lastLightDirty;
                                            } else {
                                                dirty = ChunkLightProvider.needsLightUpdate(chunk, bp.set(x, y, z), old, toSt);
                                                lastLightOld = old;
                                                lastLightDirty = dirty;
                                                lastSkipBlock = sectionNoBlockLight && old.getLuminance() == 0;
                                            }
                                            if (dirty) {
                                                anyLightDirty = true;
                                                h.queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, lastSkipBlock);
                                            }
                                        }
                                        if (sectionUpdates == null) sectionUpdates = h.tryAcquireSectionUpdateSet(chunk, si);
                                        h.markLocalUpdate(sectionUpdates, lx, ly, lz);
                                        if (poiTarget || PointOfInterestTypes.isPointOfInterest(old)) {
                                            h.world.onBlockChanged(bp.set(x, y, z).toImmutable(), old, toSt);
                                        }
                                        if (changes != null) {
                                            if (old != lastOld) {
                                                lastOld = old;
                                                lastOldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
                                            }
                                            changes.changed(PackedPos.pack(x, y, z), lastOldBlock, toBlock);
                                        }
                                        changedHere++;
                                    }
                                }
                            }
                        } finally {
                            section.unlock();
                        }
                    }
                    if (changedHere > 0) {
                        chunkChanged = true;
                        placedTotal += changedHere;
                        BulkSectionUtils.expandBounds(bounds, cxLo, syLo, czLo, cxHi, syHi, czHi);
                        if (anyLightDirty && chunk.getChunkSkyLight() != null) h.skyDropped = true;
                        if (wasEmpty != section.isEmpty()) {
                            h.sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(cxLo, syBase, czLo), section.isEmpty());
                        }
                    }
                    if (deferredBe != null) {
                        for (int i = 0; i < deferredBe.size(); i++) {
                            long pk = deferredBe.getLong(i);
                            h.writeOneVanilla(pk, PackedPos.unpackX(pk), PackedPos.unpackY(pk), PackedPos.unpackZ(pk), toBlock, changes, actor);
                        }
                    }
                }
                if (chunkChanged) h.chunkHelper.recordChunkWritten(chunk, ck);
                h.rebuildHeightmaps(chunk);
                h.resolveDeferredClearSections(chunk, cx, cz, deferredClearSys, light, lightChecks, lighting, bp, false);
                h.checkLight(light, ck, lightChecks);
            }
        }
        h.worldAccess.addPlaced(placedTotal);
        if (bounds[0] <= bounds[3] && h.effects.on(SideEffects.Effect.ENTITY_AI)) {
            h.repathMobs(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
        }
        return volume;
    }
}
