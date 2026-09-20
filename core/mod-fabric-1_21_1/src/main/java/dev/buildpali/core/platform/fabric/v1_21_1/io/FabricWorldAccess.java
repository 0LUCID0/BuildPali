package dev.buildpali.core.platform.fabric.v1_21_1.io;
import dev.buildpali.api.world.EntityData;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import net.minecraft.block.Blocks;


import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.state.property.Property;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtString;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPlayerConfigHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.LegacyNbtFixer;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import net.minecraft.util.Clearable;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.poi.PointOfInterestTypes;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.pos.PackedPos;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Box;

/**
 * Minimal WorldAccess adapter for Fabric server worlds.
 * Provides get/set using block resource IDs and preserves state properties where possible.
 */
public class FabricWorldAccess implements WorldAccess, BulkBlockWriter {
    private final ServerWorld world;
    /** What placements set off — see SideEffects. Reads don't care. */
    private final SideEffects.Settings effects;
    private static final Logger LOGGER = Logger.getLogger(FabricWorldAccess.class.getName());

    // ---- Writes made off the server thread ----
    // Each used to be its own server.execute(): an undo of 4M blocks queued 4M tasks at once, which the server ran
    // outside any budget — 10 s behind ("Can't keep up") and frozen for 27 s at a time, still going after 5 minutes.
    // They queue per access and land a tick budget's worth at a time, like an edit's batches: the first of a burst
    // right away (a few writes land as soon as server.execute put them), the rest at each tick's end. flush() waits.
    private static final java.util.Set<FabricWorldAccess> WITH_WRITES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static boolean drainRegistered = false;
    /** A flush places up to this many of its writes at once, as server.execute did; beyond that, the drain's pace. */
    private static final int FLUSH_AT_ONCE = 8192;
    private final java.util.concurrent.ConcurrentLinkedQueue<Runnable> writes = new java.util.concurrent.ConcurrentLinkedQueue<>();
    /** This access's writes not in the world yet. */
    private final java.util.concurrent.atomic.AtomicInteger pending = new java.util.concurrent.atomic.AtomicInteger();
    /** Blocks this access has put in the world: a job's progress, whichever way its writes came (batches, an undo). */
    private final java.util.concurrent.atomic.AtomicLong placed = new java.util.concurrent.atomic.AtomicLong();
    /** Writes go straight into chunk sections (see placeFast). */
    private final boolean fast;

    // ---- Block <-> state, once per kind of block ----
    // Every read built a new block (its id looked up, its properties spelled out) and every write parsed one back
    // (registry lookup, each property parsed): per block, for a million blocks. Blocks without block-entity data are
    // the same for the same state, so a read hands out one per state, and a write remembers the state of each block
    // object it's given (a pattern's stone, a read's block again on undo).
    private static final Map<BlockState, PlatformBlock> BLOCK_OF_STATE = new java.util.concurrent.ConcurrentHashMap<>();
    // By the object itself, not its equals: FabricBlockImpl's equals is the id alone, so keyed by equals every oak_stairs
    // got the state of the first one written (half=top came back half=bottom, on paste and on undo).
    private static final Map<Block, BlockState> STATE_OF_BLOCK = Collections.synchronizedMap(new java.util.IdentityHashMap<>());
    /** More than this many block objects remembered (blocks made one per cell, e.g. from a file): start again. */
    private static final int STATE_OF_BLOCK_MAX = 16384;
    private static final Heightmap.Type[] HEIGHTMAPS = {
        Heightmap.Type.MOTION_BLOCKING, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
        Heightmap.Type.OCEAN_FLOOR, Heightmap.Type.WORLD_SURFACE};

    // ---- Reads made off the server thread ----
    // world.getBlockState() off the server thread hands the chunk lookup to it and waits, every call: edit replace
    // read a million blocks that way (61 s for 1M, set took 9). A read copies its chunk on the server thread once
    // and reads the copy; a write of ours to that chunk (versions) makes the next read copy it again.
    private record ChunkCopy(long key, long version, int bottomSection,
                             List<PalettedContainer<BlockState>> sections,
                             Map<BlockPos, NbtCompound> blockEntities) {}
    private final Map<Long, ChunkCopy> chunkCopies = Collections.synchronizedMap(new java.util.LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, ChunkCopy> eldest) {
            return size() > 1024;   // a few MB at most: 1024 chunks of copied sections
        }
    });
    /** Writes of ours per chunk, so a copy taken before one isn't read after it. */
    private final Map<Long, Long> chunkVersions = new java.util.concurrent.ConcurrentHashMap<>();
    /** Set before the first copy is taken: from then on every write counts (before, there's nothing to outdate). */
    private volatile boolean copying = false;
    /** The copy the last read used: most reads are in the chunk the one before was in. */
    private volatile ChunkCopy lastCopy;

    // ---- Reading ahead (prefetch) ----
    // A walk reading a whole box (edit replace) still waited on the server once per chunk, and a busy server runs a task
    // up to 3 ticks late: most of a 1M replace. Told the box, the chunks are copied ahead of the walk, in its order,
    // COPY_GROUP to a server task, READ_AHEAD chunks ahead. A chunk not loaded is loaded as below and copied when ready
    // (it was left to the walk's own read, which loaded it on the server thread, one at a time).
    private static final int READ_AHEAD = 64;
    private static final int COPY_GROUP = 16;
    private long[] aheadOrder = new long[0];
    private final Map<Long, Integer> aheadIndex = new HashMap<>();
    private int aheadAsked;
    private final Map<Long, java.util.concurrent.CompletableFuture<ChunkCopy>> copiesComing =
        new java.util.concurrent.ConcurrentHashMap<>();

    // ---- Chunks an edit writes, loaded ahead (chunksLoaded) ----
    // A write into a chunk not loaded loaded it there and then, on the server thread, one chunk at a time and the tick
    // waiting: a 1M set where the land was never generated took 1.8 s, 0.3 s where it was. Asked for as the edit's
    // batches start, such chunks are held by EDIT_TICKET and loaded (or generated) by the chunk workers,
    // LOADING_AT_ONCE at a time in the edit's order, while ticks go on; the writes into one wait for it a tick at a
    // time. The ticket outlives the writes, then lets the chunk unload. One whose load hasn't finished LOAD_WAIT_NS
    // after it started is left to the write to load; an answer older than ANSWER_KEPT_NS is asked again.
    private static final ChunkTicketType<ChunkPos> EDIT_TICKET =
        ChunkTicketType.create("buildpali_edit", Comparator.comparingLong(ChunkPos::toLong), 20 * 30);
    /** -Dbuildpali.edit.loadAhead=false: back to a write loading its own chunk (to measure this against that). */
    private static final boolean LOAD_AHEAD = !"false".equalsIgnoreCase(System.getProperty("buildpali.edit.loadAhead"));
    private static final int LOADING_AT_ONCE = 128;
    private static final long LOAD_WAIT_NS = 20_000_000_000L;
    private static final long ANSWER_KEPT_NS = 5_000_000_000L;
    /** A chunk asked for: its load under way from {@code started}, loaded (or given up on) at {@code doneAt}. */
    private static final class Loading {
        volatile long started, doneAt;

        void finish() {
            if (doneAt == 0) doneAt = System.nanoTime();
        }
    }
    private final Map<Long, Loading> loading = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentLinkedQueue<Long> toLoad = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private final java.util.concurrent.atomic.AtomicInteger loadsUnderWay = new java.util.concurrent.atomic.AtomicInteger();
    /** A queued write (off the server thread) that waits for its chunks to load before it is placed. */
    private record ChunkWait(long[] positions, int from, int to, Runnable write) implements Runnable {
        @Override
        public void run() {
            write.run();
        }
    }

    /** Physics on: for reading, and for writers with no player to ask. */
    public FabricWorldAccess(ServerWorld world) {
        this(world, true);
    }

    /** false: BuildPali's defaults, nothing around a placed block reacts (see PlacementPhysics). */
    public FabricWorldAccess(ServerWorld world, boolean physics) {
        this(world, physics ? SideEffects.ALL_ON
            : SideEffects.DEFAULTS);
    }

    /** A player's writer: {@code SideEffects.of(playerId)} as the edit starts. */
    public FabricWorldAccess(ServerWorld world, SideEffects.Settings effects) {
        this(world, effects, false);
    }

    /**
     * {@code fast}: blocks go straight into their chunk sections (see {@link #placeFast}) — when nothing around them is
     * to react (neighbors, update and validation off, BuildPali's defaults); with any of them on, vanilla's way.
     */
    public FabricWorldAccess(ServerWorld world, SideEffects.Settings effects,
                             boolean fast) {
        this.world = world;
        this.effects = effects;
        this.fast = fast
            && !effects.on(SideEffects.Effect.NEIGHBORS)
            && !effects.on(SideEffects.Effect.UPDATE)
            && !effects.on(SideEffects.Effect.VALIDATION);
        registerDrain();
    }

    /** A player's edit: their side effects, and fast writes if they have them (/bp util fast, config fastEdits). */
    public static FabricWorldAccess forPlayer(ServerWorld world, String playerId) {
        return new FabricWorldAccess(world, SideEffects.of(playerId),
            UtilPlayerConfigHandler.isFastMode(playerId));
    }

    /** Whether this access writes straight into chunk sections. */
    public boolean isFast() {
        return fast;
    }

    /** Once per JVM: the queued writes land at every server tick's end; a stopped server's are dropped. */
    private static void registerDrain() {
        synchronized (WITH_WRITES) {
            if (drainRegistered) return;
            drainRegistered = true;
        }
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> drain(budgetNanos()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (FabricWorldAccess a : WITH_WRITES) {
                a.writes.clear();
                a.pending.set(0);
            }
            WITH_WRITES.clear();
        });
    }

    /** The per-tick budget edits use (BuildPaliConfig's tickTimeBudgetMs). */
    private static long budgetNanos() {
        var config = CommandServices.getConfigSupplier();
        int ms = config != null && config.get() != null ? config.get().getTickTimeBudgetMs() : 40;
        return ms * 1_000_000L;
    }

    /** Queued writes, each access's oldest first, until {@code budgetNs} is spent. On the server thread. */
    private static void drain(long budgetNs) {
        if (WITH_WRITES.isEmpty()) return;
        long end = System.nanoTime() + budgetNs;
        next:
        for (FabricWorldAccess a : WITH_WRITES) {
            Runnable r;
            while ((r = a.writes.peek()) != null) {
                // its chunks still loading: this access's writes go on at a later tick, in order
                if (r instanceof ChunkWait w && !a.chunksLoaded(w.positions(), w.from(), w.to())) continue next;
                a.writes.poll();
                r.run();
                if (System.nanoTime() > end) return;   // after every task: a bulk run is thousands of blocks
            }
            WITH_WRITES.remove(a);
            if (!a.writes.isEmpty()) WITH_WRITES.add(a);   // one came in after the last poll
        }
    }

    /** All of this access's queued writes, now. On the server thread. */
    private void placeQueued() {
        Runnable r;
        while ((r = writes.poll()) != null) r.run();
    }

    private static long chunkKey(int x, int z) {
        return ChunkPos.toLong(x >> 4, z >> 4);
    }

    /**
     * The chunk around {@code bp} as it is now, copied on the server thread: our copy if no write of ours has passed it,
     * one read ahead ({@link #prefetch}), or one taken now.
     */
    private ChunkCopy chunkCopy(BlockPos bp) {
        long key = chunkKey(bp.getX(), bp.getZ());
        long version = chunkVersions.getOrDefault(key, 0L);
        ChunkCopy last = lastCopy;
        if (last != null && last.key() == key && last.version() == version) return last;
        ChunkCopy copy = chunkCopies.get(key);
        if (copy == null || copy.version() != version) {
            copy = null;
            java.util.concurrent.CompletableFuture<ChunkCopy> coming = copiesComing.remove(key);
            if (coming != null) {
                synchronized (aheadIndex) {   // the next chunks asked for before this one is waited on
                    Integer at = aheadIndex.get(key);
                    if (at != null) askAhead(at);
                }
                ChunkCopy ahead = coming.join();
                if (ahead != null && ahead.version() == chunkVersions.getOrDefault(key, 0L)) copy = ahead;
            }
            if (copy == null) {
                int cx = bp.getX() >> 4, cz = bp.getZ() >> 4;
                copying = true;
                copy = world.getServer().submit(() -> copyOf(world.getChunk(cx, cz), key)).join();
            }
            chunkCopies.put(key, copy);
        }
        lastCopy = copy;
        return copy;
    }

    /** The chunk's blocks and block entities, at our current version of it. On the server thread. */
    private ChunkCopy copyOf(WorldChunk chunk, long key) {
        List<PalettedContainer<BlockState>> sections = new ArrayList<>();
        for (ChunkSection s : chunk.getSectionArray()) sections.add(s.getBlockStateContainer().copy());
        Map<BlockPos, NbtCompound> bes = new HashMap<>();
        for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
            bes.put(e.getKey(), e.getValue().createNbtWithId(world.getRegistryManager()));
        }
        return new ChunkCopy(key, chunkVersions.getOrDefault(key, 0L), world.getBottomSectionCoord(), sections, bes);
    }

    /** Copies the box's chunks ahead of a walk reading it (see the fields above). Off the server thread only. */
    @Override
    public void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        var srv = world.getServer();
        if (srv == null || srv.isOnThread()) return;   // on it, reads are straight from the world
        long columns = (long) ((maxX >> 4) - (minX >> 4) + 1) * ((maxZ >> 4) - (minZ >> 4) + 1);
        if (columns <= 0 || columns > 1_000_000) return;
        long[] order = new long[(int) columns];
        int k = 0;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) order[k++] = ChunkPos.toLong(cx, cz);
        }
        copying = true;   // from the first copy on, our writes outdate copies
        synchronized (aheadIndex) {
            aheadOrder = order;
            aheadIndex.clear();
            for (int i = 0; i < order.length; i++) aheadIndex.put(order[i], i);
            aheadAsked = 0;
            askAhead(0);
        }
    }

    /** Copies asked for, a group at a time, up to READ_AHEAD chunks past the walk's {@code at}-th. Holding aheadIndex. */
    private void askAhead(int at) {
        var srv = world.getServer();
        while (aheadAsked < aheadOrder.length && aheadAsked <= at + READ_AHEAD) {
            long[] group = Arrays.copyOfRange(aheadOrder, aheadAsked, Math.min(aheadOrder.length, aheadAsked + COPY_GROUP));
            aheadAsked += group.length;
            List<java.util.concurrent.CompletableFuture<ChunkCopy>> futures = new ArrayList<>(group.length);
            for (long key : group) {
                java.util.concurrent.CompletableFuture<ChunkCopy> f = new java.util.concurrent.CompletableFuture<>();
                copiesComing.put(key, f);
                futures.add(f);
            }
            srv.execute(() -> {
                var cm = world.getChunkManager();
                for (int j = 0; j < group.length; j++) {
                    long key = group[j];
                    java.util.concurrent.CompletableFuture<ChunkCopy> f = futures.get(j);
                    try {
                        int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                        WorldChunk chunk = cm.getWorldChunk(cx, cz);
                        if (chunk != null) {
                            f.complete(copyOf(chunk, key));
                            continue;
                        }
                        if (!LOAD_AHEAD) {
                            f.complete(null);   // off: the walk's own read loads it
                            continue;
                        }
                        loadUnderTicket(cx, cz).whenCompleteAsync((loaded, e) -> {
                            ChunkCopy copy = null;
                            try {
                                WorldChunk c = cm.getWorldChunk(cx, cz);
                                if (c != null) copy = copyOf(c, key);
                            } catch (Throwable ignored) {}
                            f.complete(copy);   // null: the walk's read loads it
                        }, srv);
                    } catch (Throwable t) {
                        f.complete(null);
                    }
                }
            });
        }
    }

    /** See the fields above ("Chunks an edit writes, loaded ahead"). */
    @Override
    public boolean chunksLoaded(long[] positions, int from, int to) {
        var srv = world.getServer();
        if (srv == null || !LOAD_AHEAD) return true;   // off: each write loads its own chunk, as it used to
        boolean onThread = srv.isOnThread(), all = true, queued = false;
        long last = Long.MIN_VALUE;
        for (int i = from; i < to; i++) {
            long key = chunkKey(PackedPos.unpackX(positions[i]), PackedPos.unpackZ(positions[i]));
            if (key == last) continue;   // a run's blocks come a section at a time
            last = key;
            long now = System.nanoTime();
            Loading l = loading.get(key);
            if (l != null && l.doneAt != 0 && now - l.doneAt > ANSWER_KEPT_NS) {   // it may have unloaded since
                loading.remove(key, l);
                l = null;
            }
            if (l == null) {
                if (onThread && world.getChunkManager().getWorldChunk(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)) != null) {
                    continue;
                }
                Loading asked = new Loading();
                l = loading.putIfAbsent(key, asked);
                if (l == null) {
                    l = asked;
                    if (!onThread) {
                        toLoad.add(key);
                        queued = true;
                    }
                }
            }
            if (l.doneAt != 0) continue;
            if (onThread && l.started == 0) startLoading(key, l);   // its writes are next: not behind the queue
            if (l.doneAt != 0) continue;
            if (l.started != 0 && now - l.started > LOAD_WAIT_NS) {   // left to the write
                l.finish();
                continue;
            }
            all = false;
        }
        if (queued) srv.execute(this::startLoads);
        return all;
    }

    /** Chunks asked for, loading while fewer than LOADING_AT_ONCE are under way. On the server thread. */
    private void startLoads() {
        Long key;
        while (loadsUnderWay.get() < LOADING_AT_ONCE && (key = toLoad.poll()) != null) {
            Loading l = loading.get(key);
            if (l != null && l.started == 0) startLoading(key, l);
        }
        if (loading.size() > 4096) {   // answers no one came back for (a cancelled edit's)
            long now = System.nanoTime();
            loading.values().removeIf(l -> l.doneAt != 0 && now - l.doneAt > ANSWER_KEPT_NS);
        }
    }

    /** The chunk loaded (or generated) by the chunk workers, under EDIT_TICKET; {@code l} finishes when it's there. On the server thread. */
    private void startLoading(long key, Loading l) {
        l.started = System.nanoTime();
        try {
            var cm = world.getChunkManager();
            int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
            if (cm.getWorldChunk(cx, cz) != null) {
                l.finish();
                return;
            }
            var future = loadUnderTicket(cx, cz);
            loadsUnderWay.incrementAndGet();
            future.whenComplete((chunk, e) -> {
                l.finish();
                loadsUnderWay.decrementAndGet();
                var srv = world.getServer();
                if (srv != null && !toLoad.isEmpty()) srv.execute(this::startLoads);
            });
        } catch (Throwable t) {
            l.finish();
        }
    }

    /**
     * The chunk held at FULL by EDIT_TICKET and loaded (or generated) by the chunk workers; the future completes when
     * it's there, or can't be. On the server thread.
     */
    private java.util.concurrent.CompletableFuture<?> loadUnderTicket(int cx, int cz) {
        var cm = world.getChunkManager();
        ChunkPos pos = new ChunkPos(cx, cz);
        cm.addTicket(EDIT_TICKET, pos, 0, pos);
        // asked from off the server thread: on it, the call waits there for the chunk (and holds the tick up)
        return java.util.concurrent.CompletableFuture.supplyAsync(
                () -> cm.getChunkFutureSyncOnMainThread(cx, cz, ChunkStatus.FULL, true), net.minecraft.util.Util.getMainWorkerExecutor())
            .thenCompose(f -> f);
    }

    /** The biome at {@code pos}, for biome masks ($plains). */
    @Override
    public String getBiome(BlockPos3i pos) {
        try {
            return world.getBiome(new BlockPos(pos.getX(), pos.getY(), pos.getZ()))
                .getKey().map(k -> k.getValue().toString()).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        try {
            BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState st;
            NbtCompound beNbt = null;
            var srv = world.getServer();
            if (srv != null && !srv.isOnThread()) {
                flush();   // what we wrote from here lands before we read it
                ChunkCopy copy = chunkCopy(bp);
                int i = (bp.getY() >> 4) - copy.bottomSection();
                st = i < 0 || i >= copy.sections().size() ? Blocks.AIR.getDefaultState()
                    : copy.sections().get(i).get(bp.getX() & 15, bp.getY() & 15, bp.getZ() & 15);
                beNbt = copy.blockEntities().get(bp);
            } else {
                st = world.getBlockState(bp);
                // Block-entity data (chest contents, sign text, ...). The old reflective lookup of
                // createNbt()/writeNbt(NbtCompound) matched no 1.21 signature, so this was always
                // null and copy/paste/undo emptied every container and blanked every sign.
                BlockEntity be = st.hasBlockEntity() ? world.getBlockEntity(bp) : null;
                if (be != null) {
                    beNbt = be.createNbtWithId(world.getRegistryManager());   // id: .schem needs the type
                }
            }
            if (beNbt == null) return BLOCK_OF_STATE.computeIfAbsent(st, FabricWorldAccess::blockOf);
            Identifier id = Registries.BLOCK.getId(st.getBlock());
            String sid = Objects.toString(id, "minecraft:air");

            // State properties, spelled the way Property.parse reads them back.
            Map<String, String> props = FabricBlockStates.propertiesOf(st);

            return new PlatformBlock(sid, Collections.unmodifiableMap(props), beNbt);
        } catch (Throwable t) {
            return new PlatformBlock("minecraft:air", Collections.emptyMap());
        }
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        if (block == null) return;
        try {
            int bottomY = world.getBottomY();
            int topY = world.getTopY();
            if (pos.getY() < bottomY || pos.getY() >= topY) {
                LOGGER.warning("setBlock out of world bounds: " + pos + " (worldY=" + bottomY + ".." + (topY - 1) + ")");
                return;
            }
            String idStr = block.getId();
            final NbtCompound beData = FabricBlockStates.blockEntityNbt(block);   // captured, or read from a file
            BlockState cached = beData == null ? STATE_OF_BLOCK.get(block) : null;
            final BlockState state = cached != null ? cached : stateOf(block, pos);
            if (cached == null && beData == null) {
                if (STATE_OF_BLOCK.size() > STATE_OF_BLOCK_MAX) STATE_OF_BLOCK.clear();
                STATE_OF_BLOCK.put(block, state);
            }

            final BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            // Schedule on the server thread when off it; on it, place now. server.execute() alone
            // queues even on the server thread while a task runs (a packet handler, say), so an
            // edit's writes landed after the edit had "finished" — and the next queued edit read
            // the block from before them (two state flips in a row: the second undid the first).
            var srv = world.getServer();
            if (srv != null && !srv.isOnThread()) {
                boolean first = pending.getAndIncrement() == 0;
                writes.add(() -> {
                    try {
                        place(bp, state, beData, idStr);
                    } finally {
                        pending.decrementAndGet();
                    }
                });
                WITH_WRITES.add(this);
                // the first of a burst: a tick budget's worth now, not at the tick's end
                if (first) srv.execute(() -> drain(budgetNanos()));
            } else {
                place(bp, state, beData, idStr);
            }
        } catch (Throwable ignored) {}
    }

    /**
     * Sets the state, then restores block-entity data if the block carried any.
     * Inventories are emptied before a replace: vanilla scatters a replaced chest's
     * items on the ground, and now that undo restores contents, that would duplicate
     * them (WorldEdit clears Clearable block entities the same way).
     */
    private void place(BlockPos bp, BlockState state, NbtCompound beData, String idStr) {
        if (copying) chunkVersions.merge(chunkKey(bp.getX(), bp.getZ()), 1L, Long::sum);   // our copy of it is old now
        if (fast && beData == null && placeFast(bp, state)) {
            placed.incrementAndGet();
            return;
        }
        // Side effects as flags where vanilla has one (neighbors, validation, the listener
        // call that re-paths mobs); the rest are dropped inside the placement's scope. With
        // BuildPali's defaults: exact state, nothing around it reacts (see PlacementPhysics).
        boolean ai = effects.on(SideEffects.Effect.ENTITY_AI);
        int flags = (effects.on(SideEffects.Effect.NEIGHBORS) ? net.minecraft.block.Block.NOTIFY_NEIGHBORS : 0)
            | (ai ? net.minecraft.block.Block.NOTIFY_LISTENERS : 0)
            | (effects.on(SideEffects.Effect.VALIDATION) ? 0 : net.minecraft.block.Block.FORCE_STATE);
        PlacementPhysics.placing(bp, effects,
            () -> placeNow(bp, state, beData, idStr, flags));
        // entity AI off: no listener call, but clients still need the block
        if (!ai) world.getChunkManager().markForUpdate(bp);
        if (effects.get(SideEffects.Effect.LIGHTING)
                == SideEffects.State.DELAYED) {
            DeferredLighting.add(world, bp);
        }
        placed.incrementAndGet();
    }

    /** Blocks put in the world through this access so far. */
    public long placedCount() {
        return placed.get();
    }

    @Override
    public boolean writesInBulk() {
        return fast;
    }

    /**
     * FastAsyncWorldEdit's way for a whole run of blocks (see {@link BulkBlockWriter}): off the server thread (an undo)
     * the run is one queued task; on it, {@link #writeBulkNow}.
     */
    @Override
    public int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, BulkBlockWriter.ChangeSink changes) {
        int n = to - from;
        if (n <= 0) return 0;
        var srv = world.getServer();
        if (srv != null && !srv.isOnThread()) {
            boolean first = pending.getAndAdd(n) == 0;
            chunksLoaded(positions, from, to);   // its chunks not loaded start loading; the drain waits for them
            writes.add(new ChunkWait(positions, from, to, () -> {
                try {
                    writeBulkNow(positions, ids, palette, from, to, changes);
                } finally {
                    pending.addAndGet(-n);
                }
            }));
            WITH_WRITES.add(this);
            if (first) srv.execute(() -> drain(budgetNanos()));
            return n;
        }
        return writeBulkNow(positions, ids, palette, from, to, changes);
    }

    /**
     * The run, block by block into its section as {@link #placeFast} does, but with what no block needs for itself done
     * once: the chunk and section looked up as the run enters them, each palette entry's state worked out once, no
     * block objects made (the one before is the state's), the chunk marked for saving and our copies of it outdated
     * once, and mobs asked to re-path once for the run (vanilla asks every loaded mob, for every block). A block entity
     * on either side, or a block carrying its data, goes vanilla's way. A section the run fills with one block, all 4096
     * of its places, is replaced whole ({@link #fillSection}). On the server thread.
     */
    private int writeBulkNow(long[] positions, int[] ids, Block[] palette, int from, int to, BulkBlockWriter.ChangeSink changes) {
        int bottom = world.getBottomY(), top = world.getTopY();
        SideEffects.State lighting = effects.get(SideEffects.Effect.LIGHTING);
        var light = world.getChunkManager().getLightingProvider();
        var chunks = world.getChunkManager();
        BlockState[] states = new BlockState[palette.length];
        boolean[] carriesData = new boolean[palette.length];
        boolean[] poi = new boolean[palette.length];
        boolean[][] counts = new boolean[palette.length][];   // which heightmaps the state counts for
        BlockPos.Mutable bp = new BlockPos.Mutable();
        long chunkKey = Long.MIN_VALUE;
        WorldChunk chunk = null;
        boolean chunkChanged = false;
        // the chunk's heightmaps, looked up once per chunk (Chunk.getHeightmap was a map lookup per block, four times)
        Heightmap[] heightmaps = new Heightmap[HEIGHTMAPS.length];
        // the chunk's light checks, handed to the light engine as one task (see checkLight)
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
            if (block == null) continue;   // nothing to put there
            int x = PackedPos.unpackX(p), y = PackedPos.unpackY(p), z = PackedPos.unpackZ(p);
            if (y < bottom || y >= top) continue;
            BlockState st = states[id];
            if (st == null) {
                carriesData[id] = FabricBlockStates.blockEntityNbt(block) != null;
                BlockState cached = STATE_OF_BLOCK.get(block);
                st = cached != null ? cached : stateOf(block, new BlockPos3i(x, y, z));
                if (cached == null && !carriesData[id]) {
                    if (STATE_OF_BLOCK.size() > STATE_OF_BLOCK_MAX) STATE_OF_BLOCK.clear();
                    STATE_OF_BLOCK.put(block, st);
                }
                states[id] = st;
                poi[id] = PointOfInterestTypes.isPointOfInterest(st);
                boolean[] c = new boolean[HEIGHTMAPS.length];
                for (int h = 0; h < HEIGHTMAPS.length; h++) c[h] = HEIGHTMAPS[h].getBlockPredicate().test(st);
                counts[id] = c;
            }
            if (carriesData[id]) {
                writeOneVanilla(p, x, y, z, block, changes);
                continue;
            }
            long ck = ChunkPos.toLong(x >> 4, z >> 4);
            if (ck != chunkKey) {
                if (chunkChanged) chunkWritten(chunk, chunkKey);
                rebuildHeightmaps(chunk);
                checkLight(light, chunkKey, lightChecks);
                chunk = world.getChunk(x >> 4, z >> 4);
                chunkKey = ck;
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
            if (sectionKey != lastSection) {   // a section's first block here: are all 4096 next, and all this block?
                lastSection = sectionKey;
                if (to - i >= 4096 && !st.hasBlockEntity() && fillsSection(positions, ids, i, cells)) {
                    int changed = fillSection(chunk, si, st, block, positions, i, heightmaps, lightChecks, lighting, changes);
                    if (changed >= 0) {
                        if (changed > 0) {
                            chunkChanged = true;
                            int bx = x & ~15, by = y & ~15, bz = z & ~15;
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
                        sectionIndex = Integer.MIN_VALUE;   // a new section object in the chunk now
                        continue;
                    }
                }
            }
            int lx = x & 15, ly = y & 15, lz = z & 15;
            BlockState old = section.getBlockState(lx, ly, lz);
            if (old == st) {
                wrote++;   // already so: nothing to write, nothing to undo
                continue;
            }
            if (old.hasBlockEntity() || st.hasBlockEntity()) {
                writeOneVanilla(p, x, y, z, block, changes);
                continue;
            }
            boolean wasEmpty = section.isEmpty();
            section.setBlockState(lx, ly, lz, st);
            for (int h = 0; h < heightmaps.length; h++) {
                Heightmap map = heightmaps[h];
                if (counts[id][h]) {
                    map.trackUpdate(lx, y, lz, st);
                } else if (map.get(lx, lz) - 1 == y) {
                    heightmapsDropped = true;   // rebuilt for the whole chunk below, not scanned down from here
                }
            }
            bp.set(x, y, z);
            if (wasEmpty != section.isEmpty()) light.setSectionStatus(bp, section.isEmpty());
            if (ChunkLightProvider.needsLightUpdate(chunk, bp, old, st)) {
                var sky = chunk.getChunkSkyLight();
                if (st.isAir() && y + 1 >= sky.get(lx, lz)) {
                    skyDropped = true;   // as with the heightmaps: the chunk's surfaces are rebuilt once, at the end
                } else {
                    sky.isSkyLightAccessible(chunk, lx, y, lz);
                }
                if (lighting == SideEffects.State.ON) {
                    lightChecks.add(bp.asLong());
                } else if (lighting == SideEffects.State.DELAYED) {
                    DeferredLighting.add(world, bp);
                }
            }
            chunks.markForUpdate(bp);
            if (old != lastOldPoi) {
                lastOldPoi = old;
                oldIsPoi = PointOfInterestTypes.isPointOfInterest(old);
            }
            if (oldIsPoi || poi[id]) {
                world.onBlockChanged(bp.toImmutable(), old, st);   // a bed, a workstation, a portal
            }
            chunkChanged = true;
            wrote++;
            if (changes != null) {
                if (old != lastOld) {
                    lastOld = old;
                    lastOldBlock = BLOCK_OF_STATE.computeIfAbsent(old, FabricWorldAccess::blockOf);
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
        if (chunkChanged) chunkWritten(chunk, chunkKey);
        rebuildHeightmaps(chunk);
        checkLight(light, chunkKey, lightChecks);
        placed.addAndGet(wrote);
        if (minX <= maxX && effects.on(SideEffects.Effect.ENTITY_AI)) repathMobs(minX, minY, minZ, maxX, maxY, maxZ);
        return handled;
    }

    /**
     * A chunk's light checks as one task for the light engine. Vanilla's checkBlock hands the light thread a task per
     * block (a lambda, a mailbox message and a wake-up each): a quarter of a bulk write's time. The same checks are made
     * by the engine's own block and sky light providers, at the same stage (after the chunk's pending light updates), in
     * a task of ServerLightingProvider.enqueue(x, z) for the chunk: on the light thread.
     */
    private static void checkLight(net.minecraft.world.chunk.light.LightingProvider light, long chunkKey, LightChecks checks) {
        if (checks.size == 0) return;
        final long[] positions = Arrays.copyOf(checks.positions, checks.size);
        checks.size = 0;
        if (!(light instanceof net.minecraft.server.world.ServerLightingProvider server)) {
            BlockPos.Mutable m = new BlockPos.Mutable();
            for (long p : positions) light.checkBlock(m.set(p));
            return;
        }
        final Thread caller = Thread.currentThread();
        server.enqueue(ChunkPos.getPackedX(chunkKey), ChunkPos.getPackedZ(chunkKey)).thenRun(() -> {
            BlockPos.Mutable m = new BlockPos.Mutable();
            if (Thread.currentThread() == caller) {   // done before we got here: then vanilla's way, from this thread
                for (long p : positions) server.checkBlock(m.set(p));
                return;
            }
            var blockLight = server.get(net.minecraft.world.LightType.BLOCK);
            var skyLight = server.get(net.minecraft.world.LightType.SKY);
            for (long p : positions) {
                m.set(p);
                blockLight.checkBlock(m);
                skyLight.checkBlock(m);
            }
        });
    }

    /** A chunk's light checks so far (see {@link #checkLight}). */
    private static final class LightChecks {
        long[] positions = new long[256];
        int size;

        void add(long pos) {
            if (size == positions.length) positions = Arrays.copyOf(positions, size * 2);
            positions[size++] = pos;
        }
    }

    /**
     * Whether {@code positions[from..from+4096)} are all 4096 places of one section, each to get {@code ids[from]}.
     * {@code cells} (64 longs) marks the places seen: a place twice means another is missing.
     */
    private static boolean fillsSection(long[] positions, int[] ids, int from, long[] cells) {
        long section = positions[from] & PackedPos.SECTION_MASK;
        int id = ids[from];
        Arrays.fill(cells, 0L);
        for (int k = from, end = from + 4096; k < end; k++) {
            long p = positions[k];
            if ((p & PackedPos.SECTION_MASK) != section || ids[k] != id) return false;
            int local = (int) ((p >>> 30) & 0xF00 | (p & 15) << 4 | (p >>> 12) & 15);   // x << 8 | y << 4 | z
            long bit = 1L << local;
            if ((cells[local >>> 6] & bit) != 0) return false;
            cells[local >>> 6] |= bit;
        }
        return true;
    }

    /**
     * FastAsyncWorldEdit's way for a section an edit fills with one block: a new section of that block put in the old
     * one's place, instead of 4096 writes into it. The blocks it had are read, for history, the light checks, the
     * clients and points of interest, as {@link #writeBulkNow} reads them; the heightmaps and the sky light's surface
     * are brought up to date a column at a time, not a block at a time, to what the block-by-block way leaves.
     * A section with a block entity in it is left to the block-by-block way (-1). On the server thread.
     *
     * @return how many of the section's blocks changed, or -1: not done
     */
    private int fillSection(WorldChunk chunk, int si, BlockState st, Block block, long[] positions, int from,
                            Heightmap[] heightmaps, LightChecks lightChecks, SideEffects.State lighting,
                            BulkBlockWriter.ChangeSink changes) {
        ChunkSection old = chunk.getSection(si);
        if (old.hasAny(BlockState::hasBlockEntity)) return -1;
        var chunks = world.getChunkManager();
        boolean poi = PointOfInterestTypes.isPointOfInterest(st) || old.hasAny(PointOfInterestTypes::isPointOfInterest);
        BlockPos.Mutable bp = new BlockPos.Mutable();
        BlockState lastOld = null;
        Block lastOldBlock = null;
        int changed = 0;
        for (int k = from, end = from + 4096; k < end; k++) {
            long p = positions[k];
            int x = PackedPos.unpackX(p), y = PackedPos.unpackY(p), z = PackedPos.unpackZ(p);
            BlockState was = old.getBlockState(x & 15, y & 15, z & 15);
            if (was == st) continue;
            changed++;
            bp.set(x, y, z);
            if (ChunkLightProvider.needsLightUpdate(chunk, bp, was, st)) {
                if (lighting == SideEffects.State.ON) {
                    lightChecks.add(bp.asLong());
                } else if (lighting == SideEffects.State.DELAYED) {
                    DeferredLighting.add(world, bp);
                }
            }
            chunks.markForUpdate(bp);
            if (poi) world.onBlockChanged(bp.toImmutable(), was, st);
            if (changes != null) {
                if (was != lastOld) {
                    lastOld = was;
                    lastOldBlock = BLOCK_OF_STATE.computeIfAbsent(was, FabricWorldAccess::blockOf);
                }
                changes.changed(p, lastOldBlock, block);
            }
        }
        if (changed == 0) return 0;

        ChunkSection filled = new ChunkSection(
            new PalettedContainer<>(net.minecraft.block.Block.STATE_IDS, st, PalettedContainer.PaletteProvider.BLOCK_STATE),
            old.getBiomeContainer());
        chunk.getSectionArray()[si] = filled;
        int bottom = chunk.sectionIndexToCoord(si) << 4, top = bottom + 15;
        if (old.isEmpty() != filled.isEmpty()) {
            chunks.getLightingProvider().setSectionStatus(
                bp.set(chunk.getPos().getStartX(), bottom, chunk.getPos().getStartZ()), filled.isEmpty());
        }
        // Heightmaps. The fill's block counts (a solid one): the column's top is at least the section's. It does not
        // (air): a top the section held goes down to the next block below that counts, which trackUpdate looks for.
        for (int h = 0; h < heightmaps.length; h++) {
            Heightmap map = heightmaps[h];
            boolean counts = HEIGHTMAPS[h].getBlockPredicate().test(st);
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    if (counts) {
                        map.trackUpdate(lx, top, lz, st);
                    } else {
                        int below = map.get(lx, lz) - 1;
                        // as above: a top inside the section goes down, and the chunk's are rebuilt once at the end
                        if (below >= bottom && below <= top) heightmapsDropped = true;
                    }
                }
            }
        }
        // The sky light's surface (the highest face that stops light) as a block-by-block write leaves it: the section's
        // top face and the one under it first; then, if the surface is in the section or under it, the face it is on
        // (each face inside is as the one under the top now) or the section's bottom face. A fill with air takes
        // surfaces away instead, which is a search down each column: left to the rebuild, as the heightmaps are.
        var sky = chunk.getChunkSkyLight();
        if (st.isAir()) {
            skyDropped = true;
            return changed;
        }
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                sky.isSkyLightAccessible(chunk, lx, top, lz);
                int surface = sky.get(lx, lz);
                if (surface < top) sky.isSkyLightAccessible(chunk, lx, surface <= bottom ? bottom : surface - 1, lz);
            }
        }
        return changed;
    }

    /** One block of a run the vanilla way (block entities, block data), what was there recorded first. */
    private void writeOneVanilla(long p, int x, int y, int z, Block block, BulkBlockWriter.ChangeSink changes) {
        BlockPos3i pos = new BlockPos3i(x, y, z);
        Block before = changes != null ? getBlock(pos) : null;
        setBlock(pos, block);
        if (changes != null) changes.changed(p, before, block);
    }

    /** A chunk a run wrote into: saved with the world, and our copies of it out of date. */
    /**
     * A write that takes a column's top block away leaves the heightmaps to be rebuilt: vanilla's trackUpdate would
     * look for the new top a block at a time, from where the old one was down to whatever is next — down a box just
     * emptied, that is the box's height for every column, four times over (a 1M set to air spent 250 ms of its 670 in
     * there, a 4M undo 810). The chunk's are rebuilt in one pass instead, which starts at its highest section holding
     * anything, so the emptied space above costs nothing. Raising a column (a block that counts) is still tracked as
     * it is written: that is a comparison, not a search.
     */
    private boolean heightmapsDropped = false;
    private static final java.util.Set<Heightmap.Type> HEIGHTMAP_TYPES = java.util.EnumSet.copyOf(java.util.List.of(HEIGHTMAPS));

    /**
     * The sky light's surfaces go the same way as the heightmaps above: taking a column's top blocker away makes
     * vanilla look for the next one down, a block at a time (70 ms of a 1M set to air). The chunk's are rebuilt in one
     * pass instead, which starts at its highest section holding anything.
     */
    private boolean skyDropped = false;

    /** On the server thread, with the chunk's writes done and before its light checks are handed over. */
    private void rebuildHeightmaps(WorldChunk chunk) {
        if (chunk != null && skyDropped) chunk.getChunkSkyLight().refreshSurfaceY(chunk);
        skyDropped = false;
        if (!heightmapsDropped) return;
        heightmapsDropped = false;
        if (chunk != null) Heightmap.populateHeightmaps(chunk, HEIGHTMAP_TYPES);
    }

    private void chunkWritten(WorldChunk chunk, long key) {
        chunk.setNeedsSaving(true);
        if (copying) chunkVersions.merge(key, 1L, Long::sum);
    }

    /** Mobs near a run that are walking a path look for a new one: the run may have walled it off or opened a shorter. */
    private void repathMobs(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        Box around = new Box(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).expand(32);
        for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, around, m -> m.getNavigation().getCurrentPath() != null)) {
            mob.getNavigation().recalculatePath();
        }
    }

    /**
     * FastAsyncWorldEdit's way: the state goes straight into its chunk section, and the chunk's own bookkeeping
     * follows — heightmaps, the section's light status, sky light and the light check (as the lighting side effect
     * says), the clients' copy, points of interest, saving. What vanilla's setBlockState adds around that is left out:
     * the old block's and the new one's reactions (onStateReplaced, onBlockAdded) and the neighbor and shape updates,
     * which are off whenever this runs. A block entity on either side takes vanilla's way (false).
     * On the server thread.
     */
    private boolean placeFast(BlockPos bp, BlockState state) {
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
        if (wasEmpty != section.isEmpty()) light.setSectionStatus(bp, section.isEmpty());
        if (ChunkLightProvider.needsLightUpdate(chunk, bp, old, state)) {
            chunk.getChunkSkyLight().isSkyLightAccessible(chunk, lx, y, lz);
            switch (effects.get(SideEffects.Effect.LIGHTING)) {
                case ON -> light.checkBlock(bp);
                case DELAYED -> DeferredLighting.add(world, bp);
                case OFF -> { }
            }
        }
        if (effects.on(SideEffects.Effect.ENTITY_AI)) {
            world.updateListeners(bp, old, state, net.minecraft.block.Block.NOTIFY_LISTENERS);   // clients, and mobs re-path
        } else {
            world.getChunkManager().markForUpdate(bp);
        }
        if (PointOfInterestTypes.isPointOfInterest(old)
                || PointOfInterestTypes.isPointOfInterest(state)) {
            world.onBlockChanged(bp, old, state);   // a bed, a workstation, a portal: villagers and portals find it
        }
        chunk.setNeedsSaving(true);
        return true;
    }

    /** The state a block names: its id and properties (with a warning, air for a name nothing has). */
    private static BlockState stateOf(Block block, BlockPos3i pos) {
        String idStr = block.getId();
        Identifier id = Identifier.tryParse(idStr);
        if (id == null) {
            LOGGER.warning("Invalid block id: " + idStr + " at " + pos);
        }
        net.minecraft.block.Block mcBlock = null;
        if (id != null) {
            mcBlock = Registries.BLOCK.get(id);
        }
        if (mcBlock == null) {
            LOGGER.warning("Block not found in registry: " + idStr + " at " + pos + " (placing air)");
            mcBlock = Blocks.AIR;
        }
        // Properties (facing, axis, half, ...) — without them every paste and undo
        // put stairs/logs/doors back in their default orientation.
        return FabricBlockStates.withProperties(mcBlock.getDefaultState(), block.getProperties());
    }

    /** The block for a state with no block-entity data (one per state: see BLOCK_OF_STATE). */
    private static PlatformBlock blockOf(BlockState st) {
        return new PlatformBlock(Objects.toString(Registries.BLOCK.getId(st.getBlock()), "minecraft:air"),
            FabricBlockStates.propertiesOf(st));
    }

    private void placeNow(BlockPos bp, BlockState state, NbtCompound beData, String idStr, int flags) {
        try {
            Clearable.clear(world.getBlockEntity(bp));
            if (!world.setBlockState(bp, state, flags)) {
                LOGGER.warning("setBlockState returned false at " + bp + " for " + idStr);
            }
            if (beData != null && !beData.isEmpty()) {
                BlockEntity be = world.getBlockEntity(bp);
                if (be != null) {
                    NbtCompound upgradedNbt = LegacyNbtFixer.fixBlockEntity(beData, idStr);
                    be.read(upgradedNbt, world.getRegistryManager());
                    be.markDirty();
                    // clients render signs, banners, heads... from the synced block entity
                    world.updateListeners(bp, state, state, net.minecraft.block.Block.NOTIFY_LISTENERS);
                }
            }
        } catch (Throwable t) {
            LOGGER.warning("setBlock failed at " + bp + " for " + idStr + ": " + t.getMessage());
        }
    }

    @Override
    public void setBlockPacked(long packedPos, int blockId) {
        // Unpack coordinates from packed format
        try {
            int x = (int) ((packedPos >>> 38) & ((1L << 26) - 1L));
            int z = (int) ((packedPos >>> 12) & ((1L << 26) - 1L));
            int y = (int) (packedPos & ((1L << 12) - 1L));

            BlockPos3i pos = new BlockPos3i(x, y, z);
            BlockPos mcPos = new BlockPos(x, y, z);

            // Try GlobalBlockPalette first to get Block object
            Block block = null;
            try {
                Class<?> paletteClass = Class.forName("dev.buildpali.core.logic.palette.GlobalBlockPalette");
                Object blockObj = paletteClass.getMethod("getBlock", int.class).invoke(null, blockId);
                if (blockObj instanceof Block) {
                    block = (Block) blockObj;
                }
            } catch (Exception ignored) {}

            if (block != null) {
                // GlobalBlockPalette에서 가져온 블록 사용
                setBlock(pos, block);
                return;
            }

            // GlobalBlockPalette 없이도 작동하도록 fallback 추가
            // blockId로부터 블록을 재구성할 수 없으므로 적어도 돌(stone)이라도 배치
            // 더 나은 방법: 캐시된 블록 정보를 사용
            try {
                Class<?> paletteClass = Class.forName("dev.buildpali.core.logic.palette.GlobalBlockPalette");
                String canonical = (String) paletteClass.getMethod("getCanonical", int.class).invoke(null, blockId);
                if (canonical != null && !canonical.isEmpty()) {
                    // 정확한 블록 ID 획득
                    Identifier id = Identifier.tryParse(canonical);
                    if (id != null) {
                        net.minecraft.block.Block mcBlock = Registries.BLOCK.get(id);
                        if (mcBlock != null) {
                            BlockState state = mcBlock.getDefaultState();
                            var srv = world.getServer();
                            if (srv != null) {
                                srv.execute(() -> world.setBlockState(mcPos, state, 3));
                            } else {
                                world.setBlockState(mcPos, state, 3);
                            }
                            return;
                        }
                    }
                }
            } catch (Exception ignored) {}

            // 최후의 수단: setBlock with AIR (안전한 fallback)
            setBlock(pos, new SimpleBlock("minecraft:air", Collections.emptyMap()));
        } catch (Throwable t) {
            // Silent fail
        }
    }

    @Override
    public String getWorldName() {
        try {
            return world.getRegistryKey().getValue().toString();
        } catch (Throwable t) {
            return "unknown";
        }
    }

    @Override
    public void flush() {
        if (pending.get() == 0) return;
        var srv = world.getServer();
        if (srv == null) return;
        if (srv.isOnThread()) {   // the queue is ours to run: the drain would wait for this tick to end
            placeQueued();
            return;
        }
        if (pending.get() <= FLUSH_AT_ONCE) {   // a few: placed now, as server.execute placed them
            srv.submit(this::placeQueued).join();
            if (pending.get() == 0) return;
        }
        // off it: the drain places them tick by tick. A server that stops draining (stopped, or waiting on
        // this thread) mustn't hang us for good.
        int last = pending.get();
        long stalledSince = System.nanoTime();
        while (pending.get() > 0) {
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            int now = pending.get();
            if (now != last) {
                last = now;
                stalledSince = System.nanoTime();
            } else if (System.nanoTime() - stalledSince > 30_000_000_000L) {
                LOGGER.warning("flush: " + now + " writes haven't moved in 30 s, not waiting for them");
                return;
            }
        }
    }

    @Override
    public void spawnEntity(EntityData entity) { /* no-op */ }

    @Override
    public void removeEntity(EntityData entity) { /* no-op */ }

    @Override
    public void modifyEntity(EntityData before, EntityData after) { /* no-op */ }
}
