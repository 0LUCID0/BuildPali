package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.util.math.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link StarlightChunkRelighter} halo expansion, tiles that fit the area a ScalableLux task holds, and null-world guards.
 */
class StarlightChunkRelighterTest {

    @Test
    void expandsDirtyChunksWithDeduplicatedOneChunkHalo() {
        assertTrue(StarlightChunkRelighter.expandWithHalo(new LongOpenHashSet()).isEmpty());

        LongOpenHashSet single = new LongOpenHashSet();
        single.add(ChunkPos.toLong(5, -3));
        LongSet singleHalo = StarlightChunkRelighter.expandWithHalo(single);
        assertEquals(9, singleHalo.size());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                assertTrue(singleHalo.contains(ChunkPos.toLong(5 + dx, -3 + dz)));
            }
        }

        LongOpenHashSet block = new LongOpenHashSet();
        block.add(ChunkPos.toLong(0, 0));
        block.add(ChunkPos.toLong(1, 0));
        block.add(ChunkPos.toLong(0, 1));
        block.add(ChunkPos.toLong(1, 1));
        LongSet blockHalo = StarlightChunkRelighter.expandWithHalo(block);
        assertEquals(16, blockHalo.size());
        for (int cx = -1; cx <= 2; cx++) {
            for (int cz = -1; cz <= 2; cz++) {
                assertTrue(blockHalo.contains(ChunkPos.toLong(cx, cz)));
            }
        }
    }

    /**
     * ScalableLux holds the chunks at most 2 from a task's chunk: every chunk a tile writes has to be one of them, and no
     * chunk may be held by two tiles, or they run one after the other.
     */
    @Test
    void everyTileStaysInsideAnAreaOnlyItsTaskHolds() {
        for (int dirty = 1; dirty <= 13; dirty++) {
            LongSet halo = StarlightChunkRelighter.expandWithHalo(square(-7, 4, dirty));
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
            LongSet halo = StarlightChunkRelighter.expandWithHalo(square(-1, -1, dirty));
            assertEquals(1, StarlightChunkRelighter.planTiles(halo).size());
        }
        assertTrue(StarlightChunkRelighter.planTiles(new LongOpenHashSet()).isEmpty());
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
        StarlightChunkRelighter.markChunkDirty(null, 0, 0);
        StarlightChunkRelighter.clearAll();
    }
}
