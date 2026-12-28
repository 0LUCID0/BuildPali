package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.mixin.LightStorageAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.SkyLightProviderAccess;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.ChunkLightingView;
import net.minecraft.world.chunk.light.ChunkSkyLight;
import net.minecraft.world.chunk.light.ChunkSkyLightProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.LongConsumer;
import java.util.function.LongFunction;

/**
 * Lights the columns an undo reopens to the sky in one array pass, doing for every column what Vanilla's check does
 * for one: set each stored cell from the sky surface up to the first 15 to 15, and queue Vanilla's increase where
 * that light can spread into a cell below a surface. Vanilla then only spreads light, instead of walking each
 * column cell by cell from boundary checks.
 *
 * <p>Exactness: this is the column step of Vanilla's sky check ({@code ChunkSkyLightProvider} column fill), with the
 * same stop rule, the same cells skipped (sections without stored light) and the same increase seeds, run for every
 * column of the reopened chunks, which the boundary checks would also reach.
 */
final class SkyOpenFill {

    /** Vanilla's increase entry for a newly lit sky cell: level 15, spreading every way but up. */
    private static final long SEED = ChunkLightProvider.class_8531.method_51574(15, false, Direction.UP);
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-light");

    private final ServerWorld world;
    private final LongSet opened;
    private final Long2ObjectOpenHashMap<WorldChunk> chunks;
    private boolean applied;

    private SkyOpenFill(ServerWorld world, LongSet opened, Long2ObjectOpenHashMap<WorldChunk> chunks) {
        this.world = world;
        this.opened = opened;
        this.chunks = chunks;
    }

    /**
     * Captures the chunks of the reopened sections, {@code openChunks} and their neighbours on the server thread; null
     * when none is loaded.
     */
    static SkyOpenFill prepare(ServerWorld world, LongSet openSections, LongSet openChunks) {
        LongOpenHashSet opened = new LongOpenHashSet(openChunks);
        LongIterator it = openSections.iterator();
        while (it.hasNext()) {
            long sec = it.nextLong();
            opened.add(ChunkPos.toLong(ChunkSectionPos.unpackX(sec), ChunkSectionPos.unpackZ(sec)));
        }
        ServerChunkManager cm = world.getChunkManager();
        Long2ObjectOpenHashMap<WorldChunk> chunks = new Long2ObjectOpenHashMap<>();
        LongIterator keys = opened.iterator();
        while (keys.hasNext()) {
            long key = keys.nextLong();
            int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    long k = ChunkPos.toLong(cx + dx, cz + dz);
                    if (chunks.containsKey(k)) continue;
                    WorldChunk chunk = cm.getWorldChunk(cx + dx, cz + dz);
                    if (chunk != null) chunks.put(k, chunk);
                }
            }
        }
        return chunks.isEmpty() ? null : new SkyOpenFill(world, opened, chunks);
    }

    /** Runs the column fill on the light thread before the queued checks; returns the cells set to 15. */
    int apply(ChunkLightingView skyView) {
        if (!(skyView instanceof ChunkSkyLightProvider sky)) return 0;
        try {
            SkyLightProviderAccess provider = (SkyLightProviderAccess) (Object) sky;
            LightStorageAccess storage = (LightStorageAccess) (Object) provider.buildpali$lightStorage();
            int filled = 0;
            int[] surface = new int[256];
            int[] neighbourMax = new int[256];
            LongIterator it = opened.iterator();
            while (it.hasNext()) {
                long key = it.nextLong();
                WorldChunk chunk = chunks.get(key);
                if (chunk == null) continue;
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                readColumns(cx, cz, chunk.getChunkSkyLight(), surface, neighbourMax);
                filled += fillChunk(cx, cz, surface, neighbourMax, world.getBottomY(), world.getTopSectionCoord(),
                    sec -> storage.buildpali$workingSection(sec, true), storage::buildpali$writableSection,
                    storage::buildpali$notifyAround, pos -> provider.buildpali$queueIncrease(pos, SEED));
            }
            applied = true;
            return filled;
        } catch (Throwable t) {
            LOGGER.warn("Sky reopen fill skipped; Vanilla checks relight the area", t);
            return 0;
        }
    }

    /** Whether the fill ran, so boundary checks at or above a surface no longer change anything. */
    boolean applied() {
        return applied;
    }

    /**
     * Whether the check of a cell where an opaque block gave way to a clear one can still change light: not at or above
     * the sky surface of a filled chunk (15, with its spread queued); a cell below it takes light from its neighbours.
     */
    boolean needsOpenCheck(int x, int y, int z) {
        int surface = applied && opened.contains(ChunkPos.toLong(x >> 4, z >> 4)) ? surfaceAt(x, z) : Integer.MIN_VALUE;
        return surface == Integer.MIN_VALUE || y < surface;
    }

    /** The current sky surface of a column, or {@link Integer#MIN_VALUE} when its chunk was not captured. */
    int surfaceAt(int x, int z) {
        WorldChunk chunk = chunks.get(ChunkPos.toLong(x >> 4, z >> 4));
        if (chunk == null) return Integer.MIN_VALUE;
        ChunkSkyLight light = chunk.getChunkSkyLight();
        return light == null ? Integer.MIN_VALUE : light.get(x & 15, z & 15);
    }

    private void readColumns(int cx, int cz, ChunkSkyLight own, int[] surface, int[] neighbourMax) {
        int bx = cx << 4, bz = cz << 4;
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int c = (lz << 4) | lx;
                surface[c] = own.get(lx, lz);
                neighbourMax[c] = Math.max(
                    Math.max(surfaceAt(bx + lx - 1, bz + lz), surfaceAt(bx + lx + 1, bz + lz)),
                    Math.max(surfaceAt(bx + lx, bz + lz - 1), surfaceAt(bx + lx, bz + lz + 1)));
            }
        }
    }

    /**
     * Fills one chunk's columns. {@code working} returns a section's current array or null when the section has no
     * stored light; {@code writable} returns the array to write; {@code seed} receives increase positions.
     */
    static int fillChunk(int cx, int cz, int[] surface, int[] neighbourMax, int bottomY, int topSection,
                         LongFunction<ChunkNibbleArray> working, LongFunction<ChunkNibbleArray> writable,
                         LongConsumer notify, LongConsumer seed) {
        int filled = 0;
        int minSurface = Integer.MAX_VALUE;
        for (int s : surface) minSurface = Math.min(minSurface, s);
        int startSection = Math.max(bottomY, minSurface) >> 4;
        boolean[] done = new boolean[256];
        for (int sy = startSection; sy <= topSection; sy++) {
            long sec = ChunkSectionPos.asLong(cx, sy, cz);
            ChunkNibbleArray stored = working.apply(sec);
            if (stored == null) continue;
            ChunkNibbleArray write = null;
            int by = sy << 4;
            for (int c = 0; c < 256; c++) {
                if (done[c]) continue;
                int lx = c & 15, lz = c >> 4;
                int k = surface[c];
                int from = Math.max(Math.max(k, bottomY), by);
                for (int y = from; y <= by + 15; y++) {
                    int ly = y - by;
                    if ((write != null ? write : stored).get(lx, ly, lz) == 15) {
                        done[c] = true;
                        break;
                    }
                    if (write == null) write = writable.apply(sec);
                    write.set(lx, ly, lz, 15);
                    filled++;
                    if (y < neighbourMax[c] || y == k) {
                        seed.accept(BlockPos.asLong((cx << 4) + lx, y, (cz << 4) + lz));
                    }
                }
            }
            if (write != null) notify.accept(sec);
        }
        return filled;
    }
}
