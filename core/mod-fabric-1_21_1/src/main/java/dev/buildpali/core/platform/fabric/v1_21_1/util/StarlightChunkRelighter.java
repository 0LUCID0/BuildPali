package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Coalesces bulk-edited chunks and dispatches them through public Starlight chunk-relight APIs when active.
 */
public final class StarlightChunkRelighter {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-world-io");

    /** Tile width/height in chunks (max 16 chunks/tick) for incremental Starlight border relighting. */
    static final int TILE_EDGE = 4;

    /**
     * Tile edge for ScalableLux tasks run on its own workers: a 3x3 tile plus the one-chunk ring a relight touches is
     * the 5x5 chunk area such a task holds, so tiles that do not overlap relight in parallel off the server thread.
     */
    static final int WORKER_TILE_EDGE = 3;

    private enum Kind { NONE, MOONRISE, SCALABLELUX }

    private static final class Backend {
        static final Backend NONE = new Backend(Kind.NONE, null, null, null, null);

        final Kind kind;
        final Method moonriseServerRelightChunks;
        final Method slGetLightEngine;
        final Method slRelightChunks;
        /** {@code StarLightInterface.scheduleChunkLight}: runs a task on ScalableLux's worker for that chunk's area. */
        final Method slScheduleChunkLight;

        private Backend(Kind kind, Method moonriseServerRelightChunks, Method slGetLightEngine, Method slRelightChunks,
                        Method slScheduleChunkLight) {
            this.kind = kind;
            this.moonriseServerRelightChunks = moonriseServerRelightChunks;
            this.slGetLightEngine = slGetLightEngine;
            this.slRelightChunks = slRelightChunks;
            this.slScheduleChunkLight = slScheduleChunkLight;
        }
    }

    private static final class WorldState {
        final LongOpenHashSet dirtyChunks = new LongOpenHashSet();
        final Deque<LongSet> pendingStripes = new ArrayDeque<>();
        long lastWriteTick;
        final AtomicInteger inFlight = new AtomicInteger();
    }

    private static final Map<Class<?>, Backend> BACKENDS = new ConcurrentHashMap<>();
    private static final Map<ServerWorld, WorldState> STATES = new WeakHashMap<>();
    private static volatile MinecraftServer lastServer;

    private StarlightChunkRelighter() {}

    /** Registers tick flush and server shutdown hooks. */
    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(StarlightChunkRelighter::onServerTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (lastServer == server) lastServer = null;
            clearAll();
        });
    }

    /** Wakes the server thread to dispatch queued relight batches immediately when no edit jobs remain active. */
    public static void wakeIfIdle() {
        MinecraftServer srv = lastServer;
        if (srv == null || PlayerWorkQueue.getServerActiveJobs().get() != 0) return;
        boolean hasWork;
        synchronized (StarlightChunkRelighter.class) {
            hasWork = false;
            for (WorldState s : STATES.values()) {
                if (s.inFlight.get() == 0 && (!s.dirtyChunks.isEmpty() || !s.pendingStripes.isEmpty())) {
                    hasWork = true;
                    break;
                }
            }
        }
        if (hasWork) {
            srv.execute(() -> onServerTick(srv));
        }
    }

    /** Returns whether ScalableLux or Moonrise public bulk chunk relighting is active for {@code world}. */
    public static boolean isAvailable(ServerWorld world) {
        if (world == null) {
            return false;
        }
        LightingProvider provider = world.getChunkManager().getLightingProvider();
        return provider != null && resolveBackend(provider).kind != Kind.NONE;
    }

    /** Queues chunk {@code (cx, cz)} for coalesced bulk relighting. */
    public static synchronized void markChunkDirty(ServerWorld world, int cx, int cz) {
        if (world == null) {
            return;
        }
        WorldState state = STATES.computeIfAbsent(world, ignored -> new WorldState());
        state.dirtyChunks.add(ChunkPos.toLong(cx, cz));
        state.lastWriteTick = currentTick(world);
    }

    /** Returns whether {@code world} has dirty chunks, queued relight stripes, or an active Starlight batch. */
    public static synchronized boolean hasPending(ServerWorld world) {
        if (world == null) {
            return false;
        }
        WorldState state = STATES.get(world);
        return state != null
            && (!state.dirtyChunks.isEmpty() || !state.pendingStripes.isEmpty() || state.inFlight.get() > 0);
    }

    /** Names what keeps {@link #hasPending} true ("dirty", "stripes", "inflight"), or null; for the bench probe. */
    public static synchronized String pendingReason(ServerWorld world) {
        WorldState state = world == null ? null : STATES.get(world);
        if (state == null) return null;
        if (state.inFlight.get() > 0) return "inflight";
        if (!state.pendingStripes.isEmpty()) return "stripes";
        return state.dirtyChunks.isEmpty() ? null : "dirty";
    }

    /** Clears all queued per-world dirty sets and pending stripes. */
    public static synchronized void clearAll() {
        STATES.clear();
    }

    /** Expands each packed chunk key by its 3x3 chunk neighborhood, deduplicated. */
    static LongSet expandWithHalo(LongSet dirtyChunks) {
        LongOpenHashSet expanded = new LongOpenHashSet();
        if (dirtyChunks == null || dirtyChunks.isEmpty()) {
            return expanded;
        }
        LongIterator it = dirtyChunks.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    expanded.add(ChunkPos.toLong(cx + dx, cz + dz));
                }
            }
        }
        return expanded;
    }

    /**
     * Partitions {@code expandedChunks} into bounded {@code tileEdge x tileEdge} chunk tiles overlapping on a
     * 1-chunk seam in both X and Z so synchronous server-thread relighting stays well within a 50 ms tick budget.
     */
    static List<LongSet> planOverlappingTiles(LongSet expandedChunks, int tileEdge) {
        if (expandedChunks == null || expandedChunks.isEmpty()) {
            return Collections.emptyList();
        }
        int edge = Math.max(2, tileEdge);
        if (expandedChunks.size() <= edge * edge) {
            return Collections.singletonList(new LongOpenHashSet(expandedChunks));
        }

        int minCx = Integer.MAX_VALUE;
        int maxCx = Integer.MIN_VALUE;
        int minCz = Integer.MAX_VALUE;
        int maxCz = Integer.MIN_VALUE;
        LongIterator boundsIt = expandedChunks.iterator();
        while (boundsIt.hasNext()) {
            long key = boundsIt.nextLong();
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            if (cx < minCx) minCx = cx;
            if (cx > maxCx) maxCx = cx;
            if (cz < minCz) minCz = cz;
            if (cz > maxCz) maxCz = cz;
        }

        int stride = edge - 1;
        int txMax = maxCx > minCx ? (maxCx - minCx - 1) / stride : 0;
        int tzMax = maxCz > minCz ? (maxCz - minCz - 1) / stride : 0;
        // Row-major (tz, tx) key order preserves spatial locality and keeps adjacent seam tiles paired.
        TreeMap<Long, LongOpenHashSet> byTile = new TreeMap<>();

        LongIterator it = expandedChunks.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int dx = ChunkPos.getPackedX(key) - minCx;
            int dz = ChunkPos.getPackedZ(key) - minCz;

            int tx0 = dx / stride;
            int txA;
            int txB = -1;
            if (tx0 <= txMax) {
                txA = tx0;
                if (dx % stride == 0 && tx0 > 0) {
                    txB = tx0 - 1;
                }
            } else {
                txA = txMax;
            }

            int tz0 = dz / stride;
            int tzA;
            int tzB = -1;
            if (tz0 <= tzMax) {
                tzA = tz0;
                if (dz % stride == 0 && tz0 > 0) {
                    tzB = tz0 - 1;
                }
            } else {
                tzA = tzMax;
            }

            addChunkToTile(byTile, txA, tzA, key);
            if (txB >= 0) {
                addChunkToTile(byTile, txB, tzA, key);
            }
            if (tzB >= 0) {
                addChunkToTile(byTile, txA, tzB, key);
                if (txB >= 0) {
                    addChunkToTile(byTile, txB, tzB, key);
                }
            }
        }
        return new ArrayList<>(byTile.values());
    }

    private static void addChunkToTile(
            TreeMap<Long, LongOpenHashSet> byTile, int tx, int tz, long chunkKey) {
        long tileKey = (((long) tz) << 32) | (tx & 0xFFFFFFFFL);
        byTile.computeIfAbsent(tileKey, ignored -> new LongOpenHashSet()).add(chunkKey);
    }

    private static long currentTick(ServerWorld world) {
        MinecraftServer server = world.getServer();
        return server != null ? server.getTicks() : world.getTime();
    }

    private static void onServerTick(MinecraftServer server) {
        lastServer = server;
        for (ServerWorld world : server.getWorlds()) {
            long now = currentTick(world);
            Backend backend = resolveBackend(world.getChunkManager().getLightingProvider());
            if (backend.kind == Kind.NONE) {
                continue;
            }
            boolean lightBusy = world.getChunkManager().getLightingProvider().hasUpdates();
            boolean writesPending = FabricWorldAccess.hasPendingWritesFor(world);

            LongSet stripeToRun = null;
            LongOpenHashSet dirtySnapshot = null;
            WorldState state;
            synchronized (StarlightChunkRelighter.class) {
                state = STATES.get(world);
                if (state == null) {
                    continue;
                }
                if (!state.pendingStripes.isEmpty()) {
                    if (!lightBusy && !writesPending) {
                        stripeToRun = state.pendingStripes.pollFirst();
                    }
                } else if (!state.dirtyChunks.isEmpty() && state.inFlight.get() == 0 && !writesPending) {
                    int activeJobs = PlayerWorkQueue.getServerActiveJobs().get();
                    if (activeJobs == 0 || (now > state.lastWriteTick && now - state.lastWriteTick >= 2)) {
                        dirtySnapshot = new LongOpenHashSet(state.dirtyChunks);
                        state.dirtyChunks.clear();
                    }
                }
            }

            if (stripeToRun != null) {
                runScalableLuxStripe(world, backend, stripeToRun);
                continue;
            }
            if (dirtySnapshot != null) {
                LongSet halo = expandWithHalo(dirtySnapshot);
                if (backend.kind == Kind.MOONRISE) {
                    Set<ChunkPos> batch = filterLightReadyChunks(world, halo);
                    if (!batch.isEmpty()) {
                        dispatchMoonrise(world, state, backend, batch);
                    }
                } else if (backend.kind == Kind.SCALABLELUX && backend.slScheduleChunkLight != null) {
                    dispatchScalableLux(world, state, backend, halo);
                } else if (backend.kind == Kind.SCALABLELUX) {
                    List<LongSet> stripes = planOverlappingTiles(halo, TILE_EDGE);
                    if (!stripes.isEmpty()) {
                        LongSet first = null;
                        synchronized (StarlightChunkRelighter.class) {
                            if (!lightBusy) {
                                first = stripes.get(0);
                                for (int i = 1; i < stripes.size(); i++) {
                                    state.pendingStripes.addLast(stripes.get(i));
                                }
                            } else {
                                state.pendingStripes.addAll(stripes);
                            }
                        }
                        if (first != null) {
                            runScalableLuxStripe(world, backend, first);
                        }
                    }
                }
            }
        }
    }

    private static Set<ChunkPos> filterLightReadyChunks(ServerWorld world, LongSet chunkKeys) {
        Set<ChunkPos> batch = new LinkedHashSet<>(chunkKeys.size());
        var cm = world.getChunkManager();
        LongIterator it = chunkKeys.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            WorldChunk chunk = cm.getWorldChunk(cx, cz);
            if (chunk != null && chunk.isLightOn() && chunk.getStatus().isAtLeast(ChunkStatus.LIGHT)) {
                batch.add(new ChunkPos(cx, cz));
            }
        }
        return batch;
    }

    private static void releaseInFlight(ServerWorld world, WorldState state) {
        if (state.inFlight.decrementAndGet() != 0) return;
        MinecraftServer srv = world.getServer();
        if (srv == null) return;
        boolean more;
        synchronized (StarlightChunkRelighter.class) {
            more = !state.dirtyChunks.isEmpty() || !state.pendingStripes.isEmpty();
        }
        if (more) {
            srv.execute(() -> onServerTick(srv));
        }
    }

    private static void dispatchMoonrise(ServerWorld world, WorldState state, Backend backend, Set<ChunkPos> batch) {
        LightingProvider provider = world.getChunkManager().getLightingProvider();
        state.inFlight.incrementAndGet();
        AtomicBoolean completed = new AtomicBoolean(false);
        IntConsumer onAllDone = count -> {
            if (completed.compareAndSet(false, true)) {
                releaseInFlight(world, state);
            }
        };
        try {
            Object scheduled = backend.moonriseServerRelightChunks.invoke(provider, batch, null, onAllDone);
            if (scheduled instanceof Integer count && count <= 0 && completed.compareAndSet(false, true)) {
                releaseInFlight(world, state);
            }
        } catch (Throwable t) {
            LOGGER.warn("Moonrise bulk chunk relight failed for {} chunks; clearing in-flight guard", batch.size(), t);
            if (completed.compareAndSet(false, true)) {
                releaseInFlight(world, state);
            }
        }
    }

    /**
     * Queues each tile's relight as a ScalableLux task centred on the tile, so its workers run the relight under their
     * own area lock, in parallel where tiles do not overlap, instead of inside a server tick.
     */
    private static void dispatchScalableLux(ServerWorld world, WorldState state, Backend backend, LongSet halo) {
        Object lightEngine;
        try {
            lightEngine = backend.slGetLightEngine.invoke(world.getChunkManager().getLightingProvider());
        } catch (Throwable t) {
            LOGGER.warn("ScalableLux light engine unavailable for bulk relight", t);
            return;
        }
        if (lightEngine == null) return;
        // Dispatch typical edits in one batch so seam chunks aren't relit 2-4x by overlapping 3x3 tiles.
        List<LongSet> tiles = halo.size() <= 144
            ? Collections.singletonList(halo)
            : planOverlappingTiles(halo, WORKER_TILE_EDGE);
        for (LongSet tile : tiles) {
            Set<ChunkPos> batch = filterLightReadyChunks(world, tile);
            if (batch.isEmpty()) continue;
            int minCx = Integer.MAX_VALUE, maxCx = Integer.MIN_VALUE, minCz = Integer.MAX_VALUE, maxCz = Integer.MIN_VALUE;
            for (ChunkPos pos : batch) {
                minCx = Math.min(minCx, pos.x);
                maxCx = Math.max(maxCx, pos.x);
                minCz = Math.min(minCz, pos.z);
                maxCz = Math.max(maxCz, pos.z);
            }
            ChunkPos centre = new ChunkPos((minCx + maxCx) >> 1, (minCz + maxCz) >> 1);
            state.inFlight.incrementAndGet();
            Runnable relight = () -> {
                try {
                    backend.slRelightChunks.invoke(lightEngine, batch, (Consumer<ChunkPos>) null, (IntConsumer) n -> {});
                } catch (Throwable t) {
                    LOGGER.warn("ScalableLux public relightChunks task failed for {} chunks", batch.size(), t);
                } finally {
                    releaseInFlight(world, state);
                }
            };
            try {
                backend.slScheduleChunkLight.invoke(lightEngine, centre, relight);
            } catch (Throwable t) {
                state.inFlight.decrementAndGet();
                LOGGER.warn("ScalableLux scheduleChunkLight failed; relighting {} chunks on the server thread", batch.size(), t);
                runScalableLuxStripe(world, backend, tile);
            }
        }
    }

    private static void runScalableLuxStripe(ServerWorld world, Backend backend, LongSet stripeKeys) {
        Set<ChunkPos> batch = filterLightReadyChunks(world, stripeKeys);
        if (batch.isEmpty()) {
            return;
        }
        try {
            Object lightEngine = backend.slGetLightEngine.invoke(world.getChunkManager().getLightingProvider());
            if (lightEngine == null) {
                return;
            }
            backend.slRelightChunks.invoke(lightEngine, batch, (Consumer<ChunkPos>) null, (IntConsumer) n -> {});
        } catch (Throwable t) {
            LOGGER.warn("ScalableLux public relightChunks stripe failed for {} chunks", batch.size(), t);
        }
    }

    private static Backend resolveBackend(LightingProvider provider) {
        return BACKENDS.computeIfAbsent(provider.getClass(), StarlightChunkRelighter::detectBackend);
    }

    private static Backend detectBackend(Class<?> providerClass) {
        ClassLoader cl = providerClass.getClassLoader();
        try {
            Class<?> moonriseIface = Class.forName(
                "ca.spottedleaf.moonrise.patches.starlight.light.StarLightLightingProvider", false, cl);
            if (moonriseIface.isAssignableFrom(providerClass)) {
                Method relight = moonriseIface.getMethod(
                    "starlight$serverRelightChunks", Collection.class, Consumer.class, IntConsumer.class);
                return new Backend(Kind.MOONRISE, relight, null, null, null);
            }
        } catch (Throwable ignored) {}

        try {
            Class<?> slIface = Class.forName(
                "ca.spottedleaf.starlight.common.light.StarLightLightingProvider", false, cl);
            if (slIface.isAssignableFrom(providerClass)) {
                Method getLightEngine = slIface.getMethod("getLightEngine");
                Class<?> slEngineClass = Class.forName(
                    "ca.spottedleaf.starlight.common.light.StarLightInterface", false, cl);
                Method relightChunks = slEngineClass.getMethod(
                    "relightChunks", Set.class, Consumer.class, IntConsumer.class);
                Method schedule = null;
                try {
                    schedule = slEngineClass.getMethod("scheduleChunkLight", ChunkPos.class, Runnable.class);
                } catch (NoSuchMethodException absent) {
                    // Older builds: relight on the server thread in small stripes instead.
                }
                return new Backend(Kind.SCALABLELUX, null, getLightEngine, relightChunks, schedule);
            }
        } catch (Throwable t) {
            LOGGER.warn("ScalableLux public relight API unavailable; falling back to per-block checks", t);
        }
        return Backend.NONE;
    }
}
