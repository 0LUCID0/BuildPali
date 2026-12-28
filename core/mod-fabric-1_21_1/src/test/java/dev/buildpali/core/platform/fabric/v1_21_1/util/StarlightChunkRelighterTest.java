package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.util.math.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link StarlightChunkRelighter} which neighbours light reaches, tiles that fit the area a ScalableLux task holds, and null-world guards.
 */
class StarlightChunkRelighterTest {

    @Test
    void wholeChunksReachEveryNeighbourOnce() {
        assertTrue(StarlightChunkRelighter.affectedChunks(new Long2IntOpenHashMap()).isEmpty());
        assertEquals(square(4, -4, 3), StarlightChunkRelighter.affectedChunks(whole(square(5, -3, 1))));
        assertEquals(square(-1, -1, 4), StarlightChunkRelighter.affectedChunks(whole(square(0, 0, 2))));
    }

    /** Every changed rectangle in a chunk: a neighbour is relit exactly when some cell of it is within 14 blocks. */
    @Test
    void aNeighbourIsRelitExactlyWhenLightCanReachIt() {
        for (int minX = 0; minX < 16; minX++) for (int maxX = minX; maxX < 16; maxX++) {
            for (int minZ = 0; minZ < 16; minZ++) for (int maxZ = minZ; maxZ < 16; maxZ++) {
                Long2IntOpenHashMap dirty = new Long2IntOpenHashMap();
                dirty.put(ChunkPos.toLong(0, 0), StarlightChunkRelighter.columns(minX, minZ, maxX, maxZ));
                LongSet affected = StarlightChunkRelighter.affectedChunks(dirty);
                for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
                    int nearest = Integer.MAX_VALUE;
                    for (int x = cx * 16; x < cx * 16 + 16; x++) for (int z = cz * 16; z < cz * 16 + 16; z++) {
                        int d = Math.max(0, Math.max(minX - x, x - maxX)) + Math.max(0, Math.max(minZ - z, z - maxZ));
                        nearest = Math.min(nearest, d);
                    }
                    assertEquals(nearest <= 14, affected.contains(ChunkPos.toLong(cx, cz)),
                        "columns " + minX + ".." + maxX + ", " + minZ + ".." + maxZ + ", neighbour " + cx + ", " + cz);
                }
            }
        }
    }

    private static Long2IntOpenHashMap whole(LongSet chunks) {
        Long2IntOpenHashMap dirty = new Long2IntOpenHashMap();
        for (long key : chunks) dirty.put(key, StarlightChunkRelighter.columns(0, 0, 15, 15));
        return dirty;
    }

    /**
     * ScalableLux holds the chunks at most 2 from a task's chunk: every chunk a tile writes has to be one of them, and no
     * chunk may be held by two tiles, or they run one after the other.
     */
    @Test
    void everyTileStaysInsideAnAreaOnlyItsTaskHolds() {
        for (int dirty = 1; dirty <= 13; dirty++) {
            LongSet halo = StarlightChunkRelighter.affectedChunks(whole(square(-7, 4, dirty)));
            LongOpenHashSet covered = new LongOpenHashSet();
            LongOpenHashSet held = new LongOpenHashSet();
            for (StarlightChunkRelighter.Tile tile : StarlightChunkRelighter.planTiles(halo)) {
                ChunkPos centre = tile.centre();
                for (long key : tile.chunks()) {
                    ChunkPos pos = new ChunkPos(key);
                    assertTrue(covered.add(key), "a chunk is relit by two tiles");
                    assertTrue(Math.abs(pos.x - centre.x) <= 2 && Math.abs(pos.z - centre.z) <= 2,
                        dirty + " dirty chunks wide: " + pos + " is outside the area held around " + centre);
                }
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        assertTrue(held.add(ChunkPos.toLong(centre.x + dx, centre.z + dz)),
                            dirty + " dirty chunks wide: two tiles hold the same chunk");
                    }
                }
            }
            assertEquals(halo, covered);
        }
    }

    @Test
    void anEditUpToThreeChunksWideIsOneTile() {
        for (int dirty = 1; dirty <= 3; dirty++) {
            LongSet halo = StarlightChunkRelighter.affectedChunks(whole(square(-1, -1, dirty)));
            assertEquals(1, StarlightChunkRelighter.planTiles(halo).size());
        }
        assertTrue(StarlightChunkRelighter.planTiles(new LongOpenHashSet()).isEmpty());
    }

    @Test
    void theLargestTileIsAsSmallAsTheHeldAreasAllow() {
        assertEquals(List.of(16, 16, 16, 16), tileSizes(8));    // cut from one corner: 25, 15, 15 and 9
        assertEquals(List.of(9, 9, 9, 9), tileSizes(6));
        assertEquals(List.of(9, 9, 9, 9, 15, 15, 15, 15, 25), tileSizes(11));
    }

    private static List<Integer> tileSizes(int edge) {
        return StarlightChunkRelighter.planTiles(square(-3, 5, edge)).stream()
            .map(tile -> tile.chunks().size()).sorted().toList();
    }

    @Test
    void chunksAreHandedOverFromTheMiddleOutwards() {
        LongSet halo = square(-7, 4, 5);
        long[] order = StarlightChunkRelighter.fromTheMiddle(halo);
        assertEquals(halo, new LongOpenHashSet(order));
        int last = 0;
        for (long key : order) {
            ChunkPos pos = new ChunkPos(key);
            int d = (pos.x + 5) * (pos.x + 5) + (pos.z - 6) * (pos.z - 6);
            assertTrue(d >= last, "a nearer chunk comes after a farther one");
            last = d;
        }
    }

    private static LongSet square(int cx, int cz, int edge) {
        LongOpenHashSet chunks = new LongOpenHashSet();
        for (int dx = 0; dx < edge; dx++) {
            for (int dz = 0; dz < edge; dz++) chunks.add(ChunkPos.toLong(cx + dx, cz + dz));
        }
        return chunks;
    }

    @Test
    void handlesNullWorldGracefully() {
        assertFalse(StarlightChunkRelighter.isAvailable(null));
        assertFalse(StarlightChunkRelighter.isStarlightEngine(null));
        assertFalse(StarlightChunkRelighter.hasPending(null));
        assertFalse(StarlightChunkRelighter.isChunkPending(null, 0, 0));
        StarlightChunkRelighter.markChunkDirty(null, 0, 0, 0, 0, 15, 15);
        StarlightChunkRelighter.clearAll();
    }
}
