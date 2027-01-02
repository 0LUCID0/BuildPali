package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.mixin.LightStorageAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.SkyLightProviderAccess;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ChunkProvider;
import net.minecraft.world.chunk.light.ChunkLightingView;
import net.minecraft.world.chunk.light.ChunkSkyLight;
import net.minecraft.world.chunk.light.ChunkSkyLightProvider;
import net.minecraft.world.chunk.light.LightSourceView;

import java.util.function.LongConsumer;
import java.util.function.LongFunction;
import java.util.function.LongToIntFunction;

/**
 * Splits the chunks of one bulk relight into groups whose light checks fit in memory together.
 *
 * <p>Vanilla queues every cell of a newly covered column before it handles the first one, and its queues have no limit:
 * a one block thick floor of 1300 x 1249 high above the ground queued 64 million cells and ran a 4 GB server out of memory.
 */
final class LightPortions {

    /**
     * Cells one portion may queue. Vanilla keeps 16 bytes for each, in the darkening and again in the brightening
     * queue, and up to three times that while a queue grows: a few hundred MB at most.
     */
    private static final long MAX_CELLS = Math.max(1, Long.getLong("buildpali.light.portion", 1L << 22));
    /** Portions are made of squares of 8 x 8 chunks, so that few chunks lie at a border between two. */
    private static final int SQUARE_SHIFT = 3;

    private final long[] chunks;
    private final long maxCells;
    private int next;

    LightPortions(LongSet chunks, long maxCells) {
        this.chunks = chunks.toLongArray();
        this.maxCells = maxCells;
        LongArrays.quickSort(this.chunks, LightPortions::compareNeighbours);
    }

    LightPortions(LongSet chunks) {
        this(chunks, MAX_CELLS);
    }

    /** Whether so few chunks need no split, whatever their columns hold. */
    static boolean fitInOne(int chunks, int worldHeight) {
        return chunks * 256L * worldHeight <= MAX_CELLS;
    }

    /**
     * Hands over the chunks of the next portion: at least one, and then as many as fit by {@code cells}, the number of
     * cells each is expected to queue. Returns whether chunks are left.
     */
    boolean take(LongToIntFunction cells, LongConsumer chunk) {
        long queued = 0;
        int from = next;
        while (next < chunks.length) {
            queued += cells.applyAsInt(chunks[next]);
            if (queued > maxCells && next > from) break;
            chunk.accept(chunks[next++]);
        }
        return next < chunks.length;
    }

    private static int compareNeighbours(long a, long b) {
        int ax = ChunkPos.getPackedX(a), az = ChunkPos.getPackedZ(a), bx = ChunkPos.getPackedX(b), bz = ChunkPos.getPackedZ(b);
        int c = Integer.compare(ax >> SQUARE_SHIFT, bx >> SQUARE_SHIFT);
        if (c == 0) c = Integer.compare(az >> SQUARE_SHIFT, bz >> SQUARE_SHIFT);
        if (c == 0) c = Integer.compare(ax, bx);
        return c != 0 ? c : Integer.compare(az, bz);
    }

    /**
     * The cells a chunk's columns still have to darken, for {@link #take}: Vanilla's column step queues each cell in
     * full sky light below the surface. On the light thread, where the light arrays are current.
     */
    static LongToIntFunction cellsToDarken(ServerWorld world, ChunkLightingView sky) {
        if (!(sky instanceof ChunkSkyLightProvider)) return chunk -> 0;
        LightStorageAccess storage = (LightStorageAccess) (Object) ((SkyLightProviderAccess) (Object) sky).buildpali$lightStorage();
        ChunkProvider chunks = world.getChunkManager();
        int lowest = world.getBottomSectionCoord() - 1;
        return chunk -> {
            int cx = ChunkPos.getPackedX(chunk), cz = ChunkPos.getPackedZ(chunk);
            LightSourceView view = chunks.getChunk(cx, cz);
            ChunkSkyLight surface = view == null ? null : view.getChunkSkyLight();
            return surface == null ? 0
                : litBelow(cx, cz, lowest, surface::get, sec -> storage.buildpali$workingSection(sec, true));
        };
    }

    @FunctionalInterface
    interface Surface {
        int at(int x, int z);
    }

    /**
     * Cells in full sky light below the surface. Every column counts: whichever few were picked, a repeating roof such
     * as a checkerboard could lie beside all of them. Each section is looked up once.
     */
    static int litBelow(int cx, int cz, int lowestSection, Surface surface, LongFunction<ChunkNibbleArray> light) {
        int[] tops = new int[256];
        int highest = Integer.MIN_VALUE;
        for (int i = 0; i < 256; i++) {
            int above = surface.at(i & 15, i >> 4);
            // a column without any surface has MIN_VALUE, and one less would be the highest number
            tops[i] = above == Integer.MIN_VALUE ? above : above - 1;
            highest = Math.max(highest, tops[i]);
        }
        int lit = 0;
        for (int sy = highest >> 4; sy >= lowestSection; sy--) {
            ChunkNibbleArray section = light.apply(ChunkSectionPos.asLong(cx, sy, cz));
            if (section == null) continue;
            for (int i = 0; i < 256; i++) {
                if (tops[i] >> 4 < sy) continue;
                int x = i & 15, z = i >> 4, y = sy == tops[i] >> 4 ? tops[i] & 15 : 15;
                if (section.get(x, y, z) == 15) lit += y + 1;
                if (section.get(x, y, z) != 15 || section.get(x, 0, z) != 15) tops[i] = Integer.MIN_VALUE;
            }
        }
        return lit;
    }
}
