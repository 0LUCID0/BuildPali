package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.platform.fabric.v1_21_1.command.OwnedBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.ServerBuilder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.protection.LandProtectionGuard;
import dev.buildpali.core.logic.protection.ProtectedWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPlayerConfigHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.LightType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal WorldAccess adapter for Fabric server worlds with bulk placement and section-level history hooks.
 *
 * <p>Parts: factory and protection/actor bindings ({@link #forPlayer}), off-thread write queue drain ({@link #flush}),
 * chunk preloading and single-block read/write ({@link #getBlock}, {@link #setBlock}), bulk box/array/section
 * operations ({@link #fillBoxBulk}, {@link #writeBulk}, {@link #revertSection}, {@link #applySection}), and state caches.
 */
public class FabricWorldAccess implements WorldAccess, BulkBlockWriter, ProtectedWorldAccess {
    private final ServerWorld world;
    private final SideEffects.Settings effects;
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-world-io");

    private static final Set<FabricWorldAccess> WITH_WRITES = ConcurrentHashMap.newKeySet();
    private static boolean drainRegistered = false;
    private static final int FLUSH_AT_ONCE = 8192;
    private final ConcurrentLinkedQueue<Runnable> writes = new ConcurrentLinkedQueue<>();
    private final AtomicInteger pending = new AtomicInteger();
    private final AtomicLong placed = new AtomicLong();
    private final boolean fast;
    private final LandProtectionGuard protectionGuard;
    // block-entity policy: whose writes these are (no player: the non-operator rules)
    private volatile String actorPlayerId;
    private ServerPlayerEntity actor;
    private volatile BlockEntityActor baseActor = BlockEntityActor.PLAYER;
    private final AtomicLong blockEntityBlocked = new AtomicLong();

    static final Map<BlockState, PlatformBlock> BLOCK_OF_STATE = new ConcurrentHashMap<>();
    static final Map<Block, BlockState> STATE_OF_BLOCK = Collections.synchronizedMap(new IdentityHashMap<>());
    static final Map<String, BlockState> DEFAULT_STATE_BY_ID = new ConcurrentHashMap<>(256);
    static final int STATE_OF_BLOCK_MAX = 16384;
    private static final class StateCache {
        BlockState state;
        PlatformBlock block;
    }
    private static final ThreadLocal<StateCache> READ_CACHE = ThreadLocal.withInitial(StateCache::new);

    private final FabricChunkAccessHelper chunkHelper;
    private final FabricBulkPlacementHelper bulkHelper;

    public FabricWorldAccess(ServerWorld world) {
        this(world, true);
    }

    public FabricWorldAccess(ServerWorld world, boolean physics) {
        this(world, physics ? SideEffects.ALL_ON : SideEffects.DEFAULTS);
    }

    public FabricWorldAccess(ServerWorld world, SideEffects.Settings effects) {
        this(world, effects, false);
    }

    public FabricWorldAccess(ServerWorld world, SideEffects.Settings effects, boolean fast) {
        this(world, effects, fast, LandProtectionGuard.ALLOW_ALL);
    }

    public FabricWorldAccess(ServerWorld world, SideEffects.Settings effects, boolean fast, LandProtectionGuard protectionGuard) {
        this.world = world;
        this.effects = effects;
        this.fast = fast
            && !effects.on(SideEffects.Effect.NEIGHBORS)
            && !effects.on(SideEffects.Effect.UPDATE)
            && !effects.on(SideEffects.Effect.VALIDATION);
        this.protectionGuard = protectionGuard != null ? protectionGuard : LandProtectionGuard.ALLOW_ALL;
        this.chunkHelper = new FabricChunkAccessHelper(world);
        this.bulkHelper = new FabricBulkPlacementHelper(this, world, effects, this.chunkHelper, this.protectionGuard);
        registerDrain();
    }

    /**
     * For the edits {@code player} gave: what land, the block entities and the speed they may write at go by them, and
     * still do when they have left before the edit starts. So hand on the player who gave the command, never one looked
     * up later. Edits nobody gave (the server's own, a rollback) use a constructor; a command block or the console comes
     * as {@link ServerBuilder}'s stand-in.
     */
    public static FabricWorldAccess forPlayer(ServerWorld world, ServerPlayerEntity player) {
        Objects.requireNonNull(player, "an edit without its player would be held back by no land");
        String playerId = player.getUuidAsString();
        FabricWorldAccess access = new FabricWorldAccess(world, SideEffects.of(playerId), UtilPlayerConfigHandler.isFastMode(playerId),
            new LandProtectionGuard(FabricLandProtectionService.checkerFor(world, player)));
        access.actorPlayerId = playerId;
        access.actor = player;
        access.baseActor = player instanceof OwnedBuilder ? BlockEntityActor.AI
            : ServerBuilder.is(player) ? BlockEntityActor.PLAYER : BlockEntityWriteGate.baseActorOf(player);
        return access;
    }

    /** The player (or outside program) whose edits these are, kept when they leave meanwhile; null when nobody's. */
    public ServerPlayerEntity actor() {
        return actor;
    }

    /** Who a block-entity write made now is by: a restore, the AI during the player's AI run, else this access's player. */
    BlockEntityActor writeActor() {
        return BlockEntityWriteScope.actorFor(actorPlayerId, baseActor);
    }

    void noteBlockEntityBlocked(int parts) {
        blockEntityBlocked.addAndGet(parts);
    }

    @Override
    public boolean isProtectionActive() {
        return protectionGuard.isActive();
    }

    @Override
    public boolean canWriteBlock(int x, int y, int z) {
        return protectionGuard.canModifyAndCount(x, y, z);
    }

    @Override
    public long getProtectionSkippedCount() {
        return protectionGuard.skippedCount();
    }

    private static void registerDrain() {
        synchronized (WITH_WRITES) {
            if (drainRegistered) return;
            drainRegistered = true;
        }
        dev.buildpali.core.logic.history.DiskBackedChangeSet.setRawBlockDataCodec(
            new dev.buildpali.core.logic.history.DiskBackedChangeSet.RawBlockDataCodec() {
                @Override
                public boolean writeIfSupported(Block block, java.io.DataOutputStream out) throws java.io.IOException {
                    if (block instanceof PlatformBlock pb) {
                        net.minecraft.nbt.NbtCompound nbt = pb.rawBlockEntityNbt();
                        if (nbt != null && !nbt.isEmpty()) {
                            out.writeByte(2);
                            net.minecraft.nbt.NbtIo.write(nbt, out);
                            return true;
                        }
                    }
                    return false;
                }

                @Override
                public Block read(String id, Map<String, String> props, java.io.DataInputStream in)
                        throws java.io.IOException {
                    net.minecraft.nbt.NbtCompound nbt = net.minecraft.nbt.NbtIo.readCompound(in);
                    return new PlatformBlock(id, props, nbt);
                }
            });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> drainWithinBudget());
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (FabricWorldAccess a : WITH_WRITES) {
                a.writes.clear();
                a.pending.set(0);
            }
            WITH_WRITES.clear();
        });
    }

    public static boolean hasPendingWritesFor(ServerWorld world) {
        if (world == null || WITH_WRITES.isEmpty()) {
            return false;
        }
        for (FabricWorldAccess access : WITH_WRITES) {
            if (access.world == world && !access.writes.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static void drainWithinBudget() {
        if (WITH_WRITES.isEmpty()) return;
        long allowed = FabricScheduler.currentAvailableEditBudgetNanos(
            BuildPaliConfig.tickTimeBudgetMs(CommandServices.getConfigSupplier()));
        if (allowed <= 0L) return;
        long start = System.nanoTime();
        drain(allowed);
        FabricScheduler.recordCurrentEditTimeSpent(System.nanoTime() - start);
    }

    /** Which access the next drain serves first; server thread only. */
    private static int drainStart;

    /**
     * Runs queued writes until the budget is spent: one from each access in turn, starting one further along each
     * call, so jobs running together share the tick (they used to go in the set's hash order, one job taking the
     * whole budget while another got none). Jobs that may write the same blocks don't run together
     * ({@code PlayerWorkQueue}'s admission), so the turn order doesn't change what ends up in the world.
     */
    private static void drain(long budgetNs) {
        if (WITH_WRITES.isEmpty()) return;
        long end = System.nanoTime() + budgetNs;
        List<FabricWorldAccess> order = new ArrayList<>(WITH_WRITES);
        int n = order.size();
        int start = Math.floorMod(drainStart++, n);
        boolean[] waiting = new boolean[n];   // its next write waits for chunks: skip it for the rest of this drain
        boolean ran = true;
        outer:
        while (ran) {
            ran = false;
            for (int k = 0; k < n; k++) {
                int i = (start + k) % n;
                if (waiting[i]) continue;
                FabricWorldAccess a = order.get(i);
                Runnable r = a.writes.peek();
                if (r == null) continue;
                if (r instanceof ChunkWait w && !w.ready().getAsBoolean()) {
                    waiting[i] = true;
                    continue;
                }
                a.writes.poll();
                if (!a.effects.on(SideEffects.Effect.NEIGHBORS) && !a.effects.on(SideEffects.Effect.UPDATE)) {
                    PlacementPhysics.withoutPhysics(r);
                } else {
                    r.run();
                }
                ran = true;
                if (System.nanoTime() > end) break outer;
            }
        }
        for (FabricWorldAccess a : order) {
            a.bulkHelper.finishSectionColumn();   // the tick that follows sees every written column finished
            if (!a.writes.isEmpty()) continue;
            WITH_WRITES.remove(a);
            if (!a.writes.isEmpty()) WITH_WRITES.add(a);   // a write came in meanwhile
        }
    }

    private void placeQueued() {
        Runnable r;
        while ((r = writes.poll()) != null) {
            if (!effects.on(SideEffects.Effect.NEIGHBORS) && !effects.on(SideEffects.Effect.UPDATE)) {
                PlacementPhysics.withoutPhysics(r);
            } else {
                r.run();
            }
        }
        bulkHelper.finishSectionColumn();
    }

    /** {@link #prefetch} for an edit that reads along {@code line} (x, y, z under 8 blocks apart), {@code reach} to each side. */
    public void prefetchAlong(List<double[]> line, int reach) {
        chunkHelper.prefetchAlong(line, reach);
    }

    @Override
    public void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        chunkHelper.prefetch(minX, minY, minZ, maxX, maxY, maxZ, true);
    }

    @Override
    public void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean includeBlockEntities) {
        chunkHelper.prefetch(minX, minY, minZ, maxX, maxY, maxZ, includeBlockEntities);
    }

    @Override
    public boolean chunksLoaded(long[] positions, int from, int to) {
        return chunkHelper.chunksLoaded(positions, from, to);
    }

    @Override
    public String getBiome(BlockPos3i pos) {
        try {
            return world.getBiome(new BlockPos(pos.getX(), pos.getY(), pos.getZ()))
                .getKey().map(k -> k.getValue().toString()).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The biome stored for the 4x4x4 cell x, y, z (block coordinates divided by 4); null when it cannot be read. */
    public String cellBiome(int x, int y, int z) {
        return world.getBiomeForNoiseGen(x, y, z).getKey().map(k -> k.getValue().toString()).orElse(null);
    }

    @Override
    public int lowestY() {
        return world.getBottomY();
    }

    @Override
    public int getBlockLight(BlockPos3i pos) {
        return light(LightType.BLOCK, pos);
    }

    @Override
    public int getSkyLight(BlockPos3i pos) {
        return light(LightType.SKY, pos);
    }

    /** The game's own light at {@code pos}, its chunk loaded first as a block read does: an unloaded chunk would answer 0. */
    private int light(LightType type, BlockPos3i pos) {
        var srv = world.getServer();
        if (srv != null && !srv.isOnThread()) chunkHelper.chunkCopy(pos.getX(), pos.getZ());
        else world.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        return world.getLightLevel(type, new BlockPos(pos.getX(), pos.getY(), pos.getZ()));
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        return readBlock(pos.getX(), pos.getY(), pos.getZ(), true);
    }

    @Override
    public Block getBlockSnapshot(int x, int y, int z) {
        return readBlock(x, y, z, false);
    }

    @Override
    public void readBox(int x0, int y0, int z0, int nx, int ny, int nz, Block[] out) {
        var srv = world.getServer();
        if (srv == null || srv.isOnThread() || nx <= 0 || ny <= 0 || nz <= 0) {
            int idx = 0;
            for (int x = 0; x < nx; x++) {
                int wx = x0 + x;
                for (int y = 0; y < ny; y++) {
                    int wy = y0 + y;
                    for (int z = 0; z < nz; z++, idx++) {
                        out[idx] = readBlock(wx, wy, z0 + z, false);
                    }
                }
            }
            return;
        }
        BlockState lastSt = null;
        PlatformBlock lastBlock = null;
        BlockPos.Mutable mpos = new BlockPos.Mutable();
        BlockState airState = Blocks.AIR.getDefaultState();
        int maxCx = (x0 + nx - 1) >> 4;
        int maxCz = (z0 + nz - 1) >> 4;
        int maxSy = (y0 + ny - 1) >> 4;
        int nyNz = ny * nz;
        for (int cx = x0 >> 4; cx <= maxCx; cx++) {
            int wx0 = Math.max(x0, cx << 4);
            int wx1 = Math.min(x0 + nx - 1, (cx << 4) + 15);
            for (int cz = z0 >> 4; cz <= maxCz; cz++) {
                int wz0 = Math.max(z0, cz << 4);
                int wz1 = Math.min(z0 + nz - 1, (cz << 4) + 15);
                ChunkCopy copy = chunkHelper.chunkCopy(cx << 4, cz << 4);
                int bottomSec = copy.bottomSection();
                var sections = copy.sections();
                var beMap = copy.blockEntities();
                for (int sy = y0 >> 4; sy <= maxSy; sy++) {
                    int wy0 = Math.max(y0, sy << 4);
                    int wy1 = Math.min(y0 + ny - 1, (sy << 4) + 15);
                    int si = sy - bottomSec;
                    var sec = (si >= 0 && si < sections.size()) ? sections.get(si) : null;
                    boolean outOfWorld = si < 0 || si >= sections.size();
                    // per section: one chest in a cave must not cost a lookup for every cell of the chunk
                    boolean hasBe = false;
                    for (BlockPos be : beMap.keySet()) hasBe |= be.getY() >> 4 == sy;
                    if (!hasBe && (outOfWorld || sec != null)) {
                        // one state throughout (air above the ground, mostly): the palette answers for all 4096 cells
                        BlockState first = outOfWorld ? airState : sec.get(0, 0, 0);
                        if (outOfWorld || !sec.hasAny(s -> s != first)) {
                            PlatformBlock block = cachedPlatformBlock(first);
                            for (int wx = wx0; wx <= wx1; wx++) {
                                for (int wy = wy0; wy <= wy1; wy++) {
                                    int row = (wx - x0) * nyNz + (wy - y0) * nz - z0;
                                    Arrays.fill(out, row + wz0, row + wz1 + 1, block);
                                }
                            }
                            continue;
                        }
                    }
                    for (int wx = wx0; wx <= wx1; wx++) {
                        int lx = wx & 15;
                        int xOff = (wx - x0) * nyNz;
                        for (int wy = wy0; wy <= wy1; wy++) {
                            int ly = wy & 15;
                            int row = xOff + (wy - y0) * nz - z0;
                            for (int wz = wz0; wz <= wz1; wz++) {
                                BlockState st;
                                if (outOfWorld) {
                                    st = airState;
                                } else if (sec != null) {
                                    st = sec.get(lx, ly, wz & 15);
                                } else {
                                    BlockPos bp = new BlockPos(wx, wy, wz);
                                    st = srv.submit(() -> world.getBlockState(bp)).join();
                                }
                                NbtCompound beNbt = hasBe ? beMap.get(mpos.set(wx, wy, wz)) : null;
                                if (beNbt == null) {
                                    if (st != lastSt) {
                                        lastSt = st;
                                        PlatformBlock cached = BLOCK_OF_STATE.get(st);
                                        lastBlock = cached != null ? cached : BLOCK_OF_STATE.computeIfAbsent(st, FabricWorldAccess::blockOf);
                                    }
                                    out[row + wz] = lastBlock;
                                } else {
                                    Identifier id = Registries.BLOCK.getId(st.getBlock());
                                    String sid = Objects.toString(id, "minecraft:air");
                                    out[row + wz] = new PlatformBlock(sid, FabricBlockStates.propertiesOf(st), beNbt);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public Block uniformSectionSnapshot(int sectionX, int sectionY, int sectionZ) {
        try {
            var srv = world.getServer();
            BlockState first;
            if (srv != null && !srv.isOnThread()) {
                ChunkCopy copy = chunkHelper.chunkCopy(sectionX << 4, sectionZ << 4);
                if (!copy.blockEntities().isEmpty()) {
                    for (BlockPos bePos : copy.blockEntities().keySet()) {
                        if ((bePos.getY() >> 4) == sectionY) {
                            return null;
                        }
                    }
                }
                int i = sectionY - copy.bottomSection();
                if (i < 0 || i >= copy.sections().size()) {
                    return null;
                }
                var sec = copy.sections().get(i);
                if (sec == null) {
                    return null;
                }
                first = sec.get(0, 0, 0);
                if (sec.hasAny(s -> s != first)) {
                    return null;
                }
            } else {
                var chunk = world.getChunkManager().getWorldChunk(sectionX, sectionZ);
                if (chunk == null) {
                    return null;
                }
                int i = sectionY - chunk.getBottomSectionCoord();
                var arr = chunk.getSectionArray();
                if (i < 0 || i >= arr.length) {
                    return null;
                }
                var sec = arr[i];
                if (sec.hasAny(BlockState::hasBlockEntity)) {
                    return null;
                }
                first = sec.getBlockState(0, 0, 0);
                if (sec.hasAny(s -> s != first)) {
                    return null;
                }
            }
            if (first.hasBlockEntity()) {
                return null;
            }
            return cachedPlatformBlock(first);
        } catch (Throwable t) {
            return null;
        }
    }

    private static PlatformBlock cachedPlatformBlock(BlockState st) {
        StateCache rc = READ_CACHE.get();
        if (rc.state == st) {
            return rc.block;
        }
        PlatformBlock cached = BLOCK_OF_STATE.get(st);
        PlatformBlock res = cached != null ? cached : BLOCK_OF_STATE.computeIfAbsent(st, FabricWorldAccess::blockOf);
        rc.state = st;
        rc.block = res;
        return res;
    }

    /** A per-thread position for block entity lookups in chunk copies (equal to any BlockPos at the same cell). */
    private static final ThreadLocal<BlockPos.Mutable> READ_POS = ThreadLocal.withInitial(BlockPos.Mutable::new);

    private Block readBlock(int x, int y, int z, boolean flushPending) {
        try {
            BlockState st;
            NbtCompound beNbt = null;
            var srv = world.getServer();
            if (srv != null && !srv.isOnThread()) {
                if (flushPending) flush();
                ChunkCopy copy = chunkHelper.chunkCopy(x, z);
                int i = (y >> 4) - copy.bottomSection();
                if (i < 0 || i >= copy.sections().size()) {
                    st = Blocks.AIR.getDefaultState();
                } else {
                    var sec = copy.sections().get(i);
                    if (sec != null) {
                        st = sec.get(x & 15, y & 15, z & 15);
                    } else {
                        BlockPos bp = new BlockPos(x, y, z);
                        st = srv.submit(() -> world.getBlockState(bp)).join();
                    }
                }
                if (!copy.blockEntities().isEmpty()) {
                    beNbt = copy.blockEntities().get(READ_POS.get().set(x, y, z));
                }
            } else {
                BlockPos bp = new BlockPos(x, y, z);
                st = world.getBlockState(bp);
                BlockEntity be = st.hasBlockEntity() ? world.getBlockEntity(bp) : null;
                if (be != null) {
                    beNbt = be.createNbtWithId(world.getRegistryManager());
                }
            }
            return blockOf(st, beNbt);
        } catch (Throwable t) {
            return new PlatformBlock("minecraft:air", Collections.emptyMap());
        }
    }

    /** The block {@code state} is, with its block entity's {@code data} (null: none). */
    public static Block blockOf(BlockState state, NbtCompound data) {
        if (data == null) return cachedPlatformBlock(state);
        Identifier id = Registries.BLOCK.getId(state.getBlock());
        String sid = Objects.toString(id, "minecraft:air");
        return new PlatformBlock(sid, Collections.unmodifiableMap(FabricBlockStates.propertiesOf(state)), data);
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        setBlock(pos, block, null);
    }

    /** {@link #setBlock(BlockPos3i, Block)} as {@code actor} (null: as decided now), for writes deferred from elsewhere. */
    void setBlock(BlockPos3i pos, Block block, BlockEntityActor actor) {
        if (block == null) return;
        try {
            int bottomY = world.getBottomY();
            int topY = world.getTopY();
            if (pos.getY() < bottomY || pos.getY() >= topY) {
                LOGGER.warn("setBlock out of world bounds: " + pos + " (worldY=" + bottomY + ".." + (topY - 1) + ")");
                return;
            }
            String idStr = block.getId();
            final NbtCompound beData = FabricBlockStates.blockEntityNbt(block);
            // decided here, on the caller's thread: an undo's restore scope does not reach a deferred write
            final BlockEntityActor beActor = beData == null ? null : (actor != null ? actor : writeActor());
            BlockState cached = beData == null ? STATE_OF_BLOCK.get(block) : null;
            final BlockState state = cached != null ? cached : stateOf(block, pos);
            if (cached == null && beData == null) {
                cacheBlockState(block, state);
            }

            final BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            var srv = world.getServer();
            if (srv != null && !srv.isOnThread()) {
                boolean first = pending.getAndIncrement() == 0;
                writes.add(() -> {
                    try {
                        place(bp, state, beData, idStr, beActor);
                    } finally {
                        pending.decrementAndGet();
                    }
                });
                WITH_WRITES.add(this);
                if (first) srv.execute(FabricWorldAccess::drainWithinBudget);
            } else {
                place(bp, state, beData, idStr, beActor);
            }
        } catch (Throwable ignored) {}
    }

    /** Places an already-resolved, in-bounds block state on the server thread without re-resolving state or bounds. */
    void placeKnownState(BlockPos bp, BlockState state, NbtCompound beData, String idStr, BlockEntityActor beActor) {
        place(bp, state, beData, idStr, beActor);
    }

    /** Same as {@link #placeKnownState}, for callers that record the chunk write and placed count once per batch. */
    void placeKnownStateBatched(BlockPos bp, BlockState state, NbtCompound beData, String idStr, BlockEntityActor beActor) {
        if (fast && beData == null && bulkHelper.placeFast(bp, state)) {
            return;
        }
        boolean ai = effects.on(SideEffects.Effect.ENTITY_AI);
        int flags = (effects.on(SideEffects.Effect.NEIGHBORS) ? net.minecraft.block.Block.NOTIFY_NEIGHBORS : 0)
            | (ai ? net.minecraft.block.Block.NOTIFY_LISTENERS : 0)
            | net.minecraft.block.Block.SKIP_DROPS
            | (effects.on(SideEffects.Effect.VALIDATION) ? 0 : net.minecraft.block.Block.FORCE_STATE);
        PlacementPhysics.placing(bp, effects,
            () -> bulkHelper.placeNow(bp, state, beData, idStr, flags, beActor));
        if (!ai) world.getChunkManager().markForUpdate(bp);
        if (effects.get(SideEffects.Effect.LIGHTING) == SideEffects.State.DELAYED) {
            DeferredLighting.add(world, bp);
        }
    }

    private void place(BlockPos bp, BlockState state, NbtCompound beData, String idStr, BlockEntityActor beActor) {
        chunkHelper.recordChunkWritten(bp.getX(), bp.getZ());
        if (fast && beData == null && bulkHelper.placeFast(bp, state)) {
            placed.incrementAndGet();
            return;
        }
        boolean ai = effects.on(SideEffects.Effect.ENTITY_AI);
        int flags = (effects.on(SideEffects.Effect.NEIGHBORS) ? net.minecraft.block.Block.NOTIFY_NEIGHBORS : 0)
            | (ai ? net.minecraft.block.Block.NOTIFY_LISTENERS : 0)
            | net.minecraft.block.Block.SKIP_DROPS
            | (effects.on(SideEffects.Effect.VALIDATION) ? 0 : net.minecraft.block.Block.FORCE_STATE);
        PlacementPhysics.placing(bp, effects,
            () -> bulkHelper.placeNow(bp, state, beData, idStr, flags, beActor));
        if (!ai) world.getChunkManager().markForUpdate(bp);
        if (effects.get(SideEffects.Effect.LIGHTING) == SideEffects.State.DELAYED) {
            DeferredLighting.add(world, bp);
        }
        placed.incrementAndGet();
    }

    public long placedCount() {
        return placed.get();
    }

    void addPlaced(long count) {
        placed.addAndGet(count);
    }

    @Override
    public boolean writesInBulk() {
        return fast;
    }

    @Override
    public boolean chunksLoadedBox(int minX, int minZ, int maxX, int maxZ) {
        return chunkHelper.chunksLoadedBox(minX, minZ, maxX, maxZ);
    }

    @Override
    public int fillBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block) {
        if (fast) {
            return fillBoxBulk(minX, minY, minZ, maxX, maxY, maxZ, block, null);
        }
        return WorldAccess.super.fillBox(minX, minY, minZ, maxX, maxY, maxZ, block);
    }

    @Override
    public int fillBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                           Block block, BulkBlockWriter.ChangeSink changes) {
        if (!fast) return -1;
        if (block == null) return 0;
        int loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);
        long vol = (long) (hiX - loX + 1) * (hiY - loY + 1) * (hiZ - loZ + 1);
        if (vol <= 0) return 0;
        int handled = (int) Math.min(Integer.MAX_VALUE, vol);
        final BlockEntityActor actor = writeActor();
        var srv = world.getServer();
        if (srv != null && !srv.isOnThread()) {
            boolean first = pending.getAndAdd(handled) == 0;
            chunksLoadedBox(loX, loZ, hiX, hiZ);
            writes.add(new ChunkWait(() -> chunksLoadedBox(loX, loZ, hiX, hiZ), () -> {
                try {
                    bulkHelper.fillBoxNow(loX, loY, loZ, hiX, hiY, hiZ, block, changes, actor);
                } finally {
                    pending.addAndGet(-handled);
                }
            }));
            WITH_WRITES.add(this);
            if (first) srv.execute(FabricWorldAccess::drainWithinBudget);
            return handled;
        }
        if (!effects.on(SideEffects.Effect.NEIGHBORS) && !effects.on(SideEffects.Effect.UPDATE)) {
            final int[] written = new int[1];
            PlacementPhysics.withoutPhysics(() -> {
                written[0] = bulkHelper.fillBoxNow(loX, loY, loZ, hiX, hiY, hiZ, block, changes, actor);
            });
            return written[0];
        }
        return bulkHelper.fillBoxNow(loX, loY, loZ, hiX, hiY, hiZ, block, changes, actor);
    }

    @Override
    public int replaceBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                              String fromBlockId, Block toBlock, BulkBlockWriter.ChangeSink changes) {
        if (!fast) return -1;
        if (fromBlockId == null || fromBlockId.isEmpty() || toBlock == null) return 0;
        if (FabricBlockStates.hasBlockEntityData(toBlock)) return -1;
        int loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        int loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        int loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);
        long vol = (long) (hiX - loX + 1) * (hiY - loY + 1) * (hiZ - loZ + 1);
        if (vol <= 0) return 0;
        int handled = (int) Math.min(Integer.MAX_VALUE, vol);
        final BlockEntityActor actor = writeActor();
        var srv = world.getServer();
        if (srv != null && !srv.isOnThread()) {
            boolean first = pending.getAndAdd(handled) == 0;
            chunksLoadedBox(loX, loZ, hiX, hiZ);
            writes.add(new ChunkWait(() -> chunksLoadedBox(loX, loZ, hiX, hiZ), () -> {
                try {
                    bulkHelper.replaceBoxNow(loX, loY, loZ, hiX, hiY, hiZ, fromBlockId, toBlock, changes, actor);
                } finally {
                    pending.addAndGet(-handled);
                }
            }));
            WITH_WRITES.add(this);
            if (first) srv.execute(FabricWorldAccess::drainWithinBudget);
            return handled;
        }
        if (!effects.on(SideEffects.Effect.NEIGHBORS) && !effects.on(SideEffects.Effect.UPDATE)) {
            final int[] written = new int[1];
            PlacementPhysics.withoutPhysics(() -> {
                written[0] = bulkHelper.replaceBoxNow(loX, loY, loZ, hiX, hiY, hiZ, fromBlockId, toBlock, changes, actor);
            });
            return written[0];
        }
        return bulkHelper.replaceBoxNow(loX, loY, loZ, hiX, hiY, hiZ, fromBlockId, toBlock, changes, actor);
    }

    @Override
    public boolean revertSection(int sectionX, int sectionY, int sectionZ,
                                 Block[] beforePalette, short[] beforeIndicesOrNull,
                                 Block[] afterPalette, short[] afterIndicesOrNull) {
        if (!fast || beforePalette == null || beforePalette.length == 0
                || afterPalette == null || afterPalette.length == 0) {
            return false;
        }
        final BlockEntityActor actor = writeActor();
        runSectionOp(sectionX, sectionY, sectionZ,
            () -> bulkHelper.revertSectionNow(sectionX, sectionY, sectionZ,
                beforePalette, beforeIndicesOrNull, afterPalette, afterIndicesOrNull, actor));
        return true;
    }

    @Override
    public boolean applySection(int sectionX, int sectionY, int sectionZ,
                                Block[] beforePalette, short[] beforeIndicesOrNull,
                                Block[] afterPalette, short[] afterIndicesOrNull) {
        if (!fast || beforePalette == null || beforePalette.length == 0
                || afterPalette == null || afterPalette.length == 0) {
            return false;
        }
        final BlockEntityActor actor = writeActor();
        runSectionOp(sectionX, sectionY, sectionZ,
            () -> bulkHelper.applySectionNow(sectionX, sectionY, sectionZ,
                beforePalette, beforeIndicesOrNull, afterPalette, afterIndicesOrNull, actor));
        return true;
    }

    private void runSectionOp(int sectionX, int sectionY, int sectionZ, Runnable action) {
        int bx = sectionX << 4, bz = sectionZ << 4;
        var srv = world.getServer();
        if (srv != null && !srv.isOnThread()) {
            boolean first = pending.getAndAdd(4096) == 0;
            chunksLoadedBox(bx, bz, bx + 15, bz + 15);
            writes.add(new ChunkWait(() -> chunksLoadedBox(bx, bz, bx + 15, bz + 15), () -> {
                try {
                    action.run();
                } finally {
                    pending.addAndGet(-4096);
                }
            }));
            WITH_WRITES.add(this);
            if (first) srv.execute(FabricWorldAccess::drainWithinBudget);
            return;
        }
        if (!effects.on(SideEffects.Effect.NEIGHBORS) && !effects.on(SideEffects.Effect.UPDATE)) {
            PlacementPhysics.withoutPhysics(action);
        } else {
            action.run();
        }
        // on the server thread the caller's next step may read the world: no column stays open
        bulkHelper.finishSectionColumn();
    }

    @Override
    public Object prepareBulk(long[] positions, int[] ids, Block[] palette, int from, int to) {
        if (!fast) return null;
        return FabricMixedSectionBuilder.prepareOffThread(positions, ids, palette, from, to, chunkHelper);
    }

    @Override
    public int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, BulkBlockWriter.ChangeSink changes) {
        return writeBulkPrepared(positions, ids, palette, from, to, changes, null);
    }

    @Override
    public int writeBulkPrepared(long[] positions, int[] ids, Block[] palette, int from, int to,
                                 BulkBlockWriter.ChangeSink changes, Object preparedObj) {
        int n = to - from;
        if (n <= 0) return 0;
        final BlockEntityActor actor = writeActor();   // decided on the caller's thread, before any deferral
        final FabricMixedSectionBuilder.PreparedBatch prepared =
            preparedObj instanceof FabricMixedSectionBuilder.PreparedBatch pb ? pb : null;
        var srv = world.getServer();
        if (srv != null && !srv.isOnThread()) {
            boolean first = pending.getAndAdd(n) == 0;
            chunksLoaded(positions, from, to);
            writes.add(new ChunkWait(() -> chunksLoaded(positions, from, to), () -> {
                try {
                    bulkHelper.writeBulkNow(positions, ids, palette, from, to, changes, actor, prepared);
                } finally {
                    pending.addAndGet(-n);
                }
            }));
            WITH_WRITES.add(this);
            if (first) srv.execute(FabricWorldAccess::drainWithinBudget);
            return n;
        }
        if (!effects.on(SideEffects.Effect.NEIGHBORS) && !effects.on(SideEffects.Effect.UPDATE)) {
            final int[] written = new int[1];
            PlacementPhysics.withoutPhysics(() -> {
                written[0] = bulkHelper.writeBulkNow(positions, ids, palette, from, to, changes, actor, prepared);
            });
            return written[0];
        }
        return bulkHelper.writeBulkNow(positions, ids, palette, from, to, changes, actor, prepared);
    }

    /** The game's state for {@code block}; {@code pos} is only named in the log when there is none. */
    public static BlockState stateOf(Block block, BlockPos3i pos) {
        String idStr = block.getId();
        boolean noProps = block.getProperties().isEmpty();
        if (noProps) {
            BlockState def = DEFAULT_STATE_BY_ID.get(idStr);
            if (def != null) return def;
        }
        Identifier id = Identifier.tryParse(idStr);
        if (id == null) {
            LOGGER.warn("Invalid block id: " + idStr + " at " + pos);
        }
        net.minecraft.block.Block mcBlock = null;
        if (id != null) {
            mcBlock = Registries.BLOCK.get(id);
        }
        if (mcBlock == null) {
            LOGGER.warn("Block not found in registry: " + idStr + " at " + pos + " (placing air)");
            mcBlock = Blocks.AIR;
        }
        if (noProps) {
            BlockState def = mcBlock.getDefaultState();
            if (id != null) DEFAULT_STATE_BY_ID.putIfAbsent(idStr, def);
            return def;
        }
        return FabricBlockStates.withProperties(mcBlock.getDefaultState(), block.getProperties());
    }

    static PlatformBlock blockOf(BlockState st) {
        return new PlatformBlock(Objects.toString(Registries.BLOCK.getId(st.getBlock()), "minecraft:air"),
            FabricBlockStates.propertiesOf(st));
    }

    static void cacheBlockState(Block block, BlockState state) {
        // Blocks carrying unique BE SNBT would miss IdentityHashMap and evict shared palette entries.
        if (block instanceof dev.buildpali.api.world.impl.SimpleBlock sb && sb.getDataKey() != null) {
            return;
        }
        if (block instanceof PlatformBlock pb && pb.hasBlockEntityNbt()) {
            return;
        }
        if (STATE_OF_BLOCK.size() > STATE_OF_BLOCK_MAX) STATE_OF_BLOCK.clear();
        STATE_OF_BLOCK.put(block, state);
    }

    /** The accesses {@link #in} made, by world: an undo of edits made elsewhere. */
    private final Map<String, FabricWorldAccess> elsewhere = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public WorldAccess in(String worldName) {
        if (getWorldName().equals(worldName)) return this;
        return elsewhere.computeIfAbsent(worldName, name -> {
            Identifier id = Identifier.tryParse(name);
            ServerWorld there = id == null || world.getServer() == null ? null
                : world.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
            if (there == null) throw new InputException("msg.history.world_gone", "The world of this edit is not there: " + name, "world", name);
            return actor != null ? forPlayer(there, actor)
                : new FabricWorldAccess(there, SideEffects.of(null), UtilPlayerConfigHandler.isFastMode(null));
        });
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
        for (FabricWorldAccess there : elsewhere.values()) there.flush();
        if (pending.get() == 0) return;
        var srv = world.getServer();
        if (srv == null) return;
        if (srv.isOnThread()) {
            placeQueued();
            return;
        }
        if (pending.get() <= FLUSH_AT_ONCE) {
            srv.submit(this::placeQueued).join();
            if (pending.get() == 0) return;
        }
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
                LOGGER.warn("flush: " + now + " writes haven't moved in 30 s, not waiting for them");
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
