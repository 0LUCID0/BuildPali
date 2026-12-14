package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.logic.protection.LandProtectionGuard;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.ChunkHolderLookupInvoker;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.ChunkHolderUpdatesAccessor;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.LegacyNbtFixer;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import it.unimi.dsi.fastutil.shorts.ShortSet;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerChunkManager;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ChunkHolder;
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
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.LightingProvider;
import net.minecraft.world.poi.PointOfInterestTypes;
import java.util.concurrent.CompletableFuture;

/**
 * Low-level bulk block mutation, section filling, and fast placement engine.
 *
 * <p>Parts: bulk packed-array placement and prepared mixed-section swapping ({@link #writeBulkNow},
 * {@link #applyPreparedMixedSection}), zero-allocation single-block box placement ({@link #fillBoxNow}), thresholded
 * whole-section replacement with pruned lighting and batched section alerts ({@link #fillWholeSection},
 * {@link #finishFilledSection}), optimistic whole-section undo/redo with cell fallback ({@link #revertSectionNow},
 * {@link #applySectionNow}), lighting and heightmap maintenance, and single-block fallback.
 */
class FabricBulkPlacementHelper {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-world-io");
    static final int SECTION_BULK_THRESHOLD = 2048;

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
    private BlockState[] localPaletteScratch = new BlockState[64];

    private boolean heightmapsDropped = false;
    private boolean skyDropped = false;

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
        int bottom = world.getBottomY(), top = world.getTopY();
        SideEffects.State lighting = effects.get(SideEffects.Effect.LIGHTING);
        var light = world.getChunkManager().getLightingProvider();
        var chunks = world.getChunkManager();
        BlockState[] states = new BlockState[palette.length];
        boolean[] carriesData = new boolean[palette.length];
        boolean[] poi = new boolean[palette.length];
        boolean[][] counts = new boolean[palette.length][];
        BlockPos.Mutable bp = new BlockPos.Mutable();
        long chunkKey = Long.MIN_VALUE;
        WorldChunk chunk = null;
        ChunkHolder holder = null;
        boolean chunkChanged = false;
        Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];
        LightChecks lightChecks = new LightChecks();
        long lastSection = Long.MIN_VALUE;
        long[] cells = new long[64];
        BlockState lastOldPoi = null;
        boolean oldIsPoi = false;
        ChunkSection section = null;
        int sectionIndex = Integer.MIN_VALUE;
        BlockState lastOld = null;
        Block lastOldBlock = null;
        int handled = 0, wrote = 0;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        for (int i = from; i < to; i++) {
            handled++;
            long p = positions[i];
            int id = ids[i];
            Block block = id >= 0 && id < palette.length ? palette[id] : null;
            if (block == null) continue;
            int x = PackedPos.unpackX(p), y = PackedPos.unpackY(p), z = PackedPos.unpackZ(p);
            if (y < bottom || y >= top) continue;
            if (protectionGuard.isActive() && !protectionGuard.canModifyAndCount(x, y, z)) continue;
            BlockState st = states[id];
            if (st == null) {
                carriesData[id] = FabricBlockStates.blockEntityNbt(block) != null;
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
            }
            if (carriesData[id]) {
                writeOneVanilla(p, x, y, z, block, changes, actor);
                continue;
            }
            long ck = ChunkPos.toLong(x >> 4, z >> 4);
            if (ck != chunkKey) {
                if (chunkChanged) chunkHelper.recordChunkWritten(chunk, chunkKey);
                rebuildHeightmaps(chunk);
                checkLight(light, chunkKey, lightChecks);
                chunk = world.getChunk(x >> 4, z >> 4);
                chunkKey = ck;
                holder = holderOf(ck);
                chunkChanged = false;
                sectionIndex = Integer.MIN_VALUE;
                for (int h = 0; h < HEIGHTMAPS.length; h++) heightmaps[h] = chunk.getHeightmap(HEIGHTMAPS[h]);
            }
            int si = chunk.getSectionIndex(y);
            if (si != sectionIndex) {
                section = chunk.getSection(si);
                sectionIndex = si;
            }
            long sectionKey = p & PackedPos.SECTION_MASK;
            if (sectionKey != lastSection) {
                lastSection = sectionKey;
                boolean sectionProtected = protectionGuard.isActive()
                    && protectionGuard.mayProtectBox(x & ~15, y & ~15, z & ~15, (x & ~15) + 15, (y & ~15) + 15, (z & ~15) + 15);
                if (!sectionProtected) {
                    int bx = x & ~15, by = y & ~15, bz = z & ~15;
                    FabricMixedSectionBuilder.PreparedSection prep = prepared != null ? prepared.at(i) : null;
                    if (prep != null) {
                        int changed = applyPreparedMixedSection(chunk, si, holder, prep, heightmaps, lightChecks, lighting, changes);
                        if (changed >= 0) {
                            if (changed > 0) {
                                chunkChanged = true;
                                minX = Math.min(minX, bx);
                                minY = Math.min(minY, by);
                                minZ = Math.min(minZ, bz);
                                maxX = Math.max(maxX, bx + 15);
                                maxY = Math.max(maxY, by + 15);
                                maxZ = Math.max(maxZ, bz + 15);
                            }
                            wrote += 4096;
                            handled += 4095;
                            i += 4095;
                            sectionIndex = Integer.MIN_VALUE;
                            continue;
                        }
                    } else if (to - i >= 4096 && !st.hasBlockEntity() && fillsSection(positions, ids, i, cells)) {
                        int changed = fillWholeSection(chunk, si, st, block, bx, by, bz,
                            heightmaps, lightChecks, lighting, changes);
                        if (changed >= 0) {
                            if (changed > 0) {
                                chunkChanged = true;
                                minX = Math.min(minX, bx);
                                minY = Math.min(minY, by);
                                minZ = Math.min(minZ, bz);
                                maxX = Math.max(maxX, bx + 15);
                                maxY = Math.max(maxY, by + 15);
                                maxZ = Math.max(maxZ, bz + 15);
                            }
                            wrote += 4096;
                            handled += 4095;
                            i += 4095;
                            sectionIndex = Integer.MIN_VALUE;
                            continue;
                        }
                    }
                }
            }
            int lx = x & 15, ly = y & 15, lz = z & 15;
            BlockState old = section.getBlockState(lx, ly, lz);
            if (old == st) {
                wrote++;
                continue;
            }
            if (old.hasBlockEntity() || st.hasBlockEntity()) {
                writeOneVanilla(p, x, y, z, block, changes, actor);
                continue;
            }
            boolean wasEmpty = section.isEmpty();
            section.setBlockState(lx, ly, lz, st);
            for (int h = 0; h < heightmaps.length; h++) {
                Heightmap map = heightmaps[h];
                if (counts[id][h]) {
                    map.trackUpdate(lx, y, lz, st);
                } else if (map.get(lx, lz) - 1 == y) {
                    heightmapsDropped = true;
                }
            }
            bp.set(x, y, z);
            if (wasEmpty != section.isEmpty()) sectionStatus(light, lighting, lightChecks, chunk, chunk.getSectionIndex(y), bp, section.isEmpty());
            if (ChunkLightProvider.needsLightUpdate(chunk, bp, old, st)) {
                var sky = chunk.getChunkSkyLight();   // null with a light engine that keeps its own (ScalableLux)
                if (sky != null) {
                    if (st.isAir() && y + 1 >= sky.get(lx, lz)) {
                        skyDropped = true;
                    } else {
                        sky.isSkyLightAccessible(chunk, lx, y, lz);
                    }
                }
                queueLightCheck(bp.asLong(), lightChecks, lighting);
            }
            if (holder != null) holder.markForBlockUpdate(bp); else chunks.markForUpdate(bp);
            if (old != lastOldPoi) {
                lastOldPoi = old;
                oldIsPoi = PointOfInterestTypes.isPointOfInterest(old);
            }
            if (oldIsPoi || poi[id]) {
                world.onBlockChanged(bp.toImmutable(), old, st);
            }
            chunkChanged = true;
            wrote++;
            if (changes != null) {
                if (old != lastOld) {
                    lastOld = old;
                    lastOldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
                }
                changes.changed(p, lastOldBlock, block);
            }
            if (x < minX) minX = x;
            if (y < minY) minY = y;
            if (z < minZ) minZ = z;
            if (x > maxX) maxX = x;
            if (y > maxY) maxY = y;
            if (z > maxZ) maxZ = z;
        }
        if (chunkChanged) chunkHelper.recordChunkWritten(chunk, chunkKey);
        rebuildHeightmaps(chunk);
        checkLight(light, chunkKey, lightChecks);
        worldAccess.addPlaced(wrote);
        if (minX <= maxX && effects.on(SideEffects.Effect.ENTITY_AI)) repathMobs(minX, minY, minZ, maxX, maxY, maxZ);
        return handled;
    }

    int fillBoxNow(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block,
                   BulkBlockWriter.ChangeSink changes, BlockEntityActor actor) {
        int loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);
        int volume = (int) Math.min(Integer.MAX_VALUE,
            (long) (hiX - loX + 1) * (hiY - loY + 1) * (hiZ - loZ + 1));
        if (volume <= 0 || block == null) return 0;

        int bottom = world.getBottomY(), top = world.getTopY();
        int y0 = Math.max(bottom, loY), y1 = Math.min(top - 1, hiY);
        if (y0 > y1) return volume;

        boolean carriesData = FabricBlockStates.blockEntityNbt(block) != null;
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
        var chunks = world.getChunkManager();
        boolean poiTarget = PointOfInterestTypes.isPointOfInterest(st);
        boolean[] counts = new boolean[HEIGHTMAPS.length];
        for (int h = 0; h < HEIGHTMAPS.length; h++) counts[h] = HEIGHTMAPS[h].getBlockPredicate().test(st);
        Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];
        LightChecks lightChecks = new LightChecks();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        BlockState lastOldPoi = null, lastOld = null;
        boolean oldIsPoi = false;
        Block lastOldBlock = null;
        long placedCount = 0L;
        int bMinX = Integer.MAX_VALUE, bMinY = Integer.MAX_VALUE, bMinZ = Integer.MAX_VALUE;
        int bMaxX = Integer.MIN_VALUE, bMaxY = Integer.MIN_VALUE, bMaxZ = Integer.MIN_VALUE;

        int minCx = loX >> 4, maxCx = hiX >> 4;
        int minCz = loZ >> 4, maxCz = hiZ >> 4;
        int minSy = y0 >> 4, maxSy = y1 >> 4;

        for (int cx = minCx; cx <= maxCx; cx++) {
            int cxLo = Math.max(loX, cx << 4), cxHi = Math.min(hiX, (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int czLo = Math.max(loZ, cz << 4), czHi = Math.min(hiZ, (cz << 4) + 15);
                boolean fullXZ = (cxHi - cxLo == 15) && (czHi - czLo == 15);
                long ck = ChunkPos.toLong(cx, cz);
                WorldChunk chunk = world.getChunk(cx, cz);
                ChunkHolder holder = holderOf(ck);
                boolean chunkChanged = false;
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
                            int changed = fillWholeSection(chunk, si, st, block, cx << 4, sy << 4, cz << 4,
                                heightmaps, lightChecks, lighting, changes);
                            if (changed >= 0) {
                                if (changed > 0) {
                                    chunkChanged = true;
                                    int bx = cx << 4, by = sy << 4, bz = cz << 4;
                                    bMinX = Math.min(bMinX, bx);
                                    bMinY = Math.min(bMinY, by);
                                    bMinZ = Math.min(bMinZ, bz);
                                    bMaxX = Math.max(bMaxX, bx + 15);
                                    bMaxY = Math.max(bMaxY, by + 15);
                                    bMaxZ = Math.max(bMaxZ, bz + 15);
                                }
                                placedCount += 4096;
                                continue;
                            }
                        }
                    }
                    ChunkSection section = chunk.getSection(si);
                    for (int x = cxLo; x <= cxHi; x++) {
                        int lx = x & 15;
                        for (int z = czLo; z <= czHi; z++) {
                            int lz = z & 15;
                            for (int y = syLo; y <= syHi; y++) {
                                if (protectionGuard.isActive() && !protectionGuard.canModifyAndCount(x, y, z)) continue;
                                int ly = y & 15;
                                BlockState old = section.getBlockState(lx, ly, lz);
                                if (old == st) {
                                    placedCount++;
                                    continue;
                                }
                                if (old.hasBlockEntity()) {
                                    writeOneVanilla(PackedPos.pack(x, y, z), x, y, z, block, changes, actor);
                                    continue;
                                }
                                boolean wasEmpty = section.isEmpty();
                                section.setBlockState(lx, ly, lz, st);
                                for (int h = 0; h < heightmaps.length; h++) {
                                    Heightmap map = heightmaps[h];
                                    if (counts[h]) {
                                        map.trackUpdate(lx, y, lz, st);
                                    } else if (map.get(lx, lz) - 1 == y) {
                                        heightmapsDropped = true;
                                    }
                                }
                                bp.set(x, y, z);
                                if (wasEmpty != section.isEmpty()) {
                                    sectionStatus(light, lighting, lightChecks, chunk, si, bp, section.isEmpty());
                                }
                                if (ChunkLightProvider.needsLightUpdate(chunk, bp, old, st)) {
                                    var sky = chunk.getChunkSkyLight();
                                    if (sky != null) {
                                        if (st.isAir() && y + 1 >= sky.get(lx, lz)) {
                                            skyDropped = true;
                                        } else {
                                            sky.isSkyLightAccessible(chunk, lx, y, lz);
                                        }
                                    }
                                    queueLightCheck(bp.asLong(), lightChecks, lighting);
                                }
                                if (holder != null) holder.markForBlockUpdate(bp); else chunks.markForUpdate(bp);
                                if (old != lastOldPoi) {
                                    lastOldPoi = old;
                                    oldIsPoi = PointOfInterestTypes.isPointOfInterest(old);
                                }
                                if (oldIsPoi || poiTarget) {
                                    world.onBlockChanged(bp.toImmutable(), old, st);
                                }
                                chunkChanged = true;
                                placedCount++;
                                if (changes != null) {
                                    if (old != lastOld) {
                                        lastOld = old;
                                        lastOldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
                                    }
                                    changes.changed(PackedPos.pack(x, y, z), lastOldBlock, block);
                                }
                                if (x < bMinX) bMinX = x;
                                if (y < bMinY) bMinY = y;
                                if (z < bMinZ) bMinZ = z;
                                if (x > bMaxX) bMaxX = x;
                                if (y > bMaxY) bMaxY = y;
                                if (z > bMaxZ) bMaxZ = z;
                            }
                        }
                    }
                }
                if (chunkChanged) chunkHelper.recordChunkWritten(chunk, ck);
                rebuildHeightmaps(chunk);
                checkLight(light, ck, lightChecks);
            }
        }
        worldAccess.addPlaced(placedCount);
        if (bMinX <= bMaxX && effects.on(SideEffects.Effect.ENTITY_AI)) repathMobs(bMinX, bMinY, bMinZ, bMaxX, bMaxY, bMaxZ);
        return volume;
    }

    /**
     * A section's empty/non-empty status for the light engine. Vanilla sends it and the light check in the same light
     * cycle (both PRE_UPDATE tasks). The batched checks below arrive a cycle later (POST_UPDATE), and a section marked
     * empty in between lost its light data before the removal of its light source ran: the source's light stayed in
     * the neighbouring sections (ghost block light around a glowstone a fast undo removed, 898 cells, saved with the
     * chunk). So "became empty" waits for its checks and goes just before them; "became non-empty" stays immediate.
     */
    private void sectionStatus(LightingProvider light, SideEffects.State lighting, LightChecks checks,
                               WorldChunk chunk, int sectionIndex, BlockPos pos, boolean empty) {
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

    private static void checkLight(LightingProvider light, long chunkKey, LightChecks checks) {
        if (checks.size == 0 && checks.emptiedCount == 0) return;
        final long[] positions = Arrays.copyOf(checks.positions, checks.size);
        final WorldChunk[] emptiedChunks = Arrays.copyOf(checks.emptiedChunks, checks.emptiedCount);
        final int[] emptiedIndex = Arrays.copyOf(checks.emptiedIndex, checks.emptiedCount);
        final long[] emptiedKey = Arrays.copyOf(checks.emptiedKey, checks.emptiedCount);
        checks.size = 0;
        checks.emptiedCount = 0;
        if (!(light instanceof ServerLightingProvider server)) {
            BlockPos.Mutable m = new BlockPos.Mutable();
            for (long p : positions) light.checkBlock(m.set(p));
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
        if (positions.length == 0) {
            sendEmptied.run();
            return;
        }
        if (!enqueueWorks) {
            // a light engine of its own (Moonrise) schedules its work itself: the status and the checks go straight in
            BlockPos.Mutable m = new BlockPos.Mutable();
            sendEmptied.run();
            for (long p : positions) server.checkBlock(m.set(p));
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
            for (long p : positions) server.checkBlock(m.set(p));
            return;
        }
        cycle.thenRun(() -> {
            BlockPos.Mutable m = new BlockPos.Mutable();
            // a PRE_UPDATE task of the next light cycle, whose light updates then take the checks queued below
            sendEmptied.run();
            if (Thread.currentThread() == caller) {
                for (long p : positions) server.checkBlock(m.set(p));
                return;
            }
            var blockLight = server.get(LightType.BLOCK);
            var skyLight = server.get(LightType.SKY);
            for (long p : positions) {
                m.set(p);
                blockLight.checkBlock(m);
                skyLight.checkBlock(m);
            }
        });
    }

    /** Whether the light engine takes tasks for its next cycle (the game's does; Moonrise's throws). */
    private static volatile boolean enqueueWorks = true;

    private static final class LightChecks {
        long[] positions = new long[256];
        int size;
        /** Sections that became empty, sent with the checks (see sectionStatus). */
        WorldChunk[] emptiedChunks = new WorldChunk[8];
        int[] emptiedIndex = new int[8];
        long[] emptiedKey = new long[8];
        int emptiedCount;

        void add(long pos) {
            if (size == positions.length) positions = Arrays.copyOf(positions, size * 2);
            positions[size++] = pos;
        }

        void emptied(WorldChunk chunk, int sectionIndex, long sectionKey) {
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

    private int fillWholeSection(WorldChunk chunk, int si, BlockState st, Block block,
                                 int baseX, int baseY, int baseZ, Heightmap[] heightmaps,
                                 LightChecks lightChecks, SideEffects.State lighting,
                                 BulkBlockWriter.ChangeSink changes) {
        ChunkSection old = chunk.getSection(si);
        if (old.hasAny(BlockState::hasBlockEntity)) return -1;
        if (old.isEmpty() && st.isAir()) return 0;

        BlockPos.Mutable bp = new BlockPos.Mutable();
        ChunkHolder holder = holderOf(chunk.getPos().toLong());
        var chunks = world.getChunkManager();
        boolean poiTarget = PointOfInterestTypes.isPointOfInterest(st);

        BlockState first = old.getBlockState(0, 0, 0);
        if (!old.hasAny(s -> s != first)) {
            if (first == st) return 0;
            if (lighting != SideEffects.State.OFF) {
                bp.set(baseX, baseY, baseZ);
                boolean anyLightDiff = ChunkLightProvider.needsLightUpdate(chunk, bp, first, st);
                boolean internalLight = anyLightDiff && sectionHasInternalLight(chunks.getLightingProvider(), baseX, baseY, baseZ);
                SectionLightPlan.Mode mode = SectionLightPlan.planUniformTarget(
                    lightKindOf(chunk, bp, st), true, lightKindOf(chunk, bp, first), anyLightDiff, internalLight);
                queueUniformSectionLighting(baseX, baseY, baseZ, mode, lightChecks, lighting, bp);
            }
            if (poiTarget || PointOfInterestTypes.isPointOfInterest(first)) {
                notifyPoiSectionUniform(baseX, baseY, baseZ, first, st, bp);
            }
            markSectionForUpdate(holder, chunks, si, baseX, baseY, baseZ, bp);
            if (changes != null) {
                Block oldBlock = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(first, FabricWorldAccess::blockOf);
                changes.sectionChanged(baseX >> 4, baseY >> 4, baseZ >> 4,
                    new Block[]{ oldBlock }, null, block, 4096);
            }
            finishFilledSection(chunk, si, old, st, heightmaps, lightChecks, lighting, bp);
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
            boolean[] palLightDirty = null;
            if (lighting != SideEffects.State.OFF) {
                palLightDirty = new boolean[palSize];
                boolean anyLightDirty = false;
                bp.set(baseX, baseY, baseZ);
                for (int k = 0; k < palSize; k++) {
                    boolean dirty = ChunkLightProvider.needsLightUpdate(chunk, bp, localPaletteScratch[k], st);
                    palLightDirty[k] = dirty;
                    if (dirty) anyLightDirty = true;
                }
                boolean internalLight = anyLightDirty && sectionHasInternalLight(chunks.getLightingProvider(), baseX, baseY, baseZ);
                lightMode = SectionLightPlan.planUniformTarget(
                    lightKindOf(chunk, bp, st), false, SectionLightPlan.LightKind.OTHER, anyLightDirty, internalLight);
            }
            int idx = 0;
            if (poi || lightMode != SectionLightPlan.Mode.NONE) {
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
                                queueLightCheck(bp.asLong(), lightChecks, lighting);
                            }
                            if (poi) world.onBlockChanged(bp.toImmutable(), was, st);
                        }
                    }
                }
            }
            markSectionForUpdate(holder, chunks, si, baseX, baseY, baseZ, bp);
            if (changes != null) {
                Block[] beforeBlocks = new Block[palSize];
                for (int k = 0; k < palSize; k++) {
                    beforeBlocks[k] = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(
                        localPaletteScratch[k], FabricWorldAccess::blockOf);
                }
                changes.sectionChanged(baseX >> 4, baseY >> 4, baseZ >> 4,
                    beforeBlocks, sectionIndexScratch, block, changed);
            }
            finishFilledSection(chunk, si, old, st, heightmaps, lightChecks, lighting, bp);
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
                    mutateCellInSection(chunk, old, si, holder, chunks, light, heightmaps, counts,
                        bp, x, y, z, was, st, poi, lightChecks, lighting);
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

    private int applyPreparedMixedSection(WorldChunk chunk, int si, ChunkHolder holder,
                                          FabricMixedSectionBuilder.PreparedSection prep,
                                          Heightmap[] heightmaps, LightChecks lightChecks,
                                          SideEffects.State lighting, BulkBlockWriter.ChangeSink changes) {
        ChunkSection live = chunk.getSection(si);
        if (live.hasAny(BlockState::hasBlockEntity)) return -1;
        long liveVersion = (live instanceof SectionVersioned v) ? v.buildpali$getSectionVersion() : -1L;
        if (!SectionVersioned.versionMatches(prep.expectedLiveSection, prep.expectedSectionVersion, live, liveVersion)) {
            return -1;
        }

        int[] changedCount = new int[1];
        int palSize = scanLiveSection(live, null, prep.afterStates, prep.afterIndices, changedCount);
        int changed = changedCount[0];
        if (changed == 0) return 0;
        if (changed < SECTION_BULK_THRESHOLD) return -1;

        int bx = prep.sectionX << 4, by = prep.sectionY << 4, bz = prep.sectionZ << 4;
        var chunks = world.getChunkManager();
        var light = chunks.getLightingProvider();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        boolean poi = prep.hasPoi || live.hasAny(PointOfInterestTypes::isPointOfInterest);

        SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.ALL_DIRTY;
        if (lighting != SideEffects.State.OFF && prep.allOpaqueDark
                && !sectionHasInternalLight(light, bx, by, bz)) {
            boolean anyOldDiff = false;
            bp.set(bx, by, bz);
            for (int k = 0; k < palSize; k++) {
                if (lightKindOf(chunk, bp, localPaletteScratch[k]) != SectionLightPlan.LightKind.OPAQUE_DARK) {
                    anyOldDiff = true;
                    break;
                }
            }
            lightMode = anyOldDiff ? SectionLightPlan.Mode.SHELL_ONLY : SectionLightPlan.Mode.NONE;
        }

        if (poi || (lighting != SideEffects.State.OFF && lightMode != SectionLightPlan.Mode.NONE)) {
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                int y = by + ly;
                for (int lz = 0; lz < 16; lz++) {
                    int z = bz + lz;
                    for (int lx = 0; lx < 16; lx++) {
                        BlockState was = localPaletteScratch[sectionIndexScratch[idx] & 0xFFFF];
                        int tid = prep.afterIndices[idx++] & 0xFFFF;
                        BlockState target = prep.afterStates[tid];
                        if (was == target) continue;
                        bp.set(bx + lx, y, z);
                        if (lighting != SideEffects.State.OFF && lightMode != SectionLightPlan.Mode.NONE
                                && (lightMode == SectionLightPlan.Mode.ALL_DIRTY || SectionLightPlan.isShellCell(lx, ly, lz))
                                && ChunkLightProvider.needsLightUpdate(chunk, bp, was, target)) {
                            queueLightCheck(bp.asLong(), lightChecks, lighting);
                        }
                        if (poi) world.onBlockChanged(bp.toImmutable(), was, target);
                    }
                }
            }
        }

        ChunkSection built = new ChunkSection(prep.container, live.getBiomeContainer());
        chunk.getSectionArray()[si] = built;
        markSectionForUpdate(holder, chunks, si, bx, by, bz, bp);
        if (live.isEmpty() != built.isEmpty()) {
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
            changes.sectionChangedMixed(prep.sectionX, prep.sectionY, prep.sectionZ,
                beforeBlocks, sectionIndexScratch, prep.afterPalette, prep.afterIndices, changed);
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
        WorldChunk chunk = world.getChunk(sectionX, sectionZ);
        int si = chunk.getSectionIndex(by);
        ChunkSection live = chunk.getSection(si);
        ChunkHolder holder = holderOf(ck);
        var chunks = world.getChunkManager();
        var light = chunks.getLightingProvider();
        SideEffects.State lighting = effects.get(SideEffects.Effect.LIGHTING);
        Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];
        for (int h = 0; h < HEIGHTMAPS.length; h++) heightmaps[h] = chunk.getHeightmap(HEIGHTMAPS[h]);
        LightChecks lightChecks = new LightChecks();
        BlockPos.Mutable bp = new BlockPos.Mutable();

        boolean sectionProtected = protectionGuard.isActive()
            && protectionGuard.mayProtectBox(bx, by, bz, bx + 15, by + 15, bz + 15);
        long changed = 0L;

        if (!sectionProtected && !toHasBe && !live.hasAny(BlockState::hasBlockEntity)
                && sectionMatches(live, fromStates, fromIndices)) {
            if (toIndices == null) {
                BlockState target = toStates[0];
                if (fromIndices == null) {
                    BlockState was = fromStates[0];
                    if (was == target) return;
                    changed = 4096;
                    if (lighting != SideEffects.State.OFF) {
                        bp.set(bx, by, bz);
                        boolean anyLightDiff = ChunkLightProvider.needsLightUpdate(chunk, bp, was, target);
                        boolean internalLight = anyLightDiff && sectionHasInternalLight(light, bx, by, bz);
                        SectionLightPlan.Mode mode = SectionLightPlan.planUniformTarget(
                            lightKindOf(chunk, bp, target), true, lightKindOf(chunk, bp, was), anyLightDiff, internalLight);
                        queueUniformSectionLighting(bx, by, bz, mode, lightChecks, lighting, bp);
                    }
                    if (PointOfInterestTypes.isPointOfInterest(target) || PointOfInterestTypes.isPointOfInterest(was)) {
                        notifyPoiSectionUniform(bx, by, bz, was, target, bp);
                    }
                    markSectionForUpdate(holder, chunks, si, bx, by, bz, bp);
                    finishFilledSection(chunk, si, live, target, heightmaps, lightChecks, lighting, bp);
                } else {
                    boolean poi = PointOfInterestTypes.isPointOfInterest(target)
                        || live.hasAny(PointOfInterestTypes::isPointOfInterest);
                    SectionLightPlan.Mode lightMode = SectionLightPlan.Mode.NONE;
                    boolean[] fromLightDirty = null;
                    if (lighting != SideEffects.State.OFF) {
                        fromLightDirty = new boolean[fromStates.length];
                        boolean anyLightDirty = false;
                        bp.set(bx, by, bz);
                        for (int k = 0; k < fromStates.length; k++) {
                            boolean dirty = ChunkLightProvider.needsLightUpdate(chunk, bp, fromStates[k], target);
                            fromLightDirty[k] = dirty;
                            if (dirty) anyLightDirty = true;
                        }
                        boolean internalLight = anyLightDirty && sectionHasInternalLight(light, bx, by, bz);
                        lightMode = SectionLightPlan.planUniformTarget(
                            lightKindOf(chunk, bp, target), false, SectionLightPlan.LightKind.OTHER, anyLightDirty, internalLight);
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
                                        queueLightCheck(bp.asLong(), lightChecks, lighting);
                                    }
                                    if (poi) world.onBlockChanged(bp.toImmutable(), was, target);
                                }
                            }
                        }
                    }
                    if (changed > 0) {
                        markSectionForUpdate(holder, chunks, si, bx, by, bz, bp);
                        finishFilledSection(chunk, si, live, target, heightmaps, lightChecks, lighting, bp);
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
                if (uniformFrom && lighting != SideEffects.State.OFF) {
                    toLightDirtyUniform = new boolean[toStates.length];
                    bp.set(bx, by, bz);
                    for (int k = 0; k < toStates.length; k++) {
                        toLightDirtyUniform[k] = ChunkLightProvider.needsLightUpdate(chunk, bp, fromStates[0], toStates[k]);
                    }
                }
                int idx = 0;
                for (int ly = 0; ly < 16; ly++) {
                    int y = by + ly;
                    for (int lz = 0; lz < 16; lz++) {
                        int z = bz + lz;
                        for (int lx = 0; lx < 16; lx++) {
                            int tid = toIndices[idx++] & 0xFFFF;
                            BlockState target = toStates[tid];
                            if (!target.isAir()) {
                                restored.setBlockState(lx, ly, lz, target);
                            }
                            BlockState was = uniformFrom ? fromStates[0] : fromStates[fromIndices[idx - 1] & 0xFFFF];
                            if (was == target) continue;
                            changed++;
                            boolean needLight = lighting != SideEffects.State.OFF && (uniformFrom
                                ? toLightDirtyUniform[tid]
                                : ChunkLightProvider.needsLightUpdate(chunk, bp.set(bx + lx, y, z), was, target));
                            boolean needPoi = checkPoi && (poiLive || toPoi[tid]);
                            if (needLight || needPoi) {
                                bp.set(bx + lx, y, z);
                                if (needLight) queueLightCheck(bp.asLong(), lightChecks, lighting);
                                if (needPoi) world.onBlockChanged(bp.toImmutable(), was, target);
                            }
                        }
                    }
                }
                if (changed > 0) {
                    chunk.getSectionArray()[si] = restored;
                    markSectionForUpdate(holder, chunks, si, bx, by, bz, bp);
                    if (live.isEmpty() != restored.isEmpty()) {
                        sectionStatus(light, lighting, lightChecks, chunk, si, bp.set(bx, by, bz), restored.isEmpty());
                    }
                    heightmapsDropped = true;
                    skyDropped = true;
                }
            }
            if (changed > 0) {
                chunkHelper.recordChunkWritten(chunk, ck);
                rebuildHeightmaps(chunk);
                checkLight(light, ck, lightChecks);
                worldAccess.addPlaced(changed);
                EditEvents.sectionReplaced(worldAccess.getWorldName(), sectionX, sectionY, sectionZ, (int) changed);
                if (effects.on(SideEffects.Effect.ENTITY_AI)) repathMobs(bx, by, bz, bx + 15, by + 15, bz + 15);
            }
            return;
        }

        // Cell-level fallback (section modified externally, protected, or holds block entities).
        boolean[] counts = new boolean[HEIGHTMAPS.length];
        boolean[] lastCountedTarget = null;
        BlockState lastToState = null;
        int yStart = revert ? 15 : 0, yEnd = revert ? -1 : 16, yStep = revert ? -1 : 1;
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
                        writeOneVanilla(PackedPos.pack(x, y, z), x, y, z, toBlock, null, actor);
                        continue;
                    }
                    if (target != lastToState) {
                        lastToState = target;
                        for (int h = 0; h < HEIGHTMAPS.length; h++) counts[h] = HEIGHTMAPS[h].getBlockPredicate().test(target);
                        lastCountedTarget = counts;
                    }
                    boolean poi = PointOfInterestTypes.isPointOfInterest(cur) || PointOfInterestTypes.isPointOfInterest(target);
                    mutateCellInSection(chunk, live, si, holder, chunks, light, heightmaps, lastCountedTarget,
                        bp, x, y, z, cur, target, poi, lightChecks, lighting);
                    changed++;
                }
            }
        }
        if (changed > 0) {
            chunkHelper.recordChunkWritten(chunk, ck);
            rebuildHeightmaps(chunk);
            checkLight(light, ck, lightChecks);
            worldAccess.addPlaced(changed);
            if (effects.on(SideEffects.Effect.ENTITY_AI)) repathMobs(bx, by, bz, bx + 15, by + 15, bz + 15);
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
            boolean carriesData = FabricBlockStates.blockEntityNbt(b) != null;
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

    private void queueLightCheck(long packedBlockPos, LightChecks lightChecks, SideEffects.State lighting) {
        if (lighting == SideEffects.State.ON) {
            lightChecks.add(packedBlockPos);
        } else if (lighting == SideEffects.State.DELAYED) {
            DeferredLighting.addLong(world, packedBlockPos);
        }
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

    private void queueUniformSectionLighting(int baseX, int baseY, int baseZ, SectionLightPlan.Mode mode,
                                             LightChecks lightChecks, SideEffects.State lighting, BlockPos.Mutable bp) {
        if (lighting == SideEffects.State.OFF || mode == SectionLightPlan.Mode.NONE) {
            return;
        }
        if (mode == SectionLightPlan.Mode.SHELL_ONLY) {
            for (int ly = 0; ly < 16; ly++) {
                boolean yEdge = ly == 0 || ly == 15;
                int y = baseY + ly;
                for (int lz = 0; lz < 16; lz++) {
                    int z = baseZ + lz;
                    if (yEdge || lz == 0 || lz == 15) {
                        for (int lx = 0; lx < 16; lx++) {
                            queueLightCheck(bp.set(baseX + lx, y, z).asLong(), lightChecks, lighting);
                        }
                    } else {
                        queueLightCheck(bp.set(baseX, y, z).asLong(), lightChecks, lighting);
                        queueLightCheck(bp.set(baseX + 15, y, z).asLong(), lightChecks, lighting);
                    }
                }
            }
            return;
        }
        for (int ly = 0; ly < 16; ly++) {
            int y = baseY + ly;
            for (int lz = 0; lz < 16; lz++) {
                int z = baseZ + lz;
                for (int lx = 0; lx < 16; lx++) {
                    queueLightCheck(bp.set(baseX + lx, y, z).asLong(), lightChecks, lighting);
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

    private void markSectionForUpdate(ChunkHolder holder, ServerChunkManager chunks, int si,
                                      int baseX, int baseY, int baseZ, BlockPos.Mutable bp) {
        if (holder instanceof ChunkHolderUpdatesAccessor acc) {
            ShortSet[] bySection = acc.buildpali$getBlockUpdatesBySection();
            if (bySection != null && si >= 0 && si < bySection.length) {
                bySection[si] = FullSectionShortSet.INSTANCE;
                acc.buildpali$setPendingBlockUpdates(true);
                return;
            }
        }
        for (int ly = 0; ly < 16; ly++) {
            int y = baseY + ly;
            for (int lz = 0; lz < 16; lz++) {
                int z = baseZ + lz;
                for (int lx = 0; lx < 16; lx++) {
                    bp.set(baseX + lx, y, z);
                    if (holder != null) holder.markForBlockUpdate(bp); else chunks.markForUpdate(bp);
                }
            }
        }
    }

    private void mutateCellInSection(WorldChunk chunk, ChunkSection section, int si, ChunkHolder holder,
                                     ServerChunkManager chunks, LightingProvider light,
                                     Heightmap[] heightmaps, boolean[] counts, BlockPos.Mutable bp,
                                     int x, int y, int z, BlockState old, BlockState st, boolean poi,
                                     LightChecks lightChecks, SideEffects.State lighting) {
        int lx = x & 15, lz = z & 15;
        boolean wasEmpty = section.isEmpty();
        section.setBlockState(lx, y & 15, lz, st);
        for (int h = 0; h < heightmaps.length; h++) {
            Heightmap map = heightmaps[h];
            if (counts[h]) {
                map.trackUpdate(lx, y, lz, st);
            } else if (map.get(lx, lz) - 1 == y) {
                heightmapsDropped = true;
            }
        }
        bp.set(x, y, z);
        if (wasEmpty != section.isEmpty()) {
            sectionStatus(light, lighting, lightChecks, chunk, si, bp, section.isEmpty());
        }
        if (ChunkLightProvider.needsLightUpdate(chunk, bp, old, st)) {
            var sky = chunk.getChunkSkyLight();
            if (sky != null) {
                if (st.isAir() && y + 1 >= sky.get(lx, lz)) {
                    skyDropped = true;
                } else {
                    sky.isSkyLightAccessible(chunk, lx, y, lz);
                }
            }
            queueLightCheck(bp.asLong(), lightChecks, lighting);
        }
        if (holder != null) holder.markForBlockUpdate(bp); else chunks.markForUpdate(bp);
        if (poi) world.onBlockChanged(bp.toImmutable(), old, st);
    }

    private void finishFilledSection(WorldChunk chunk, int si, ChunkSection old, BlockState st,
                                     Heightmap[] heightmaps, LightChecks lightChecks, SideEffects.State lighting,
                                     BlockPos.Mutable bp) {
        ChunkSection filled = new ChunkSection(
            new PalettedContainer<>(net.minecraft.block.Block.STATE_IDS, st, PalettedContainer.PaletteProvider.BLOCK_STATE),
            old.getBiomeContainer());
        chunk.getSectionArray()[si] = filled;
        int bottom = chunk.sectionIndexToCoord(si) << 4, top = bottom + 15;
        if (old.isEmpty() != filled.isEmpty()) {
            sectionStatus(world.getChunkManager().getLightingProvider(), lighting, lightChecks, chunk, si,
                bp.set(chunk.getPos().getStartX(), bottom, chunk.getPos().getStartZ()), filled.isEmpty());
        }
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

    private ChunkHolder holderOf(long chunkKey) {
        try {
            return ((ChunkHolderLookupInvoker) world.getChunkManager())
                .buildpali$getChunkHolder(chunkKey);
        } catch (Throwable t) {
            return null;
        }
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
        try {
            PlacementPhysics.clearBlockEntityForReplace(world, bp, state);
            if (!world.setBlockState(bp, state, flags)) {
                LOGGER.warn("setBlockState returned false at " + bp + " for " + idStr);
            }
            if (beData != null && !beData.isEmpty()) {
                BlockEntity be = world.getBlockEntity(bp);
                if (be != null) {
                    NbtCompound upgradedNbt = LegacyNbtFixer.fixBlockEntity(beData, idStr);
                    // the block-entity policy, on the modern keys and the type the world actually made
                    BlockEntityWriteGate.Admitted admitted = BlockEntityWriteGate.admit(
                        String.valueOf(Registries.BLOCK_ENTITY_TYPE.getId(be.getType())), upgradedNbt,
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
