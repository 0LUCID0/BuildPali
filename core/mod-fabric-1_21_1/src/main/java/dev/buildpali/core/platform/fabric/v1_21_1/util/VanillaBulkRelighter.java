package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.ChunkHolderLookupInvoker;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerLightingProvider;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.LongToIntFunction;

/**
 * Batches sky checks at exposed faces and vertical run ends so Vanilla propagates changes beyond the edit.
 *
 * <p>Parts:
 * <ul>
 *   <li>collecting what an edit changed until its last tick, per world</li>
 *   <li>the flush: what needs the whole edit at once (section states, outside faces, column ends)</li>
 *   <li>feeding the checks to the light thread in {@link LightPortions}, holding the chunks until the last one</li>
 *   <li>finishing the owed light before the server stops</li>
 * </ul>
 */
public final class VanillaBulkRelighter {

    private static final class WorldState {
        final LongOpenHashSet opaqueZero = new LongOpenHashSet();
        final LongOpenHashSet skyFifteen = new LongOpenHashSet();
        final LongOpenHashSet roofChunks = new LongOpenHashSet();
        final LongOpenHashSet openChunks = new LongOpenHashSet();
        /** Whether some deferred checks come from anything but an opaque roof placed into air. */
        boolean deferredNotRoof;
        long lastWriteTick;
        final AtomicInteger inFlight = new AtomicInteger();
        final Map<Long, List<Deferred>> deferred = new HashMap<>();
        /** When the light engine last finished a portion, in {@link System#nanoTime()}. */
        volatile long lastPortion;
    }

    /** Checks held until the flush, and how many cells they are. */
    private record Deferred(ChunkChecks checks, int cells) {}

    /**
     * A chunk's own block checks, run in the flush pass; {@code lightThread} says whether to feed the engines
     * directly, {@code skyKeep}, when not null, which sky cells still need a check, {@code roofKeep} the same for
     * cells that got an opaque block, and {@code openKeep} for cells where an opaque block gave way to a clear one.
     */
    @FunctionalInterface
    public interface ChunkChecks {
        void run(ServerLightingProvider server, boolean lightThread, CellFilter skyKeep, CellFilter roofKeep,
                 CellFilter openKeep);
    }

    /** Which cells keep their check. */
    @FunctionalInterface
    public interface CellFilter {
        boolean keep(int x, int y, int z);
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-light");
    private static final Map<ServerWorld, WorldState> STATES = new WeakHashMap<>();
    /** Keeps the chunks of a relight in several portions loaded: a chunk that unloads is saved with the light it has. */
    private static final ChunkTicketType<ChunkPos> RELIGHT_TICKET =
        ChunkTicketType.create("buildpali_light_portions", Comparator.comparingLong(ChunkPos::toLong));
    /** How long a stopping server waits for one portion before it gives up on the light. */
    private static final long STOP_WAIT_NANOS = 60_000_000_000L;

    private VanillaBulkRelighter() {}

    private static volatile MinecraftServer lastServer;

    /** Registers tick flush and server shutdown hooks. */
    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(VanillaBulkRelighter::onEndServerTick);
        ServerLifecycleEvents.SERVER_STOPPING.register(VanillaBulkRelighter::finishBeforeStop);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (lastServer == server) lastServer = null;
            clearAll();
        });
    }

    /** Wakes the server thread to flush queued light checks immediately when no edit jobs remain active. */
    public static void wakeIfIdle() {
        MinecraftServer srv = lastServer;
        if (srv == null || PlayerWorkQueue.getServerActiveJobs().get() != 0) return;
        boolean hasWork;
        synchronized (VanillaBulkRelighter.class) {
            hasWork = false;
            for (WorldState s : STATES.values()) {
                if (s.inFlight.get() > 0 || !s.opaqueZero.isEmpty() || !s.skyFifteen.isEmpty() || !s.deferred.isEmpty()) {
                    hasWork = true;
                    break;
                }
            }
        }
        if (hasWork) {
            srv.execute(() -> onEndServerTick(srv));
        }
    }

    /** Returns whether {@code world} uses pure Vanilla sky lighting eligible for coalesced section enqueueing. */
    public static boolean isEligible(ServerWorld world, SideEffects.State lighting) {
        if (world == null || lighting != SideEffects.State.ON) {
            return false;
        }
        if (StarlightChunkRelighter.isStarlightEngine(world) || !world.getDimension().hasSkyLight()) {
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

    /**
     * Marks a chunk that got an opaque roof in a partial section, so its shadow joins the one-pass zero
     * ({@link SkyShadowPrezero}) like chunks with a whole opaque section.
     */
    public static synchronized void markRoofChunk(ServerWorld world, int cx, int cz) {
        if (world == null) {
            return;
        }
        WorldState state = STATES.computeIfAbsent(world, ignored -> new WorldState());
        state.roofChunks.add(ChunkPos.toLong(cx, cz));
        state.lastWriteTick = currentTick(world);
    }

    /**
     * Marks a chunk where many opaque blocks gave way to clear ones in partial sections, so its reopened columns join the
     * one-pass fill ({@link SkyOpenFill}) like chunks with a whole reopened section. Its checks must be deferred too.
     */
    public static synchronized void markOpenChunk(ServerWorld world, int cx, int cz) {
        if (world == null) {
            return;
        }
        WorldState state = STATES.computeIfAbsent(world, ignored -> new WorldState());
        state.openChunks.add(ChunkPos.toLong(cx, cz));
        state.lastWriteTick = currentTick(world);
    }

    /**
     * Holds a chunk's per-cell checks until the next flush, so a roof's partial sections are checked after the shadow
     * pre-zero instead of darkening whole columns cell by cell first. {@code cells}: how many cells it checks.
     */
    public static synchronized void deferChecks(ServerWorld world, long chunkKey, boolean roofOnly, int cells,
                                                ChunkChecks checks) {
        WorldState state = STATES.computeIfAbsent(world, ignored -> new WorldState());
        if (!roofOnly) state.deferredNotRoof = true;
        state.deferred.computeIfAbsent(chunkKey, ignored -> new ArrayList<>()).add(new Deferred(checks, cells));
        state.lastWriteTick = currentTick(world);
    }

    /** Returns whether {@code world} has queued Vanilla bulk sections or in-flight boundary checks. */
    public static synchronized boolean hasPending(ServerWorld world) {
        if (world == null) {
            return false;
        }
        WorldState state = STATES.get(world);
        return state != null
            && (!state.opaqueZero.isEmpty() || !state.skyFifteen.isEmpty() || !state.deferred.isEmpty()
                || state.inFlight.get() > 0);
    }

    /**
     * Lights what is left before a stopping server saves its chunks: the game itself saves them with the light they have
     * once its own queues look empty, as they do between two portions. Gives up when no portion ends for
     * {@link #STOP_WAIT_NANOS} (the light engine has died). On the server thread.
     */
    private static void finishBeforeStop(MinecraftServer server) {
        long start = System.nanoTime();
        while (true) {
            onEndServerTick(server);
            long last = start;
            boolean busy = false;
            synchronized (VanillaBulkRelighter.class) {
                for (WorldState state : STATES.values()) {
                    if (state.inFlight.get() == 0) continue;
                    busy = true;
                    last = Math.max(last, state.lastPortion);
                }
            }
            if (!busy) return;
            if (System.nanoTime() - last > STOP_WAIT_NANOS) {
                LOGGER.warn("The light engine no longer answers; the last large edit is saved with unfinished light");
                return;
            }
            LockSupport.parkNanos(1_000_000L);
        }
    }

    /** Clears all per-world Vanilla bulk-relight queues. */
    public static synchronized void clearAll() {
        STATES.clear();
    }

    /** Exterior faces in one destination chunk. Edges shared by several faces are visited once. */
    static final class BoundaryChunk {
        private static final int WEST = 1, EAST = 2, NORTH = 4, SOUTH = 8, DOWN = 16, UP = 32;
        private final Int2IntOpenHashMap facesBySection = new Int2IntOpenHashMap();

        void forEachCell(long chunk, int minY, int maxY, Consumer<BlockPos> check) {
            int bx = ChunkPos.getPackedX(chunk) << 4;
            int bz = ChunkPos.getPackedZ(chunk) << 4;
            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (Int2IntMap.Entry e : facesBySection.int2IntEntrySet()) {
                int sy = e.getIntKey();
                int faces = e.getIntValue();
                int by = sy << 4;
                for (int y = Math.max(by, minY); y <= Math.min(by + 15, maxY); y++) {
                    boolean cap = (y == by && (faces & DOWN) != 0)
                        || (y == by + 15 && (faces & UP) != 0);
                    for (int z = 0; z < 16; z++) {
                        if (cap || (z == 0 && (faces & NORTH) != 0) || (z == 15 && (faces & SOUTH) != 0)) {
                            for (int x = 0; x < 16; x++) check.accept(pos.set(bx + x, y, bz + z));
                        } else {
                            if ((faces & WEST) != 0) check.accept(pos.set(bx, y, bz + z));
                            if ((faces & EAST) != 0) check.accept(pos.set(bx + 15, y, bz + z));
                        }
                    }
                }
            }
        }
    }

    /** Groups exposed faces by destination section before the lighting queue expands them into block checks. */
    static Long2ObjectOpenHashMap<BoundaryChunk> collectOutsideFaces(LongSet sections, int minY, int maxY) {
        Long2ObjectOpenHashMap<BoundaryChunk> chunks = new Long2ObjectOpenHashMap<>();
        if (sections == null) return chunks;
        LongIterator it = sections.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int cx = ChunkSectionPos.unpackX(key), sy = ChunkSectionPos.unpackY(key), cz = ChunkSectionPos.unpackZ(key);
            int by = sy << 4;
            if (by > maxY || by + 15 < minY) continue;
            addOutsideFace(chunks, sections, cx - 1, sy, cz, BoundaryChunk.EAST);
            addOutsideFace(chunks, sections, cx + 1, sy, cz, BoundaryChunk.WEST);
            addOutsideFace(chunks, sections, cx, sy, cz - 1, BoundaryChunk.SOUTH);
            addOutsideFace(chunks, sections, cx, sy, cz + 1, BoundaryChunk.NORTH);
            if (by > minY) addOutsideFace(chunks, sections, cx, sy - 1, cz, BoundaryChunk.UP);
            if (by + 15 < maxY) addOutsideFace(chunks, sections, cx, sy + 1, cz, BoundaryChunk.DOWN);
        }
        return chunks;
    }

    // Overwriting sky arrays loses the old levels Vanilla needs to propagate shadows below a roof.
    // Seed both faces of each end section, including a transition between opaque and open sections.
    static void addColumnEnds(Long2ObjectOpenHashMap<BoundaryChunk> chunks, LongSet handled, LongSet opaque) {
        LongIterator it = handled.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int cx = ChunkSectionPos.unpackX(key), sy = ChunkSectionPos.unpackY(key), cz = ChunkSectionPos.unpackZ(key);
            long above = ChunkSectionPos.asLong(cx, sy + 1, cz);
            long below = ChunkSectionPos.asLong(cx, sy - 1, cz);
            boolean dark = opaque.contains(key);
            if (handled.contains(above) && handled.contains(below)
                    && dark == opaque.contains(above) && dark == opaque.contains(below)) continue;
            long ck = ChunkPos.toLong(cx, cz);
            BoundaryChunk bc = chunks.get(ck);
            if (bc == null) {
                bc = new BoundaryChunk();
                chunks.put(ck, bc);
            }
            bc.facesBySection.put(sy, BoundaryChunk.UP | BoundaryChunk.DOWN);
        }
    }

    private static void addOutsideFace(Long2ObjectOpenHashMap<BoundaryChunk> chunks, LongSet sections,
                                       int cx, int sy, int cz, int face) {
        if (sections.contains(ChunkSectionPos.asLong(cx, sy, cz))) return;
        long ck = ChunkPos.toLong(cx, cz);
        BoundaryChunk chunk = chunks.get(ck);
        if (chunk == null) {
            chunk = new BoundaryChunk();
            chunks.put(ck, chunk);
        }
        chunk.facesBySection.put(sy, chunk.facesBySection.get(sy) | face);
    }

    private static long currentTick(ServerWorld world) {
        MinecraftServer server = world.getServer();
        return server != null ? server.getTicks() : world.getTime();
    }

    private static void onEndServerTick(MinecraftServer server) {
        lastServer = server;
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
            LongOpenHashSet roofSnap = null;
            LongOpenHashSet openSnap = null;
            boolean deferredNotRoof = false;
            Map<Long, List<Deferred>> deferredSnap = null;
            boolean tickInFlight = false;
            synchronized (VanillaBulkRelighter.class) {
                state = STATES.get(world);
                if (state == null) {
                    continue;
                }
                if (state.inFlight.get() > 0) {
                    tickInFlight = true;
                } else if ((!state.opaqueZero.isEmpty() || !state.skyFifteen.isEmpty() || !state.deferred.isEmpty())
                        && !writesPending) {
                    // An idle queue needs no extra tick. Active jobs still get the existing coalescing window.
                    int activeJobs = PlayerWorkQueue.getServerActiveJobs().get();
                    if (activeJobs == 0 || now - state.lastWriteTick >= 2) {
                        opaqueSnap = new LongOpenHashSet(state.opaqueZero);
                        skySnap = new LongOpenHashSet(state.skyFifteen);
                        roofSnap = new LongOpenHashSet(state.roofChunks);
                        openSnap = new LongOpenHashSet(state.openChunks);
                        deferredNotRoof = state.deferredNotRoof;
                        deferredSnap = new HashMap<>(state.deferred);
                        state.opaqueZero.clear();
                        state.skyFifteen.clear();
                        state.roofChunks.clear();
                        state.openChunks.clear();
                        state.deferredNotRoof = false;
                        state.deferred.clear();
                    }
                }
            }

            if (tickInFlight && opaqueSnap == null) {
                serverLight.tick();
            }
            if (opaqueSnap != null || skySnap != null) {
                flush(world, state, serverLight, opaqueSnap, skySnap, roofSnap, openSnap, deferredNotRoof,
                    deferredSnap);
            }
        }
    }

    private static void flush(ServerWorld world,
                              WorldState state,
                              ServerLightingProvider serverLight,
                              LongOpenHashSet opaqueSnap,
                              LongOpenHashSet skySnap,
                              LongOpenHashSet roofSnap,
                              LongOpenHashSet openSnap,
                              boolean deferredNotRoof,
                              Map<Long, List<Deferred>> deferredSnap) {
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
            markLightDirty(world, secPos);
            allHandled.add(secKey);
        }

        if (allHandled.isEmpty() && deferredSnap.isEmpty()) {
            return;
        }

        int minY = world.getBottomY();
        int maxY = world.getTopY() - 1;
        Long2ObjectOpenHashMap<BoundaryChunk> outsideByChunk = collectOutsideFaces(allHandled, minY, maxY);
        addColumnEnds(outsideByChunk, allHandled, opaqueSnap);
        final Thread caller = Thread.currentThread();

        Long2ObjectOpenHashMap<BoundaryChunk> loaded = new Long2ObjectOpenHashMap<>();
        List<CompletableFuture<?>> cycles = new ArrayList<>();
        for (Long2ObjectMap.Entry<BoundaryChunk> entry : outsideByChunk.long2ObjectEntrySet()) {
            long chunkKey = entry.getLongKey();
            if (cm.getWorldChunk(ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey)) == null) {
                continue;
            }
            loaded.put(chunkKey, entry.getValue());
            try {
                // Completes on the light thread once this chunk's earlier section updates have run.
                cycles.add(serverLight.enqueue(ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey)));
            } catch (UnsupportedOperationException noQueue) {
                // No task queue: the checks below go through checkBlock's own scheduling.
            }
        }
        for (Long chunkKey : deferredSnap.keySet()) {
            long ck = chunkKey.longValue();
            if (loaded.containsKey(ck)) continue;
            loaded.put(ck, null);
            try {
                cycles.add(serverLight.enqueue(ChunkPos.getPackedX(ck), ChunkPos.getPackedZ(ck)));
            } catch (UnsupportedOperationException noQueue) {
                // No task queue: the deferred checks below schedule themselves.
            }
        }
        if (loaded.isEmpty()) {
            return;
        }
        boolean roofs = !opaqueSnap.isEmpty() || !roofSnap.isEmpty();
        SkyShadowPrezero prezero = roofs ? SkyShadowPrezero.prepare(world, opaqueSnap, roofSnap) : null;
        SkyOpenFill open = roofs || skySnap.isEmpty() && openSnap.isEmpty() ? null
            : SkyOpenFill.prepare(world, skySnap, openSnap);
        // Everything above and the two one-pass fills see the whole edit; only the checks are handed over in portions.
        boolean oneCycle = LightPortions.fitInOne(loaded.size(), maxY + 1 - minY);
        List<ChunkPos> held = oneCycle ? List.of() : hold(world, loaded.keySet());
        state.inFlight.incrementAndGet();
        state.lastPortion = System.nanoTime();
        AtomicBoolean ended = new AtomicBoolean();
        Runnable done = () -> {
            if (ended.compareAndSet(false, true)) finished(world, state, held);
        };
        // The checks go in after every chunk is ready, so the light passes see the pre-zeroed shadow and every roof
        // column together instead of decreases and increases undoing each other across separate passes.
        CompletableFuture.allOf(cycles.toArray(CompletableFuture[]::new)).whenComplete((ignored, err) -> {
            try {
                var sky = serverLight.get(LightType.SKY);
                boolean lightThread = err == null && !cycles.isEmpty() && Thread.currentThread() != caller;
                if (lightThread && prezero != null) {
                    prezero.apply(sky);
                }
                if (lightThread && open != null) {
                    open.apply(sky);
                }
                Consumer<BlockPos> check = lightThread ? sky::checkBlock : serverLight::checkBlock;
                Consumer<BlockPos> boundaryCheck = check;
                if (lightThread && prezero != null && skySnap.isEmpty()) {
                    // Only new roofs: the zero pass covers zone cells, and direct-sky cells keep 15.
                    boundaryCheck = p -> {
                        if (prezero.needsCheck(p.getX(), p.getY(), p.getZ())) check.accept(p);
                    };
                } else if (lightThread && open != null && open.applied()) {
                    // Only reopened sky: the fill already lit every cell at or above a surface.
                    boundaryCheck = p -> {
                        int surface = open.surfaceAt(p.getX(), p.getZ());
                        if (surface == Integer.MIN_VALUE || p.getY() < surface) check.accept(p);
                    };
                }
                // Only new roofs: a zone cell is zeroed with its edge seeded, so its own check changes nothing.
                CellFilter roofKeep = lightThread && prezero != null && skySnap.isEmpty()
                    ? prezero::needsRoofCheck : null;
                CellFilter deferredKeep = deferredNotRoof ? null : roofKeep;
                CellFilter openKeep = lightThread && open != null && open.applied() ? open::needsOpenCheck : null;
                Consumer<BlockPos> boundary = boundaryCheck;
                LongConsumer feed = chunk -> {
                    BoundaryChunk faces = loaded.get(chunk);
                    if (faces != null) faces.forEachCell(chunk, minY, maxY, boundary);
                    for (Deferred own : deferredSnap.getOrDefault(chunk, List.of())) {
                        own.checks().run(serverLight, lightThread, deferredKeep, roofKeep, openKeep);
                    }
                };
                LongToIntFunction cells;
                if (oneCycle || !lightThread) {
                    cells = chunk -> 0;
                } else {
                    LongToIntFunction darken = LightPortions.cellsToDarken(world, sky);
                    cells = chunk -> {
                        int own = darken.applyAsInt(chunk);
                        for (Deferred checks : deferredSnap.getOrDefault(chunk, List.of())) own += checks.cells();
                        return own;
                    };
                }
                feedPortion(world, state, serverLight, new LightPortions(loaded.keySet()), cells, feed, done);
            } catch (Throwable t) {
                LOGGER.warn("Bulk relight stopped; part of the last edit keeps its old light", t);
                done.run();
            }
        });
        serverLight.tick();
    }

    /**
     * Hands one portion of the checks to the light engine and the next one when its light pass has ended, so the
     * engine's queues hold one portion at a time; then runs {@code done}. On the light thread.
     */
    private static void feedPortion(ServerWorld world, WorldState state, ServerLightingProvider serverLight,
                                    LightPortions portions, LongToIntFunction cells, LongConsumer feed, Runnable done) {
        long[] last = new long[1];
        boolean more = portions.take(cells, chunk -> {
            feed.accept(chunk);
            last[0] = chunk;
        });
        // Completes after the light pass that takes the checks just fed.
        serverLight.enqueue(ChunkPos.getPackedX(last[0]), ChunkPos.getPackedZ(last[0])).whenComplete((v, err) -> {
            state.lastPortion = System.nanoTime();
            if (!more || err != null) {
                done.run();
                return;
            }
            try {
                feedPortion(world, state, serverLight, portions, cells, feed, done);
            } catch (Throwable t) {
                LOGGER.warn("Bulk relight stopped; part of the last edit keeps its old light", t);
                done.run();
            }
        });
        // Wake the server thread to drain the queued checks now instead of waiting up to a full 50 ms tick.
        MinecraftServer server = world.getServer();
        if (server != null) server.execute(serverLight::tick);
    }

    private static List<ChunkPos> hold(ServerWorld world, LongSet chunks) {
        List<ChunkPos> held = new ArrayList<>(chunks.size());
        LongIterator it = chunks.iterator();
        while (it.hasNext()) {
            ChunkPos pos = new ChunkPos(it.nextLong());
            if (world.getChunkManager().getWorldChunk(pos.x, pos.z) == null) continue;
            world.getChunkManager().addTicket(RELIGHT_TICKET, pos, 0, pos);
            held.add(pos);
        }
        return held;
    }

    /** Ends a flush: lets its chunks go and flushes what was written meanwhile. */
    private static void finished(ServerWorld world, WorldState state, List<ChunkPos> held) {
        MinecraftServer server = world.getServer();
        if (server != null && !held.isEmpty()) {
            // Before the next flush, which may hold the same chunks again.
            server.execute(() -> {
                for (ChunkPos pos : held) world.getChunkManager().removeTicket(RELIGHT_TICKET, pos, 0, pos);
            });
        }
        if (state.inFlight.decrementAndGet() != 0 || server == null) return;
        boolean more;
        synchronized (VanillaBulkRelighter.class) {
            more = !state.opaqueZero.isEmpty() || !state.skyFifteen.isEmpty() || !state.deferred.isEmpty();
        }
        if (more) server.execute(() -> onEndServerTick(server));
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
