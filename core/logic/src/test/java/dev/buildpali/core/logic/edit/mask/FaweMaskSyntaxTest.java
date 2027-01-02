package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import dev.buildpali.core.logic.edit.PlayerEditState;
import java.util.Arrays;

/** FastAsyncWorldEdit's extra masks, on small made-up worlds. */
class FaweMaskSyntaxTest {

    /** A world of these blocks, air elsewhere, with {@code origin} as where the edit starts. */
    private static WorldAwareMask.WorldAccessor world(final Map<BlockPos3i, String> blocks, final BlockPos3i origin) {
        return new WorldAwareMask.WorldAccessor() {
            @Override
            public String getBlockAt(BlockPos3i pos) {
                String id = blocks.get(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()));
                return id != null ? id : "minecraft:air";
            }

            @Override
            public BlockPos3i origin() {
                return origin;
            }
        };
    }

    private static boolean test(String mask, Map<BlockPos3i, String> blocks, int x, int y, int z) {
        Mask m = WorldAwareMask.bindIfAware(MaskParser.parse(mask), world(blocks, null));
        String id = blocks.get(BlockPos3i.of(x, y, z));
        return m.test(BlockPos3i.of(x, y, z), id != null ? id : "minecraft:air");
    }

    /** Columns filled from y=0 up to height(x, z). */
    private interface Height {
        int at(int x, int z);
    }

    private static Map<BlockPos3i, String> terrain(Height h) {
        Map<BlockPos3i, String> w = new HashMap<>();
        for (int x = -2; x <= 14; x++) {
            for (int z = -2; z <= 14; z++) {
                for (int y = 0; y <= h.at(x, z); y++) w.put(BlockPos3i.of(x, y, z), "minecraft:stone");
            }
        }
        return w;
    }

    @Test
    void adjacentCountsSixFacesAndBesideTheFourSideways() {
        Map<BlockPos3i, String> w = new HashMap<>();
        w.put(BlockPos3i.of(6, 5, 5), "minecraft:stone");
        w.put(BlockPos3i.of(4, 5, 5), "minecraft:stone");
        w.put(BlockPos3i.of(5, 6, 5), "minecraft:stone");   // three stone neighbours, two of them sideways
        assertTrue(test("touching(stone)", w, 5, 5, 5), "one is enough by default");
        assertTrue(test(WorldEditMasks.convert("~stone"), w, 5, 5, 5), "FAWE's bare ~stone comes through as touching(stone)");
        assertTrue(test("touching(stone,3)", w, 5, 5, 5), "exactly three");
        assertFalse(test("touching(stone,2)", w, 5, 5, 5), "not exactly two");
        assertFalse(test("touching(stone,1..2)", w, 5, 5, 5), "three is past two");
        assertTrue(test("beside(stone,2..2)", w, 5, 5, 5), "sideways only: two");
        assertFalse(test("beside(stone,3..4)", w, 5, 5, 5), "the one above doesn't count sideways");
        assertFalse(test("touching(stone)", w, 9, 9, 9), "nothing near");
        assertDoesNotThrow(() -> MaskParser.parse("touching(!air&above(stone),1..6)"), "a full mask inside parses");
    }

    @Test
    void angleIsTheSteepestRiseOverTheNeighbouringColumns() {
        Map<BlockPos3i, String> ramp = terrain((x, z) -> x);            // 45 degrees along x
        assertTrue(test("angle(40..50)", ramp, 5, 5, 5));
        assertFalse(test("angle(0..30)", ramp, 5, 5, 5));
        assertTrue(test("angle(slope(0.9..1.1))", ramp, 5, 5, 5), "FAWE's / alias, rise over run");
        assertFalse(test("angle(40..50)", ramp, 5, 9, 5), "air is never a slope");
        Map<BlockPos3i, String> flat = terrain((x, z) -> 3);
        assertTrue(test("angle(slope(0..0.1))", flat, 5, 3, 5));
        assertFalse(test("angle(slope(0.5..2))", flat, 5, 3, 5));
        assertTrue(test("angle(slope(0..0.1))", flat, 5, 1, 5), "a buried block takes its column's slope");
        assertFalse(test("angle(slope(0..0.1),exposed)", flat, 5, 1, 5), "-o: exposed blocks only");
    }

    @Test
    void bendPeaksAndPitsFindTheRidgeAndTheGully() {
        Map<BlockPos3i, String> ridge = terrain((x, z) -> 5 - Math.abs(x - 5));   // a ridge along z at x=5
        assertTrue(test("bend(-1.5..-0.5)", ridge, 5, 5, 5), "the ridge bends down both ways");
        assertFalse(test("bend(0..1)", ridge, 5, 5, 5));
        assertTrue(test("peaks(0.5..1.5)", ridge, 5, 5, 5), "a peak");
        assertFalse(test("pits(0..)", ridge, 5, 5, 5), "a peak is no pit");
        assertTrue(test("bend(-0.1..0.1)", ridge, 3, 3, 5), "the straight flank doesn't bend");
        assertFalse(test("peaks(0..)", ridge, 3, 3, 5), "the flank is no peak");
        Map<BlockPos3i, String> gully = terrain((x, z) -> 1 + Math.abs(x - 5));
        assertTrue(test("pits(0.5..1.5)", gully, 5, 1, 5), "a pit");
        assertFalse(test("peaks(0..)", gully, 5, 1, 5), "a pit is no peak");
        Map<BlockPos3i, String> flat = terrain((x, z) -> 3);
        assertFalse(test("peaks(0..)|pits(0..)", flat, 5, 3, 5), "flat ground is neither");
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("peaks(-2..-1)"), "a size is never below 0");
    }

    /** What FAWE's #extrema measures: the largest bend over the four axes whose two sides go the same way. */
    private static double extrema(int[][] h, int x, int z) {
        double best = 0;
        for (int[] a : new int[][]{{1, 0}, {0, 1}, {1, 1}, {-1, 1}}) {
            int up = h[x + a[0]][z + a[1]] - h[x][z], down = h[x - a[0]][z - a[1]] - h[x][z];
            if (up * down <= 0) continue;
            double v = (up + down) * (a[0] != 0 && a[1] != 0 ? 1 / Math.sqrt(8) : 0.5);
            if (Math.abs(v) > Math.abs(best)) best = v;
        }
        return best;
    }

    @Test
    void extremaKeepsItsBoundsAndSigns() {
        java.util.Random random = new java.util.Random(5);
        int[][] h = new int[11][11];
        for (int[] row : h) for (int z = 0; z < row.length; z++) row[z] = 1 + random.nextInt(4);
        Map<BlockPos3i, String> ground = terrain((x, z) -> h[Math.max(0, Math.min(10, x))][Math.max(0, Math.min(10, z))]);
        double[][] bounds = {{-1.5, -0.5}, {-1, 1}, {-0.5, 2}, {0, 1}, {0.5, 2}, {-2, 0}, {-9, 9}, {1, 3}, {2, 1}};
        for (double[] b : bounds) {
            String mask = "#extrema[" + b[0] + "][" + b[1] + "]";
            for (int x = 1; x < 10; x++) {
                for (int z = 1; z < 10; z++) {
                    double v = extrema(h, x, z);
                    assertEquals(v > b[0] && v < b[1], test(WorldEditMasks.convert(mask), ground, x, h[x][z], z), mask + " at " + x + "," + z + " of " + v);
                }
            }
        }
        assertFalse(test(WorldEditMasks.convert("#extrema[-9][9]"), ground, 5, 9, 5), "air is never taken");
    }

    @Test
    void surfaceAngleIsHowFarTheFaceTurnsFromUp() {
        Map<BlockPos3i, String> floor = terrain((x, z) -> 3);   // solid under the measured block too
        assertTrue(test("surfaceangle(0..10)", floor, 5, 3, 5));
        assertFalse(test("surfaceangle(80..90)", floor, 5, 3, 5));
        Map<BlockPos3i, String> wall = new HashMap<>();
        for (int x = -4; x <= 0; x++)
            for (int y = 0; y <= 10; y++)
                for (int z = -4; z <= 4; z++) wall.put(BlockPos3i.of(x, y, z), "minecraft:stone");
        assertTrue(test("surfaceangle(80..90)", wall, 0, 5, 0), "a wall facing +x");
        assertFalse(test("surfaceangle(0..10)", wall, 0, 5, 0));
        assertFalse(test("surfaceangle(0..90)", wall, -2, 5, 0), "inside, touching no air");
    }

    @Test
    void axisMasksKeepTheLayerThroughTheOrigin() {
        Map<BlockPos3i, String> none = new HashMap<>();
        Mask y = WorldAwareMask.bindIfAware(MaskParser.parse("axis(y)"), world(none, BlockPos3i.of(0, 5, 0)));
        assertTrue(y.test(BlockPos3i.of(3, 5, 9), "minecraft:stone"));
        assertFalse(y.test(BlockPos3i.of(0, 6, 0), "minecraft:stone"));
        Mask x = MaskParser.parse("axis(x)");   // nothing bound: FAWE's first block tested
        assertTrue(x.test(BlockPos3i.of(7, 0, 0), "minecraft:stone"));
        assertTrue(x.test(BlockPos3i.of(7, 9, 9), "minecraft:stone"));
        assertFalse(x.test(BlockPos3i.of(8, 0, 0), "minecraft:stone"));
    }

    @Test
    void hotbarMaskIsTheBlocksInThatPlayersHotbar() {
        PlayerEditState.bindHotbar("hotbar-player", Arrays.asList("minecraft:stone"));
        WorldAwareMask.WorldAccessor theirs = new WorldAwareMask.WorldAccessor() {
            @Override public String getBlockAt(BlockPos3i pos) { return "minecraft:air"; }
            @Override public String playerId() { return "hotbar-player"; }
        };
        Mask m = WorldAwareMask.bindIfAware(MaskParser.parse("hotbar()"), theirs);
        assertTrue(m.test(BlockPos3i.of(0, 0, 0), "minecraft:stone"));
        assertTrue(m.test(BlockPos3i.of(0, 0, 0), "stone"), "bare ids too");
        assertFalse(m.test(BlockPos3i.of(0, 0, 0), "minecraft:dirt"));
        Mask nobody = WorldAwareMask.bindIfAware(MaskParser.parse("hotbar()"), world(new HashMap<BlockPos3i, String>(), null));
        assertFalse(nobody.test(BlockPos3i.of(0, 0, 0), "minecraft:stone"), "no player: nothing");
        PlayerEditState.bindHotbar("hotbar-player", null);
    }

    @Test
    void radiusIsAShellAroundTheOrigin() {
        Mask shell = WorldAwareMask.bindIfAware(MaskParser.parse("radius(2..3)"), world(new HashMap<BlockPos3i, String>(), BlockPos3i.of(10, 64, 10)));
        assertTrue(shell.test(BlockPos3i.of(13, 64, 10), "minecraft:stone"), "3 away");
        assertTrue(shell.test(BlockPos3i.of(10, 66, 10), "minecraft:stone"), "2 away");
        assertFalse(shell.test(BlockPos3i.of(11, 64, 10), "minecraft:stone"), "1 away is inside the shell");
        assertFalse(shell.test(BlockPos3i.of(14, 64, 10), "minecraft:stone"), "4 away is outside");
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("{[2]"));
    }

    @Test
    void simplexIsABandOfTheSameNoiseEveryTime() {
        Mask all = MaskParser.parse("noise(simplex,0..1,size=10)");
        Mask band = MaskParser.parse("noise(simplex,0.4..0.6,size=10)");
        int inAll = 0, inBand = 0, n = 0;
        for (int x = 0; x < 40; x++) {
            for (int z = 0; z < 40; z++) {
                BlockPos3i p = BlockPos3i.of(x, 64, z);
                n++;
                if (all.test(p, "minecraft:stone")) inAll++;
                if (band.test(p, "minecraft:stone")) inBand++;
                assertEquals(band.test(p, "minecraft:stone"), band.test(p, "minecraft:stone"));
            }
        }
        assertTrue(inAll > n * 0.99, "0..100 is all of it: " + inAll + "angle()" + n);
        assertTrue(inBand > n * 0.1 && inBand < n * 0.9, "40..60 is a band: " + inBand + "angle()" + n);
    }

    @Test
    void faweOffsetSpellingAndBadInputs() {
        Map<BlockPos3i, String> w = new HashMap<>();
        w.put(BlockPos3i.of(0, 0, 0), "minecraft:stone");
        assertTrue(test("offset(0,-1,0,stone)", w, 0, 1, 0));
        assertFalse(test("offset(0,-1,0,stone)", w, 5, 1, 5));
        assertTrue(test("offset(0,-1,0,stone)", w, 0, 1, 0), "BP's spelling still works");
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("angle(10..percent(5))"), "a share is not an angle");
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("touching(stone,x)"));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("#simplex[1][2]"));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("#offset[0][1][stone]"));
    }
}
