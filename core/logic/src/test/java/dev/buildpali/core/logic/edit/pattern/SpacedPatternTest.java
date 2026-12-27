package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** spaced(): no two chosen cells nearer than the distance, no large hole, the same cells from any order. */
class SpacedPatternTest {

    private static SpacedPattern parse(String text) {
        return (SpacedPattern) PatternParser.parse(text, id -> new SimpleBlock(dev.buildpali.core.logic.edit.PlatformBlockInfo.namespaced(id)));
    }

    private static List<int[]> cells(SpacedPattern p, long seed, int size, int height) {
        List<int[]> out = new ArrayList<>();
        for (int x = -size / 2; x < size / 2; x++) {
            for (int z = -size / 2; z < size / 2; z++) {
                for (int y = -height / 2; y < (height + 1) / 2; y++) if (p.chosen(seed, x, y, z)) out.add(new int[]{x, y, z});
            }
        }
        return out;
    }

    private static double distance(int[] a, int[] b) {
        return Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
    }

    private static double nearest(int[] from, List<int[]> cells) {
        double best = Double.MAX_VALUE;
        for (int[] c : cells) if (c != from) best = Math.min(best, distance(from, c));
        return best;
    }

    @Test
    void noTwoAreNearerThanTheDistance() {
        for (double d : new double[]{1.5, 2, 3, 3.9, 5, 8}) {
            List<int[]> cells = cells(new SpacedPattern(d, false, parse("spaced(2,stone)")), 11, 32, 24);
            assertTrue(cells.size() > 5, d + ": " + cells.size());
            for (int[] c : cells) assertTrue(nearest(c, cells) >= d, d + ": two are " + nearest(c, cells) + " apart");
        }
    }

    @Test
    void columnsAreSpacedOnTheGroundWithNoLargeHole() {
        SpacedPattern p = parse("spaced2d(8,stone)");
        List<int[]> cells = cells(p, 3, 128, 1);
        for (int[] c : cells) assertTrue(nearest(c, cells) >= 8);
        for (int x = -48; x < 48; x += 3) {
            for (int z = -48; z < 48; z += 3) {
                double near = nearest(new int[]{x, 0, z}, cells);
                assertTrue(near < 16, "nothing within " + near + " of " + x + "," + z);
            }
        }
        for (int[] c : cells) assertTrue(p.chosen(3, c[0], 200, c[2]) && p.chosen(3, c[0], -60, c[2]), "the whole column");
    }

    @Test
    void oneIsEveryCell() {
        assertEquals(10 * 10, cells(parse("spaced2d(1,stone)"), 5, 10, 1).size());
    }

    @Test
    void whatItIsWrittenAs() {
        assertEquals("spaced(8,minecraft:lantern)", parse("spaced(4*2,lantern)").toString());
        assertEquals("spaced2d(2.5,minecraft:stone)", parse("spaced2d(2.5,stone)").toString());
        for (String bad : new String[]{"spaced(0.5,stone)", "spaced(-3,stone)", "spaced(1001,stone)", "spaced(5)", "spaced(5,stone,dirt)"}) {
            assertThrows(IllegalArgumentException.class, () -> parse(bad), bad);
        }
    }

    /** The smallest distances decide the most: every cell is a candidate of its own. */
    @Test
    void itStaysCheapAtSmallDistances() {
        long start = System.nanoTime();
        int cells = 0;
        for (double d : new double[]{1.5, 1.99, 2, 3, 3.9, 4, 8}) {
            long from = System.nanoTime();
            int found = cells(new SpacedPattern(d, false, parse("spaced(2,stone)")), 1, 48, 48).size();
            cells += 48 * 48 * 48;
            System.out.println("spaced " + d + ": " + found + " cells, " + (System.nanoTime() - from) / (48 * 48 * 48) + " ns per block");
        }
        assertTrue((System.nanoTime() - start) / cells < 5_000, "ns per block");
    }
}
