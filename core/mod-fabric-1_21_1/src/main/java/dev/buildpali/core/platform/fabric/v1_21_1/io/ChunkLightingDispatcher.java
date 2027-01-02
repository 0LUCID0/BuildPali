package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import net.minecraft.server.world.ServerLightingProvider;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Dispatches accumulated chunk light checks and section-status updates to Starlight, Moonrise, or vanilla relighters.
 */
final class ChunkLightingDispatcher {

    /** Whether the light engine takes tasks for its next cycle (the game's does; Moonrise's throws). */
    private static volatile boolean enqueueWorks = true;

    /** Covered cells from which a chunk's shadow is zeroed whole: below it, that pass costs more than their checks. */
    private static final int ROOF_CHUNK_CELLS = 1024;

    /** Reopened cells from which a chunk's columns are lit whole, by the same measure. */
    private static final int OPEN_CHUNK_CELLS = 1024;

    private ChunkLightingDispatcher() {}

    static boolean useStarlightRelight(ServerWorld world, SideEffects.State lighting) {
        return lighting != SideEffects.State.OFF && StarlightChunkRelighter.isAvailable(world);
    }

    static void sectionStatus(ServerWorld world, LightingProvider light, SideEffects.State lighting, LightChecks checks,
                              WorldChunk chunk, int sectionIndex, BlockPos pos, boolean empty) {
        if (useStarlightRelight(world, lighting)) {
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

    static void checkLight(ServerWorld world, LightingProvider light, long chunkKey, LightChecks checks) {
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
            LightChecks.checkCombinedLight(light, m, skyBoxes, boxSize, skyPositions, blockPositions);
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
                if (boxSize > 0) LightChecks.checkSkyBoxes(skyBoxes, boxSize, m, skyLight::checkBlock);
                for (long p : skyPositions) skyLight.checkBlock(m.set(p));
                for (long p : blockPositions) blockLight.checkBlock(m.set(p));
            }
            return;
        }
        if (VanillaBulkRelighter.isEligible(world, SideEffects.State.ON)) {
            // Checked in the relighter's pass, after the shadow under a new roof is pre-zeroed.
            int cells = LightChecks.cellCount(skyBoxes, boxSize) + skyPositions.length + roofPositions.length + openPositions.length
                + blockPositions.length;
            VanillaBulkRelighter.deferChecks(world, chunkKey, roofOnly, cells, (srv, lightThread, skyKeep, roofKeep, openKeep) -> {
                BlockPos.Mutable m = new BlockPos.Mutable();
                sendEmptied.run();
                if (!lightThread) {
                    LightChecks.checkCombinedLight(srv, m, skyBoxes, boxSize, skyPositions, blockPositions);
                    for (long p : roofPositions) srv.checkBlock(m.set(p));
                    for (long p : openPositions) srv.checkBlock(m.set(p));
                    return;
                }
                var skyLight = srv.get(LightType.SKY);
                var blockLight = srv.get(LightType.BLOCK);
                Consumer<BlockPos> skyCheck = skyKeep == null ? skyLight::checkBlock
                    : p -> { if (skyKeep.keep(p.getX(), p.getY(), p.getZ())) skyLight.checkBlock(p); };
                if (boxSize > 0) LightChecks.checkSkyBoxes(skyBoxes, boxSize, m, skyCheck);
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
            LightChecks.checkCombinedLight(server, m, skyBoxes, boxSize, skyPositions, blockPositions);
            return;
        }
        cycle.thenRun(() -> {
            BlockPos.Mutable m = new BlockPos.Mutable();
            // a PRE_UPDATE task of the next light cycle, whose light updates then take the checks queued below
            sendEmptied.run();
            if (Thread.currentThread() == caller) {
                LightChecks.checkCombinedLight(server, m, skyBoxes, boxSize, skyPositions, blockPositions);
                return;
            }
            var blockLight = server.get(LightType.BLOCK);
            var skyLight = server.get(LightType.SKY);
            if (boxSize > 0) LightChecks.checkSkyBoxes(skyBoxes, boxSize, m, skyLight::checkBlock);
            for (long p : skyPositions) {
                skyLight.checkBlock(m.set(p));
            }
            for (long p : blockPositions) {
                blockLight.checkBlock(m.set(p));
            }
        });
    }
}
