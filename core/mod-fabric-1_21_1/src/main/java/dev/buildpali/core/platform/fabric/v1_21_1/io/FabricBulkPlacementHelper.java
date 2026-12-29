package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.edit.operation.ChunkUpdatePacer;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.logic.protection.LandProtectionGuard;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.LegacyNbtFixer;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerLightingProvider;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.util.collection.PaletteStorage;
import net.minecraft.world.chunk.Palette;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.LightingProvider;
import net.minecraft.world.poi.PointOfInterestTypes;
import java.util.concurrent.CompletableFuture;

/**
 * Low-level bulk block mutation, section filling, and fast placement engine.
 *
 * <p>Parts: bulk packed-array placement with section-grouped runs and prepared mixed-section swapping ({@link #writeBulkNow},
 * {@link #writeSectionRun}, {@link #applyPreparedMixedSection}), zero-allocation single-block box placement with
 * section-grouped boundary writes ({@link #fillBoxNow}, {@link #fillPartialSectionBox}), thresholded whole-section
 * replacement with pruned lighting and batched section alerts ({@link #fillWholeSection}, {@link #finishFilledSection}),
 * optimistic whole-section undo/redo with cell fallback ({@link #revertSectionNow}, {@link #applySectionNow}), lighting
 * and heightmap maintenance, and single-block fallback.
 */
class FabricBulkPlacementHelper {
    private static final ConcurrentHashMap<BlockEntityType<?>, String> BLOCK_ENTITY_TYPE_IDS = new ConcurrentHashMap<>();

    private static String blockEntityTypeId(BlockEntityType<?> type) {
        String id = BLOCK_ENTITY_TYPE_IDS.get(type);
        if (id == null) {
            id = String.valueOf(Registries.BLOCK_ENTITY_TYPE.getId(type));
            BLOCK_ENTITY_TYPE_IDS.put(type, id);
        }
        return id;
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-world-io");
    static final int SECTION_BULK_THRESHOLD = 2048;
    // One short index per section cell costs as much as this many individual packed position keys.
    private static final int UNIFORM_BOX_HISTORY_THRESHOLD = 4096 * Short.BYTES / Long.BYTES;

    private static final Heightmap.Type[] HEIGHTMAPS = {
        Heightmap.Type.MOTION_BLOCKING, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
        Heightmap.Type.OCEAN_FLOOR, Heightmap.Type.WORLD_SURFACE
    };
    private static final Set<Heightmap.Type> HEIGHTMAP_TYPES = EnumSet.copyOf(List.of(HEIGHTMAPS));

    private final FabricWorldAccess worldAccess;
    private final ServerWorld world;
    private final SideEffects.Settings effects;
    private final FabricChunkAccessHelper chunkHelper;
    private final LandProtectionGuard protectionGuard;

    private final short[] sectionIndexScratch = new short[4096];
    private final byte[] partialColMaxLyScratch = new byte[256];
    private BlockState[] localPaletteScratch = new BlockState[64];

    private boolean heightmapsDropped = false;
    private boolean skyDropped = false;

    // Fast section undo/redo finishes a chunk column once (heightmaps, sky surface, light, mob paths), not per section:
    // the column's sections arrive one queued write each, and a full heightmap rebuild per section cost more than the
    // section swap itself. Server thread only; finishSectionColumn() runs before any other write and at each drain end.
    private WorldChunk pendingColumnChunk;
    private final LightChecks pendingColumnLight = new LightChecks();
    private boolean pendingColumnHeightmaps, pendingColumnSky;
    private final IntArrayList pendingColumnClearSys = new IntArrayList(8);
    private final IntArrayList pendingMixedAir = new IntArrayList();
    private final int[] pendingColumnBounds = emptyBounds();

    FabricBulkPlacementHelper(FabricWorldAccess worldAccess, ServerWorld world,
                              SideEffects.Settings effects, FabricChunkAccessHelper chunkHelper,
                              LandProtectionGuard protectionGuard) {
        this.worldAccess = worldAccess;
        this.world = world;
        this.effects = effects;
        this.chunkHelper = chunkHelper;
        this.protectionGuard = protectionGuard != null ? protectionGuard : LandProtectionGuard.ALLOW_ALL;
    }

    int writeBulkNow(long[] positions, int[] ids, Block[] palette, int from, int to, BulkBlockWriter.ChangeSink changes,
                     BlockEntityActor actor) {
        return writeBulkNow(positions, ids, palette, from, to, changes, actor, null);
    }

    int writeBulkNow(long[] positions, int[] ids, Block[] palette, int from, int to, BulkBlockWriter.ChangeSink changes,
                     BlockEntityActor actor, FabricMixedSectionBuilder.PreparedBatch prepared) {
        finishSectionColumn();
        int bottom = world.getBottomY(), top = world.getTopY();
        SideEffects.State lighting = effects.get(SideEffects.Effect.LIGHTING);
        var light = world.getChunkManager().getLightingProvider();
        BlockState[] states = new BlockState[palette.length];
        boolean[] carriesData = new boolean[palette.length];
        boolean[] poi = new boolean[palette.length];
        boolean[][] counts = new boolean[palette.length][];
        BlockPos.Mutable bp = new BlockPos.Mutable();
        long chunkKey = Long.MIN_VALUE;
        WorldChunk chunk = null;
        boolean chunkChanged = false;
        Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];
        int minHmY = Integer.MIN_VALUE;
        LightChecks lightChecks = new LightChecks();
        IntArrayList deferredClearSys = VanillaBulkRelighter.isEligible(world, lighting) ? new IntArrayList(8) : null;
        long[] cells = new long[64];
        int handled = 0, wrote = 0;
        int[] bounds = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};

        for (int i = from; i < to; i++) {
            long p0 = positions[i];
            long sectionKey = p0 & PackedPos.SECTION_MASK;
            int runEnd = i + 1;
            while (runEnd < to && (positions[runEnd] & PackedPos.SECTION_MASK) == sectionKey) {
                runEnd++;
            }
            int runLen = runEnd - i;
            int x0 = PackedPos.unpackX(p0), y0 = PackedPos.unpackY(p0), z0 = PackedPos.unpackZ(p0);
            int bx = x0 & ~15, by = y0 & ~15, bz = z0 & ~15;
            if (by + 15 < bottom || by >= top) {
                handled += runLen;
                i = runEnd - 1;
                continue;
            }
            long ck = ChunkPos.toLong(bx >> 4, bz >> 4);
            if (ck != chunkKey) {
                if (chunk != null) {
                    if (chunkChanged) chunkHelper.recordChunkWritten(chunk, chunkKey);
                    rebuildHeightmaps(chunk);
                    resolveDeferredClearSections(chunk, ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey),
                        deferredClearSys, light, lightChecks, lighting, bp, false);
                    checkLight(light, chunkKey, lightChecks);
                }
                chunk = world.getChunk(bx >> 4, bz >> 4);
                chunkKey = ck;
                chunkChanged = false;
                for (int h = 0; h < HEIGHTMAPS.length; h++) heightmaps[h] = chunk.getHeightmap(HEIGHTMAPS[h]);
                minHmY = minHeightmapY(heightmaps);
            }
            int si = chunk.getSectionIndex(Math.max(bottom, by));
            ChunkSection section = chunk.getSection(si);
            boolean sectionProtected = protectionGuard.isActive()
                && protectionGuard.mayProtectBox(bx, by, bz, bx + 15, by + 15, bz + 15);
            if (!sectionProtected) {
                FabricMixedSectionBuilder.PreparedSection prep = prepared != null ? prepared.at(i) : null;
                if (prep != null) {
                    int changed = applyPreparedMixedSection(chunk, si, prep, lightChecks, lighting, changes);
                    if (changed >= 0) {
                        if (changed > 0) {
                            chunkChanged = true;
                            expandBounds(bounds, bx, by, bz, bx + 15, by + 15, bz + 15);
                        }
                        wrote += prep.runLen;
                        handled += prep.runLen;
                        i += prep.runLen - 1;
                        continue;
                    }
                } else if (runLen >= 4096) {
                    int firstId = ids[i];
                    Block firstBlock = firstId >= 0 && firstId < palette.length ? palette[firstId] : null;
                    if (firstBlock != null) {
                        BlockState firstSt = resolveBlockMeta(firstId, firstBlock, x0, y0, z0,
                            states, carriesData, poi, counts);
                        if (!carriesData[firstId] && !firstSt.hasBlockEntity() && fillsSection(positions, ids, i, cells)) {
                            int changed = fillWholeSection(chunk, si, bp, firstSt, firstBlock, bx, by, bz,
                                heightmaps, lightChecks, lighting, changes, true, true, deferredClearSys);
                            if (changed >= 0) {
                                if (changed > 0) {
                                    chunkChanged = true;
                                    expandBounds(bounds, bx, by, bz, bx + 15, by + 15, bz + 15);
                                }
                                wrote += 4096;
                                handled += 4096;
                                i += 4095;
                                continue;
                            }
                        }
                    }
                }
            }
            long packedCounts = writeSectionRun(chunk, section, si, light, heightmaps, minHmY, lightChecks, lighting,
                positions, ids, palette, states, carriesData, poi, counts, i, runEnd, bx, by, bz, bottom, top,
                sectionProtected, changes, actor, bp, bounds);
            int runChanged = (int) (packedCounts >>> 32);
            int runWrote = (int) packedCounts;
            handled += runLen;
            wrote += runWrote;
            if (runChanged > 0) chunkChanged = true;
            i = runEnd - 1;
        }
        if (chunk != null) {
            if (chunkChanged) chunkHelper.recordChunkWritten(chunk, chunkKey);
            rebuildHeightmaps(chunk);
            resolveDeferredClearSections(chunk, ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey),
                deferredClearSys, light, lightChecks, lighting, bp, false);
            checkLight(light, chunkKey, lightChecks);
        }
        worldAccess.addPlaced(wrote);
        if (bounds[0] <= bounds[3] && effects.on(SideEffects.Effect.ENTITY_AI)) {
            repathMobs(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
        }
        return handled;
    }

    int replaceBoxNow(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                      String fromBlockId, Block toBlock, BulkBlockWriter.ChangeSink changes, BlockEntityActor actor) {
        int loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);
        long volLong = (long) (hiX - loX + 1) * (hiY - loY + 1) * (hiZ - loZ + 1);
        if (volLong <= 0) return 0;
        int volume = (int) Math.min(Integer.MAX_VALUE, volLong);

        net.minecraft.util.Identifier fromId = net.minecraft.util.Identifier.tryParse(fromBlockId);
        if (fromId == null) return -1;
        net.minecraft.block.Block mcFromBlock = Registries.BLOCK.get(fromId);
        if (mcFromBlock == Blocks.AIR && !fromBlockId.equals("minecraft:air")) return -1;

        BlockState cachedTo = FabricWorldAccess.STATE_OF_BLOCK.get(toBlock);
        BlockState toSt = cachedTo != null ? cachedTo : FabricWorldAccess.stateOf(toBlock, new BlockPos3i(loX, loY, loZ));
        if (cachedTo == null) FabricWorldAccess.cacheBlockState(toBlock, toSt);
        if (toSt.hasBlockEntity()) return -1;

        finishSectionColumn();
        int bottom = world.getBottomY(), top = world.getTopY();
        int yLo = Math.max(bottom, loY), yHi = Math.min(top - 1, hiY);
        if (yLo > yHi) return volume;

        SideEffects.State lighting = effects.get(SideEffects.Effect.LIGHTING);
        var light = world.getChunkManager().getLightingProvider();
        boolean poiTarget = PointOfInterestTypes.isPointOfInterest(toSt);
        BlockState fromDefault = mcFromBlock.getDefaultState();
        boolean fromDefaultNoBe = !fromDefault.hasBlockEntity();
        boolean fromDefaultNoPoi = !PointOfInterestTypes.isPointOfInterest(fromDefault);
        Block fromDefaultBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(fromDefault, FabricWorldAccess::blockOf);
        boolean[] counts = new boolean[HEIGHTMAPS.length];
        for (int h = 0; h < HEIGHTMAPS.length; h++) counts[h] = HEIGHTMAPS[h].getBlockPredicate().test(toSt);
        boolean allCounts = allHeightmapsCount(counts);
        boolean guardActive = protectionGuard.isActive();

        BlockPos.Mutable bp = new BlockPos.Mutable();
        Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];
        LightChecks lightChecks = new LightChecks();
        IntArrayList deferredClearSys = VanillaBulkRelighter.isEligible(world, lighting) ? new IntArrayList(8) : null;
        int[] bounds = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        long placedTotal = 0L;

        for (int cx = loX >> 4; cx <= hiX >> 4; cx++) {
            int cxLo = Math.max(loX, cx << 4), cxHi = Math.min(hiX, (cx << 4) + 15);
            for (int cz = loZ >> 4; cz <= hiZ >> 4; cz++) {
                int czLo = Math.max(loZ, cz << 4), czHi = Math.min(hiZ, (cz << 4) + 15);
                WorldChunk chunk = world.getChunk(cx, cz);
                long ck = ChunkPos.toLong(cx, cz);
                boolean chunkChanged = false;
                for (int h = 0; h < HEIGHTMAPS.length; h++) heightmaps[h] = chunk.getHeightmap(HEIGHTMAPS[h]);
                int minHmY = minHeightmapY(heightmaps);

                for (int sy = yLo >> 4; sy <= yHi >> 4; sy++) {
                    int syBase = sy << 4;
                    int syLo = Math.max(yLo, syBase), syHi = Math.min(yHi, syBase + 15);
                    int si = chunk.getSectionIndex(syLo);
                    ChunkSection section = chunk.getSection(si);
                    if (!section.hasAny(s -> s.getBlock() == mcFromBlock)) continue;

                    boolean sectionProtected = guardActive
                        && protectionGuard.mayProtectBox(cxLo, syLo, czLo, cxHi, syHi, czHi);
                    boolean fullSection = (cxHi - cxLo == 15) && (syHi - syLo == 15) && (czHi - czLo == 15);
                    if (!sectionProtected && fullSection && !poiTarget
                            && !section.hasAny(s -> s.getBlock() != mcFromBlock || s.hasBlockEntity() || PointOfInterestTypes.isPointOfInterest(s))) {
                        int changed = fillWholeSection(chunk, si, bp, toSt, toBlock, cxLo, syBase, czLo,
                            heightmaps, lightChecks, lighting, changes, false, false, deferredClearSys);
                        if (changed > 0) {
                            chunkChanged = true;
                            placedTotal += changed;
                            expandBounds(bounds, cxLo, syBase, czLo, cxHi, syBase + 15, czHi);
                        }
                        continue;
                    }

                    boolean wasEmpty = section.isEmpty();
                    boolean anyLightDirty = false;
                    ChunkUpdatePacer.SectionDelta sectionUpdates = null;
                    BlockState lastLightOld = null, lastOld = null;
                    boolean lastLightDirty = false, lastSkipBlock = false;
                    boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !useStarlightRelight(lighting)
                        && toSt.getLuminance() == 0 && sectionAndNeighborsBlockLightZero(light, cx, syBase >> 4, cz);
                    Block lastOldBlock = null;
                    int changedHere = 0;
                    it.unimi.dsi.fastutil.longs.LongArrayList deferredBe = null;

                    boolean canSwapUnsafe = !sectionProtected && !poiTarget && fromDefaultNoBe && fromDefaultNoPoi
                        && fromDefault != toSt && section.getBlockStateContainer() instanceof PalettedContainer<?>;
                    if (canSwapUnsafe) {
                        PalettedContainer<BlockState> pc = section.getBlockStateContainer();
                        boolean defaultNeedsLight = lighting != SideEffects.State.OFF
                            && ChunkLightProvider.needsLightUpdate(chunk, bp.set(cxLo, syLo, czLo), fromDefault, toSt);
                        boolean defaultSkipBlock = sectionNoBlockLight && fromDefault.getLuminance() == 0;
                        boolean skipHm = !heightmapsDropped && allCounts && syHi < minHmY - 1;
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
                                    boolean trackHm = !skipHm && !heightmapsDropped && !(allCounts && y < minHmY - 1);
                                    for (int z = czLo; z <= czHi; z++) {
                                        int lz = z & 15;
                                        int yzOff = yOff | (lz << 4);
                                        for (int x = cxLo; x <= cxHi; x++) {
                                            int lx = x & 15;
                                            if (storage != null) {
                                                int idx = yzOff | lx;
                                                if (storage.get(idx) == fromPalId) {
                                                    storage.set(idx, toPalId);
                                                    if (trackHm) trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
                                                    if (defaultNeedsLight) {
                                                        anyLightDirty = true;
                                                        queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, defaultSkipBlock);
                                                    }
                                                    if (sectionUpdates == null) sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
                                                    markLocalUpdate(sectionUpdates, lx, ly, lz);
                                                    if (changes != null) changes.changed(PackedPos.pack(x, y, z), fromDefaultBlock, toBlock);
                                                    swapCount++;
                                                    changedHere++;
                                                }
                                            } else if (pc.get(lx, ly, lz) == fromDefault) {
                                                pc.swapUnsafe(lx, ly, lz, toSt);
                                                if (trackHm) trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
                                                if (defaultNeedsLight) {
                                                    anyLightDirty = true;
                                                    queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, defaultSkipBlock);
                                                }
                                                if (sectionUpdates == null) sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
                                                markLocalUpdate(sectionUpdates, lx, ly, lz);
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
                                boolean trackHm = !skipHm && !heightmapsDropped && !(allCounts && y < minHmY - 1);
                                for (int z = czLo; z <= czHi; z++) {
                                    int lz = z & 15;
                                    for (int x = cxLo; x <= cxHi; x++) {
                                        int lx = x & 15;
                                        BlockState old = pc.get(lx, ly, lz);
                                        if (old == fromDefault) {
                                            pc.swapUnsafe(lx, ly, lz, toSt);
                                            if (trackHm) trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
                                            if (defaultNeedsLight) {
                                                anyLightDirty = true;
                                                queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, defaultSkipBlock);
                                            }
                                            if (sectionUpdates == null) sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
                                            markLocalUpdate(sectionUpdates, lx, ly, lz);
                                            if (changes != null) changes.changed(PackedPos.pack(x, y, z), fromDefaultBlock, toBlock);
                                            swapCount++;
                                            changedHere++;
                                        } else if (old.getBlock() == mcFromBlock && old != toSt) {
                                            if (old.hasBlockEntity()) {
                                                if (deferredBe == null) deferredBe = new it.unimi.dsi.fastutil.longs.LongArrayList(8);
                                                deferredBe.add(PackedPos.pack(x, y, z));
                                                continue;
                                            }
                                            pc.swapUnsafe(lx, ly, lz, toSt);
                                            if (trackHm) trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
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
                                                    queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, lastSkipBlock);
                                                }
                                            }
                                            if (sectionUpdates == null) sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
                                            markLocalUpdate(sectionUpdates, lx, ly, lz);
                                            if (PointOfInterestTypes.isPointOfInterest(old)) {
                                                world.onBlockChanged(bp.set(x, y, z).toImmutable(), old, toSt);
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
                                        if (sectionProtected && !protectionGuard.canModifyAndCount(x, y, z)) continue;
                                        int lx = x & 15;
                                        BlockState old = section.getBlockState(lx, ly, lz);
                                        if (old.getBlock() != mcFromBlock || old == toSt) continue;
                                        if (old.hasBlockEntity()) {
                                            if (deferredBe == null) deferredBe = new it.unimi.dsi.fastutil.longs.LongArrayList(8);
                                            deferredBe.add(PackedPos.pack(x, y, z));
                                            continue;
                                        }
                                        section.setBlockState(lx, ly, lz, toSt, false);
                                        if (!heightmapsDropped && !(allCounts && y < minHmY - 1)) {
                                            trackCellHeightmaps(heightmaps, counts, lx, y, lz, toSt);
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
                                                queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, lastSkipBlock);
                                            }
                                        }
                                        if (sectionUpdates == null) sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
                                        markLocalUpdate(sectionUpdates, lx, ly, lz);
                                        if (poiTarget || PointOfInterestTypes.isPointOfInterest(old)) {
                                            world.onBlockChanged(bp.set(x, y, z).toImmutable(), old, toSt);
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
                        expandBounds(bounds, cxLo, syLo, czLo, cxHi, syHi, czHi);
                        if (anyLightDirty && chunk.getChunkSkyLight() != null) skyDropped = true;
                        if (wasEmpty != section.isEmpty()) {
                            sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(cxLo, syBase, czLo), section.isEmpty());
                        }
                    }
                    if (deferredBe != null) {
                        for (int i = 0; i < deferredBe.size(); i++) {
                            long pk = deferredBe.getLong(i);
                            writeOneVanilla(pk, PackedPos.unpackX(pk), PackedPos.unpackY(pk), PackedPos.unpackZ(pk), toBlock, changes, actor);
                        }
                    }
                }
                if (chunkChanged) chunkHelper.recordChunkWritten(chunk, ck);
                rebuildHeightmaps(chunk);
                resolveDeferredClearSections(chunk, cx, cz, deferredClearSys, light, lightChecks, lighting, bp, false);
                checkLight(light, ck, lightChecks);
            }
        }
        worldAccess.addPlaced(placedTotal);
        if (bounds[0] <= bounds[3] && effects.on(SideEffects.Effect.ENTITY_AI)) {
            repathMobs(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
        }
        return volume;
    }

    int fillBoxNow(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block,
                   BulkBlockWriter.ChangeSink changes, BlockEntityActor actor) {
        int loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);
        int volume = (int) Math.min(Integer.MAX_VALUE,
            (long) (hiX - loX + 1) * (hiY - loY + 1) * (hiZ - loZ + 1));
        if (volume <= 0 || block == null) return 0;
        finishSectionColumn();

        int bottom = world.getBottomY(), top = world.getTopY();
        int y0 = Math.max(bottom, loY), y1 = Math.min(top - 1, hiY);
        if (y0 > y1) return volume;

        boolean carriesData = FabricBlockStates.hasBlockEntityData(block);
        BlockState cached = FabricWorldAccess.STATE_OF_BLOCK.get(block);
        BlockState st = cached != null ? cached : FabricWorldAccess.stateOf(block, new BlockPos3i(loX, y0, loZ));
        if (cached == null && !carriesData) {
            FabricWorldAccess.cacheBlockState(block, st);
        }
        if (carriesData || st.hasBlockEntity()) {
            boolean guardActive = protectionGuard.isActive();
            for (int x = loX; x <= hiX; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = loZ; z <= hiZ; z++) {
                        if (guardActive && !protectionGuard.canModifyAndCount(x, y, z)) continue;
                        writeOneVanilla(PackedPos.pack(x, y, z), x, y, z, block, changes, actor);
                    }
                }
            }
            return volume;
        }

        SideEffects.State lighting = effects.get(SideEffects.Effect.LIGHTING);
        var light = world.getChunkManager().getLightingProvider();
        boolean poiTarget = PointOfInterestTypes.isPointOfInterest(st);
        boolean[] counts = new boolean[HEIGHTMAPS.length];
        for (int h = 0; h < HEIGHTMAPS.length; h++) counts[h] = HEIGHTMAPS[h].getBlockPredicate().test(st);
        Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];
        int minHmY = Integer.MIN_VALUE;
        LightChecks lightChecks = new LightChecks();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        long placedCount = 0L;
        int[] bounds = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};

        int minCx = loX >> 4, maxCx = hiX >> 4;
        int minCz = loZ >> 4, maxCz = hiZ >> 4;
        int minSy = y0 >> 4, maxSy = y1 >> 4;
        IntArrayList deferredClearSys = VanillaBulkRelighter.isEligible(world, lighting)
            ? new IntArrayList(maxSy - minSy + 1) : null;

        for (int cx = minCx; cx <= maxCx; cx++) {
            int cxLo = Math.max(loX, cx << 4), cxHi = Math.min(hiX, (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int czLo = Math.max(loZ, cz << 4), czHi = Math.min(hiZ, (cz << 4) + 15);
                boolean fullXZ = (cxHi - cxLo == 15) && (czHi - czLo == 15);
                long ck = ChunkPos.toLong(cx, cz);
                WorldChunk chunk = world.getChunk(cx, cz);
                boolean chunkChanged = false;
                boolean fullColFilled = false;
                int fullColMinY = Integer.MAX_VALUE;
                int fullColMaxY = Integer.MIN_VALUE;
                int runStartSi = -1;
                int runEndSi = -2;
                for (int h = 0; h < HEIGHTMAPS.length; h++) heightmaps[h] = chunk.getHeightmap(HEIGHTMAPS[h]);

                for (int sy = minSy; sy <= maxSy; sy++) {
                    int syLo = Math.max(y0, sy << 4), syHi = Math.min(y1, (sy << 4) + 15);
                    boolean fullY = (syHi - syLo == 15);
                    int si = chunk.getSectionIndex(syLo);
                    if (fullXZ && fullY) {
                        boolean sectionProtected = protectionGuard.isActive()
                            && protectionGuard.mayProtectBox(cx << 4, sy << 4, cz << 4,
                                (cx << 4) + 15, (sy << 4) + 15, (cz << 4) + 15);
                        if (!sectionProtected) {
                            int changed = fillWholeSection(chunk, si, bp, st, block, cx << 4, sy << 4, cz << 4,
                                heightmaps, lightChecks, lighting, changes, false, false, deferredClearSys);
                            if (changed >= 0) {
                                if (changed > 0) {
                                    chunkChanged = true;
                                    if (runStartSi < 0) {
                                        runStartSi = si;
                                        runEndSi = si;
                                    } else if (si == runEndSi + 1) {
                                        runEndSi = si;
                                    } else {
                                        FabricChunkUpdatePacer.markSectionRangeFull(world, cx, cz, runStartSi, runEndSi);
                                        runStartSi = si;
                                        runEndSi = si;
                                    }
                                    int bx = cx << 4, by = sy << 4, bz = cz << 4;
                                    expandBounds(bounds, bx, by, bz, bx + 15, by + 15, bz + 15);
                                    fullColFilled = true;
                                    if (by < fullColMinY) fullColMinY = by;
                                    if (by + 15 > fullColMaxY) fullColMaxY = by + 15;
                                }
                                placedCount += 4096;
                                continue;
                            }
                        }
                    }
                    ChunkSection section = chunk.getSection(si);
                    long partialResult = fillPartialSectionBox(chunk, section, si, light, heightmaps,
                        lightChecks, lighting, block, st, poiTarget, counts, cx, sy, cz, cxLo, cxHi, syLo, syHi,
                        czLo, czHi, changes, actor, bp, bounds);
                    int changedHere = (int) (partialResult >>> 32);
                    int placedHere = (int) partialResult;
                    placedCount += placedHere;
                    if (changedHere > 0) chunkChanged = true;
                }
                if (runStartSi >= 0) {
                    FabricChunkUpdatePacer.markSectionRangeFull(world, cx, cz, runStartSi, runEndSi);
                }
                if (fullColFilled) {
                    updateColumnHeightmapsAndSky(chunk, heightmaps, st, fullColMinY, fullColMaxY, bp);
                }
                if (chunkChanged) chunkHelper.recordChunkWritten(chunk, ck);
                rebuildHeightmaps(chunk);
                resolveDeferredClearSections(chunk, cx, cz, deferredClearSys, light, lightChecks, lighting, bp, false);
                checkLight(light, ck, lightChecks);
            }
        }
        worldAccess.addPlaced(placedCount);
        if (bounds[0] <= bounds[3] && effects.on(SideEffects.Effect.ENTITY_AI)) {
            repathMobs(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
        }
        return volume;
    }

    /**
     * A section's empty/non-empty status for the light engine. Vanilla sends it and the light check in the same light
     * cycle (both PRE_UPDATE tasks). The batched checks below arrive a cycle later (POST_UPDATE), and a section marked
     * empty in between lost its light data before the removal of its light source ran: the source's light stayed in
     * the neighbouring sections (ghost block light around a glowstone a fast undo removed, 898 cells, saved with the
     * chunk). So "became empty" waits for its checks and goes just before them; "became non-empty" stays immediate.
     */
    private boolean useStarlightRelight(SideEffects.State lighting) {
        return lighting != SideEffects.State.OFF && StarlightChunkRelighter.isAvailable(world);
    }

    private void sectionStatus(LightingProvider light, SideEffects.State lighting, LightChecks checks,
                               WorldChunk chunk, int sectionIndex, BlockPos pos, boolean empty) {
        if (useStarlightRelight(lighting)) {
            return;
        }
        if (empty && light instanceof ServerLightingProvider) {
            if (lighting == SideEffects.State.ON) {
                checks.emptied(chunk, sectionIndex, ChunkSectionPos.toLong(pos));
                return;
            }
            if (lighting == SideEffects.State.DELAYED) {
                DeferredLighting.addEmptied(world, chunk, sectionIndex, ChunkSectionPos.toLong(pos));
                return;
            }
        }
        light.setSectionStatus(pos, empty);
    }

    private void checkLight(LightingProvider light, long chunkKey, LightChecks checks) {
        if (checks.relitMaxX >= 0) {
            StarlightChunkRelighter.markChunkDirty(world, ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey),
                checks.relitMinX, checks.relitMinZ, checks.relitMaxX, checks.relitMaxZ);
            checks.clearRelit();
        }
        // Many cells covered: the chunk's shadow is zeroed in one pass, which leaves these cells nothing to check.
        final long[] roofPositions = checks.roofSize >= ROOF_CHUNK_CELLS && VanillaBulkRelighter.isEligible(world, SideEffects.State.ON)
            ? Arrays.copyOf(checks.roofPositions, checks.roofSize) : LightChecks.EMPTY;
        if (roofPositions.length > 0) {
            VanillaBulkRelighter.markRoofChunk(world, ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey));
        } else {
            for (int k = 0; k < checks.roofSize; k++) checks.addSkyOnly(checks.roofPositions[k]);
        }
        checks.roofSize = 0;
        // Many cells reopened: the chunk's columns are lit in one pass, and only cells still under a roof are checked.
        final long[] openPositions = checks.openSize >= OPEN_CHUNK_CELLS && VanillaBulkRelighter.isEligible(world, SideEffects.State.ON)
            ? Arrays.copyOf(checks.openPositions, checks.openSize) : LightChecks.EMPTY;
        if (openPositions.length > 0) {
            VanillaBulkRelighter.markOpenChunk(world, ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey));
        } else {
            for (int k = 0; k < checks.openSize; k++) checks.addSkyOnly(checks.openPositions[k]);
        }
        checks.openSize = 0;
        if (checks.boxSize == 0 && checks.skySize == 0 && checks.blockSize == 0 && checks.emptiedCount == 0
                && roofPositions.length == 0 && openPositions.length == 0) return;
        final long[] skyBoxes = checks.skyBoxes;
        final int boxSize = checks.boxSize;
        checks.skyBoxes = LightChecks.EMPTY;
        checks.boxSize = 0;
        final boolean roofOnly = !checks.notRoof;
        checks.notRoof = false;
        final boolean sharedSkyBlock = checks.sharedSkyBlock && checks.blockSize == 0;
        final long[] skyPositions = checks.skySize == 0 ? LightChecks.EMPTY : Arrays.copyOf(checks.skyPositions, checks.skySize);
        final long[] blockPositions = sharedSkyBlock ? skyPositions
            : (checks.blockSize == 0 ? LightChecks.EMPTY : Arrays.copyOf(checks.blockPositions, checks.blockSize));
        final WorldChunk[] emptiedChunks = Arrays.copyOf(checks.emptiedChunks, checks.emptiedCount);
        final int[] emptiedIndex = Arrays.copyOf(checks.emptiedIndex, checks.emptiedCount);
        final long[] emptiedKey = Arrays.copyOf(checks.emptiedKey, checks.emptiedCount);
        checks.skySize = 0;
        checks.blockSize = 0;
        checks.sharedSkyBlock = true;
        checks.emptiedCount = 0;
        if (!(light instanceof ServerLightingProvider server)) {
            BlockPos.Mutable m = new BlockPos.Mutable();
            checkCombinedLight(light, m, skyBoxes, boxSize, skyPositions, blockPositions);
            return;
        }
        // only if still empty when sent (a later write in the batch may have filled the section again)
        final Runnable sendEmptied = () -> {
            for (int k = 0; k < emptiedChunks.length; k++) {
                if (emptiedChunks[k].getSection(emptiedIndex[k]).isEmpty()) {
                    server.setSectionStatus(ChunkSectionPos.from(emptiedKey[k]), true);
                }
            }
        };
        if (boxSize == 0 && skyPositions.length == 0 && blockPositions.length == 0 && roofPositions.length == 0
                && openPositions.length == 0) {
            sendEmptied.run();
            return;
        }
        if (!enqueueWorks) {
            // a light engine of its own (Moonrise) schedules its work itself: the status and the checks go straight in
            BlockPos.Mutable m = new BlockPos.Mutable();
            sendEmptied.run();
            if (boxSize == 0 && Arrays.equals(skyPositions, blockPositions)) {
                for (long p : skyPositions) server.checkBlock(m.set(p));
            } else {
                var blockLight = server.get(LightType.BLOCK);
                var skyLight = server.get(LightType.SKY);
                if (boxSize > 0) checkSkyBoxes(skyBoxes, boxSize, m, skyLight::checkBlock);
                for (long p : skyPositions) skyLight.checkBlock(m.set(p));
                for (long p : blockPositions) blockLight.checkBlock(m.set(p));
            }
            return;
        }
        if (VanillaBulkRelighter.isEligible(world, SideEffects.State.ON)) {
            // Checked in the relighter's pass, after the shadow under a new roof is pre-zeroed.
            VanillaBulkRelighter.deferChecks(world, chunkKey, roofOnly, (srv, lightThread, skyKeep, roofKeep, openKeep) -> {
                BlockPos.Mutable m = new BlockPos.Mutable();
                sendEmptied.run();
                if (!lightThread) {
                    checkCombinedLight(srv, m, skyBoxes, boxSize, skyPositions, blockPositions);
                    for (long p : roofPositions) srv.checkBlock(m.set(p));
                    for (long p : openPositions) srv.checkBlock(m.set(p));
                    return;
                }
                var skyLight = srv.get(LightType.SKY);
                var blockLight = srv.get(LightType.BLOCK);
                java.util.function.Consumer<BlockPos> skyCheck = skyKeep == null ? skyLight::checkBlock
                    : p -> { if (skyKeep.keep(p.getX(), p.getY(), p.getZ())) skyLight.checkBlock(p); };
                if (boxSize > 0) checkSkyBoxes(skyBoxes, boxSize, m, skyCheck);
                for (long p : skyPositions) skyCheck.accept(m.set(p));
                for (long p : roofPositions) {
                    m.set(p);
                    if (roofKeep == null || roofKeep.keep(m.getX(), m.getY(), m.getZ())) skyLight.checkBlock(m);
                }
                for (long p : openPositions) {
                    m.set(p);
                    if (openKeep == null || openKeep.keep(m.getX(), m.getY(), m.getZ())) skyLight.checkBlock(m);
                }
                for (long p : blockPositions) blockLight.checkBlock(m.set(p));
            });
            return;
        }
        final Thread caller = Thread.currentThread();
        CompletableFuture<?> cycle;
        try {
            cycle = server.enqueue(ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey));
        } catch (UnsupportedOperationException noQueue) {
            // Moonrise's light engine has no task queue (it threw, and the server crashed): straight in from now on
            enqueueWorks = false;
            BlockPos.Mutable m = new BlockPos.Mutable();
            sendEmptied.run();
            checkCombinedLight(server, m, skyBoxes, boxSize, skyPositions, blockPositions);
            return;
        }
        cycle.thenRun(() -> {
            BlockPos.Mutable m = new BlockPos.Mutable();
            // a PRE_UPDATE task of the next light cycle, whose light updates then take the checks queued below
            sendEmptied.run();
            if (Thread.currentThread() == caller) {
                checkCombinedLight(server, m, skyBoxes, boxSize, skyPositions, blockPositions);
                return;
            }
            var blockLight = server.get(LightType.BLOCK);
            var skyLight = server.get(LightType.SKY);
            if (boxSize > 0) checkSkyBoxes(skyBoxes, boxSize, m, skyLight::checkBlock);
            for (long p : skyPositions) {
                skyLight.checkBlock(m.set(p));
            }
            for (long p : blockPositions) {
                blockLight.checkBlock(m.set(p));
            }
        });
    }

    /** Whether the light engine takes tasks for its next cycle (the game's does; Moonrise's throws). */
    private static volatile boolean enqueueWorks = true;

    private static void checkCombinedLight(LightingProvider light, BlockPos.Mutable pos, long[] boxes, int size,
                                           long[] skyPositions, long[] blockPositions) {
        if (size > 0) checkSkyBoxes(boxes, size, pos, light::checkBlock);
        for (long p : skyPositions) light.checkBlock(pos.set(p));
        if (blockPositions.length > 0 && !Arrays.equals(skyPositions, blockPositions)) {
            for (long p : blockPositions) light.checkBlock(pos.set(p));
        }
    }

    // The light worker expands uniform cuboids without retaining a long per cell in its queue.
    private static void checkSkyBoxes(long[] boxes, int size, BlockPos.Mutable m,
                                      java.util.function.Consumer<BlockPos> check) {
        for (int i = 0; i < size; i += 2) {
            long lo = boxes[i], hi = boxes[i + 1];
            for (int y = BlockPos.unpackLongY(lo); y <= BlockPos.unpackLongY(hi); y++) {
                for (int z = BlockPos.unpackLongZ(lo); z <= BlockPos.unpackLongZ(hi); z++) {
                    for (int x = BlockPos.unpackLongX(lo); x <= BlockPos.unpackLongX(hi); x++) {
                        check.accept(m.set(x, y, z));
                    }
                }
            }
        }
    }

    /** Covered cells from which a chunk's shadow is zeroed whole: below it, that pass costs more than their checks. */
    private static final int ROOF_CHUNK_CELLS = 1024;

    /** Reopened cells from which a chunk's columns are lit whole, by the same measure. */
    private static final int OPEN_CHUNK_CELLS = 1024;

    private static final class LightChecks {
        static final long[] EMPTY = new long[0];
        long[] skyBoxes = EMPTY;
        int boxSize;

        // Six disjoint faces for a non-roof uniform box (e.g. removing an opaque box to air).
        void addNonRoofSkyShell(int x0, int y0, int z0, int x1, int y1, int z1) {
            notRoof = true;
            addSkyShell(x0, y0, z0, x1, y1, z1);
        }

        // Six disjoint faces for an opaque box replacing uniformly lit air. The caps cover every column.
        void addSkyShell(int x0, int y0, int z0, int x1, int y1, int z1) {
            addRoofBox(BlockPos.asLong(x0, y0, z0), BlockPos.asLong(x1, y0, z1));
            addRoofBox(BlockPos.asLong(x0, y1, z0), BlockPos.asLong(x1, y1, z1));
            addRoofBox(BlockPos.asLong(x0, y0 + 1, z0), BlockPos.asLong(x1, y1 - 1, z0));
            addRoofBox(BlockPos.asLong(x0, y0 + 1, z1), BlockPos.asLong(x1, y1 - 1, z1));
            addRoofBox(BlockPos.asLong(x0, y0 + 1, z0 + 1), BlockPos.asLong(x0, y1 - 1, z1 - 1));
            addRoofBox(BlockPos.asLong(x1, y0 + 1, z0 + 1), BlockPos.asLong(x1, y1 - 1, z1 - 1));
        }

        /** Whether any check here comes from something other than an opaque roof placed into air. */
        boolean notRoof;

        void addSkyBox(long lo, long hi) {
            notRoof = true;
            addRoofBox(lo, hi);
        }

        /** A face of an opaque box placed into lit air, in a chunk marked with {@link VanillaBulkRelighter#markRoofChunk}. */
        void addRoofBox(long lo, long hi) {
            if (boxSize == skyBoxes.length) skyBoxes = Arrays.copyOf(skyBoxes, Math.max(8, boxSize * 2));
            skyBoxes[boxSize++] = lo;
            skyBoxes[boxSize++] = hi;
        }

        long[] skyPositions = EMPTY;
        int skySize;
        long[] blockPositions = EMPTY;
        int blockSize;
        boolean sharedSkyBlock = true;
        /** Columns (0-15 in the chunk) whose change needs a bulk relight; none while the maximums are negative. */
        int relitMinX = 16;
        int relitMinZ = 16;
        int relitMaxX = -1;
        int relitMaxZ = -1;
        /** Sections that became empty, sent with the checks (see sectionStatus). */
        WorldChunk[] emptiedChunks = new WorldChunk[8];
        int[] emptiedIndex = new int[8];
        long[] emptiedKey = new long[8];
        int emptiedCount;

        void clearRelit() {
            relitMinX = 16;
            relitMinZ = 16;
            relitMaxX = -1;
            relitMaxZ = -1;
        }

        void relight(int minX, int minZ, int maxX, int maxZ) {
            relitMinX = Math.min(relitMinX, minX);
            relitMinZ = Math.min(relitMinZ, minZ);
            relitMaxX = Math.max(relitMaxX, maxX);
            relitMaxZ = Math.max(relitMaxZ, maxZ);
        }

        void relightAll() {
            relight(0, 0, 15, 15);
        }

        /** Adds the columns of a section's changed cells. Reads only columns that would widen the area known so far. */
        void relightChanged(ChangedCell changed) {
            for (int x = 0; x < relitMinX; x++) if (anyInX(changed, x)) relitMinX = x;
            for (int x = 15; x > relitMaxX; x--) if (anyInX(changed, x)) relitMaxX = x;
            for (int z = 0; z < relitMinZ; z++) if (anyInZ(changed, z)) relitMinZ = z;
            for (int z = 15; z > relitMaxZ; z--) if (anyInZ(changed, z)) relitMaxZ = z;
        }

        private static boolean anyInX(ChangedCell changed, int x) {
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) if (changed.test(x, y, z)) return true;
            return false;
        }

        private static boolean anyInZ(ChangedCell changed, int z) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (changed.test(x, y, z)) return true;
            return false;
        }

        void add(long pos) {
            if (sharedSkyBlock) {
                notRoof = true;
                if (skySize == skyPositions.length) skyPositions = Arrays.copyOf(skyPositions, Math.max(256, skySize * 2));
                skyPositions[skySize++] = pos;
                return;
            }
            addSkyOnly(pos);
            addBlockOnly(pos);
        }

        private void splitShared() {
            if (!sharedSkyBlock) return;
            sharedSkyBlock = false;
            if (skySize > 0) {
                blockPositions = Arrays.copyOf(skyPositions, skySize);
                blockSize = skySize;
            }
        }

        void addSkyOnly(long pos) {
            splitShared();
            notRoof = true;
            if (skySize == skyPositions.length) skyPositions = Arrays.copyOf(skyPositions, Math.max(256, skySize * 2));
            skyPositions[skySize++] = pos;
        }

        /** Cells that got an opaque, unlit block: their sky light can only go to 0 (see {@code SkyShadowPrezero}). */
        long[] roofPositions = EMPTY;
        int roofSize;

        void addRoofCell(long pos, boolean skyOnly) {
            if (roofSize == roofPositions.length) roofPositions = Arrays.copyOf(roofPositions, Math.max(256, roofSize * 2));
            roofPositions[roofSize++] = pos;
            if (!skyOnly) addBlockOnly(pos);
        }

        /** Cells where an opaque, unlit block gave way to a clear, unlit one: lit from the sky or from beside. */
        long[] openPositions = EMPTY;
        int openSize;

        void addOpenCell(long pos, boolean skyOnly) {
            notRoof = true;
            if (openSize == openPositions.length) openPositions = Arrays.copyOf(openPositions, Math.max(256, openSize * 2));
            openPositions[openSize++] = pos;
            if (!skyOnly) addBlockOnly(pos);
        }

        void addBlockOnly(long pos) {
            splitShared();
            notRoof = true;
            if (blockSize == blockPositions.length) blockPositions = Arrays.copyOf(blockPositions, Math.max(256, blockSize * 2));
            blockPositions[blockSize++] = pos;
        }

        void emptied(WorldChunk chunk, int sectionIndex, long sectionKey) {
            notRoof = true;
            for (int k = 0; k < emptiedCount; k++) if (emptiedKey[k] == sectionKey) return;
            if (emptiedCount == emptiedKey.length) {
                emptiedChunks = Arrays.copyOf(emptiedChunks, emptiedCount * 2);
                emptiedIndex = Arrays.copyOf(emptiedIndex, emptiedCount * 2);
                emptiedKey = Arrays.copyOf(emptiedKey, emptiedCount * 2);
            }
            emptiedChunks[emptiedCount] = chunk;
            emptiedIndex[emptiedCount] = sectionIndex;
            emptiedKey[emptiedCount++] = sectionKey;
        }
    }

    /** Whether a section's cell (0-15 each way) gets another block. */
    @FunctionalInterface
    interface ChangedCell {
        boolean test(int x, int y, int z);
    }

    private static boolean fillsSection(long[] positions, int[] ids, int from, long[] cells) {
        long section = positions[from] & PackedPos.SECTION_MASK;
        int id = ids[from];
        Arrays.fill(cells, 0L);
        for (int k = from, end = from + 4096; k < end; k++) {
            long p = positions[k];
            if ((p & PackedPos.SECTION_MASK) != section || ids[k] != id) return false;
            int local = (int) ((p >>> 30) & 0xF00 | (p & 15) << 4 | (p >>> 12) & 15);
            long bit = 1L << local;
            if ((cells[local >>> 6] & bit) != 0) return false;
            cells[local >>> 6] |= bit;
        }
        return true;
    }

    private int fillWholeSection(WorldChunk chunk, int si, BlockPos.Mutable bp,
                                 BlockState st, Block block, int baseX, int baseY, int baseZ,
                                 Heightmap[] heightmaps, LightChecks lightChecks, SideEffects.State lighting,
                                 BulkBlockWriter.ChangeSink changes, boolean updateHeightmaps,
                                 boolean markClientUpdate, IntArrayList deferredClearSys) {
        ChunkSection old = chunk.getSection(si);
        boolean oldEmpty = old.isEmpty();
        if (oldEmpty && st.isAir()) return 0;
        if (!oldEmpty && old.hasAny(BlockState::hasBlockEntity)) return -1;

        var chunks = world.getChunkManager();
        boolean poiTarget = PointOfInterestTypes.isPointOfInterest(st);

        BlockState first = oldEmpty ? Blocks.AIR.getDefaultState() : old.getBlockState(0, 0, 0);
        if (oldEmpty || !old.hasAny(s -> s != first)) {
            if (first == st) return 0;
            boolean deferSectionStatus = false;
            if (lighting != SideEffects.State.OFF) {
                bp.set(baseX, baseY, baseZ);
                boolean anyLightDiff = ChunkLightProvider.needsLightUpdate(chunk, bp, first, st);
                if (useStarlightRelight(lighting)) {
                    if (anyLightDiff) lightChecks.relightAll();
                } else {
                    LightingProvider lp = chunks.getLightingProvider();
                    boolean internalLight = anyLightDiff && sectionHasInternalLight(lp, baseX, baseY, baseZ);
                    SectionLightPlan.LightKind targetKind = lightKindOf(chunk, bp, st);
                    deferSectionStatus = scheduleUniformLight(lp, chunk, bp, first, targetKind, anyLightDiff,
                        internalLight, deferredClearSys != null, lightChecks, lighting);
                    if (deferSectionStatus && targetKind == SectionLightPlan.LightKind.CLEAR_DARK) {
                        deferredClearSys.add(baseY >> 4);
                    }
                }
            }
            if (poiTarget || PointOfInterestTypes.isPointOfInterest(first)) {
                notifyPoiSectionUniform(baseX, baseY, baseZ, first, st, bp);
            }
            if (markClientUpdate) {
                markSectionForUpdate(si, baseX, baseZ);
            }
            if (changes != null) {
                Block oldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(first, FabricWorldAccess::blockOf);
                changes.sectionChanged(baseX >> 4, baseY >> 4, baseZ >> 4,
                    new Block[]{ oldBlock }, null, block, 4096);
            }
            finishFilledSection(chunk, si, old, st, heightmaps, lightChecks, lighting, bp, updateHeightmaps, deferSectionStatus);
            EditEvents.sectionReplaced(worldAccess.getWorldName(), baseX >> 4, baseY >> 4, baseZ >> 4, 4096);
            return 4096;
        }

        int[] changedCount = new int[1];
        int palSize = scanLiveSection(old, st, null, null, changedCount);
        int changed = changedCount[0];
        if (changed == 0) return 0;

        boolean poi = poiTarget || old.hasAny(PointOfInterestTypes::isPointOfInterest);
        if (changed >= SECTION_BULK_THRESHOLD) {
            SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.NONE;
            boolean skipBlock = false;
            boolean[] palLightDirty = null;
            boolean deferSectionStatus = false;
            if (lighting != SideEffects.State.OFF) {
                bp.set(baseX, baseY, baseZ);
                if (useStarlightRelight(lighting)) {
                    for (int k = 0; k < palSize; k++) {
                        if (ChunkLightProvider.needsLightUpdate(chunk, bp, localPaletteScratch[k], st)) {
                            lightChecks.relightChanged((x, y, z) -> old.getBlockState(x, y, z) != st);
                            break;
                        }
                    }
                } else {
                    palLightDirty = new boolean[palSize];
                    boolean anyLightDirty = false;
                    for (int k = 0; k < palSize; k++) {
                        boolean dirty = ChunkLightProvider.needsLightUpdate(chunk, bp, localPaletteScratch[k], st);
                        palLightDirty[k] = dirty;
                        if (dirty) anyLightDirty = true;
                    }
                    LightingProvider lp = chunks.getLightingProvider();
                    boolean internalLight = anyLightDirty && sectionHasInternalLight(lp, baseX, baseY, baseZ);
                    SectionLightPlan.LightKind targetKind = lightKindOf(chunk, bp, st);
                    SectionLightPlan.LightKind oldCommon = commonLightKind(chunk, bp, localPaletteScratch, palSize);
                    lightMode = SectionLightPlan.planSection(targetKind, oldCommon, anyLightDirty, internalLight);
                    skipBlock = lightMode != SectionLightPlan.Mode.NONE
                        && st.getLuminance() == 0
                        && !hasAnyLuminance(localPaletteScratch, palSize)
                        && sectionAndNeighborsBlockLightZero(lp, baseX >> 4, baseY >> 4, baseZ >> 4);
                    if (skipBlock && VanillaBulkRelighter.isEligible(world, lighting)) {
                        if (targetKind == SectionLightPlan.LightKind.OPAQUE_DARK) {
                            VanillaBulkRelighter.markOpaqueZero(world, baseX >> 4, baseY >> 4, baseZ >> 4);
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
                SkyChange[] skyChanges = new SkyChange[palSize];
                for (int k = 0; k < palSize; k++) {
                    skyChanges[k] = skyChange(chunk, bp.set(baseX, baseY, baseZ), localPaletteScratch[k], st);
                }
                for (int ly = 0; ly < 16; ly++) {
                    int y = baseY + ly;
                    for (int lz = 0; lz < 16; lz++) {
                        int z = baseZ + lz;
                        for (int lx = 0; lx < 16; lx++) {
                            int pid = sectionIndexScratch[idx++] & 0xFFFF;
                            BlockState was = localPaletteScratch[pid];
                            if (was == st) continue;
                            bp.set(baseX + lx, y, z);
                            if (lightMode != SectionLightPlan.Mode.NONE
                                    && SectionLightPlan.shouldCheckCell(lightMode, lx, ly, lz, palLightDirty[pid])) {
                                queueLightCheck(bp.asLong(), lightChecks, lighting, skipBlock, skyChanges[pid]);
                            }
                            if (poi) world.onBlockChanged(bp.toImmutable(), was, st);
                        }
                    }
                }
            }
            if (markClientUpdate) {
                markSectionForUpdate(si, baseX, baseZ);
            }
            if (changes != null) {
                Block[] beforeBlocks = new Block[palSize];
                for (int k = 0; k < palSize; k++) {
                    beforeBlocks[k] = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(
                        localPaletteScratch[k], FabricWorldAccess::blockOf);
                }
                changes.sectionChanged(baseX >> 4, baseY >> 4, baseZ >> 4,
                    beforeBlocks, sectionIndexScratch, block, changed);
            }
            finishFilledSection(chunk, si, old, st, heightmaps, lightChecks, lighting, bp, updateHeightmaps, deferSectionStatus);
            EditEvents.sectionReplaced(worldAccess.getWorldName(), baseX >> 4, baseY >> 4, baseZ >> 4, changed);
            return changed;
        }

        // Sparse edit (< 50% changed): mutate only changed cells and log only changed cells.
        boolean[] counts = new boolean[HEIGHTMAPS.length];
        for (int h = 0; h < HEIGHTMAPS.length; h++) counts[h] = HEIGHTMAPS[h].getBlockPredicate().test(st);
        var light = world.getChunkManager().getLightingProvider();
        Block[] beforeBlocks = changes != null ? new Block[palSize] : null;
        int idx = 0;
        for (int ly = 0; ly < 16; ly++) {
            int y = baseY + ly;
            for (int lz = 0; lz < 16; lz++) {
                int z = baseZ + lz;
                for (int lx = 0; lx < 16; lx++) {
                    int pid = sectionIndexScratch[idx++] & 0xFFFF;
                    BlockState was = localPaletteScratch[pid];
                    if (was == st) continue;
                    int x = baseX + lx;
                    mutateCellInSection(chunk, old, si, light, heightmaps, counts,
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

    private int scanLiveSection(ChunkSection live, BlockState uniformTarget,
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
                                if (localPaletteScratch[k] == was) {
                                    pid = k;
                                    break;
                                }
                            }
                        }
                        if (pid < 0) {
                            if (palSize == localPaletteScratch.length) {
                                localPaletteScratch = Arrays.copyOf(localPaletteScratch, palSize * 2);
                            }
                            if (overflowMap == null && palSize == 16) {
                                overflowMap = new IdentityHashMap<>(32);
                                for (int k = 0; k < palSize; k++) overflowMap.put(localPaletteScratch[k], k);
                            }
                            pid = palSize++;
                            localPaletteScratch[pid] = was;
                            if (overflowMap != null) overflowMap.put(was, pid);
                        }
                        r2 = r1; r2Idx = r1Idx;
                        r1 = was; r1Idx = pid;
                    }
                    sectionIndexScratch[idx++] = (short) pid;
                }
            }
        }
        changedOut[0] = changed;
        return palSize;
    }

    private int applyPreparedMixedSection(WorldChunk chunk, int si,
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
            localPaletteScratch[0] = first;
            palSize = 1;
            changed = 4096;
            for (int k = 0; k < prep.afterStates.length; k++) {
                if (prep.afterStates[k] == first) changed -= prep.frequencies[k];
            }
        } else {
            int[] changedCount = new int[1];
            palSize = scanLiveSection(live, null, prep.afterStates, prep.afterIndices, changedCount);
            changed = changedCount[0];
        }
        if (changed == 0) return 0;
        if (changed < SECTION_BULK_THRESHOLD) return -1;

        int bx = prep.sectionX << 4, by = prep.sectionY << 4, bz = prep.sectionZ << 4;
        var chunks = world.getChunkManager();
        var light = chunks.getLightingProvider();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        boolean poi = prep.hasPoi || live.hasAny(PointOfInterestTypes::isPointOfInterest);

        SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.NONE;
        boolean skipBlock = false;
        boolean opaqueBulk = false;
        if (lighting != SideEffects.State.OFF) {
            bp.set(bx, by, bz);
            SectionLightPlan.LightKind oldCommon = commonLightKind(chunk, bp, localPaletteScratch, palSize);
            SectionLightPlan.LightKind targetCommon = commonLightKind(chunk, bp, prep.afterStates, prep.afterStates.length);
            boolean anyLightDiff = !(targetCommon == oldCommon && targetCommon != SectionLightPlan.LightKind.OTHER);
            if (useStarlightRelight(lighting)) {
                if (anyLightDiff) {
                    lightChecks.relightChanged((x, y, z) -> live.getBlockState(x, y, z)
                        != prep.afterStates[prep.afterIndices == null ? 0 : prep.afterIndices[y << 8 | z << 4 | x] & 0xFFFF]);
                }
            } else {
                boolean internalLight = anyLightDiff && sectionHasInternalLight(light, bx, by, bz);
                lightMode = SectionLightPlan.planSection(targetCommon, oldCommon, anyLightDiff, internalLight);
                skipBlock = lightMode != SectionLightPlan.Mode.NONE
                    && !hasAnyLuminance(localPaletteScratch, palSize)
                    && !hasAnyLuminance(prep.afterStates, prep.afterStates.length)
                    && sectionAndNeighborsBlockLightZero(light, bx >> 4, by >> 4, bz >> 4);
                opaqueBulk = skipBlock && targetCommon == SectionLightPlan.LightKind.OPAQUE_DARK
                    && VanillaBulkRelighter.isEligible(world, lighting);
                if (opaqueBulk) lightMode = SectionLightPlan.Mode.NONE;
            }
        }

        boolean partial = prep.runLen < 4096;
        ChunkUpdatePacer.SectionDelta sectionUpdates = partial ? tryAcquireSectionUpdateSet(chunk, si) : null;
        if (partial || poi || (lighting != SideEffects.State.OFF && lightMode != SectionLightPlan.Mode.NONE)) {
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                int y = by + ly;
                for (int lz = 0; lz < 16; lz++) {
                    int z = bz + lz;
                    for (int lx = 0; lx < 16; lx++) {
                        BlockState was = uniform ? first : localPaletteScratch[sectionIndexScratch[idx] & 0xFFFF];
                        int tid = prep.afterIndices[idx++] & 0xFFFF;
                        BlockState target = prep.afterStates[tid];
                        if (was == target) continue;
                        if (sectionUpdates != null) markLocalUpdate(sectionUpdates, lx, ly, lz);
                        if (poi || (lighting != SideEffects.State.OFF && lightMode != SectionLightPlan.Mode.NONE)) {
                            bp.set(bx + lx, y, z);
                            if (lighting != SideEffects.State.OFF && lightMode != SectionLightPlan.Mode.NONE
                                    && (lightMode == SectionLightPlan.Mode.ALL_DIRTY || SectionLightPlan.isShellCell(lx, ly, lz))
                                    && ChunkLightProvider.needsLightUpdate(chunk, bp, was, target)) {
                                queueLightCheck(bp.asLong(), lightChecks, lighting, skipBlock);
                            }
                            if (poi) world.onBlockChanged(bp.toImmutable(), was, target);
                        }
                    }
                }
            }
        }

        ChunkSection built = new ChunkSection(prep.container, live.getBiomeContainer());
        chunk.getSectionArray()[si] = built;
        if (!partial) {
            markSectionForUpdate(si, bx, bz);
        }
        if (opaqueBulk) {
            VanillaBulkRelighter.markOpaqueZero(world, prep.sectionX, prep.sectionY, prep.sectionZ);
        } else if (live.isEmpty() != built.isEmpty()) {
            sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(bx, by, bz), built.isEmpty());
        }
        heightmapsDropped = true;
        skyDropped = true;

        if (changes != null) {
            Block[] beforeBlocks = new Block[palSize];
            for (int k = 0; k < palSize; k++) {
                beforeBlocks[k] = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(
                    localPaletteScratch[k], FabricWorldAccess::blockOf);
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
                            int fid = sectionIndexScratch[idx] & 0xFFFF;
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
                    beforeBlocks, uniform ? null : sectionIndexScratch, prep.afterPalette, prep.afterIndices, changed);
            }
        }
        EditEvents.sectionReplaced(worldAccess.getWorldName(), prep.sectionX, prep.sectionY, prep.sectionZ, changed);
        return changed;
    }

    void revertSectionNow(int sectionX, int sectionY, int sectionZ,
                          Block[] beforePalette, short[] beforeIndicesOrNull,
                          Block[] afterPalette, short[] afterIndicesOrNull,
                          BlockEntityActor actor) {
        restoreSectionNow(true, sectionX, sectionY, sectionZ,
            beforePalette, beforeIndicesOrNull, afterPalette, afterIndicesOrNull, actor);
    }

    void applySectionNow(int sectionX, int sectionY, int sectionZ,
                         Block[] beforePalette, short[] beforeIndicesOrNull,
                         Block[] afterPalette, short[] afterIndicesOrNull,
                         BlockEntityActor actor) {
        restoreSectionNow(false, sectionX, sectionY, sectionZ,
            beforePalette, beforeIndicesOrNull, afterPalette, afterIndicesOrNull, actor);
    }

    private void restoreSectionNow(boolean revert, int sectionX, int sectionY, int sectionZ,
                                   Block[] beforePalette, short[] beforeIndicesOrNull,
                                   Block[] afterPalette, short[] afterIndicesOrNull,
                                   BlockEntityActor actor) {
        int bx = sectionX << 4, by = sectionY << 4, bz = sectionZ << 4;
        if (by < world.getBottomY() || by + 15 >= world.getTopY()) return;

        BlockPos3i origin = new BlockPos3i(bx, by, bz);
        Block[] fromPalette = revert ? afterPalette : beforePalette;
        short[] fromIndices = revert ? afterIndicesOrNull : beforeIndicesOrNull;
        Block[] toPalette = revert ? beforePalette : afterPalette;
        short[] toIndices = revert ? beforeIndicesOrNull : afterIndicesOrNull;

        BlockState[] fromStates = new BlockState[fromPalette.length];
        boolean[] fromBe = new boolean[fromPalette.length];
        resolvePaletteStates(fromPalette, fromStates, fromBe, origin);

        BlockState[] toStates = new BlockState[toPalette.length];
        boolean[] toBe = new boolean[toPalette.length];
        boolean toHasBe = resolvePaletteStates(toPalette, toStates, toBe, origin);

        long ck = ChunkPos.toLong(sectionX, sectionZ);
        if (pendingColumnChunk != null && ck != pendingColumnChunk.getPos().toLong()) finishSectionColumn();
        WorldChunk chunk = world.getChunk(sectionX, sectionZ);
        int si = chunk.getSectionIndex(by);
        ChunkSection live = chunk.getSection(si);
        var chunks = world.getChunkManager();
        var light = chunks.getLightingProvider();
        SideEffects.State lighting = effects.get(SideEffects.Effect.LIGHTING);
        Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];
        for (int h = 0; h < HEIGHTMAPS.length; h++) heightmaps[h] = chunk.getHeightmap(HEIGHTMAPS[h]);
        BlockPos.Mutable bp = new BlockPos.Mutable();

        boolean sectionProtected = protectionGuard.isActive()
            && protectionGuard.mayProtectBox(bx, by, bz, bx + 15, by + 15, bz + 15);
        long changed = 0L;
        boolean deferredRestoreClear = false;
        boolean mixedAir = false;
        boolean wholeSection = !sectionProtected && !toHasBe && !live.hasAny(BlockState::hasBlockEntity)
            && sectionMatches(live, fromStates, fromIndices);
        // the cell path writes through vanilla, which must see this column's earlier sections finished
        if (!wholeSection) finishSectionColumn();
        LightChecks lightChecks = wholeSection ? pendingColumnLight : new LightChecks();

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
                        if (useStarlightRelight(lighting)) {
                            if (anyLightDiff) lightChecks.relightAll();
                        } else {
                            boolean internalLight = anyLightDiff && sectionHasInternalLight(light, bx, by, bz);
                            SectionLightPlan.LightKind targetKind = lightKindOf(chunk, bp, target);
                            deferSectionStatus = scheduleUniformLight(light, chunk, bp, was, targetKind, anyLightDiff,
                                internalLight, true, lightChecks, lighting);
                            deferredRestoreClear = deferSectionStatus && targetKind == SectionLightPlan.LightKind.CLEAR_DARK;
                        }
                    }
                    if (PointOfInterestTypes.isPointOfInterest(target) || PointOfInterestTypes.isPointOfInterest(was)) {
                        notifyPoiSectionUniform(bx, by, bz, was, target, bp);
                    }
                    markSectionForUpdate(si, bx, bz);
                    finishFilledSection(chunk, si, live, target, heightmaps, lightChecks, lighting, bp, true, deferSectionStatus);
                } else {
                    boolean poi = PointOfInterestTypes.isPointOfInterest(target)
                        || live.hasAny(PointOfInterestTypes::isPointOfInterest);
                    SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.NONE;
                    boolean skipBlock = false;
                    boolean[] fromLightDirty = null;
                    boolean deferSectionStatus = false;
                    if (lighting != SideEffects.State.OFF) {
                        bp.set(bx, by, bz);
                        if (useStarlightRelight(lighting)) {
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
                            boolean internalLight = anyLightDirty && sectionHasInternalLight(light, bx, by, bz);
                            SectionLightPlan.LightKind targetKind = lightKindOf(chunk, bp, target);
                            SectionLightPlan.LightKind oldCommon = commonLightKind(chunk, bp, fromStates, fromStates.length);
                            lightMode = SectionLightPlan.planSection(targetKind, oldCommon, anyLightDirty, internalLight);
                            skipBlock = lightMode != SectionLightPlan.Mode.NONE
                                && target.getLuminance() == 0
                                && !hasAnyLuminance(fromStates, fromStates.length)
                                && sectionAndNeighborsBlockLightZero(light, bx >> 4, by >> 4, bz >> 4);
                            if (skipBlock && VanillaBulkRelighter.isEligible(world, lighting)) {
                                if (targetKind == SectionLightPlan.LightKind.OPAQUE_DARK) {
                                    VanillaBulkRelighter.markOpaqueZero(world, sectionX, sectionY, sectionZ);
                                    lightMode = SectionLightPlan.Mode.NONE;
                                    deferSectionStatus = true;
                                } else if (target.isAir() && lightMode == SectionLightPlan.Mode.ALL_DIRTY
                                        && fromStates.length == 2 && (fromStates[0] == target || fromStates[1] == target)
                                        && lightKindOf(chunk, bp, fromStates[fromStates[0] == target ? 1 : 0])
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
                                        queueLightCheck(bp.asLong(), lightChecks, lighting, skipBlock,
                                            skyChange(chunk, bp, was, target));
                                    }
                                    if (poi) world.onBlockChanged(bp.toImmutable(), was, target);
                                }
                            }
                        }
                    }
                    if (changed > 0) {
                        markSectionForUpdate(si, bx, bz);
                        finishFilledSection(chunk, si, live, target, heightmaps, lightChecks, lighting, bp, true, deferSectionStatus);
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
                    SectionLightPlan.LightKind oldCommon = commonLightKind(chunk, bp, fromStates, fromStates.length);
                    SectionLightPlan.LightKind targetCommon = commonLightKind(chunk, bp, toStates, toStates.length);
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
                    if (useStarlightRelight(lighting)) {
                        if (anyLightDiff) {
                            lightChecks.relightChanged((x, y, z) -> {
                                int cell = y << 8 | z << 4 | x;
                                return fromStates[uniformFrom ? 0 : fromIndices[cell] & 0xFFFF]
                                    != toStates[toIndices[cell] & 0xFFFF];
                            });
                        }
                    } else {
                        boolean internalLight = anyLightDiff && sectionHasInternalLight(light, bx, by, bz);
                        lightMode = SectionLightPlan.planSection(targetCommon, oldCommon, anyLightDiff, internalLight);
                        skipBlock = lightMode != SectionLightPlan.Mode.NONE
                            && !hasAnyLuminance(fromStates, fromStates.length)
                            && !hasAnyLuminance(toStates, toStates.length)
                            && sectionAndNeighborsBlockLightZero(light, bx >> 4, by >> 4, bz >> 4);
                        opaqueBulk = skipBlock && targetCommon == SectionLightPlan.LightKind.OPAQUE_DARK
                            && VanillaBulkRelighter.isEligible(world, lighting);
                        if (opaqueBulk) lightMode = SectionLightPlan.Mode.NONE;
                    }
                }
                BlockState lastWas = null, lastTarget = null;
                SkyChange lastSkyChange = SkyChange.OTHER;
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
                                            lastSkyChange = skyChange(chunk, bp.set(bx + lx, y, z), was, target);
                                        }
                                        queueLightCheck(packed, lightChecks, lighting, skipBlock, lastSkyChange);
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
                                    world.onBlockChanged(bp.set(bx + lx, y, z).toImmutable(), was, target);
                                }
                            }
                        }
                    }
                }
                if (changed > 0) {
                    chunk.getSectionArray()[si] = restored;
                    markSectionForUpdate(si, bx, bz);
                    if (opaqueBulk) {
                        VanillaBulkRelighter.markOpaqueZero(world, sectionX, sectionY, sectionZ);
                    } else if (live.isEmpty() != restored.isEmpty()) {
                        sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(bx, by, bz), restored.isEmpty());
                    }
                    heightmapsDropped = true;
                    skyDropped = true;
                }
            }
            if (changed > 0) {
                chunkHelper.recordChunkWritten(chunk, ck);
                // heightmaps, sky surface, deferred clear sections, light and mob paths wait for the column's end
                pendingColumnChunk = chunk;
                pendingColumnHeightmaps |= heightmapsDropped;
                pendingColumnSky |= skyDropped;
                heightmapsDropped = false;
                skyDropped = false;
                if (deferredRestoreClear) pendingColumnClearSys.add(sectionY);
                if (mixedAir) pendingMixedAir.add(sectionY);
                expandBounds(pendingColumnBounds, bx, by, bz, bx + 15, by + 15, bz + 15);
                worldAccess.addPlaced(changed);
                EditEvents.sectionReplaced(worldAccess.getWorldName(), sectionX, sectionY, sectionZ, (int) changed);
            }
            return;
        }

        // Cell-level fallback (section modified externally, protected, or holds block entities).
        // Collect block-entity restores and replay them after normal cells so the normal loop stays under one lock.
        boolean[] counts = new boolean[HEIGHTMAPS.length];
        boolean[] lastCountedTarget = null;
        BlockState lastToState = null;
        it.unimi.dsi.fastutil.longs.LongArrayList deferredBe = null;
        java.util.ArrayList<Block> deferredBeBlocks = null;
        java.util.ArrayList<BlockState> deferredBeStates = null;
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
                        if (protectionGuard.isActive() && !protectionGuard.canModifyAndCount(x, y, z)) continue;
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
                                deferredBe = new it.unimi.dsi.fastutil.longs.LongArrayList(8);
                                deferredBeBlocks = new java.util.ArrayList<>(8);
                                deferredBeStates = new java.util.ArrayList<>(8);
                            }
                            deferredBe.add(PackedPos.pack(x, y, z));
                            deferredBeBlocks.add(toBlock);
                            deferredBeStates.add(target);
                            continue;
                        }
                        if (target != lastToState) {
                            lastToState = target;
                            for (int h = 0; h < HEIGHTMAPS.length; h++) counts[h] = HEIGHTMAPS[h].getBlockPredicate().test(target);
                            lastCountedTarget = counts;
                        }
                        boolean poi = PointOfInterestTypes.isPointOfInterest(cur) || PointOfInterestTypes.isPointOfInterest(target);
                        mutateCellInSection(chunk, live, si, light, heightmaps, lastCountedTarget,
                            bp, x, y, z, cur, target, poi, lightChecks, lighting, false);
                        changed++;
                    }
                }
            }
        } finally {
            live.unlock();
        }
        if (changed > 0) {
            chunkHelper.recordChunkWritten(chunk, ck);
            rebuildHeightmaps(chunk);
            checkLight(light, ck, lightChecks);
            worldAccess.addPlaced(changed);
            if (effects.on(SideEffects.Effect.ENTITY_AI)) repathMobs(bx, by, bz, bx + 15, by + 15, bz + 15);
        }
        if (deferredBe != null) {
            chunkHelper.recordChunkWritten(chunk, ck);
            BlockEntityActor resolvedActor = actor != null ? actor : worldAccess.writeActor();
            int beCount = deferredBe.size();
            for (int i = 0; i < beCount; i++) {
                long pk = deferredBe.getLong(i);
                Block beBlock = deferredBeBlocks.get(i);
                BlockState beState = deferredBeStates.get(i);
                NbtCompound beData = FabricBlockStates.blockEntityNbt(beBlock);
                BlockPos bePos = new BlockPos(PackedPos.unpackX(pk), PackedPos.unpackY(pk), PackedPos.unpackZ(pk));
                worldAccess.placeKnownStateBatched(bePos, beState, beData, beBlock.getId(), beData == null ? null : resolvedActor);
            }
            worldAccess.addPlaced(beCount);
        }
    }

    private static boolean resolvePaletteStates(Block[] palette, BlockState[] statesOut,
                                                boolean[] hasBeOut, BlockPos3i pos) {
        boolean anyBe = false;
        for (int i = 0; i < palette.length; i++) {
            Block b = palette[i];
            if (b == null) {
                statesOut[i] = Blocks.AIR.getDefaultState();
                continue;
            }
            boolean carriesData = FabricBlockStates.hasBlockEntityData(b);
            BlockState cached = carriesData ? null : FabricWorldAccess.STATE_OF_BLOCK.get(b);
            BlockState st = cached != null ? cached : FabricWorldAccess.stateOf(b, pos);
            if (cached == null && !carriesData) {
                FabricWorldAccess.cacheBlockState(b, st);
            }
            statesOut[i] = st;
            boolean be = carriesData || st.hasBlockEntity();
            hasBeOut[i] = be;
            if (be) anyBe = true;
        }
        return anyBe;
    }

    private static boolean sectionMatches(ChunkSection live, BlockState[] expectedStates, short[] expectedIndicesOrNull) {
        if (expectedIndicesOrNull == null) {
            BlockState expected = expectedStates[0];
            return !live.hasAny(s -> s != expected);
        }
        int idx = 0;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    if (live.getBlockState(lx, ly, lz) != expectedStates[expectedIndicesOrNull[idx++] & 0xFFFF]) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** What a cell's change does to the sky light: it got an opaque block, or a clear one in place of an opaque one. */
    private enum SkyChange { COVERS, OPENS, OTHER }

    private void queueLightCheck(long packedBlockPos, LightChecks lightChecks, SideEffects.State lighting,
                                 boolean skyOnly, SkyChange change) {
        if (change == SkyChange.OTHER || lighting != SideEffects.State.ON || useStarlightRelight(lighting)) {
            queueLightCheck(packedBlockPos, lightChecks, lighting, skyOnly);
        } else if (change == SkyChange.COVERS) {
            lightChecks.addRoofCell(packedBlockPos, skyOnly);
        } else {
            lightChecks.addOpenCell(packedBlockPos, skyOnly);
        }
    }

    private static SkyChange skyChange(WorldChunk chunk, BlockPos.Mutable bp, BlockState old, BlockState st) {
        SectionLightPlan.LightKind kind = lightKindOf(chunk, bp, st);
        if (kind == SectionLightPlan.LightKind.OPAQUE_DARK) return SkyChange.COVERS;
        return kind == SectionLightPlan.LightKind.CLEAR_DARK
            && lightKindOf(chunk, bp, old) == SectionLightPlan.LightKind.OPAQUE_DARK ? SkyChange.OPENS : SkyChange.OTHER;
    }

    private void queueLightCheck(long packedBlockPos, LightChecks lightChecks, SideEffects.State lighting,
                                 boolean skyOnly) {
        if (useStarlightRelight(lighting)) {
            int x = BlockPos.unpackLongX(packedBlockPos) & 15;
            int z = BlockPos.unpackLongZ(packedBlockPos) & 15;
            lightChecks.relight(x, z, x, z);
            return;
        }
        if (lighting == SideEffects.State.ON) {
            if (skyOnly) lightChecks.addSkyOnly(packedBlockPos);
            else lightChecks.add(packedBlockPos);
        } else if (lighting == SideEffects.State.DELAYED) {
            DeferredLighting.addLong(world, packedBlockPos);
        }
    }

    private static boolean hasAnyLuminance(BlockState[] states, int len) {
        for (int i = 0; i < len; i++) {
            if (states[i] != null && states[i].getLuminance() > 0) return true;
        }
        return false;
    }

    private static boolean sectionAndNeighborsBlockLightZero(LightingProvider light, int cx, int sy, int cz) {
        var blockView = light.get(LightType.BLOCK);
        return isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx - 1, sy, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx + 1, sy, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy - 1, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy + 1, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy, cz - 1)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy, cz + 1)));
    }

    private static SectionLightPlan.LightKind lightKindOf(WorldChunk chunk, BlockPos.Mutable bp, BlockState st) {
        return SectionLightPlan.classify(st.getOpacity(chunk, bp), st.getLuminance(), st.hasSidedTransparency());
    }

    private static boolean sectionHasInternalLight(LightingProvider light, int baseX, int baseY, int baseZ) {
        ChunkSectionPos secPos = ChunkSectionPos.from(baseX >> 4, baseY >> 4, baseZ >> 4);
        if (!isAllZero(light.get(LightType.BLOCK).getLightSection(secPos))) {
            return true;
        }
        return !isAllZeroOrFifteen(light.get(LightType.SKY).getLightSection(secPos));
    }

    private static boolean isAllZero(ChunkNibbleArray nib) {
        if (nib == null || nib.isUninitialized(0)) return true;
        if (nib.isArrayUninitialized()) return false;
        byte[] raw = nib.asByteArray();
        if (raw == null) return true;
        for (byte b : raw) {
            if (b != 0) return false;
        }
        return true;
    }

    private static boolean isAllZeroOrFifteen(ChunkNibbleArray nib) {
        if (nib == null || nib.isUninitialized(0) || nib.isUninitialized(15)) return true;
        if (nib.isArrayUninitialized()) return false;
        byte[] raw = nib.asByteArray();
        if (raw == null || raw.length == 0) return true;
        byte first = raw[0];
        if (first != 0 && first != (byte) 0xFF) return false;
        for (int i = 1; i < raw.length; i++) {
            if (raw[i] != first) return false;
        }
        return true;
    }

    /** Returns whether the bulk relighter will issue section status along with the sky update. */
    private boolean scheduleUniformLight(LightingProvider light, WorldChunk chunk, BlockPos.Mutable bp,
                                         BlockState old, SectionLightPlan.LightKind targetKind,
                                         boolean changed, boolean internal, boolean canDeferClear,
                                         LightChecks checks, SideEffects.State lighting) {
        int x = bp.getX(), y = bp.getY(), z = bp.getZ();
        SectionLightPlan.LightKind oldKind = lightKindOf(chunk, bp, old);
        SectionLightPlan.Mode mode = SectionLightPlan.planUniformTarget(targetKind, true, oldKind, changed, internal);
        boolean skyOnly = mode != SectionLightPlan.Mode.NONE
            && targetKind != SectionLightPlan.LightKind.OTHER && oldKind != SectionLightPlan.LightKind.OTHER
            && sectionAndNeighborsBlockLightZero(light, x >> 4, y >> 4, z >> 4);
        if (skyOnly && mode == SectionLightPlan.Mode.SHELL_ONLY && VanillaBulkRelighter.isEligible(world, lighting)) {
            if (targetKind == SectionLightPlan.LightKind.OPAQUE_DARK) {
                VanillaBulkRelighter.markOpaqueZero(world, x >> 4, y >> 4, z >> 4);
                return true;
            }
            if (targetKind == SectionLightPlan.LightKind.CLEAR_DARK && canDeferClear) return true;
        }
        queueUniformSectionLighting(x, y, z, mode, skyOnly, checks, lighting, bp);
        return false;
    }

    private void queueUniformSectionLighting(int baseX, int baseY, int baseZ, SectionLightPlan.Mode mode,
                                             boolean skipBlockLight, LightChecks lightChecks,
                                             SideEffects.State lighting, BlockPos.Mutable bp) {
        if (lighting == SideEffects.State.OFF || mode == SectionLightPlan.Mode.NONE) {
            return;
        }
        boolean shellOnly = mode == SectionLightPlan.Mode.SHELL_ONLY;
        for (int ly = 0; ly < 16; ly++) {
            int y = baseY + ly;
            boolean yEdge = ly == 0 || ly == 15;
            for (int lz = 0; lz < 16; lz++) {
                int z = baseZ + lz;
                if (shellOnly && !yEdge && lz != 0 && lz != 15) {
                    long first = bp.set(baseX, y, z).asLong();
                    long last = bp.set(baseX + 15, y, z).asLong();
                    queueLightCheck(first, lightChecks, lighting, skipBlockLight);
                    queueLightCheck(last, lightChecks, lighting, skipBlockLight);
                    continue;
                }
                for (int lx = 0; lx < 16; lx++) {
                    long packed = bp.set(baseX + lx, y, z).asLong();
                    queueLightCheck(packed, lightChecks, lighting, skipBlockLight);
                }
            }
        }
    }

    private void notifyPoiSectionUniform(int baseX, int baseY, int baseZ, BlockState was, BlockState target,
                                         BlockPos.Mutable bp) {
        for (int ly = 0; ly < 16; ly++) {
            int y = baseY + ly;
            for (int lz = 0; lz < 16; lz++) {
                int z = baseZ + lz;
                for (int lx = 0; lx < 16; lx++) {
                    bp.set(baseX + lx, y, z);
                    world.onBlockChanged(bp.toImmutable(), was, target);
                }
            }
        }
    }

    static short packLocal(int lx, int ly, int lz) {
        return (short) ((lx << 8) | (lz << 4) | ly);
    }

    private static int[] emptyBounds() {
        return new int[] {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
    }

    /**
     * Finishes the chunk column the fast section undo/redo left open: one heightmap and sky-surface rebuild, then the
     * clear sections that waited for that surface, then the column's light checks and mob repaths. A no-op when none is
     * open. Called before every other write and when a drain of queued writes ends, so no tick sees it unfinished.
     */
    void finishSectionColumn() {
        WorldChunk chunk = pendingColumnChunk;
        if (chunk == null) return;
        long ck = chunk.getPos().toLong();
        pendingColumnChunk = null;
        heightmapsDropped |= pendingColumnHeightmaps;
        skyDropped |= pendingColumnSky;
        pendingColumnHeightmaps = false;
        pendingColumnSky = false;
        rebuildHeightmaps(chunk);
        var light = world.getChunkManager().getLightingProvider();
        SideEffects.State lighting = effects.get(SideEffects.Effect.LIGHTING);
        BlockPos.Mutable bp = new BlockPos.Mutable();
        resolveDeferredClearSections(chunk, ChunkPos.getPackedX(ck), ChunkPos.getPackedZ(ck), pendingColumnClearSys,
            light, pendingColumnLight, lighting, bp, false);
        resolveDeferredClearSections(chunk, ChunkPos.getPackedX(ck), ChunkPos.getPackedZ(ck), pendingMixedAir,
            light, pendingColumnLight, lighting, bp, true);
        checkLight(light, ck, pendingColumnLight);
        int[] b = pendingColumnBounds;
        if (b[0] <= b[3] && effects.on(SideEffects.Effect.ENTITY_AI)) repathMobs(b[0], b[1], b[2], b[3], b[4], b[5]);
        System.arraycopy(emptyBounds(), 0, b, 0, b.length);
    }

    private static void expandBounds(int[] bounds, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (minX < bounds[0]) bounds[0] = minX;
        if (minY < bounds[1]) bounds[1] = minY;
        if (minZ < bounds[2]) bounds[2] = minZ;
        if (maxX > bounds[3]) bounds[3] = maxX;
        if (maxY > bounds[4]) bounds[4] = maxY;
        if (maxZ > bounds[5]) bounds[5] = maxZ;
    }

    private static BlockState resolveBlockMeta(int id, Block block, int x, int y, int z,
                                               BlockState[] states, boolean[] carriesData,
                                               boolean[] poi, boolean[][] counts) {
        BlockState st = states[id];
        if (st != null) return st;
        carriesData[id] = FabricBlockStates.hasBlockEntityData(block);
        BlockState cached = FabricWorldAccess.STATE_OF_BLOCK.get(block);
        st = cached != null ? cached : FabricWorldAccess.stateOf(block, new BlockPos3i(x, y, z));
        if (cached == null && !carriesData[id]) {
            FabricWorldAccess.cacheBlockState(block, st);
        }
        states[id] = st;
        poi[id] = PointOfInterestTypes.isPointOfInterest(st);
        boolean[] c = new boolean[HEIGHTMAPS.length];
        for (int h = 0; h < HEIGHTMAPS.length; h++) c[h] = HEIGHTMAPS[h].getBlockPredicate().test(st);
        counts[id] = c;
        return st;
    }

    private static SectionLightPlan.LightKind commonLightKind(WorldChunk chunk, BlockPos.Mutable bp,
                                                              BlockState[] states, int count) {
        if (count <= 0) return SectionLightPlan.LightKind.OTHER;
        SectionLightPlan.LightKind acc = lightKindOf(chunk, bp, states[0]);
        if (acc == SectionLightPlan.LightKind.OTHER) return SectionLightPlan.LightKind.OTHER;
        for (int i = 1; i < count; i++) {
            acc = SectionLightPlan.combine(acc, lightKindOf(chunk, bp, states[i]));
            if (acc == SectionLightPlan.LightKind.OTHER) return SectionLightPlan.LightKind.OTHER;
        }
        return acc;
    }

    private ChunkUpdatePacer.SectionDelta tryAcquireSectionUpdateSet(WorldChunk chunk, int si) {
        return FabricChunkUpdatePacer.acquireSectionDelta(world, chunk.getPos().x, chunk.getPos().z, si);
    }

    private void markLocalUpdate(ChunkUpdatePacer.SectionDelta sectionUpdates, int lx, int ly, int lz) {
        sectionUpdates.addLocal(packLocal(lx, ly, lz));
    }

    private long fillPartialSectionBox(WorldChunk chunk, ChunkSection section, int si,
                                       LightingProvider light, Heightmap[] heightmaps,
                                       LightChecks lightChecks, SideEffects.State lighting, Block block, BlockState st,
                                       boolean poiTarget, boolean[] counts, int cx, int sy, int cz,
                                       int cxLo, int cxHi, int syLo, int syHi, int czLo, int czHi,
                                       BulkBlockWriter.ChangeSink changes, BlockEntityActor actor,
                                       BlockPos.Mutable bp, int[] bounds) {
        int subVolume = (cxHi - cxLo + 1) * (syHi - syLo + 1) * (czHi - czLo + 1);
        boolean sectionProtected = protectionGuard.isActive()
            && protectionGuard.mayProtectBox(cxLo, syLo, czLo, cxHi, syHi, czHi);
        BlockState first = section.getBlockState(0, 0, 0);
        boolean uniformOld = !section.hasAny(s -> s != first);
        if (uniformOld && first == st && !sectionProtected) {
            return subVolume;
        }
        boolean sectionHasBe = uniformOld ? first.hasBlockEntity() : section.hasAny(BlockState::hasBlockEntity);
        boolean sectionHasPoi = poiTarget || (uniformOld
            ? PointOfInterestTypes.isPointOfInterest(first)
            : section.hasAny(PointOfInterestTypes::isPointOfInterest));

        if (uniformOld && !sectionProtected && !sectionHasBe) {
            return fillPartialUniform(chunk, section, si, light, heightmaps, lightChecks, lighting,
                block, st, first, counts, cx, sy, cz, cxLo, cxHi, syLo, syHi, czLo, czHi, subVolume, sectionHasPoi,
                changes, bp, bounds);
        }
        if (!sectionProtected && !sectionHasBe && !sectionHasPoi) {
            return fillPartialMixedFast(chunk, section, si, light, heightmaps, lightChecks, lighting,
                block, st, counts, sy, cxLo, cxHi, syLo, syHi, czLo, czHi, changes, bp, bounds);
        }
        return fillPartialFallback(chunk, section, si, light, heightmaps, lightChecks, lighting,
            block, st, counts, sectionHasPoi, cxLo, cxHi, syLo, syHi, czLo, czHi, changes, actor, bp, bounds);
    }

    private ChunkSection copyPartialSection(ChunkSection section, BlockState first, BlockState target,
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

    private long fillPartialUniform(WorldChunk chunk, ChunkSection section, int si,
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
        ChunkUpdatePacer.SectionDelta sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
        if (!sectionHasPoi) {
            // A bulk backend relights this chunk once, regardless of how many cells the fill touched.
            boolean bulkLight = needsLight && useStarlightRelight(lighting);
            boolean checkCells = needsLight && !bulkLight;
            boolean skyOnly = checkCells && lighting == SideEffects.State.ON
                && lightKindOf(chunk, bp, first) != SectionLightPlan.LightKind.OTHER
                && lightKindOf(chunk, bp, st) != SectionLightPlan.LightKind.OTHER
                && sectionAndNeighborsBlockLightZero(light, cx, sy, cz);
            if (bulkLight) lightChecks.relight(cxLo & 15, czLo & 15, cxHi & 15, czHi & 15);
            boolean vanillaSky = skyOnly && VanillaBulkRelighter.isEligible(world, lighting);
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
                                    if (lighting == SideEffects.State.DELAYED) DeferredLighting.addLong(world, pos);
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
                    && !sectionHasInternalLight(light, cxLo, syLo, czLo)) {
                // Direct skylight is removed down each column. Keep both ends of the new shadow,
                // but retain all six faces under a roof where light can enter laterally.
                VanillaBulkRelighter.markRoofChunk(world, cx, cz);
                if (chunkMaxSkySurfaceY(chunk) <= syLo
                        && world.getLightLevel(LightType.SKY, bp.set(cxLo, syLo, czLo)) == 15) {
                    lightChecks.addRoofBox(BlockPos.asLong(cxLo, syLo, czLo), BlockPos.asLong(cxHi, syLo, czHi));
                    lightChecks.addRoofBox(BlockPos.asLong(cxLo, syHi, czLo), BlockPos.asLong(cxHi, syHi, czHi));
                } else {
                    lightChecks.addSkyShell(cxLo, syLo, czLo, cxHi, syHi, czHi);
                }
            } else if (skyOnly
                    && ((first.getOpacity(chunk, bp) == 15 && st.getOpacity(chunk, bp) == 0)
                        || (first.getOpacity(chunk, bp) == 0 && st.getOpacity(chunk, bp) == 15))
                    && cxHi - cxLo > 1 && syHi - syLo > 1 && czHi - czLo > 1
                    && !sectionHasInternalLight(light, cxLo, syLo, czLo)) {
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
                        if (needsLight) queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, false);
                        markLocalUpdate(sectionUpdates, lx, ly, lz);
                        world.onBlockChanged(bp.set(x, y, z).toImmutable(), first, st);
                    }
                }
            }
        }
        if (wasEmpty != section.isEmpty()) {
            sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(cxLo, syLo, czLo), section.isEmpty());
        }
        updatePartialColumnHeightmapsAndSky(chunk, heightmaps, st, counts, needsLight, cxLo, cxHi, syLo, syHi, czLo, czHi, bp);
        if (changes != null) {
            Block oldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(first, FabricWorldAccess::blockOf);
            if (subVolume >= UNIFORM_BOX_HISTORY_THRESHOLD) {
                Arrays.fill(sectionIndexScratch, (short) 0);
                int lx0 = cxLo & 15, lx1 = cxHi & 15;
                int ly0 = syLo & 15, ly1 = syHi & 15;
                int lz0 = czLo & 15, lz1 = czHi & 15;
                for (int ly = ly0; ly <= ly1; ly++) {
                    int rowBase = ly << 8;
                    for (int lz = lz0; lz <= lz1; lz++) {
                        Arrays.fill(sectionIndexScratch, rowBase + (lz << 4) + lx0, rowBase + (lz << 4) + lx1 + 1, (short) 1);
                    }
                }
                changes.sectionChangedMixed(cx, sy, cz, new Block[]{ oldBlock }, null,
                    new Block[]{ oldBlock, block }, sectionIndexScratch, subVolume);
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
        expandBounds(bounds, cxLo, syLo, czLo, cxHi, syHi, czHi);
        return ((long) subVolume << 32) | (subVolume & 0xFFFFFFFFL);
    }

    private long fillPartialMixedFast(WorldChunk chunk, ChunkSection section, int si,
                                      LightingProvider light, Heightmap[] heightmaps,
                                      LightChecks lightChecks, SideEffects.State lighting, Block block, BlockState st,
                                      boolean[] counts, int sy, int cxLo, int cxHi, int syLo, int syHi,
                                      int czLo, int czHi, BulkBlockWriter.ChangeSink changes,
                                      BlockPos.Mutable bp, int[] bounds) {
        boolean wasEmpty = section.isEmpty();
        ChunkUpdatePacer.SectionDelta sectionUpdates = null;
        BlockState lastLightOld = null, lastOld = null;
        boolean lastLightDirty = false, lastSkipBlock = false;
        boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !useStarlightRelight(lighting)
            && st.getLuminance() == 0 && sectionAndNeighborsBlockLightZero(light, cxLo >> 4, sy, czLo >> 4);
        Block lastOldBlock = null;
        byte[] colMaxLy = partialColMaxLyScratch;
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
                        if (old == st) continue;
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
                                queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, lastSkipBlock);
                            }
                        }
                        if (sectionUpdates == null) {
                            sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
                        }
                        markLocalUpdate(sectionUpdates, lx, ly, lz);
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
                sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(cxLo, syLo, czLo), section.isEmpty());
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
                    for (int h = 0; h < heightmaps.length; h++) {
                        Heightmap map = heightmaps[h];
                        if (counts[h]) {
                            map.trackUpdate(lx, maxY, lz, st);
                        } else if (!heightmapsDropped) {
                            int below = map.get(lx, lz) - 1;
                            if (below >= syLo && below <= maxY) heightmapsDropped = true;
                        }
                    }
                    if (sky != null) {
                        if (transparentTarget && maxY + 1 >= sky.get(lx, lz)) {
                            skyDropped = true;
                        } else {
                            sky.isSkyLightAccessible(chunk, lx, maxY, lz);
                        }
                    }
                }
            }
            expandBounds(bounds, cxLo, syLo, czLo, cxHi, syHi, czHi);
        }
        return ((long) changed << 32) | (placed & 0xFFFFFFFFL);
    }

    private long fillPartialFallback(WorldChunk chunk, ChunkSection section, int si,
                                     LightingProvider light, Heightmap[] heightmaps,
                                     LightChecks lightChecks, SideEffects.State lighting, Block block, BlockState st,
                                     boolean[] counts, boolean poiTarget, int cxLo, int cxHi, int syLo, int syHi,
                                     int czLo, int czHi, BulkBlockWriter.ChangeSink changes, BlockEntityActor actor,
                                     BlockPos.Mutable bp, int[] bounds) {
        boolean wasEmpty = section.isEmpty();
        boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !useStarlightRelight(lighting)
            && st.getLuminance() == 0 && sectionAndNeighborsBlockLightZero(light, cxLo >> 4, syLo >> 4, czLo >> 4);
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
                    if (protectionGuard.isActive() && !protectionGuard.canModifyAndCount(x, y, z)) continue;
                    int ly = y & 15;
                    BlockState old = section.getBlockState(lx, ly, lz);
                    if (old == st) {
                        placed++;
                        continue;
                    }
                    if (old.hasBlockEntity()) {
                        writeOneVanilla(PackedPos.pack(x, y, z), x, y, z, block, changes, actor);
                        continue;
                    }
                    section.setBlockState(lx, ly, lz, st);
                    trackCellHeightmaps(heightmaps, counts, lx, y, lz, st);
                    bp.set(x, y, z);
                    trackCellLight(chunk, bp, old, st, lightChecks, lighting,
                sectionNoBlockLight && old.getLuminance() == 0 && st.getLuminance() == 0);
                    if (sectionUpdates == null) {
                        sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
                    }
                    markLocalUpdate(sectionUpdates, lx, ly, lz);
                    if (old != lastOldPoi) {
                        lastOldPoi = old;
                        oldIsPoi = PointOfInterestTypes.isPointOfInterest(old);
                    }
                    if (oldIsPoi || poiTarget) {
                        world.onBlockChanged(bp.toImmutable(), old, st);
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
                    expandBounds(bounds, x, y, z, x, y, z);
                }
            }
        }
        if (changed > 0 && wasEmpty != section.isEmpty()) {
            sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(cxLo, syLo, czLo), section.isEmpty());
        }
        return ((long) changed << 32) | (placed & 0xFFFFFFFFL);
    }

    private void updatePartialColumnHeightmapsAndSky(WorldChunk chunk, Heightmap[] heightmaps, BlockState st, boolean[] counts, boolean needsLight,
                                                     int cxLo, int cxHi, int syLo, int syHi, int czLo, int czHi,
                                                     BlockPos.Mutable bp) {
        var sky = needsLight ? chunk.getChunkSkyLight() : null;
        boolean transparentTarget = sky != null && (st.isAir() || (!st.hasSidedTransparency()
            && st.getOpacity(chunk, bp.set(cxLo, syLo, czLo)) == 0));
        for (int x = cxLo; x <= cxHi; x++) {
            int lx = x & 15;
            for (int z = czLo; z <= czHi; z++) {
                int lz = z & 15;
                for (int h = 0; h < HEIGHTMAPS.length; h++) {
                    Heightmap map = heightmaps[h];
                    if (counts[h]) {
                        map.trackUpdate(lx, syHi, lz, st);
                    } else if (!heightmapsDropped) {
                        int below = map.get(lx, lz) - 1;
                        if (below >= syLo && below <= syHi) heightmapsDropped = true;
                    }
                }
                if (sky != null) {
                    if (transparentTarget) {
                        if (syHi + 1 >= sky.get(lx, lz)) skyDropped = true;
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

    private long writeSectionRun(WorldChunk chunk, ChunkSection section, int si,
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
            BlockState st = resolveBlockMeta(id, block, bx, clampedBy, bz,
                states, carriesData, poi, counts);
            if (carriesData[id] || st.hasBlockEntity()) runHasBe = true;
            if (poi[id]) runHasPoi = true;
        }
        if (!runHasBe && !runHasPoi && by >= bottom && by + 15 < top) {
            return writeSectionRunFast(chunk, section, si, light, heightmaps, minHmY, lightChecks, lighting,
                positions, ids, palette, states, counts, runStart, runEnd, bx, by, bz, changes, bp, bounds);
        }
        return writeSectionRunFallback(chunk, section, si, light, heightmaps, lightChecks, lighting,
            positions, ids, palette, states, carriesData, poi, counts, runStart, runEnd, bottom, top, changes, actor,
            bp, bounds);
    }

    private static int minHeightmapY(Heightmap[] heightmaps) {
        int min = Integer.MAX_VALUE;
        for (int h = 0; h < heightmaps.length; h++) {
            Heightmap map = heightmaps[h];
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    int y = map.get(lx, lz);
                    if (y < min) min = y;
                }
            }
        }
        return min;
    }

    private static boolean allHeightmapsCount(boolean[] counts) {
        for (int h = 0; h < counts.length; h++) {
            if (!counts[h]) return false;
        }
        return true;
    }

    private long writeSectionRunFast(WorldChunk chunk, ChunkSection section, int si,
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

        if (changes != null && runLen >= SECTION_BULK_THRESHOLD) {
            BlockState first = section.getBlockState(0, 0, 0);
            if (!section.hasAny(s -> s != first)) {
                trackDenseHistory = true;
                uniformFirst = first;
                oldUniformBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(first, FabricWorldAccess::blockOf);
                Arrays.fill(sectionIndexScratch, (short) 0);
                densePalette = new Block[16];
                densePalette[0] = oldUniformBlock;
            }
        }

        ChunkUpdatePacer.SectionDelta sectionUpdates = null;
        BlockState lastLightOld = null, lastLightNew = null, lastOld = null;
        boolean lastLightDirty = false, lastSkipBlock = false;
        SkyChange lastSkyChange = SkyChange.OTHER;
        boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !useStarlightRelight(lighting)
            && sectionAndNeighborsBlockLightZero(light, bx >> 4, by >> 4, bz >> 4);
        Block lastOldBlock = null;
        boolean anyLightDirty = false;
        int changed = 0, wrote = 0;
        int lastHmId = -1;
        boolean lastAllCounts = false;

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
                    continue;
                }
                if (id != lastHmId) {
                    lastHmId = id;
                    lastAllCounts = allHeightmapsCount(counts[id]);
                }
                if (!heightmapsDropped && !(lastAllCounts && y < minHmY - 1)) {
                    trackCellHeightmaps(heightmaps, counts[id], lx, y, lz, st);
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
                        lastSkyChange = dirty ? skyChange(chunk, bp, old, st) : SkyChange.OTHER;
                    }
                    if (dirty) {
                        anyLightDirty = true;
                        queueLightCheck(BlockPos.asLong(x, y, z), lightChecks, lighting, lastSkipBlock, lastSkyChange);
                    }
                }
                if (sectionUpdates == null) {
                    sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
                }
                markLocalUpdate(sectionUpdates, lx, ly, lz);
                if (trackDenseHistory) {
                    int slot = (ly << 8) | (lz << 4) | lx;
                    int prevIdx = sectionIndexScratch[slot] & 0xFFFF;
                    if (st == uniformFirst) {
                        if (prevIdx != 0) {
                            sectionIndexScratch[slot] = 0;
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
                        sectionIndexScratch[slot] = (short) lid;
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
                expandBounds(bounds, x, y, z, x, y, z);
            }
        } finally {
            section.unlock();
        }
        if (anyLightDirty && chunk.getChunkSkyLight() != null) {
            skyDropped = true;
        }
        if (changed > 0 && wasEmpty != section.isEmpty()) {
            sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(bx, by, bz), section.isEmpty());
        }
        if (trackDenseHistory) {
            emitDenseUniformRunHistory(changes, bx, by, bz, oldUniformBlock, densePalette, densePalSize, distinctChanged);
        }
        return ((long) changed << 32) | (wrote & 0xFFFFFFFFL);
    }

    private void emitDenseUniformRunHistory(BulkBlockWriter.ChangeSink changes, int bx, int by, int bz,
                                            Block oldUniformBlock, Block[] densePalette, int densePalSize,
                                            int distinctChanged) {
        if (distinctChanged <= 0) return;
        if (distinctChanged >= SECTION_BULK_THRESHOLD) {
            changes.sectionChangedMixed(bx >> 4, by >> 4, bz >> 4,
                new Block[]{ oldUniformBlock }, null, Arrays.copyOf(densePalette, densePalSize),
                sectionIndexScratch, distinctChanged);
            EditEvents.sectionReplaced(worldAccess.getWorldName(), bx >> 4, by >> 4, bz >> 4, distinctChanged);
            return;
        }
        for (int slot = 0; slot < 4096; slot++) {
            int pid = sectionIndexScratch[slot] & 0xFFFF;
            if (pid == 0) continue;
            int ly = slot >>> 8;
            int lz = (slot >>> 4) & 15;
            int lx = slot & 15;
            changes.changed(PackedPos.pack(bx + lx, by + ly, bz + lz), oldUniformBlock, densePalette[pid]);
        }
    }

    private long writeSectionRunFallback(WorldChunk chunk, ChunkSection section, int si,
                                       LightingProvider light, Heightmap[] heightmaps,
                                       LightChecks lightChecks, SideEffects.State lighting, long[] positions, int[] ids,
                                       Block[] palette, BlockState[] states, boolean[] carriesData, boolean[] poi,
                                       boolean[][] counts, int runStart, int runEnd, int bottom, int top,
                                       BulkBlockWriter.ChangeSink changes, BlockEntityActor actor,
                                       BlockPos.Mutable bp, int[] bounds) {
        boolean wasEmpty = section.isEmpty();
        boolean sectionNoBlockLight = lighting == SideEffects.State.ON && !useStarlightRelight(lighting)
            && runStart < runEnd
            && sectionAndNeighborsBlockLightZero(light,
                PackedPos.unpackX(positions[runStart]) >> 4,
                PackedPos.unpackY(positions[runStart]) >> 4,
                PackedPos.unpackZ(positions[runStart]) >> 4);
        ChunkUpdatePacer.SectionDelta sectionUpdates = null;
        BlockState lastOldPoi = null, lastOld = null;
        boolean oldIsPoi = false;
        Block lastOldBlock = null;
        int changed = 0, wrote = 0;
        int firstX = 0, firstY = 0, firstZ = 0;
        for (int k = runStart; k < runEnd; k++) {
            long p = positions[k];
            int id = ids[k];
            Block block = id >= 0 && id < palette.length ? palette[id] : null;
            if (block == null) continue;
            int x = PackedPos.unpackX(p), y = PackedPos.unpackY(p), z = PackedPos.unpackZ(p);
            if (y < bottom || y >= top) continue;
            if (protectionGuard.isActive() && !protectionGuard.canModifyAndCount(x, y, z)) continue;
            if (carriesData[id]) {
                writeOneVanilla(p, x, y, z, block, changes, actor);
                continue;
            }
            int lx = x & 15, ly = y & 15, lz = z & 15;
            BlockState st = states[id];
            BlockState old = section.getBlockState(lx, ly, lz);
            if (old == st) {
                wrote++;
                continue;
            }
            if (old.hasBlockEntity() || st.hasBlockEntity()) {
                writeOneVanilla(p, x, y, z, block, changes, actor);
                continue;
            }
            section.setBlockState(lx, ly, lz, st);
            trackCellHeightmaps(heightmaps, counts[id], lx, y, lz, st);
            bp.set(x, y, z);
            trackCellLight(chunk, bp, old, st, lightChecks, lighting,
                sectionNoBlockLight && old.getLuminance() == 0 && st.getLuminance() == 0);
            if (sectionUpdates == null) {
                sectionUpdates = tryAcquireSectionUpdateSet(chunk, si);
            }
            markLocalUpdate(sectionUpdates, lx, ly, lz);
            if (old != lastOldPoi) {
                lastOldPoi = old;
                oldIsPoi = PointOfInterestTypes.isPointOfInterest(old);
            }
            if (oldIsPoi || poi[id]) {
                world.onBlockChanged(bp.toImmutable(), old, st);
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
            expandBounds(bounds, x, y, z, x, y, z);
        }
        if (changed > 0 && wasEmpty != section.isEmpty()) {
            sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(firstX, firstY, firstZ), section.isEmpty());
        }
        return ((long) changed << 32) | (wrote & 0xFFFFFFFFL);
    }

    private void markSectionForUpdate(int si, int baseX, int baseZ) {
        FabricChunkUpdatePacer.markSectionFull(world, baseX >> 4, baseZ >> 4, si);
    }

    private void trackCellHeightmaps(Heightmap[] heightmaps, boolean[] counts, int lx, int y, int lz, BlockState st) {
        for (int h = 0; h < heightmaps.length; h++) {
            Heightmap map = heightmaps[h];
            if (counts[h]) {
                map.trackUpdate(lx, y, lz, st);
            } else if (map.get(lx, lz) - 1 == y) {
                heightmapsDropped = true;
            }
        }
    }

    private void trackCellLight(WorldChunk chunk, BlockPos.Mutable bp, BlockState old, BlockState st,
                                LightChecks lightChecks, SideEffects.State lighting) {
        trackCellLight(chunk, bp, old, st, lightChecks, lighting, false);
    }

    private void trackCellLight(WorldChunk chunk, BlockPos.Mutable bp, BlockState old, BlockState st,
                                LightChecks lightChecks, SideEffects.State lighting, boolean skipBlock) {
        int lx = bp.getX() & 15, y = bp.getY(), lz = bp.getZ() & 15;
        if (ChunkLightProvider.needsLightUpdate(chunk, bp, old, st)) {
            var sky = chunk.getChunkSkyLight();
            if (sky != null) {
                if (st.isAir() && y + 1 >= sky.get(lx, lz)) {
                    skyDropped = true;
                } else {
                    sky.isSkyLightAccessible(chunk, lx, y, lz);
                }
            }
            queueLightCheck(bp.asLong(), lightChecks, lighting, skipBlock, skyChange(chunk, bp, old, st));
        }
    }

    private void mutateCellInSection(WorldChunk chunk, ChunkSection section, int si,
                                     LightingProvider light,
                                     Heightmap[] heightmaps, boolean[] counts, BlockPos.Mutable bp,
                                     int x, int y, int z, BlockState old, BlockState st, boolean poi,
                                     LightChecks lightChecks, SideEffects.State lighting, boolean lock) {
        int lx = x & 15, lz = z & 15;
        boolean wasEmpty = section.isEmpty();
        section.setBlockState(lx, y & 15, lz, st, lock);
        trackCellHeightmaps(heightmaps, counts, lx, y, lz, st);
        bp.set(x, y, z);
        if (wasEmpty != section.isEmpty()) {
            sectionStatus(light, lighting, lightChecks, chunk, si, bp, section.isEmpty());
        }
        trackCellLight(chunk, bp, old, st, lightChecks, lighting);
        FabricChunkUpdatePacer.markLocalBlock(world, chunk.getPos().x, chunk.getPos().z, si, packLocal(lx, y & 15, lz));
        if (poi) world.onBlockChanged(bp.toImmutable(), old, st);
    }

    private void finishFilledSection(WorldChunk chunk, int si, ChunkSection old, BlockState st,
                                     Heightmap[] heightmaps, LightChecks lightChecks, SideEffects.State lighting,
                                     BlockPos.Mutable bp, boolean updateHeightmaps, boolean deferSectionStatus) {
        ChunkSection filled = new ChunkSection(
            new PalettedContainer<>(net.minecraft.block.Block.STATE_IDS, st, PalettedContainer.PaletteProvider.BLOCK_STATE),
            old.getBiomeContainer());
        chunk.getSectionArray()[si] = filled;
        int bottom = chunk.sectionIndexToCoord(si) << 4, top = bottom + 15;
        if (!deferSectionStatus && old.isEmpty() != filled.isEmpty()) {
            sectionStatus(world.getChunkManager().getLightingProvider(), lighting, lightChecks, chunk, si,
                bp.set(chunk.getPos().getStartX(), bottom, chunk.getPos().getStartZ()), filled.isEmpty());
        }
        if (updateHeightmaps) {
            updateColumnHeightmapsAndSky(chunk, heightmaps, st, bottom, top, bp);
        }
    }

    private void resolveDeferredClearSections(WorldChunk chunk, int cx, int cz, IntArrayList deferredClearSys,
                                              LightingProvider light, LightChecks lightChecks,
                                              SideEffects.State lighting, BlockPos.Mutable bp, boolean mixedAir) {
        if (deferredClearSys == null || deferredClearSys.isEmpty()) {
            return;
        }
        int maxSurfaceY = chunkMaxSkySurfaceY(chunk);
        int baseX = cx << 4, baseZ = cz << 4;
        for (int i = 0; i < deferredClearSys.size(); i++) {
            int sy = deferredClearSys.getInt(i);
            int baseY = sy << 4;
            int si = chunk.getSectionIndex(baseY);
            boolean empty = chunk.getSection(si).isEmpty();
            if (baseY >= maxSurfaceY && (!mixedAir || empty)) {
                VanillaBulkRelighter.markSkyFifteen(world, cx, sy, cz);
            } else {
                if (empty) {
                    sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(baseX, baseY, baseZ), true);
                }
                if (mixedAir) {
                    // A roof or a later write prevents the clear-column shortcut. Check the interior too.
                    lightChecks.addSkyBox(BlockPos.asLong(baseX, baseY, baseZ),
                        BlockPos.asLong(baseX + 15, baseY + 15, baseZ + 15));
                } else {
                    queueUniformSectionLighting(baseX, baseY, baseZ,
                        SectionLightPlan.Mode.SHELL_ONLY, true, lightChecks, lighting, bp);
                }
            }
        }
        deferredClearSys.clear();
    }

    private static int chunkMaxSkySurfaceY(WorldChunk chunk) {
        var sky = chunk.getChunkSkyLight();
        if (sky == null) {
            return Integer.MAX_VALUE;
        }
        int maxSurfaceY = Integer.MIN_VALUE;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int y = sky.get(lx, lz);
                if (y > maxSurfaceY) {
                    maxSurfaceY = y;
                }
            }
        }
        return maxSurfaceY;
    }

    private void updateColumnHeightmapsAndSky(WorldChunk chunk, Heightmap[] heightmaps, BlockState st,
                                              int bottom, int top, BlockPos.Mutable bp) {
        for (int h = 0; h < heightmaps.length; h++) {
            Heightmap map = heightmaps[h];
            boolean counts = HEIGHTMAPS[h].getBlockPredicate().test(st);
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    if (counts) {
                        map.trackUpdate(lx, top, lz, st);
                    } else {
                        int below = map.get(lx, lz) - 1;
                        if (below >= bottom && below <= top) heightmapsDropped = true;
                    }
                }
            }
        }
        var sky = chunk.getChunkSkyLight();
        if (sky == null) return;   // the light engine keeps its own sky surface (ScalableLux)
        if (st.isAir() || (!st.hasSidedTransparency()
                && st.getOpacity(chunk, bp.set(chunk.getPos().getStartX(), bottom, chunk.getPos().getStartZ())) == 0)) {
            skyDropped = true;
            return;
        }
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                sky.isSkyLightAccessible(chunk, lx, top, lz);
                int surface = sky.get(lx, lz);
                if (surface < top) sky.isSkyLightAccessible(chunk, lx, surface <= bottom ? bottom : surface - 1, lz);
            }
        }
    }

    private void writeOneVanilla(long p, int x, int y, int z, Block block, BulkBlockWriter.ChangeSink changes,
                                 BlockEntityActor actor) {
        BlockPos3i pos = new BlockPos3i(x, y, z);
        Block before = changes != null ? worldAccess.getBlock(pos) : null;
        worldAccess.setBlock(pos, block, actor);
        if (changes != null) changes.changed(p, before, block);
    }

    private void rebuildHeightmaps(WorldChunk chunk) {
        if (chunk != null && skyDropped && chunk.getChunkSkyLight() != null) chunk.getChunkSkyLight().refreshSurfaceY(chunk);
        skyDropped = false;
        if (!heightmapsDropped) return;
        heightmapsDropped = false;
        if (chunk != null) Heightmap.populateHeightmaps(chunk, HEIGHTMAP_TYPES);
    }

    private void repathMobs(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        Box around = new Box(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).expand(32);
        for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, around, m -> m.getNavigation().getCurrentPath() != null)) {
            mob.getNavigation().recalculatePath();
        }
    }

    boolean placeFast(BlockPos bp, BlockState state) {
        finishSectionColumn();
        WorldChunk chunk = world.getChunk(bp.getX() >> 4, bp.getZ() >> 4);
        int y = bp.getY();
        ChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        int lx = bp.getX() & 15, ly = y & 15, lz = bp.getZ() & 15;
        BlockState old = section.getBlockState(lx, ly, lz);
        if (old == state) return true;
        if (old.hasBlockEntity() || state.hasBlockEntity()) return false;
        boolean wasEmpty = section.isEmpty();
        section.setBlockState(lx, ly, lz, state);
        for (Heightmap.Type type : HEIGHTMAPS) chunk.getHeightmap(type).trackUpdate(lx, y, lz, state);
        var light = world.getChunkManager().getLightingProvider();
        if (wasEmpty != section.isEmpty()) {
            // ON checks right away (same light cycle, like vanilla); DELAYED sends "empty" with its later checks
            if (section.isEmpty() && effects.get(SideEffects.Effect.LIGHTING) == SideEffects.State.DELAYED) {
                DeferredLighting.addEmptied(world, chunk, chunk.getSectionIndex(y), ChunkSectionPos.toLong(bp));
            } else {
                light.setSectionStatus(bp, section.isEmpty());
            }
        }
        if (ChunkLightProvider.needsLightUpdate(chunk, bp, old, state)) {
            if (chunk.getChunkSkyLight() != null) chunk.getChunkSkyLight().isSkyLightAccessible(chunk, lx, y, lz);
            switch (effects.get(SideEffects.Effect.LIGHTING)) {
                case ON -> light.checkBlock(bp);
                case DELAYED -> DeferredLighting.addLong(world, bp.asLong());
                case OFF -> { }
            }
        }
        if (effects.on(SideEffects.Effect.ENTITY_AI)) {
            world.updateListeners(bp, old, state, net.minecraft.block.Block.NOTIFY_LISTENERS);
        } else {
            world.getChunkManager().markForUpdate(bp);
        }
        if (PointOfInterestTypes.isPointOfInterest(old)
                || PointOfInterestTypes.isPointOfInterest(state)) {
            world.onBlockChanged(bp, old, state);
        }
        chunk.setNeedsSaving(true);
        return true;
    }

    void placeNow(BlockPos bp, BlockState state, NbtCompound beData, String idStr, int flags, BlockEntityActor actor) {
        finishSectionColumn();
        try {
            PlacementPhysics.clearBlockEntityForReplace(world, bp, state);
            boolean hasBeNbt = beData != null && !beData.isEmpty();
            BlockEntity was = hasBeNbt ? world.getBlockEntity(bp) : null;
            // Avoid firing block-update listeners twice when block-entity NBT immediately follows with its own update.
            int initialFlags = hasBeNbt ? (flags & ~net.minecraft.block.Block.NOTIFY_LISTENERS) : flags;
            // false also means "already that block": only a write the world refused is worth a line in the log
            if (!world.setBlockState(bp, state, initialFlags) && world.getBlockState(bp) != state) {
                LOGGER.warn("setBlockState returned false at " + bp + " for " + idStr);
            }
            if (hasBeNbt) {
                BlockEntity be = world.getBlockEntity(bp);
                if (be != null && be == was) {
                    // reading data leaves what it does not name (a chest's name) as it is: start from an empty one
                    world.removeBlockEntity(bp);
                    be = world.getBlockEntity(bp);
                }
                if (be != null) {
                    NbtCompound upgradedNbt = LegacyNbtFixer.fixBlockEntity(beData, idStr);
                    // the block-entity policy, on the modern keys and the type the world actually made
                    BlockEntityWriteGate.Admitted admitted = BlockEntityWriteGate.admit(
                        blockEntityTypeId(be.getType()), upgradedNbt,
                        actor != null ? actor : worldAccess.writeActor());
                    if (!admitted.blocked().isEmpty()) worldAccess.noteBlockEntityBlocked(admitted.blocked().size());
                    be.read(admitted.nbt(), world.getRegistryManager());
                    be.markDirty();
                    world.updateListeners(bp, state, state, net.minecraft.block.Block.NOTIFY_LISTENERS);
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("setBlock failed at " + bp + " for " + idStr, t);
        }
    }
}
