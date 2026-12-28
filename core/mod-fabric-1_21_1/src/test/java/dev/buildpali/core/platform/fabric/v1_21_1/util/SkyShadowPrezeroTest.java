package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.ChunkNibbleArray;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.LongFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link SkyShadowPrezero#zeroChunk}: the whole zone below a roof is zeroed, decreases start only at its
 * edge, and sections without stored light count with the bottom layer of the stored section above them.
 */
class SkyShadowPrezeroTest {

    private static final int W = 48;
    private static final int ROOF = 100;
    private static final int GROUND = 64;

    /** A 3×3 chunk grid whose middle chunk is roofed at {@link #ROOF}; the ring is open down to {@link #GROUND}. */
    private static int[] surfaces() {
        int[] surface = new int[W * W];
        for (int z = 0; z < W; z++) {
            for (int x = 0; x < W; x++) surface[z * W + x] = inMiddle(x, z) ? ROOF : GROUND;
        }
        return surface;
    }

    private static boolean[] zone() {
        boolean[] zone = new boolean[W * W];
        for (int z = 0; z < W; z++) {
            for (int x = 0; x < W; x++) zone[z * W + x] = inMiddle(x, z);
        }
        return zone;
    }

    private static boolean inMiddle(int x, int z) {
        return x >= 16 && x < 32 && z >= 16 && z < 32;
    }

    private record Seed(long pos, int old) {}

    private static List<Seed> run(Long2ObjectOpenHashMap<ChunkNibbleArray> sections, int[] zeroed) {
        // The ring around the roofed chunk has stored light everywhere.
        return run(sections, zeroed, new LongOpenHashSet(), sec -> new ChunkNibbleArray(15));
    }

    private static List<Seed> run(Long2ObjectOpenHashMap<ChunkNibbleArray> sections, int[] zeroed, LongSet opaque,
                                  LongFunction<ChunkNibbleArray> ring) {
        List<Seed> seeds = new ArrayList<>();
        boolean[] known = new boolean[W * W];
        Arrays.fill(known, true);
        LongFunction<ChunkNibbleArray> working = sec ->
            ChunkSectionPos.unpackX(sec) == 1 && ChunkSectionPos.unpackZ(sec) == 1 ? sections.get(sec) : ring.apply(sec);
        zeroed[0] = SkyShadowPrezero.zeroChunk(1, 1, 16, 16, W, surfaces(), zone(), known, opaque, 4, 7,
            working, sections::get, sec -> { }, (pos, old, directions) -> seeds.add(new Seed(pos, old)));
        return seeds;
    }

    private static long sec(int sy) {
        return ChunkSectionPos.asLong(1, sy, 1);
    }

    @Test
    void zeroesTheWholeZoneAndSeedsOnlyItsEdge() {
        Long2ObjectOpenHashMap<ChunkNibbleArray> sections = new Long2ObjectOpenHashMap<>();
        for (int sy = 4; sy <= 6; sy++) sections.put(sec(sy), new ChunkNibbleArray(15));
        int[] zeroed = new int[1];
        List<Seed> seeds = run(sections, zeroed);

        assertEquals(256 * (ROOF - GROUND), zeroed[0]);
        assertEquals(0, sections.get(sec(5)).get(7, 3, 7));
        assertEquals(15, sections.get(sec(6)).get(7, ROOF - 96, 7), "the roof surface itself stays lit");
        // 60 chunk-edge columns over the 36 zone layers, plus the top layer of the 196 inner columns.
        assertEquals(60 * (ROOF - GROUND) + 196, seeds.size());
        assertTrue(seeds.stream().allMatch(s -> s.old() == 15));
        assertFalse(seeds.stream().anyMatch(s -> BlockPos.unpackLongX(s.pos()) == 16 + 7
            && BlockPos.unpackLongZ(s.pos()) == 16 + 7 && BlockPos.unpackLongY(s.pos()) < ROOF - 1),
            "an inner column below its top cell only touches zone cells");
    }

    @Test
    void sectionWithoutStoredLightUsesTheBottomLayerAbove() {
        Long2ObjectOpenHashMap<ChunkNibbleArray> sections = new Long2ObjectOpenHashMap<>();
        sections.put(sec(4), new ChunkNibbleArray(15));
        ChunkNibbleArray upper = new ChunkNibbleArray(15);
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) upper.set(x, 0, z, 7);
        }
        sections.put(sec(6), upper);
        int[] zeroed = new int[1];
        List<Seed> seeds = run(sections, zeroed);

        assertEquals(256 * 16 + 256 * (ROOF - 96), zeroed[0], "only stored cells are written");
        long implied = seeds.stream().filter(s -> BlockPos.unpackLongY(s.pos()) >= 80
            && BlockPos.unpackLongY(s.pos()) < 96).peek(s -> assertEquals(7, s.old())).count();
        assertEquals(60 * 16, implied);
    }

    @Test
    void darkSectionIsSkippedAndDarkensTheMissingOneBelow() {
        Long2ObjectOpenHashMap<ChunkNibbleArray> sections = new Long2ObjectOpenHashMap<>();
        sections.put(sec(4), new ChunkNibbleArray(15));
        sections.put(sec(6), new ChunkNibbleArray());
        int[] zeroed = new int[1];
        List<Seed> seeds = run(sections, zeroed);

        assertEquals(256 * 16, zeroed[0]);
        assertTrue(seeds.stream().allMatch(s -> BlockPos.unpackLongY(s.pos()) < 80));
        assertEquals(60 * 16, seeds.size());
    }

    @Test
    void opaqueSectionBesideDirectSkyGetsNoSeeds() {
        Long2ObjectOpenHashMap<ChunkNibbleArray> sections = new Long2ObjectOpenHashMap<>();
        for (int sy = 4; sy <= 6; sy++) sections.put(sec(sy), new ChunkNibbleArray(15));
        int[] zeroed = new int[1];
        List<Seed> seeds = run(sections, zeroed, LongSet.of(sec(5), sec(6)), sec -> new ChunkNibbleArray(15));

        assertEquals(256 * (ROOF - GROUND), zeroed[0], "its cells are zeroed all the same");
        assertEquals(60 * 16, seeds.size());
        assertTrue(seeds.stream().allMatch(s -> BlockPos.unpackLongY(s.pos()) < 80));
    }

    @Test
    void neighbourSectionsWithoutStoredLightGetNoSeeds() {
        Long2ObjectOpenHashMap<ChunkNibbleArray> sections = new Long2ObjectOpenHashMap<>();
        for (int sy = 4; sy <= 6; sy++) sections.put(sec(sy), new ChunkNibbleArray(15));
        List<Seed> seeds = run(sections, new int[1], new LongOpenHashSet(), sec -> null);

        assertEquals(256, seeds.size(), "only the top layer, whose neighbour above is stored in the same section");
        assertTrue(seeds.stream().allMatch(s -> BlockPos.unpackLongY(s.pos()) == ROOF - 1));
    }

    @Test
    void opaqueCellKeepsItsSeedTowardsAShadowedOrUnknownNeighbour() {
        int[] surface = surfaces();
        boolean[] zone = zone();
        boolean[] known = new boolean[W * W];
        Arrays.fill(known, true);
        int west = 20 * W + 16;
        int toWest = 1 << Direction.WEST.ordinal();
        assertEquals(0, SkyShadowPrezero.seedDirections(surface, zone, known, W, west, 90, true, 63));
        assertEquals(toWest, SkyShadowPrezero.seedDirections(surface, zone, known, W, west, 90, false, 63));
        surface[west - 1] = 95;
        assertEquals(toWest, SkyShadowPrezero.seedDirections(surface, zone, known, W, west, 90, true, 63));
        surface[west - 1] = GROUND;
        known[west - 1] = false;
        assertEquals(toWest, SkyShadowPrezero.seedDirections(surface, zone, known, W, west, 90, true, 63));
    }

    @Test
    void lowerNeighbourSurfaceIsAnEdge() {
        int[] surface = surfaces();
        boolean[] zone = zone();
        int i = 20 * W + 20;
        assertFalse(SkyShadowPrezero.isZoneEdge(surface, zone, W, i, 90));
        surface[i + 1] = 80;
        assertTrue(SkyShadowPrezero.isZoneEdge(surface, zone, W, i, 90));
        assertFalse(SkyShadowPrezero.isZoneEdge(surface, zone, W, i, 79));
    }
}
