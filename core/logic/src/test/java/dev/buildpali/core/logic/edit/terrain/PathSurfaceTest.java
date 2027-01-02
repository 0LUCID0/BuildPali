package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.shape.CurveGenerator;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The flat path: how wide it is along a curve, what it does on the ground, and the curve it is laid along. */
class PathSurfaceTest {

    private static final int LOW = -64, HIGH = 319;
    private final Map<BlockPos3i, Block> world = new HashMap<>();
    private final Map<BlockPos3i, Double> along = new HashMap<>();

    private void put(int x, int y, int z, String id) {
        world.put(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:" + id));
    }

    private String at(int x, int y, int z) {
        Block b = world.get(BlockPos3i.of(x, y, z));
        return b == null ? "air" : b.getId().substring("minecraft:".length());
    }

    /** Dirt under grass, its top at {@code y}, for x from {@code x0} to {@code x1} and z from -6 to 6. */
    private void land(int x0, int x1, int y) {
        for (int x = x0; x <= x1; x++) for (int z = -6; z <= 6; z++) {
            for (int d = 8; d > 0; d--) put(x, y - d, z, "dirt");
            put(x, y, z, "grass_block");
        }
    }

    private List<TerrainSlope.Write> plan(int from, int to, PathSurface.Options o, int limit, BlockPos3i... points) {
        CurveGenerator.Curve curve = CurveGenerator.curve(Arrays.asList(points), 0.5);
        o.surface = pos -> new SimpleBlock("minecraft:stone_bricks");
        o.places = along::put;
        return PathSurface.plan(PathRibbon.columns(curve, from, to, limit), curve, o,
            (x, y, z) -> world.get(BlockPos3i.of(x, y, z)), LOW, HIGH, limit);
    }

    private void lay(int from, int to, PathSurface.Options o, BlockPos3i... points) {
        for (TerrainSlope.Write w : plan(from, to, o, 100_000, points)) {
            Block b = w.surface ? o.surface.at(w.pos) : w.block;
            if (b == null) world.remove(w.pos);
            else world.put(w.pos, b);
        }
    }

    private int widthAt(int x, int y) {
        int n = 0;
        for (int z = -20; z <= 20; z++) if (at(x, y, z).equals("stone_bricks")) n++;
        return n;
    }

    @Test
    void isAsWideAsAskedAndOneBlockDeep() {
        for (int width = 1; width <= 6; width++) {
            world.clear();
            lay(width, width, new PathSurface.Options(), BlockPos3i.of(0, 64, 0), BlockPos3i.of(12, 64, 0));
            for (int x = 0; x <= 12; x++) assertEquals(width, widthAt(x, 64), "width " + width + " at " + x);
            assertEquals(0, widthAt(5, 63));
            assertEquals(0, widthAt(5, 65));
        }
    }

    @Test
    void thicknessGoesDownFromTheSurface() {
        PathSurface.Options o = new PathSurface.Options();
        o.depth = 3;
        lay(2, 2, o, BlockPos3i.of(0, 64, 0), BlockPos3i.of(12, 64, 0));
        for (int y = 62; y <= 64; y++) assertEquals(2, widthAt(6, y));
        assertEquals(0, widthAt(6, 61));
    }

    @Test
    void narrowsFromStartToEnd() {
        lay(7, 3, new PathSurface.Options(), BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 64, 0));
        assertEquals(7, widthAt(0, 64));
        assertEquals(3, widthAt(20, 64));
        for (int x = 1; x <= 20; x++) assertTrue(widthAt(x, 64) <= widthAt(x - 1, 64), "wider again at " + x);
    }

    @Test
    void aBendHasNoHoles() {
        lay(5, 5, new PathSurface.Options(), BlockPos3i.of(0, 64, 0), BlockPos3i.of(12, 64, 0), BlockPos3i.of(12, 64, 12));
        for (Map.Entry<BlockPos3i, Block> e : new HashMap<>(world).entrySet()) {
            BlockPos3i p = e.getKey();
            for (int[] d : new int[][] {{1, 0}, {0, 1}}) {
                boolean hole = at(p.getX() + d[0], 64, p.getZ() + d[1]).equals("air")
                    && !at(p.getX() + 2 * d[0], 64, p.getZ() + 2 * d[1]).equals("air");
                assertFalse(hole, "a hole next to " + p.getX() + "," + p.getZ());
            }
        }
    }

    @Test
    void onTheGroundItTakesTheTopBlockAndThePlantsOnIt() {
        land(-4, 5, 64);
        land(6, 20, 67);
        put(3, 65, 0, "fern");
        PathSurface.Options o = new PathSurface.Options();
        o.ground = true;
        lay(3, 3, o, BlockPos3i.of(0, 65, 0), BlockPos3i.of(14, 68, 0));
        for (int x = 0; x <= 14; x++) {
            int y = x <= 5 ? 64 : 67;
            assertEquals(3, widthAt(x, y), "at " + x);
            assertEquals("air", at(x, y + 1, 0));
            assertEquals("dirt", at(x, y - 1, 0));
        }
    }

    @Test
    void whereThereIsNoGroundItStops() {
        land(-4, 5, 64);
        PathSurface.Options o = new PathSurface.Options();
        o.ground = true;
        lay(1, 1, o, BlockPos3i.of(0, 65, 0), BlockPos3i.of(14, 65, 0));
        assertEquals("stone_bricks", at(5, 64, 0));
        for (int y = LOW; y < 70; y++) assertEquals("air", at(9, y, 0));
    }

    @Test
    void smoothTurnsAStepInTheGroundIntoHalves() {
        land(-4, 5, 64);
        land(6, 20, 65);
        PathSurface.Options o = new PathSurface.Options();
        o.ground = true;
        lay(1, 1, o, BlockPos3i.of(0, 65, 0), BlockPos3i.of(14, 66, 0));
        Set<String> plain = new HashSet<>();
        for (int x = 0; x <= 14; x++) plain.add(at(x, x <= 5 ? 64 : 65, 0));
        assertEquals(java.util.Collections.singleton("stone_bricks"), plain, "full blocks unless asked");
        o.smooth = true;
        lay(1, 1, o, BlockPos3i.of(0, 65, 0), BlockPos3i.of(14, 66, 0));
        boolean halves = false;
        for (int x = 4; x <= 7; x++) for (int y = 64; y <= 66; y++) halves |= at(x, y, 0).endsWith("_slab") || at(x, y, 0).endsWith("_stairs");
        assertTrue(halves);
        assertEquals("stone_bricks", at(1, 64, 0), "level ground stays full blocks");
    }

    @Test
    void everyBlockKnowsHowFarAlongItIs() {
        lay(3, 3, new PathSurface.Options(), BlockPos3i.of(0, 64, 0), BlockPos3i.of(10, 64, 0));
        for (BlockPos3i p : world.keySet()) assertEquals(p.getX() / 10.0, along.get(p), 0.06);
    }

    @Test
    void refusesMoreThanTheLimit() {
        assertNull(plan(5, 5, new PathSurface.Options(), 20, BlockPos3i.of(0, 64, 0), BlockPos3i.of(30, 64, 0)));
    }

    @Test
    void theRoundPathHasTheSameBlocksAndTheirPlaces() {
        List<BlockPos3i> points = Arrays.asList(BlockPos3i.of(0, 64, 0), BlockPos3i.of(9, 70, 4), BlockPos3i.of(20, 64, 0));
        Map<BlockPos3i, Double> places = CurveGenerator.placesAlong(CurveGenerator.curve(points, 0.5), 2, 100_000);
        assertEquals(new HashSet<>(CurveGenerator.catmullRom(points, 0.5, 2)), places.keySet());
        assertEquals(0, places.get(points.get(0)), 1e-9);
        assertEquals(1, places.get(points.get(2)), 1e-9);
        assertEquals(0.5, places.get(points.get(1)), 0.1);
    }
}
