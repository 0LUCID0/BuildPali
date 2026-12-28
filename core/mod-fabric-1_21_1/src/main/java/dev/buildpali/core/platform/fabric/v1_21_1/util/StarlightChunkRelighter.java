package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerLightingProvider;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Coalesces bulk-edited chunks and asks a Starlight engine (ScalableLux, Moonrise) to relight them in bulk.
 * Methods and calling rules checked against ScalableLux 0.1.0.1 and Moonrise 0.1.0-beta.15.
 */
public final class StarlightChunkRelighter {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-world-io");

    /**
     * Largest tile, in chunks, one ScalableLux task relights. {@code scheduleChunkLight} holds the 5x5 chunks around the
     * task's chunk, and {@code relightChunks} writes only the chunks it is given (it reads the blocks one chunk further
     * out into arrays of its own), so a tile up to this size writes nothing outside the held area. Tiles do not overlap:
     * light reaches 15 blocks, less than the one-chunk ring every relight recomputes, so each tile's edge is right alone.
     */
    static final int TILE_EDGE = 5;

    /** Furthest a changed cell alters light: level 15 at the cell leaves 1 at 14 blocks and none at 15. */
    private static final int LIGHT_REACH = 14;

    /** Keeps a batch's chunks loaded until ScalableLux has relit them ({@code relightChunks} requires it); per batch. */
    private static final ChunkTicketType<Long> RELIGHT_TICKET =
        ChunkTicketType.create("buildpali_relight", Long::compare);
    private static final AtomicLong NEXT_TICKET_ID = new AtomicLong();

    /** UNSUPPORTED: a Starlight engine without the methods used here, so edits use per-block checks. */
    private enum Kind { NONE, UNSUPPORTED, MOONRISE, SCALABLELUX }

    private static final class Backend {
        static final Backend NONE = new Backend(Kind.NONE, null, null, null, null);
        static final Backend UNSUPPORTED = new Backend(Kind.UNSUPPORTED, null, null, null, null);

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
        /** Edited chunks with the columns changed in each ({@link #columns}). */
        final Long2IntOpenHashMap dirtyChunks = new Long2IntOpenHashMap();
        long lastWriteTick;
        final AtomicInteger inFlight = new AtomicInteger();
        /** Chunks handed to the engine whose new light is not visible yet. */
        final LongOpenHashSet relighting = new LongOpenHashSet();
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
                if (s.inFlight.get() == 0 && !s.dirtyChunks.isEmpty()) {
                    hasWork = true;
                    break;
                }
            }
        }
        if (hasWork) {
            srv.execute(() -> onServerTick(srv));
        }
    }

    /** Returns whether bulk chunk relighting through ScalableLux or Moonrise is active for {@code world}. */
    public static boolean isAvailable(ServerWorld world) {
        Kind kind = kindOf(world);
        return kind == Kind.MOONRISE || kind == Kind.SCALABLELUX;
    }

    /** Returns whether {@code world}'s light engine is a Starlight one, also when it cannot be asked to relight in bulk. */
    public static boolean isStarlightEngine(ServerWorld world) {
        return kindOf(world) != Kind.NONE;
    }

    private static Kind kindOf(ServerWorld world) {
        if (world == null) {
            return Kind.NONE;
        }
        LightingProvider provider = world.getChunkManager().getLightingProvider();
        return provider == null ? Kind.NONE : resolveBackend(provider).kind;
    }

    /** Queues chunk {@code (cx, cz)}, changed in the given columns (0-15 in the chunk), for coalesced bulk relighting. */
    public static synchronized void markChunkDirty(ServerWorld world, int cx, int cz,
                                                   int minX, int minZ, int maxX, int maxZ) {
        if (world == null) {
            return;
        }
        WorldState state = STATES.computeIfAbsent(world, ignored -> new WorldState());
        state.dirtyChunks.mergeInt(ChunkPos.toLong(cx, cz), columns(minX, minZ, maxX, maxZ),
            StarlightChunkRelighter::unionColumns);
        state.lastWriteTick = currentTick(world);
    }

    /** Returns whether {@code world} has dirty chunks or an active Starlight batch. */
    public static synchronized boolean hasPending(ServerWorld world) {
        if (world == null) {
            return false;
        }
        WorldState state = STATES.get(world);
        return state != null
            && (!state.dirtyChunks.isEmpty() || state.inFlight.get() > 0);
    }

    /** Returns whether chunk {@code (cx, cz)} still gets new light from a queued or running batch. */
    public static synchronized boolean isChunkPending(ServerWorld world, int cx, int cz) {
        WorldState state = world == null ? null : STATES.get(world);
        if (state == null) return false;
        if (state.relighting.contains(ChunkPos.toLong(cx, cz))) return true;
        if (state.dirtyChunks.isEmpty()) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (state.dirtyChunks.containsKey(ChunkPos.toLong(cx + dx, cz + dz))) return true;
            }
        }
        return false;
    }

    private static synchronized void startRelight(WorldState state, Collection<ChunkPos> batch) {
        for (ChunkPos pos : batch) state.relighting.add(pos.toLong());
    }

    private static synchronized void endRelight(WorldState state, Collection<ChunkPos> batch) {
        for (ChunkPos pos : batch) state.relighting.remove(pos.toLong());
    }

    /** Names what keeps {@link #hasPending} true ("dirty", "inflight"), or null; for the bench probe. */
    public static synchronized String pendingReason(ServerWorld world) {
        WorldState state = world == null ? null : STATES.get(world);
        if (state == null) return null;
        if (state.inFlight.get() > 0) return "inflight";
        return state.dirtyChunks.isEmpty() ? null : "dirty";
    }

    /** Clears all queued per-world dirty sets. */
    public static synchronized void clearAll() {
        STATES.clear();
    }

    /** Packs the rectangle of columns changed in a chunk, 4 bits a side. */
    static int columns(int minX, int minZ, int maxX, int maxZ) {
        return minX | minZ << 4 | maxX << 8 | maxZ << 12;
    }

    private static int unionColumns(int a, int b) {
        return columns(Math.min(a & 15, b & 15), Math.min(a >> 4 & 15, b >> 4 & 15),
            Math.max(a >> 8 & 15, b >> 8 & 15), Math.max(a >> 12 & 15, b >> 12 & 15));
    }

    /**
     * The edited chunks and the neighbours their light can reach. Light loses at least 1 a block from at most 15, so a
     * changed column alters light at most {@link #LIGHT_REACH} blocks away, counted along x plus z; sky light changed
     * further down the same column spreads from there alike.
     */
    static LongSet affectedChunks(Long2IntMap dirtyChunks) {
        LongOpenHashSet affected = new LongOpenHashSet();
        for (Long2IntMap.Entry e : dirtyChunks.long2IntEntrySet()) {
            int cx = ChunkPos.getPackedX(e.getLongKey());
            int cz = ChunkPos.getPackedZ(e.getLongKey());
            int columns = e.getIntValue();
            for (int dx = -1; dx <= 1; dx++) {
                int alongX = blocksToNeighbour(dx, columns & 15, columns >> 8 & 15);
                for (int dz = -1; dz <= 1; dz++) {
                    int alongZ = blocksToNeighbour(dz, columns >> 4 & 15, columns >> 12 & 15);
                    if (alongX + alongZ <= LIGHT_REACH) affected.add(ChunkPos.toLong(cx + dx, cz + dz));
                }
            }
        }
        return affected;
    }

    private static int blocksToNeighbour(int side, int min, int max) {
        return side < 0 ? min + 1 : side > 0 ? 16 - max : 0;
    }

    /**
     * One side of the relit area cut into parts of up to {@link #TILE_EDGE} chunks, at least two when it is wider than one
     * chunk. The two end parts share what the full parts between them leave, and the area held for an end part reaches outwards only: held evenly around its own
     * chunks, it would take chunks of the next part, and the two tasks would wait for each other.
     *
     * @param firstEnd the last chunk of the first part
     */
    private record Cut(int firstEnd, int parts) {
        static Cut of(int min, int max) {
            int width = max - min + 1;
            int parts = Math.max(Math.min(width, 2), (width + TILE_EDGE - 1) / TILE_EDGE);
            int first = parts == 1 ? width : (width - (parts - 2) * TILE_EDGE + 1) / 2;
            return new Cut(min + first - 1, parts);
        }

        int part(int chunk) {
            return chunk <= firstEnd ? 0 : Math.min(parts - 1, 1 + (chunk - firstEnd - 1) / TILE_EDGE);
        }

        int centre(int part) {
            return firstEnd - TILE_EDGE / 2 + part * TILE_EDGE;
        }
    }

    /** Chunks one ScalableLux task relights, and the chunk whose 5x5 surroundings that task holds. */
    record Tile(ChunkPos centre, LongSet chunks) {}

    /**
     * Partitions {@code chunks} into tiles of up to {@link #TILE_EDGE}, row by row, as even in size as the held areas
     * allow: the relight is over when its largest tile is. Each side is cut by {@link Cut}.
     */
    static List<Tile> planTiles(LongSet chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return Collections.emptyList();
        }
        int minCx = Integer.MAX_VALUE;
        int minCz = Integer.MAX_VALUE;
        int maxCx = Integer.MIN_VALUE;
        int maxCz = Integer.MIN_VALUE;
        LongIterator bounds = chunks.iterator();
        while (bounds.hasNext()) {
            long key = bounds.nextLong();
            minCx = Math.min(minCx, ChunkPos.getPackedX(key));
            minCz = Math.min(minCz, ChunkPos.getPackedZ(key));
            maxCx = Math.max(maxCx, ChunkPos.getPackedX(key));
            maxCz = Math.max(maxCz, ChunkPos.getPackedZ(key));
        }
        Cut alongX = Cut.of(minCx, maxCx);
        Cut alongZ = Cut.of(minCz, maxCz);
        TreeMap<Long, Tile> byCell = new TreeMap<>();
        LongIterator it = chunks.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int tx = alongX.part(ChunkPos.getPackedX(key));
            int tz = alongZ.part(ChunkPos.getPackedZ(key));
            ChunkPos centre = new ChunkPos(alongX.centre(tx), alongZ.centre(tz));
            byCell.computeIfAbsent(((long) tz << 32) | tx, ignored -> new Tile(centre, new LongOpenHashSet()))
                .chunks().add(key);
        }
        return new ArrayList<>(byCell.values());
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
            if (backend.kind != Kind.MOONRISE && backend.kind != Kind.SCALABLELUX) {
                continue;
            }
            boolean writesPending = FabricWorldAccess.hasPendingWritesFor(world);

            Long2IntOpenHashMap dirtySnapshot = null;
            WorldState state;
            synchronized (StarlightChunkRelighter.class) {
                state = STATES.get(world);
                if (state == null) {
                    continue;
                }
                if (!state.dirtyChunks.isEmpty() && state.inFlight.get() == 0 && !writesPending) {
                    int activeJobs = PlayerWorkQueue.getServerActiveJobs().get();
                    if (activeJobs == 0 || (now > state.lastWriteTick && now - state.lastWriteTick >= 2)) {
                        dirtySnapshot = new Long2IntOpenHashMap(state.dirtyChunks);
                        state.dirtyChunks.clear();
                    }
                }
            }

            if (dirtySnapshot != null) {
                LongSet affected = affectedChunks(dirtySnapshot);
                if (backend.kind == Kind.MOONRISE) {
                    Set<ChunkPos> batch = filterLightReadyChunks(world, affected);
                    if (!batch.isEmpty()) {
                        dispatchMoonrise(world, state, backend, batch);
                    }
                } else {
                    dispatchScalableLux(world, state, backend, affected);
                }
            }
        }
    }

    /** {@code chunkKeys} from the middle outwards: the order Starlight's {@code relightChunks} asks for to run fastest. */
    static long[] fromTheMiddle(LongSet chunkKeys) {
        long[] keys = chunkKeys.toLongArray();
        long sumX = 0;
        long sumZ = 0;
        for (long key : keys) {
            sumX += ChunkPos.getPackedX(key);
            sumZ += ChunkPos.getPackedZ(key);
        }
        int n = Math.max(1, keys.length);
        int midX = Math.round((float) sumX / n);
        int midZ = Math.round((float) sumZ / n);
        LongArrays.quickSort(keys, (a, b) -> {
            int c = Long.compare(squaredDistance(a, midX, midZ), squaredDistance(b, midX, midZ));
            return c != 0 ? c : Long.compare(a, b);
        });
        return keys;
    }

    private static long squaredDistance(long key, int x, int z) {
        long dx = ChunkPos.getPackedX(key) - x;
        long dz = ChunkPos.getPackedZ(key) - z;
        return dx * dx + dz * dz;
    }

    private static Set<ChunkPos> filterLightReadyChunks(ServerWorld world, LongSet chunkKeys) {
        Set<ChunkPos> batch = new LinkedHashSet<>(chunkKeys.size());
        var cm = world.getChunkManager();
        for (long key : fromTheMiddle(chunkKeys)) {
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
            more = !state.dirtyChunks.isEmpty();
        }
        if (more) {
            srv.execute(() -> onServerTick(srv));
        }
    }

    private static void dispatchMoonrise(ServerWorld world, WorldState state, Backend backend, Set<ChunkPos> batch) {
        LightingProvider provider = world.getChunkManager().getLightingProvider();
        state.inFlight.incrementAndGet();
        startRelight(state, batch);
        AtomicBoolean completed = new AtomicBoolean(false);
        Runnable finish = () -> {
            if (completed.compareAndSet(false, true)) {
                endRelight(state, batch);
                releaseInFlight(world, state);
            }
        };
        IntConsumer onAllDone = count -> finish.run();
        // Called on the light thread once a chunk's sky and block light are both stored and visible.
        Consumer<ChunkPos> onChunkLit = pos -> endRelight(state, List.of(pos));
        try {
            Object scheduled = backend.moonriseServerRelightChunks.invoke(provider, batch, onChunkLit, onAllDone);
            if (scheduled instanceof Integer count && count <= 0) {
                finish.run();
            }
        } catch (Throwable t) {
            LOGGER.warn("Moonrise bulk chunk relight failed for {} chunks; clearing in-flight guard", batch.size(), t);
            finish.run();
        }
    }

    /**
     * Queues each tile's relight as a ScalableLux task centred on the tile, so its workers run it holding the area it
     * writes ({@link #TILE_EDGE}), with the tile's chunks ticketed until it is done. Neighbouring tiles hold areas that do
     * not overlap, so they relight in parallel. On the server thread (tickets).
     */
    private static void dispatchScalableLux(ServerWorld world, WorldState state, Backend backend, LongSet affected) {
        Object lightEngine;
        try {
            lightEngine = backend.slGetLightEngine.invoke(world.getChunkManager().getLightingProvider());
        } catch (Throwable t) {
            LOGGER.warn("ScalableLux light engine unavailable for bulk relight", t);
            return;
        }
        if (lightEngine == null) return;
        for (Tile tile : planTiles(affected)) {
            Set<ChunkPos> batch = filterLightReadyChunks(world, tile.chunks());
            if (batch.isEmpty()) continue;
            Long ticketId = NEXT_TICKET_ID.incrementAndGet();
            for (ChunkPos pos : batch) world.getChunkManager().addTicket(RELIGHT_TICKET, pos, 0, ticketId);
            state.inFlight.incrementAndGet();
            startRelight(state, batch);
            Runnable done = () -> {
                endRelight(state, batch);
                world.getServer().execute(() -> {
                    for (ChunkPos pos : batch) world.getChunkManager().removeTicket(RELIGHT_TICKET, pos, 0, ticketId);
                });
                releaseInFlight(world, state);
            };
            Runnable relight = () -> {
                try {
                    backend.slRelightChunks.invoke(lightEngine, batch, (Consumer<ChunkPos>) null, (IntConsumer) n -> {});
                } catch (Throwable t) {
                    LOGGER.warn("ScalableLux relightChunks task failed for {} chunks", batch.size(), t);
                } finally {
                    done.run();
                }
            };
            try {
                backend.slScheduleChunkLight.invoke(lightEngine, tile.centre(), relight);
            } catch (Throwable t) {
                LOGGER.warn("ScalableLux scheduleChunkLight failed; {} chunks keep their old light", batch.size(), t);
                done.run();
            }
        }
        // scheduleChunkLight only queues: without this (as ScalableLux's own lightChunk does) the tiles wait for the next tick.
        if (world.getChunkManager().getLightingProvider() instanceof ServerLightingProvider serverLight) {
            serverLight.tick();
        }
    }

    private static Backend resolveBackend(LightingProvider provider) {
        return BACKENDS.computeIfAbsent(provider.getClass(), StarlightChunkRelighter::detectBackend);
    }

    private static Backend detectBackend(Class<?> providerClass) {
        ClassLoader cl = providerClass.getClassLoader();
        Class<?> moonrise = implemented(providerClass, "ca.spottedleaf.moonrise.patches.starlight.light.StarLightLightingProvider");
        Class<?> scalableLux = moonrise != null ? null
            : implemented(providerClass, "ca.spottedleaf.starlight.common.light.StarLightLightingProvider");
        try {
            if (moonrise != null) {
                Method relight = moonrise.getMethod(
                    "starlight$serverRelightChunks", Collection.class, Consumer.class, IntConsumer.class);
                if (relight.getReturnType() != int.class) throw new NoSuchMethodException(relight + " does not return int");
                return new Backend(Kind.MOONRISE, relight, null, null, null);
            }
            if (scalableLux != null) {
                Class<?> engine = Class.forName("ca.spottedleaf.starlight.common.light.StarLightInterface", false, cl);
                return new Backend(Kind.SCALABLELUX, null, scalableLux.getMethod("getLightEngine"),
                    engine.getMethod("relightChunks", Set.class, Consumer.class, IntConsumer.class),
                    engine.getMethod("scheduleChunkLight", ChunkPos.class, Runnable.class));
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            // once per light provider class: resolveBackend keeps the result
            LOGGER.warn("{} has no bulk relight methods BuildPali knows; big edits light block by block (slower)",
                moonrise != null ? "Moonrise" : "ScalableLux", e);
            return Backend.UNSUPPORTED;
        }
        return Backend.NONE;
    }

    /** The interface {@code name} when {@code providerClass} implements it; null when that mod is not installed. */
    private static Class<?> implemented(Class<?> providerClass, String name) {
        try {
            Class<?> iface = Class.forName(name, false, providerClass.getClassLoader());
            return iface.isAssignableFrom(providerClass) ? iface : null;
        } catch (ClassNotFoundException absent) {
            return null;
        }
    }
}
