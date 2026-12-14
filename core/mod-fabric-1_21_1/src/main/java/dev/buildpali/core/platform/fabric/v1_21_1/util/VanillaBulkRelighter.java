package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.ChunkHolderLookupInvoker;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerLightingProvider;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Coalesces uniform opaque and open-sky section fills for pure Vanilla servers via official sky-nibble enqueueing.
 */
public final class VanillaBulkRelighter {

    private static final class WorldState {
        final LongOpenHashSet opaqueZero = new LongOpenHashSet();
        final LongOpenHashSet skyFifteen = new LongOpenHashSet();
        long lastWriteTick;
        final AtomicInteger inFlight = new AtomicInteger();
    }

    private static final Map<ServerWorld, WorldState> STATES = new WeakHashMap<>();

    private VanillaBulkRelighter() {}

    /** Registers tick flush and server shutdown hooks. */
    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(VanillaBulkRelighter::onEndServerTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAll());
    }

    /** Returns whether {@code world} uses pure Vanilla sky lighting eligible for coalesced section enqueueing. */
    public static boolean isEligible(ServerWorld world, SideEffects.State lighting) {
        if (world == null || lighting != SideEffects.State.ON) {
            return false;
        }
        if (StarlightChunkRelighter.isAvailable(world) || !world.getDimension().hasSkyLight()) {
            return false;
        }
        return world.getChunkManager().getLightingProvider() instanceof ServerLightingProvider;
    }

    /** Marks a uniform zero-block-light opaque section as sky-light 0 and removes any prior sky-15 mark. */
    public static synchronized void markOpaqueZero(ServerWorld world, int cx, int sy, int cz) {
        if (world == null) {
            return;
        }
        long key = ChunkSectionPos.asLong(cx, sy, cz);
        WorldState state = STATES.computeIfAbsent(world, ignored -> new WorldState());
        state.skyFifteen.remove(key);
        state.opaqueZero.add(key);
        state.lastWriteTick = currentTick(world);
    }

    /** Marks a uniform open-sky section strictly above the chunk's sky surface as sky-light 15. */
    public static synchronized void markSkyFifteen(ServerWorld world, int cx, int sy, int cz) {
        if (world == null) {
            return;
        }
        long key = ChunkSectionPos.asLong(cx, sy, cz);
        WorldState state = STATES.computeIfAbsent(world, ignored -> new WorldState());
        state.opaqueZero.remove(key);
        state.skyFifteen.add(key);
        state.lastWriteTick = currentTick(world);
    }

    /** Returns whether {@code world} has queued Vanilla bulk sections or in-flight boundary checks. */
    public static synchronized boolean hasPending(ServerWorld world) {
        if (world == null) {
            return false;
        }
        WorldState state = STATES.get(world);
        return state != null
            && (!state.opaqueZero.isEmpty() || !state.skyFifteen.isEmpty() || state.inFlight.get() > 0);
    }

    /** Clears all per-world Vanilla bulk-relight queues. */
    public static synchronized void clearAll() {
        STATES.clear();
    }

    /**
     * Collects deduplicated outside face-neighbor block positions (grouped by neighbor chunk key) for every
     * section face not bordered by another section in {@code sections}.
     */
    static Map<Long, LongArrayList> collectOutsideFaceCells(LongSet sections, int minWorldY, int maxWorldY) {
        if (sections == null || sections.isEmpty()) {
            return Map.of();
        }
        Map<Long, LongOpenHashSet> byChunkSet = new HashMap<>();
        LongIterator it = sections.iterator();
        while (it.hasNext()) {
            long secKey = it.nextLong();
            int cx = ChunkSectionPos.unpackX(secKey);
            int sy = ChunkSectionPos.unpackY(secKey);
            int cz = ChunkSectionPos.unpackZ(secKey);
            int bx = cx << 4;
            int by = sy << 4;
            int bz = cz << 4;
            int yLo = Math.max(minWorldY, by);
            int yHi = Math.min(maxWorldY, by + 15);
            if (yLo > yHi) {
                continue;
            }

            if (!sections.contains(ChunkSectionPos.asLong(cx - 1, sy, cz))) {
                LongOpenHashSet dst = chunkSet(byChunkSet, cx - 1, cz);
                int ox = bx - 1;
                for (int y = yLo; y <= yHi; y++) {
                    for (int z = bz; z <= bz + 15; z++) {
                        dst.add(BlockPos.asLong(ox, y, z));
                    }
                }
            }
            if (!sections.contains(ChunkSectionPos.asLong(cx + 1, sy, cz))) {
                LongOpenHashSet dst = chunkSet(byChunkSet, cx + 1, cz);
                int ox = bx + 16;
                for (int y = yLo; y <= yHi; y++) {
                    for (int z = bz; z <= bz + 15; z++) {
                        dst.add(BlockPos.asLong(ox, y, z));
                    }
                }
            }
            if (!sections.contains(ChunkSectionPos.asLong(cx, sy, cz - 1))) {
                LongOpenHashSet dst = chunkSet(byChunkSet, cx, cz - 1);
                int oz = bz - 1;
                for (int y = yLo; y <= yHi; y++) {
                    for (int x = bx; x <= bx + 15; x++) {
                        dst.add(BlockPos.asLong(x, y, oz));
                    }
                }
            }
            if (!sections.contains(ChunkSectionPos.asLong(cx, sy, cz + 1))) {
                LongOpenHashSet dst = chunkSet(byChunkSet, cx, cz + 1);
                int oz = bz + 16;
                for (int y = yLo; y <= yHi; y++) {
                    for (int x = bx; x <= bx + 15; x++) {
                        dst.add(BlockPos.asLong(x, y, oz));
                    }
                }
            }
            int belowY = by - 1;
            if (belowY >= minWorldY && !sections.contains(ChunkSectionPos.asLong(cx, sy - 1, cz))) {
                LongOpenHashSet dst = chunkSet(byChunkSet, cx, cz);
                for (int x = bx; x <= bx + 15; x++) {
                    for (int z = bz; z <= bz + 15; z++) {
                        dst.add(BlockPos.asLong(x, belowY, z));
                    }
                }
            }
            int aboveY = by + 16;
            if (aboveY <= maxWorldY && !sections.contains(ChunkSectionPos.asLong(cx, sy + 1, cz))) {
                LongOpenHashSet dst = chunkSet(byChunkSet, cx, cz);
                for (int x = bx; x <= bx + 15; x++) {
                    for (int z = bz; z <= bz + 15; z++) {
                        dst.add(BlockPos.asLong(x, aboveY, z));
                    }
                }
            }
        }

        Map<Long, LongArrayList> result = new HashMap<>(byChunkSet.size() * 2);
        for (Map.Entry<Long, LongOpenHashSet> entry : byChunkSet.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                result.put(entry.getKey(), new LongArrayList(entry.getValue()));
            }
        }
        return result;
    }

    private static LongOpenHashSet chunkSet(Map<Long, LongOpenHashSet> map, int cx, int cz) {
        return map.computeIfAbsent(ChunkPos.toLong(cx, cz), ignored -> new LongOpenHashSet(256));
    }

    private static long currentTick(ServerWorld world) {
        MinecraftServer server = world.getServer();
        return server != null ? server.getTicks() : world.getTime();
    }

    private static void onEndServerTick(MinecraftServer server) {
        for (ServerWorld world : server.getWorlds()) {
            LightingProvider lp = world.getChunkManager().getLightingProvider();
            if (!(lp instanceof ServerLightingProvider serverLight)) {
                continue;
            }
            long now = currentTick(world);
            boolean writesPending = FabricWorldAccess.hasPendingWritesFor(world);

            WorldState state;
            LongOpenHashSet opaqueSnap = null;
            LongOpenHashSet skySnap = null;
            boolean tickInFlight = false;
            synchronized (VanillaBulkRelighter.class) {
                state = STATES.get(world);
                if (state == null) {
                    continue;
                }
                if (state.inFlight.get() > 0) {
                    tickInFlight = true;
                } else if ((!state.opaqueZero.isEmpty() || !state.skyFifteen.isEmpty())
                        && !writesPending && now > state.lastWriteTick) {
                    int activeJobs = PlayerWorkQueue.getServerActiveJobs().get();
                    if (activeJobs == 0 || now - state.lastWriteTick >= 2) {
                        opaqueSnap = new LongOpenHashSet(state.opaqueZero);
                        skySnap = new LongOpenHashSet(state.skyFifteen);
                        state.opaqueZero.clear();
                        state.skyFifteen.clear();
                    }
                }
            }

            if (tickInFlight && opaqueSnap == null) {
                serverLight.tick();
            }
            if (opaqueSnap != null || skySnap != null) {
                flush(world, state, serverLight, opaqueSnap, skySnap);
            }
        }
    }

    private static void flush(ServerWorld world,
                              WorldState state,
                              ServerLightingProvider serverLight,
                              LongOpenHashSet opaqueSnap,
                              LongOpenHashSet skySnap) {
        var cm = world.getChunkManager();
        LongOpenHashSet allHandled = new LongOpenHashSet(opaqueSnap.size() + skySnap.size());

        LongIterator opIt = opaqueSnap.iterator();
        while (opIt.hasNext()) {
            long secKey = opIt.nextLong();
            int cx = ChunkSectionPos.unpackX(secKey);
            int cz = ChunkSectionPos.unpackZ(secKey);
            if (cm.getWorldChunk(cx, cz) == null) {
                continue;
            }
            ChunkSectionPos secPos = ChunkSectionPos.from(secKey);
            serverLight.setSectionStatus(secPos, false);
            serverLight.enqueueSectionData(LightType.SKY, secPos, new ChunkNibbleArray(0));
            markLightDirty(world, secPos);
            allHandled.add(secKey);
        }

        LongIterator skyIt = skySnap.iterator();
        while (skyIt.hasNext()) {
            long secKey = skyIt.nextLong();
            int cx = ChunkSectionPos.unpackX(secKey);
            int sy = ChunkSectionPos.unpackY(secKey);
            int cz = ChunkSectionPos.unpackZ(secKey);
            WorldChunk chunk = cm.getWorldChunk(cx, cz);
            if (chunk == null) {
                continue;
            }
            ChunkSectionPos secPos = ChunkSectionPos.from(secKey);
            int si = chunk.getSectionIndex(sy << 4);
            boolean empty = si >= 0 && si < chunk.getSectionArray().length && chunk.getSection(si).isEmpty();
            serverLight.setSectionStatus(secPos, empty);
            serverLight.enqueueSectionData(LightType.SKY, secPos, new ChunkNibbleArray(15));
            markLightDirty(world, secPos);
            allHandled.add(secKey);
        }

        if (allHandled.isEmpty()) {
            return;
        }

        Map<Long, LongArrayList> outsideByChunk = collectOutsideFaceCells(
            allHandled, world.getBottomY(), world.getTopY() - 1);
        final Thread caller = Thread.currentThread();

        for (Map.Entry<Long, LongArrayList> entry : outsideByChunk.entrySet()) {
            long chunkKey = entry.getKey();
            int ncx = ChunkPos.getPackedX(chunkKey);
            int ncz = ChunkPos.getPackedZ(chunkKey);
            if (cm.getWorldChunk(ncx, ncz) == null) {
                continue;
            }
            long[] positions = entry.getValue().toLongArray();
            if (positions.length == 0) {
                continue;
            }
            state.inFlight.incrementAndGet();
            try {
                CompletableFuture<?> cycle = serverLight.enqueue(ncx, ncz);
                cycle.whenComplete((ignored, err) -> {
                    boolean barrierScheduled = false;
                    try {
                        if (err == null) {
                            BlockPos.Mutable m = new BlockPos.Mutable();
                            if (Thread.currentThread() == caller) {
                                for (long p : positions) {
                                    serverLight.checkBlock(m.set(p));
                                }
                            } else {
                                var skyLight = serverLight.get(LightType.SKY);
                                for (long p : positions) {
                                    skyLight.checkBlock(m.set(p));
                                }
                            }
                            CompletableFuture<?> drainBarrier = serverLight.enqueue(ncx, ncz);
                            drainBarrier.whenComplete((v2, e2) -> state.inFlight.decrementAndGet());
                            barrierScheduled = true;
                        }
                    } catch (Throwable ignored2) {
                        // Release inFlight below if the drain barrier could not be scheduled.
                    } finally {
                        if (!barrierScheduled) {
                            state.inFlight.decrementAndGet();
                        }
                    }
                });
            } catch (UnsupportedOperationException noQueue) {
                BlockPos.Mutable m = new BlockPos.Mutable();
                for (long p : positions) {
                    serverLight.checkBlock(m.set(p));
                }
                state.inFlight.decrementAndGet();
            } catch (Throwable t) {
                state.inFlight.decrementAndGet();
            }
        }
        serverLight.tick();
    }

    private static void markLightDirty(ServerWorld world, ChunkSectionPos secPos) {
        try {
            ChunkHolder holder = ((ChunkHolderLookupInvoker) world.getChunkManager())
                .buildpali$getChunkHolder(ChunkPos.toLong(secPos.getSectionX(), secPos.getSectionZ()));
            if (holder != null) {
                holder.markForLightUpdate(LightType.SKY, secPos.getSectionY());
            }
        } catch (Throwable ignored) {
            // Best-effort client light notification; full-chunk packet fallback handles large edits.
        }
    }
}
