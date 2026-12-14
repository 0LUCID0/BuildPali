package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.util.math.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link StarlightChunkRelighter} halo expansion, overlapping stripe planning, and null-world guards.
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

    @Test
    void plansOverlappingTwoDimensionalTilesWithinCap() {
        assertTrue(StarlightChunkRelighter.planOverlappingTiles(new LongOpenHashSet(), 4).isEmpty());

        LongOpenHashSet small = new LongOpenHashSet();
        for (int cx = 0; cx < 4; cx++) {
            for (int cz = 0; cz < 4; cz++) {
                small.add(ChunkPos.toLong(cx, cz));
            }
        }
        List<LongSet> smallTiles = StarlightChunkRelighter.planOverlappingTiles(small, 4);
        assertEquals(1, smallTiles.size());
        assertEquals(small, smallTiles.get(0));

        LongOpenHashSet wide = new LongOpenHashSet();
        for (int cx = 0; cx < 12; cx++) {
            for (int cz = 0; cz < 12; cz++) {
                wide.add(ChunkPos.toLong(cx, cz));
            }
        }
        List<LongSet> wideTiles = StarlightChunkRelighter.planOverlappingTiles(wide, 4);
        // 12 chunks with stride 3 across X and Z spans 4 x 4 = 16 tiles.
        assertEquals(16, wideTiles.size());

        LongOpenHashSet covered = new LongOpenHashSet();
        for (LongSet tile : wideTiles) {
            assertTrue(tile.size() <= 16, "tile exceeds 4x4 cap: " + tile.size());
            covered.addAll(tile);
        }
        assertEquals(wide, covered);

        // Consecutive tiles in the first row must overlap by a 1-chunk seam column (4 chunks).
        LongOpenHashSet overlap = new LongOpenHashSet(wideTiles.get(0));
        overlap.retainAll(wideTiles.get(1));
        assertEquals(4, overlap.size(), "adjacent tiles must overlap on a 1-chunk seam");
    }

    @Test
    void handlesNullWorldGracefully() {
        assertFalse(StarlightChunkRelighter.isAvailable(null));
        assertFalse(StarlightChunkRelighter.hasPending(null));
        StarlightChunkRelighter.markChunkDirty(null, 0, 0);
        StarlightChunkRelighter.clearAll();
    }
}
