package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.core.logic.pos.PackedPos;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import java.util.LinkedHashMap;
import net.minecraft.util.Util;

/**
 * Handles off-thread chunk copying, prefetching, and chunk-ticket load management.
 */
class FabricChunkAccessHelper {
    private static final int READ_AHEAD = 256;
    private static final int COPY_GROUP = 64;
    private static final int LOADING_AT_ONCE = 128;
    private static final long LOAD_WAIT_NS = 20_000_000_000L;
    private static final long ANSWER_KEPT_NS = 5_000_000_000L;
    /** Read-only shared container returned in ChunkCopy snapshots for completely empty sections. */
    private static final PalettedContainer<BlockState> EMPTY_AIR_CONTAINER = new PalettedContainer<>(
        net.minecraft.block.Block.STATE_IDS, Blocks.AIR.getDefaultState(), PalettedContainer.PaletteProvider.BLOCK_STATE);

    private static final ChunkTicketType<ChunkPos> EDIT_TICKET =
        ChunkTicketType.create("buildpali_edit", Comparator.comparingLong(ChunkPos::toLong), 20 * 30);
    private static final boolean LOAD_AHEAD = !"false".equalsIgnoreCase(System.getProperty("buildpali.edit.loadAhead"));

    private final ServerWorld world;

    private final Map<Long, ChunkCopy> chunkCopies = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, ChunkCopy> eldest) {
            return size() > 1024;
        }
    });
    private final Map<Long, Long> chunkVersions = new ConcurrentHashMap<>();
    private volatile boolean copying = false;
    private volatile ChunkCopy lastCopy;
    /** Counts every chunk version bump, so a repeat read of the last chunk can skip the (boxing) version lookup. */
    private final java.util.concurrent.atomic.AtomicLong versionBumps = new java.util.concurrent.atomic.AtomicLong();
    /** The last chunk copy handed out with the bump count it was checked against. */
    private record LastHit(ChunkCopy copy, long bumps) {}
    private volatile LastHit lastHit;

    private long[] aheadOrder = new long[0];
    private final Map<Long, Integer> aheadIndex = new HashMap<>();
    private int aheadAsked;
    private final Map<Long, CompletableFuture<ChunkCopy>> copiesComing = new ConcurrentHashMap<>();
    private volatile int prefetchMinSy = Integer.MIN_VALUE;
    private volatile int prefetchMaxSy = Integer.MAX_VALUE;
    private volatile boolean prefetchBlockEntities = true;

    private static final class Loading {
        volatile long started, doneAt;
        void finish() {
            if (doneAt == 0) doneAt = System.nanoTime();
        }
    }

    private final Map<Long, Loading> loading = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<Long> toLoad = new ConcurrentLinkedQueue<>();
    private final AtomicInteger loadsUnderWay = new AtomicInteger();

    FabricChunkAccessHelper(ServerWorld world) {
        this.world = world;
    }

    static long chunkKey(int x, int z) {
        return ChunkPos.toLong(x >> 4, z >> 4);
    }

    boolean isCopying() {
        return copying;
    }

    void recordChunkWritten(int x, int z) {
        if (copying) {
            chunkVersions.merge(chunkKey(x, z), 1L, Long::sum);
            versionBumps.incrementAndGet();
        }
    }

    void recordChunkWritten(WorldChunk chunk, long key) {
        chunk.setNeedsSaving(true);
        if (copying) {
            chunkVersions.merge(key, 1L, Long::sum);
            versionBumps.incrementAndGet();
        }
    }

    ChunkCopy chunkCopy(BlockPos bp) {
        return chunkCopy(bp.getX(), bp.getZ());
    }

    ChunkCopy chunkCopy(int x, int z) {
        long key = chunkKey(x, z);
        long bumps = versionBumps.get();
        LastHit hit = lastHit;
        // no chunk changed version since this copy was checked: still current
        if (hit != null && hit.bumps() == bumps && hit.copy().key() == key) return hit.copy();
        long version = chunkVersions.isEmpty() ? 0L : chunkVersions.getOrDefault(key, 0L);
        ChunkCopy last = lastCopy;
        if (last != null && last.key() == key && last.version() == version) {
            lastHit = new LastHit(last, bumps);
            return last;
        }
        ChunkCopy copy = chunkCopies.get(key);
        if (copy == null || copy.version() != version) {
            copy = null;
            CompletableFuture<ChunkCopy> coming = copiesComing.remove(key);
            if (coming != null) {
                synchronized (aheadIndex) {
                    Integer at = aheadIndex.get(key);
                    if (at != null) askAhead(at);
                }
                ChunkCopy ahead = coming.join();
                long liveVersion = chunkVersions.isEmpty() ? 0L : chunkVersions.getOrDefault(key, 0L);
                if (ahead != null && ahead.version() == liveVersion) copy = ahead;
            }
            if (copy == null) {
                int cx = x >> 4, cz = z >> 4;
                copying = true;
                copy = world.getServer().submit(() ->
                    copyOf(world.getChunk(cx, cz), key, Integer.MIN_VALUE, Integer.MAX_VALUE)).join();
            }
            chunkCopies.put(key, copy);
        }
        lastHit = new LastHit(copy, bumps);
        return lastCopy = copy;
    }

    ChunkCopy peekCachedCopy(int cx, int cz) {
        return chunkCopies.get(ChunkPos.toLong(cx, cz));
    }

    ChunkCopy copyOf(WorldChunk chunk, long key, int minSy, int maxSy) {
        return copyOf(chunk, key, minSy, maxSy, true);
    }

    ChunkCopy copyOf(WorldChunk chunk, long key, int minSy, int maxSy, boolean includeBlockEntities) {
        ChunkSection[] rawSections = chunk.getSectionArray();
        List<PalettedContainer<BlockState>> sections = new ArrayList<>(rawSections.length);
        ChunkSection[] liveSections = new ChunkSection[rawSections.length];
        long[] sectionVersions = new long[rawSections.length];
        int bottomSec = chunk.getBottomSectionCoord();
        for (int i = 0; i < rawSections.length; i++) {
            ChunkSection s = rawSections[i];
            int secY = bottomSec + i;
            if (secY >= minSy && secY <= maxSy) {
                sections.add(s.isEmpty() ? EMPTY_AIR_CONTAINER : s.getBlockStateContainer().copy());
            } else {
                sections.add(null);
            }
            liveSections[i] = s;
            sectionVersions[i] = (s instanceof SectionVersioned v) ? v.buildpali$getSectionVersion() : -1L;
        }
        Map<BlockPos, NbtCompound> blockEntityMap = Collections.emptyMap();
        if (includeBlockEntities && !chunk.getBlockEntities().isEmpty()) {
            for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
                int sy = e.getKey().getY() >> 4;
                if (sy < minSy || sy > maxSy) continue;
                if (blockEntityMap.isEmpty()) {
                    blockEntityMap = new HashMap<>(chunk.getBlockEntities().size() * 2);
                }
                blockEntityMap.put(e.getKey(), e.getValue().createNbtWithId(world.getRegistryManager()));
            }
        }
        long ver = chunkVersions.isEmpty() ? 0L : chunkVersions.getOrDefault(key, 0L);
        return new ChunkCopy(key, ver, world.getBottomSectionCoord(),
            sections, liveSections, sectionVersions, blockEntityMap);
    }

    void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        prefetch(minX, minY, minZ, maxX, maxY, maxZ, true);
    }

    void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean includeBlockEntities) {
        var srv = world.getServer();
        if (srv == null || srv.isOnThread()) return;
        if (includeBlockEntities && !prefetchBlockEntities) {
            chunkCopies.clear();
            lastCopy = null;
            lastHit = null;
        }
        long columns = (long) ((maxX >> 4) - (minX >> 4) + 1) * ((maxZ >> 4) - (minZ >> 4) + 1);
        if (columns <= 0 || columns > 1_000_000) return;
        long[] order = new long[(int) columns];
        int k = 0;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) order[k++] = ChunkPos.toLong(cx, cz);
        }
        prefetchMinSy = minY >> 4;
        prefetchMaxSy = maxY >> 4;
        prefetchBlockEntities = includeBlockEntities;
        readAhead(order);
    }

    /** Copies the chunks at most {@code reach} from {@code line} ahead, in its order and at every height. */
    void prefetchAlong(List<double[]> line, int reach) {
        var srv = world.getServer();
        if (srv == null || srv.isOnThread()) return;
        LinkedHashSet<Long> order = new LinkedHashSet<>();
        int cellX = 0, cellZ = 0;
        boolean first = true;
        for (double[] p : line) {
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[2]);
            if (!first && x >> 3 == cellX && z >> 3 == cellZ) continue;
            first = false;
            cellX = x >> 3;
            cellZ = z >> 3;
            int around = reach + 8;   // the rest of this cell of 8 by 8 is passed over
            for (int cx = (x - around) >> 4; cx <= (x + around) >> 4; cx++) {
                for (int cz = (z - around) >> 4; cz <= (z + around) >> 4; cz++) order.add(ChunkPos.toLong(cx, cz));
            }
        }
        prefetchMinSy = Integer.MIN_VALUE;
        prefetchMaxSy = Integer.MAX_VALUE;
        prefetchBlockEntities = true;
        readAhead(order.stream().mapToLong(Long::longValue).toArray());
    }

    private void readAhead(long[] order) {
        copying = true;
        synchronized (aheadIndex) {
            aheadOrder = order;
            aheadIndex.clear();
            for (int i = 0; i < order.length; i++) aheadIndex.put(order[i], i);
            aheadAsked = 0;
            askAhead(0);
        }
    }

    private void askAhead(int at) {
        var srv = world.getServer();
        while (aheadAsked < aheadOrder.length && aheadAsked <= at + READ_AHEAD) {
            long[] group = Arrays.copyOfRange(aheadOrder, aheadAsked, Math.min(aheadOrder.length, aheadAsked + COPY_GROUP));
            aheadAsked += group.length;
            List<CompletableFuture<ChunkCopy>> futures = new ArrayList<>(group.length);
            for (long key : group) {
                CompletableFuture<ChunkCopy> f = new CompletableFuture<>();
                copiesComing.put(key, f);
                futures.add(f);
            }
            final int minSy = prefetchMinSy;
            final int maxSy = prefetchMaxSy;
            final boolean includeBe = prefetchBlockEntities;
            srv.execute(() -> {
                var cm = world.getChunkManager();
                for (int j = 0; j < group.length; j++) {
                    long key = group[j];
                    CompletableFuture<ChunkCopy> f = futures.get(j);
                    try {
                        int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                        WorldChunk chunk = cm.getWorldChunk(cx, cz);
                        if (chunk != null) {
                            f.complete(copyOf(chunk, key, minSy, maxSy, includeBe));
                            continue;
                        }
                        if (!LOAD_AHEAD) {
                            f.complete(null);
                            continue;
                        }
                        loadUnderTicket(cx, cz).whenCompleteAsync((loaded, e) -> {
                            ChunkCopy copy = null;
                            try {
                                WorldChunk c = cm.getWorldChunk(cx, cz);
                                if (c != null) copy = copyOf(c, key, minSy, maxSy, includeBe);
                            } catch (Throwable ignored) {}
                            f.complete(copy);
                        }, srv);
                    } catch (Throwable t) {
                        f.complete(null);
                    }
                }
            });
        }
    }

    boolean chunksLoaded(long[] positions, int from, int to) {
        var srv = world.getServer();
        if (srv == null || !LOAD_AHEAD) return true;
        boolean onThread = srv.isOnThread(), all = true;
        boolean[] queued = {false};
        long now = System.nanoTime();
        long last = Long.MIN_VALUE;
        for (int i = from; i < to; i++) {
            long key = chunkKey(PackedPos.unpackX(positions[i]), PackedPos.unpackZ(positions[i]));
            if (key == last) continue;
            last = key;
            if (!checkChunkLoaded(key, onThread, now, queued)) {
                all = false;
            }
        }
        if (queued[0]) srv.execute(this::startLoads);
        return all;
    }

    boolean chunksLoadedBox(int minX, int minZ, int maxX, int maxZ) {
        var srv = world.getServer();
        if (srv == null || !LOAD_AHEAD) return true;
        boolean onThread = srv.isOnThread(), all = true;
        boolean[] queued = {false};
        long now = System.nanoTime();
        int minCx = Math.min(minX, maxX) >> 4, maxCx = Math.max(minX, maxX) >> 4;
        int minCz = Math.min(minZ, maxZ) >> 4, maxCz = Math.max(minZ, maxZ) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!checkChunkLoaded(ChunkPos.toLong(cx, cz), onThread, now, queued)) {
                    all = false;
                }
            }
        }
        if (queued[0]) srv.execute(this::startLoads);
        return all;
    }

    private boolean checkChunkLoaded(long key, boolean onThread, long now, boolean[] queued) {
        Loading l = loading.get(key);
        if (l != null && l.doneAt != 0 && now - l.doneAt > ANSWER_KEPT_NS) {
            loading.remove(key, l);
            l = null;
        }
        if (l == null) {
            if (onThread && world.getChunkManager().getWorldChunk(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)) != null) {
                return true;
            }
            Loading asked = new Loading();
            l = loading.putIfAbsent(key, asked);
            if (l == null) {
                l = asked;
                if (!onThread) {
                    toLoad.add(key);
                    queued[0] = true;
                }
            }
        }
        if (l.doneAt != 0) return true;
        if (onThread && l.started == 0) startLoading(key, l);
        if (l.doneAt != 0) return true;
        if (l.started != 0 && now - l.started > LOAD_WAIT_NS) {
            l.finish();
            return true;
        }
        return false;
    }

    private void startLoads() {
        Long key;
        while (loadsUnderWay.get() < LOADING_AT_ONCE && (key = toLoad.poll()) != null) {
            Loading l = loading.get(key);
            if (l != null && l.started == 0) startLoading(key, l);
        }
        if (loading.size() > 4096) {
            long now = System.nanoTime();
            loading.values().removeIf(l -> l.doneAt != 0 && now - l.doneAt > ANSWER_KEPT_NS);
        }
    }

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

    private CompletableFuture<?> loadUnderTicket(int cx, int cz) {
        var cm = world.getChunkManager();
        ChunkPos pos = new ChunkPos(cx, cz);
        cm.addTicket(EDIT_TICKET, pos, 0, pos);
        return CompletableFuture.supplyAsync(
                () -> cm.getChunkFutureSyncOnMainThread(cx, cz, ChunkStatus.FULL, true), Util.getMainWorkerExecutor())
            .thenCompose(f -> f);
    }
}
