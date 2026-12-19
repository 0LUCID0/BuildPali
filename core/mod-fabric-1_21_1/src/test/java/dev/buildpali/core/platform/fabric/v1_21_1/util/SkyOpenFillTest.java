package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkNibbleArray;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link SkyOpenFill#fillChunk} follows Vanilla's sky column fill: 15 from the surface up to the first 15,
 * sections without stored light passed over, and increases seeded at the surface and below higher neighbours.
 */
class SkyOpenFillTest {

    private static final int GROUND = 64;

    private static long sec(int sy) {
        return ChunkSectionPos.asLong(0, sy, 0);
    }

    private static int[] flat(int value) {
        int[] a = new int[256];
        Arrays.fill(a, value);
        return a;
    }

    private static int run(Long2ObjectOpenHashMap<ChunkNibbleArray> sections, int[] neighbourMax, LongArrayList seeds) {
        return SkyOpenFill.fillChunk(0, 0, flat(GROUND), neighbourMax, -64, 19,
            sections::get, sections::get, sec -> { }, seeds::add);
    }

    @Test
    void fillsUpToTheFirstFifteenAndSeedsTheSurface() {
        Long2ObjectOpenHashMap<ChunkNibbleArray> sections = new Long2ObjectOpenHashMap<>();
        sections.put(sec(4), new ChunkNibbleArray());
        sections.put(sec(5), new ChunkNibbleArray());
        sections.put(sec(6), new ChunkNibbleArray(15));
        LongArrayList seeds = new LongArrayList();
        int filled = run(sections, flat(GROUND), seeds);

        assertEquals(256 * 32, filled);
        assertEquals(15, sections.get(sec(5)).get(3, 15, 3));
        assertEquals(256, seeds.size());
        assertTrue(seeds.longStream().allMatch(p -> BlockPos.unpackLongY(p) == GROUND));
    }

    @Test
    void seedsBelowAHigherNeighbourSurface() {
        Long2ObjectOpenHashMap<ChunkNibbleArray> sections = new Long2ObjectOpenHashMap<>();
        sections.put(sec(4), new ChunkNibbleArray());
        sections.put(sec(5), new ChunkNibbleArray(15));
        int[] neighbourMax = flat(GROUND);
        neighbourMax[0] = GROUND + 6;
        LongArrayList seeds = new LongArrayList();
        run(sections, neighbourMax, seeds);

        assertEquals(255 + 6, seeds.size());
    }

    @Test
    void passesOverMissingSectionsAndStopsAtAnExistingFifteen() {
        Long2ObjectOpenHashMap<ChunkNibbleArray> sections = new Long2ObjectOpenHashMap<>();
        ChunkNibbleArray ground = new ChunkNibbleArray();
        ground.set(0, 6, 0, 15);
        sections.put(sec(4), ground);
        sections.put(sec(6), new ChunkNibbleArray());
        sections.put(sec(7), new ChunkNibbleArray(15));
        LongArrayList seeds = new LongArrayList();
        int filled = run(sections, flat(GROUND), seeds);

        assertEquals(6 + 255 * 32, filled, "column 0 stops at its 15; the others skip section 5 and fill 4 and 6");
        assertEquals(0, sections.get(sec(6)).get(0, 0, 0));
        assertEquals(15, sections.get(sec(6)).get(1, 0, 0));
    }
}
