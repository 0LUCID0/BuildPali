package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.util.math.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link StarlightChunkRelighter} halo expansion, deduplication, and null-world safety guards.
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
    void handlesNullWorldGracefully() {
        assertFalse(StarlightChunkRelighter.isAvailable(null));
        assertFalse(StarlightChunkRelighter.hasPending(null));
        StarlightChunkRelighter.markChunkDirty(null, 0, 0);
        StarlightChunkRelighter.clearAll();
    }
}
