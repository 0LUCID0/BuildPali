package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.mixin.LightStorageAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.SkyLightProviderAccess;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.ChunkLightingView;
import net.minecraft.world.chunk.light.ChunkSkyLight;
import net.minecraft.world.chunk.light.ChunkSkyLightProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Zeroes the sky light a new opaque roof provably cuts off, so Vanilla's roof checks only walk the lit edge band.
 *
 * <p>Bound: below its column's sky surface a cell is reached only through an entry column (its surface block lets
 * light in, or a neighbour's surface is lower), an entry cell holds at most 14 and every horizontal step costs at
 * least one level. A column {@link #REACH} or more steps from every entry column is therefore dark below its surface.
 * Zeroed cells on the edge of that area queue Vanilla's own decrease with their old level, so light that leaked
 * from them into other cells is removed exactly as when Vanilla darkens the column itself.
 */
final class SkyShadowPrezero {

    static final int REACH = 14;
    private static final long MAX_COLUMNS = 1L << 22;
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-light");

    private final ServerWorld world;
    private final LongSet roofed;
    private final Long2ObjectOpenHashMap<WorldChunk> chunks;
    private final int minCx, minCz, width, depth;

    private SkyShadowPrezero(ServerWorld world, LongSet roofed, Long2ObjectOpenHashMap<WorldChunk> chunks,
                             int minCx, int minCz, int width, int depth) {
        this.world = world;
        this.roofed = roofed;
        this.chunks = chunks;
        this.minCx = minCx;
        this.minCz = minCz;
        this.width = width;
        this.depth = depth;
    }

    /**
     * Captures the chunks around the roofed sections on the server thread; null when there is nothing to prove.
     * The bound itself is computed on the light thread from the surfaces the checks will also read.
     */
    static SkyShadowPrezero prepare(ServerWorld world, LongSet opaqueSections) {
        LongOpenHashSet roofed = new LongOpenHashSet();
        LongIterator it = opaqueSections.iterator();
        int minCx = Integer.MAX_VALUE, minCz = Integer.MAX_VALUE, maxCx = Integer.MIN_VALUE, maxCz = Integer.MIN_VALUE;
        while (it.hasNext()) {
            long sec = it.nextLong();
            int cx = ChunkSectionPos.unpackX(sec), cz = ChunkSectionPos.unpackZ(sec);
            if (roofed.add(ChunkPos.toLong(cx, cz))) {
                minCx = Math.min(minCx, cx);
                minCz = Math.min(minCz, cz);
                maxCx = Math.max(maxCx, cx);
                maxCz = Math.max(maxCz, cz);
            }
        }
        if (roofed.isEmpty()) return null;
        // One chunk of margin: REACH is below 16, so every column a dark cell depends on is inside the grid.
        minCx--;
        minCz--;
        maxCx++;
        maxCz++;
        long columns = (long) (maxCx - minCx + 1) * (maxCz - minCz + 1) * 256L;
        if (columns > MAX_COLUMNS) return null;
        ServerChunkManager cm = world.getChunkManager();
        Long2ObjectOpenHashMap<WorldChunk> chunks = new Long2ObjectOpenHashMap<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                WorldChunk chunk = cm.getWorldChunk(cx, cz);
                if (chunk != null) chunks.put(ChunkPos.toLong(cx, cz), chunk);
            }
        }
        return new SkyShadowPrezero(world, roofed, chunks, minCx, minCz,
            (maxCx - minCx + 1) << 4, (maxCz - minCz + 1) << 4);
    }

    /**
     * Returns, per column of a {@code width × depth} grid, whether every cell below its surface is provably sky-dark.
     * A column is an entry when it is not sealed (unknown, empty, or its surface block lets light through), when a
     * neighbour's surface is lower, or when it lies on the grid edge (its outside neighbours are unknown).
     */
    static boolean[] darkColumns(int[] surface, boolean[] sealed, int width, int depth) {
        int n = width * depth;
        int[] dist = new int[n];
        for (int z = 0, i = 0; z < depth; z++) {
            for (int x = 0; x < width; x++, i++) {
                int s = surface[i];
                boolean entry = !sealed[i] || x == 0 || z == 0 || x == width - 1 || z == depth - 1
                    || surface[i - 1] < s || surface[i + 1] < s || surface[i - width] < s || surface[i + width] < s;
                dist[i] = entry ? 0 : REACH;
            }
        }
        // Two-pass city-block distance, capped at REACH: only "at least REACH" matters.
        for (int z = 0, i = 0; z < depth; z++) {
            for (int x = 0; x < width; x++, i++) {
                if (x > 0) dist[i] = Math.min(dist[i], dist[i - 1] + 1);
                if (z > 0) dist[i] = Math.min(dist[i], dist[i - width] + 1);
            }
        }
        for (int z = depth - 1, i = n - 1; z >= 0; z--) {
            for (int x = width - 1; x >= 0; x--, i--) {
                if (x < width - 1) dist[i] = Math.min(dist[i], dist[i + 1] + 1);
                if (z < depth - 1) dist[i] = Math.min(dist[i], dist[i + width] + 1);
            }
        }
        boolean[] dark = new boolean[n];
        for (int i = 0; i < n; i++) dark[i] = dist[i] >= REACH;
        return dark;
    }

    /**
     * Writes the proven-dark cells of the roofed chunks on the light thread, before the queued checks run.
     * Returns the number of cells zeroed; any failure leaves the remaining work to Vanilla's checks.
     */
    int apply(ChunkLightingView skyView) {
        if (!(skyView instanceof ChunkSkyLightProvider sky)) return 0;
        try {
            int n = width * depth;
            int[] surface = new int[n];
            boolean[] sealed = new boolean[n];
            boolean[] roofedColumn = new boolean[n];
            readSurfaces(surface, sealed, roofedColumn);
            boolean[] dark = darkColumns(surface, sealed, width, depth);
            for (int i = 0; i < n; i++) dark[i] &= roofedColumn[i];
            return zero(sky, surface, dark);
        } catch (Throwable t) {
            LOGGER.warn("Sky shadow pre-zero skipped; Vanilla checks relight the area", t);
            return 0;
        }
    }

    private void readSurfaces(int[] surface, boolean[] sealed, boolean[] roofedColumn) {
        int bottom = world.getBottomY();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int gcz = 0; gcz < depth >> 4; gcz++) {
            for (int gcx = 0; gcx < width >> 4; gcx++) {
                long key = ChunkPos.toLong(minCx + gcx, minCz + gcz);
                WorldChunk chunk = chunks.get(key);
                ChunkSkyLight skyLight = chunk != null ? chunk.getChunkSkyLight() : null;
                boolean inRoof = roofed.contains(key);
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        int i = ((gcz << 4) + lz) * width + (gcx << 4) + lx;
                        roofedColumn[i] = inRoof;
                        if (skyLight == null) {
                            surface[i] = bottom;
                            continue;
                        }
                        int s = skyLight.get(lx, lz);
                        surface[i] = s;
                        if (s > bottom) {
                            pos.set(((minCx + gcx) << 4) + lx, s - 1, ((minCz + gcz) << 4) + lz);
                            BlockState top = chunk.getBlockState(pos);
                            // Opacity 15 means no propagation step can enter the block, so it seals the column.
                            sealed[i] = top.getOpacity(chunk, pos) >= 15;
                        }
                    }
                }
            }
        }
    }

    private int zero(ChunkSkyLightProvider sky, int[] surface, boolean[] dark) {
        SkyLightProviderAccess provider = (SkyLightProviderAccess) (Object) sky;
        LightStorageAccess storage = (LightStorageAccess) (Object) provider.buildpali$lightStorage();
        int bottomSection = world.getBottomSectionCoord();
        int topSection = world.getTopSectionCoord();
        int zeroed = 0;
        LongIterator it = roofed.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
            int gx0 = (cx - minCx) << 4, gz0 = (cz - minCz) << 4;
            int maxSurface = Integer.MIN_VALUE;
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    int i = (gz0 + lz) * width + gx0 + lx;
                    if (dark[i]) maxSurface = Math.max(maxSurface, surface[i]);
                }
            }
            if (maxSurface == Integer.MIN_VALUE) continue;
            int highest = Math.min(topSection - 1, (maxSurface - 1) >> 4);
            for (int sy = bottomSection; sy <= highest; sy++) {
                long sec = ChunkSectionPos.asLong(cx, sy, cz);
                ChunkNibbleArray working = storage.buildpali$workingSection(sec, true);
                if (working == null) continue;
                ChunkNibbleArray writable = null;
                int by = sy << 4;
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        int i = (gz0 + lz) * width + gx0 + lx;
                        if (!dark[i]) continue;
                        int top = Math.min(15, surface[i] - 1 - by);
                        boolean edge = !dark[i - 1] || !dark[i + 1] || !dark[i - width] || !dark[i + width];
                        for (int ly = 0; ly <= top; ly++) {
                            int old = (writable != null ? writable : working).get(lx, ly, lz);
                            if (old == 0) continue;
                            if (writable == null) writable = storage.buildpali$writableSection(sec);
                            writable.set(lx, ly, lz, 0);
                            zeroed++;
                            if (edge) {
                                provider.buildpali$queueDecrease(BlockPos.asLong((cx << 4) + lx, by + ly, (cz << 4) + lz),
                                    ChunkLightProvider.class_8531.packWithAllDirectionsSet(old));
                            }
                        }
                    }
                }
                if (writable != null) storage.buildpali$notifyAround(sec);
            }
        }
        return zeroed;
    }
}
