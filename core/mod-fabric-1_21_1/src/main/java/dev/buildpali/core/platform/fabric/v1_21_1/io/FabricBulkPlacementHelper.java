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
    static final int UNIFORM_BOX_HISTORY_THRESHOLD = 4096 * Short.BYTES / Long.BYTES;

    static final Heightmap.Type[] HEIGHTMAPS = {
        Heightmap.Type.MOTION_BLOCKING, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
        Heightmap.Type.OCEAN_FLOOR, Heightmap.Type.WORLD_SURFACE
    };
    private static final Set<Heightmap.Type> HEIGHTMAP_TYPES = EnumSet.copyOf(List.of(HEIGHTMAPS));

    final FabricWorldAccess worldAccess;
    final ServerWorld world;
    final SideEffects.Settings effects;
    final FabricChunkAccessHelper chunkHelper;
    final LandProtectionGuard protectionGuard;

    final short[] sectionIndexScratch = new short[4096];
    final byte[] partialColMaxLyScratch = new byte[256];
    BlockState[] localPaletteScratch = new BlockState[64];

    boolean heightmapsDropped = false;
    boolean skyDropped = false;

    // Fast section undo/redo finishes a chunk column once (heightmaps, sky surface, light, mob paths), not per section:
    // the column's sections arrive one queued write each, and a full heightmap rebuild per section cost more than the
    // section swap itself. Server thread only; finishSectionColumn() runs before any other write and at each drain end.
    WorldChunk pendingColumnChunk;
    final LightChecks pendingColumnLight = new LightChecks();
    boolean pendingColumnHeightmaps, pendingColumnSky;
    final IntArrayList pendingColumnClearSys = new IntArrayList(8);
    final IntArrayList pendingMixedAir = new IntArrayList();
    final int[] pendingColumnBounds = emptyBounds();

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
        return BoxReplaceHelper.replaceBoxNow(this, minX, minY, minZ, maxX, maxY, maxZ, fromBlockId, toBlock, changes, actor);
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
    boolean useStarlightRelight(SideEffects.State lighting) {
        return ChunkLightingDispatcher.useStarlightRelight(world, lighting);
    }

    void sectionStatus(LightingProvider light, SideEffects.State lighting, LightChecks checks,
                       WorldChunk chunk, int sectionIndex, BlockPos pos, boolean empty) {
        ChunkLightingDispatcher.sectionStatus(world, light, lighting, checks, chunk, sectionIndex, pos, empty);
    }

    void checkLight(LightingProvider light, long chunkKey, LightChecks checks) {
        ChunkLightingDispatcher.checkLight(world, light, chunkKey, checks);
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

    int fillWholeSection(WorldChunk chunk, int si, BlockPos.Mutable bp,
                         BlockState st, Block block, int baseX, int baseY, int baseZ,
                         Heightmap[] heightmaps, LightChecks lightChecks, SideEffects.State lighting,
                         BulkBlockWriter.ChangeSink changes, boolean updateHeightmaps,
                         boolean markClientUpdate, IntArrayList deferredClearSys) {
        return WholeSectionWriter.fillWholeSection(this, chunk, si, bp, st, block, baseX, baseY, baseZ,
            heightmaps, lightChecks, lighting, changes, updateHeightmaps, markClientUpdate, deferredClearSys);
    }

    private int applyPreparedMixedSection(WorldChunk chunk, int si,
                                          FabricMixedSectionBuilder.PreparedSection prep,
                                          LightChecks lightChecks,
                                          SideEffects.State lighting, BulkBlockWriter.ChangeSink changes) {
        return WholeSectionWriter.applyPreparedMixedSection(this, chunk, si, prep, lightChecks, lighting, changes);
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
        SectionRestoreHelper.restoreSectionNow(this, revert, sectionX, sectionY, sectionZ,
            beforePalette, beforeIndicesOrNull, afterPalette, afterIndicesOrNull, actor);
    }

    private static boolean resolvePaletteStates(Block[] palette, BlockState[] statesOut,
                                                boolean[] hasBeOut, BlockPos3i pos) {
        return BulkSectionUtils.resolvePaletteStates(palette, statesOut, hasBeOut, pos);
    }

    private static boolean sectionMatches(ChunkSection live, BlockState[] expectedStates, short[] expectedIndicesOrNull) {
        return BulkSectionUtils.sectionMatches(live, expectedStates, expectedIndicesOrNull);
    }

    /** What a cell's change does to the sky light: it got an opaque block, or a clear one in place of an opaque one. */
    enum SkyChange { COVERS, OPENS, OTHER }

    void queueLightCheck(long packedBlockPos, LightChecks lightChecks, SideEffects.State lighting,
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
        return SectionLightAnalysis.skyChange(chunk, bp, old, st);
    }

    void queueLightCheck(long packedBlockPos, LightChecks lightChecks, SideEffects.State lighting,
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
        return SectionLightAnalysis.hasAnyLuminance(states, len);
    }

    static boolean sectionAndNeighborsBlockLightZero(LightingProvider light, int cx, int sy, int cz) {
        return SectionLightAnalysis.sectionAndNeighborsBlockLightZero(light, cx, sy, cz);
    }

    private static SectionLightPlan.LightKind lightKindOf(WorldChunk chunk, BlockPos.Mutable bp, BlockState st) {
        return SectionLightAnalysis.lightKindOf(chunk, bp, st);
    }

    boolean sectionHasInternalLight(LightingProvider light, int baseX, int baseY, int baseZ) {
        return SectionLightAnalysis.sectionHasInternalLight(light, baseX, baseY, baseZ);
    }

    /** Returns whether the bulk relighter will issue section status along with the sky update. */
    boolean scheduleUniformLight(LightingProvider light, WorldChunk chunk, BlockPos.Mutable bp,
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

    void notifyPoiSectionUniform(int baseX, int baseY, int baseZ, BlockState was, BlockState target,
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
        return BulkSectionUtils.packLocal(lx, ly, lz);
    }

    private static int[] emptyBounds() {
        return BulkSectionUtils.emptyBounds();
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
        BulkSectionUtils.expandBounds(bounds, minX, minY, minZ, maxX, maxY, maxZ);
    }

    static BlockState resolveBlockMeta(int id, Block block, int x, int y, int z,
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
        return SectionLightAnalysis.commonLightKind(chunk, bp, states, count);
    }

    ChunkUpdatePacer.SectionDelta tryAcquireSectionUpdateSet(WorldChunk chunk, int si) {
        return FabricChunkUpdatePacer.acquireSectionDelta(world, chunk.getPos().x, chunk.getPos().z, si);
    }

    void markLocalUpdate(ChunkUpdatePacer.SectionDelta sectionUpdates, int lx, int ly, int lz) {
        sectionUpdates.addLocal(packLocal(lx, ly, lz));
    }

    private long fillPartialSectionBox(WorldChunk chunk, ChunkSection section, int si,
                                       LightingProvider light, Heightmap[] heightmaps,
                                       LightChecks lightChecks, SideEffects.State lighting, Block block, BlockState st,
                                       boolean poiTarget, boolean[] counts, int cx, int sy, int cz,
                                       int cxLo, int cxHi, int syLo, int syHi, int czLo, int czHi,
                                       BulkBlockWriter.ChangeSink changes, BlockEntityActor actor,
                                       BlockPos.Mutable bp, int[] bounds) {
        return PartialSectionFiller.fillPartialSectionBox(this, chunk, section, si, light, heightmaps, lightChecks, lighting,
            block, st, poiTarget, counts, cx, sy, cz, cxLo, cxHi, syLo, syHi, czLo, czHi, changes, actor, bp, bounds);
    }

    /**
     * A section's blocks: {@code first} everywhere, {@code target} in the box. Delegates to {@link PartialSectionFiller}.
     */
    static PalettedContainer<BlockState> partialContainer(BlockState first, BlockState target,
                                                          int x0, int y0, int z0, int x1, int y1, int z1) {
        return PartialSectionFiller.partialContainer(first, target, x0, y0, z0, x1, y1, z1);
    }

    private long writeSectionRun(WorldChunk chunk, ChunkSection section, int si,
                               LightingProvider light, Heightmap[] heightmaps, int minHmY,
                               LightChecks lightChecks, SideEffects.State lighting, long[] positions, int[] ids,
                               Block[] palette, BlockState[] states, boolean[] carriesData, boolean[] poi,
                               boolean[][] counts, int runStart, int runEnd, int bx, int by, int bz,
                               int bottom, int top, boolean sectionProtected, BulkBlockWriter.ChangeSink changes,
                               BlockEntityActor actor, BlockPos.Mutable bp, int[] bounds) {
        return SectionRunWriter.writeSectionRun(this, chunk, section, si, light, heightmaps, minHmY, lightChecks, lighting,
            positions, ids, palette, states, carriesData, poi, counts, runStart, runEnd, bx, by, bz,
            bottom, top, sectionProtected, changes, actor, bp, bounds);
    }

    private static int minHeightmapY(Heightmap[] heightmaps) {
        return BulkSectionUtils.minHeightmapY(heightmaps);
    }

    private static boolean allHeightmapsCount(boolean[] counts) {
        return BulkSectionUtils.allHeightmapsCount(counts);
    }

    void markSectionForUpdate(int si, int baseX, int baseZ) {
        FabricChunkUpdatePacer.markSectionFull(world, baseX >> 4, baseZ >> 4, si);
    }

    void trackCellHeightmaps(Heightmap[] heightmaps, boolean[] counts, int lx, int y, int lz, BlockState st) {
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

    void trackCellLight(WorldChunk chunk, BlockPos.Mutable bp, BlockState old, BlockState st,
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

    void mutateCellInSection(WorldChunk chunk, ChunkSection section, int si,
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

    void finishFilledSection(WorldChunk chunk, int si, ChunkSection old, BlockState st,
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

    void resolveDeferredClearSections(WorldChunk chunk, int cx, int cz, IntArrayList deferredClearSys,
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
        return BulkSectionUtils.chunkMaxSkySurfaceY(chunk);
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

    void writeOneVanilla(long p, int x, int y, int z, Block block, BulkBlockWriter.ChangeSink changes,
                                 BlockEntityActor actor) {
        BlockPos3i pos = new BlockPos3i(x, y, z);
        Block before = changes != null ? worldAccess.getBlock(pos) : null;
        worldAccess.setBlock(pos, block, actor);
        if (changes == null) return;
        if (!BulkBlockWriter.sameBlock(before, block)) changes.changed(p, before, block);
        else if (changes.wantsKept(x, y, z, x, y, z)) changes.kept(p, before);
    }

    void rebuildHeightmaps(WorldChunk chunk) {
        if (chunk != null && skyDropped && chunk.getChunkSkyLight() != null) chunk.getChunkSkyLight().refreshSurfaceY(chunk);
        skyDropped = false;
        if (!heightmapsDropped) return;
        heightmapsDropped = false;
        if (chunk != null) Heightmap.populateHeightmaps(chunk, HEIGHTMAP_TYPES);
    }

    void repathMobs(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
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
