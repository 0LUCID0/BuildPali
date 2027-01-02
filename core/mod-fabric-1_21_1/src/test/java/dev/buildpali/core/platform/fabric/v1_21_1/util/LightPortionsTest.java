package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkNibbleArray;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that {@link LightPortions} hands over every chunk once, keeps portions below the limit and counts what a column darkens.
 */
class LightPortionsTest {

    private static LongOpenHashSet square(int side) {
        LongOpenHashSet chunks = new LongOpenHashSet();
        for (int x = 0; x < side; x++) for (int z = 0; z < side; z++) chunks.add(ChunkPos.toLong(x - 5, z - 9));
        return chunks;
    }

    private static List<List<Long>> portions(LongOpenHashSet chunks, long max, int each) {
        LightPortions portions = new LightPortions(chunks, max);
        List<List<Long>> out = new ArrayList<>();
        boolean more = true;
        while (more) {
            List<Long> one = new ArrayList<>();
            more = portions.take(c -> each, one::add);
            out.add(one);
        }
        return out;
    }

    @Test
    void everyChunkIsHandedOverOnceWithinTheLimit() {
        LongOpenHashSet chunks = square(20);
        List<List<Long>> portions = portions(chunks, 1000, 90);
        assertEquals(37, portions.size());
        Set<Long> seen = new HashSet<>();
        for (List<Long> portion : portions) {
            assertTrue(portion.size() <= 11);
            for (long chunk : portion) assertTrue(seen.add(chunk));
        }
        assertEquals(chunks.size(), seen.size());
    }

    @Test
    void aChunkAboveTheLimitGoesAlone() {
        List<List<Long>> portions = portions(square(4), 10, 90);
        assertEquals(16, portions.size());
        for (List<Long> portion : portions) assertEquals(1, portion.size());
    }

    @Test
    void chunksWithNothingToDarkenShareOnePortion() {
        assertEquals(1, portions(square(80), 1, 0).size());
    }

    @Test
    void onlyAWideEditIsWeighed() {
        assertTrue(LightPortions.fitInOne(42, 384));
        assertFalse(LightPortions.fitInOne(43, 384));
    }

    @Test
    void countsFullSkyLightBelowTheSurfaceDownToTheFirstDarkerCell() {
        ChunkNibbleArray full = new ChunkNibbleArray(15);
        // a floor at y 40 with light stored in the sections of y 32-47 and 0-15 only, the lower one dark at y 0-3
        ChunkNibbleArray partly = new ChunkNibbleArray(15);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 4; y++) partly.set(x, y, z, 0);
        int cells = LightPortions.litBelow(3, -2, -5, (x, z) -> 41, sec -> {
            assertEquals(3, ChunkSectionPos.unpackX(sec));
            assertEquals(-2, ChunkSectionPos.unpackZ(sec));
            return switch (ChunkSectionPos.unpackY(sec)) {
                case 2 -> full;
                case 0 -> partly;
                default -> null;
            };
        });
        assertEquals(256 * (9 + 16), cells);
        assertEquals(0, LightPortions.litBelow(0, 0, -5, (x, z) -> 41, sec -> new ChunkNibbleArray(0)));
    }

    @Test
    void aOneBlockWideLineIsSeenInEveryRow() {
        ChunkNibbleArray full = new ChunkNibbleArray(15);
        for (int line = 0; line < 16; line++) {
            int at = line;
            assertEquals(16 * 16, LightPortions.litBelow(0, 0, 0, (x, z) -> x == at ? 16 : 0, sec -> full));
            assertEquals(16 * 16, LightPortions.litBelow(0, 0, 0, (x, z) -> z == at ? 16 : 0, sec -> full));
        }
    }
}
