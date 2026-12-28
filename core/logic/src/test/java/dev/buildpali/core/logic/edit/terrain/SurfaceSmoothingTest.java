package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.terrain.SurfaceSmoothing.Mode;
import dev.buildpali.core.logic.shape.SphereShape;
import dev.buildpali.core.logic.shape.SurfaceChecks;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks surface smoothing on the defects it is for (lone bumps and pits, rough slopes) and on what it must keep: flat
 * ground, round shapes, box edges, thin walls and pillars, volume, block entities, fluids and ground layers.
 */
class SurfaceSmoothingTest {

    private Map<BlockPos3i, Block> world = new HashMap<>();

    private TerrainCells cells() {
        return new TerrainCells() {
            @Override public Block get(BlockPos3i pos) { return world.get(pos); }
            @Override public void set(BlockPos3i pos, Block block) {
                if (block == null || Block.isAirId(block.getId())) world.remove(pos); else world.put(pos, block);
            }
            @Override public boolean inBounds(BlockPos3i pos) { return true; }
        };
    }

    private static Block b(String id) { return new SimpleBlock("minecraft:" + id); }

    private static Block chest() {
        return new SimpleBlock("minecraft:chest", Collections.emptyMap(), "{id:\"minecraft:chest\"}");
    }

    private void put(int x, int y, int z, String id) { world.put(BlockPos3i.of(x, y, z), b(id)); }

    private String id(int x, int y, int z) {
        Block bl = world.get(BlockPos3i.of(x, y, z));
        return bl == null ? "air" : bl.getId().substring("minecraft:".length());
    }

    private boolean solid(int x, int y, int z) { return world.containsKey(BlockPos3i.of(x, y, z)); }

    /** Terrain columns over x, z 0..size with the given top heights: stone, three dirt, grass on top. */
    private void terrain(int size, int[][] h) {
        world.clear();
        for (int x = 0; x <= size; x++) for (int z = 0; z <= size; z++) column(x, z, h[x][z]);
    }

    private void column(int x, int z, int top) {
        for (int y = 0; y <= top; y++) put(x, y, z, y == top ? "grass_block" : y >= top - 3 ? "dirt" : "stone");
    }

    private static int[][] flatHeights(int size, int h) {
        int[][] a = new int[size + 1][size + 1];
        for (int[] row : a) java.util.Arrays.fill(row, h);
        return a;
    }

    private int top(int x, int z) {
        for (int y = 60; y >= 0; y--) if (solid(x, y, z)) return y;
        return -1;
    }

    private static TerrainArea box(int size, int topY) { return TerrainArea.box(0, 0, 0, size, topY, size, 0); }

    private int run(TerrainArea area, Mode mode, int passes) {
        return SurfaceSmoothing.apply(area, cells(), mode, passes);
    }

    // ---------------------------------------------------------------- terrain (heightmap)

    @Test
    void flatGroundIsLeftAloneInBothModes() {
        terrain(16, flatHeights(16, 10));
        assertEquals(0, run(box(16, 20), Mode.HEIGHT, 4));
        assertEquals(0, run(box(16, 20), Mode.VOLUME, 4));
    }

    @Test
    void aLoneBumpAndALonePitAreLevelledAndTheGrassComesBack() {
        terrain(16, flatHeights(16, 10));
        put(8, 11, 8, "grass_block");
        put(8, 10, 8, "dirt");
        world.remove(BlockPos3i.of(4, 10, 4));
        run(box(16, 20), Mode.AUTO, 4);
        assertEquals(10, top(8, 8), "the bump is cut down");
        assertEquals(10, top(4, 4), "the pit is filled");
        assertEquals("grass_block", id(4, 10, 4), "the filled pit takes the grass of the ground around it");
        assertEquals("grass_block", id(8, 10, 8));
        for (int x = 0; x <= 16; x++) for (int z = 0; z <= 16; z++) assertEquals(10, top(x, z), "flat at " + x + "," + z);
    }

    @Test
    void aRoughHillGetsSmootherWithoutShrinking() {
        int size = 24;
        int[][] h = hill(size, new Random(7));
        terrain(size, h);
        int before = world.size();
        double roughBefore = roughness(size);
        int changed = run(box(size, 40), Mode.HEIGHT, 4);
        assertTrue(changed > 0);
        assertTrue(roughness(size) < roughBefore * 0.7, "rougher: " + roughBefore + " -> " + roughness(size));
        int[][] tops = new int[size + 1][size + 1];
        for (int x = 0; x <= size; x++) for (int z = 0; z <= size; z++) tops[x][z] = top(x, z);
        assertEquals(0, SurfaceChecks.topPitsAndPimples(tops), "no pit or pimple left on the hill");
        assertTrue(Math.abs(world.size() - before) <= Math.max(2, before / 100),
            "volume " + before + " -> " + world.size());
        assertTrue(top(size / 2, size / 2) >= peak(h) - 2, "the hill keeps its height");
    }

    @Test
    void aSecondPassChangesAlmostNothing() {
        int size = 24;
        terrain(size, hill(size, new Random(11)));
        int first = run(box(size, 40), Mode.HEIGHT, 4);
        int second = run(box(size, 40), Mode.HEIGHT, 4);
        assertTrue(second <= Math.max(2, first / 20), "first " + first + ", second " + second);
    }

    @Test
    void theSameGroundGivesTheSameResult() {
        int size = 20;
        terrain(size, hill(size, new Random(3)));
        Map<BlockPos3i, Block> start = new HashMap<>(world);
        run(box(size, 40), Mode.AUTO, 4);
        Map<BlockPos3i, Block> once = world;
        world = new HashMap<>(start);
        run(box(size, 40), Mode.AUTO, 4);
        assertEquals(once, world);
    }

    @Test
    void aCliffIsAnEdgeAndStays() {
        int size = 16;
        int[][] h = flatHeights(size, 5);
        for (int x = 8; x <= size; x++) for (int z = 0; z <= size; z++) h[x][z] = 15;
        terrain(size, h);
        assertEquals(0, run(box(size, 30), Mode.HEIGHT, 4));
    }

    @Test
    void stoneGroundStaysStoneAndOresAreNotSpread() {
        world.clear();
        for (int x = 0; x <= 16; x++) for (int z = 0; z <= 16; z++) for (int y = 0; y <= 10; y++) put(x, y, z, "stone");
        put(8, 11, 8, "stone");
        world.remove(BlockPos3i.of(4, 10, 4));
        put(5, 10, 4, "iron_ore");
        put(3, 10, 4, "iron_ore");
        put(4, 10, 5, "iron_ore");
        run(box(16, 20), Mode.HEIGHT, 4);
        assertEquals("stone", id(4, 10, 4), "no ore and no grass in the filled pit");
        assertEquals("iron_ore", id(5, 10, 4));
        assertEquals(10, top(8, 8));
    }

    @Test
    void aBlockEntityIsNeverRemovedOrCopied() {
        terrain(16, flatHeights(16, 10));
        world.put(BlockPos3i.of(8, 11, 8), chest());
        world.put(BlockPos3i.of(4, 9, 4), chest());
        world.remove(BlockPos3i.of(4, 10, 4));
        world.remove(BlockPos3i.of(5, 10, 4));
        for (Mode mode : Mode.values()) {
            run(box(16, 20), mode, 4);
            assertEquals("chest", id(8, 11, 8), mode + ": the chest on the ground stays");
            assertEquals("chest", id(4, 9, 4), mode + ": the chest in the pit stays");
            long chests = world.values().stream().filter(bl -> bl.getDataKey() != null).count();
            assertEquals(2, chests, mode + ": no block entity copied");
        }
    }

    @Test
    void groundTouchingWaterIsLeftAlone() {
        terrain(16, flatHeights(16, 10));
        put(8, 11, 8, "grass_block");
        put(9, 11, 8, "water");
        run(box(16, 20), Mode.AUTO, 4);
        assertEquals("grass_block", id(8, 11, 8));
        assertEquals("water", id(9, 11, 8));
    }

    @Test
    void aFlowerMovesWithTheGround() {
        terrain(16, flatHeights(16, 10));
        put(8, 11, 8, "grass_block");
        put(8, 12, 8, "poppy");
        run(box(16, 20), Mode.HEIGHT, 4);
        assertEquals("grass_block", id(8, 10, 8));
        assertEquals("poppy", id(8, 11, 8), "the flower sits on the lowered ground");
        assertEquals("air", id(8, 12, 8));
    }

    @Test
    void aBrushSphereFadesToNothingAtItsRim() {
        terrain(30, flatHeights(30, 10));
        put(15, 11, 15, "grass_block");
        put(15 + 9, 11, 15, "grass_block");   // past the radius
        run(TerrainArea.sphere(15, 10, 15, 8, 1.0), Mode.AUTO, 4);
        assertEquals(10, top(15, 15), "inside: levelled");
        assertEquals(11, top(24, 15), "outside: untouched");
    }

    // ---------------------------------------------------------------- 3D

    @Test
    void anOverhangPicksThe3dModeAndSurvives() {
        terrain(16, flatHeights(16, 5));
        for (int x = 4; x <= 12; x++) for (int z = 4; z <= 12; z++) for (int y = 9; y <= 11; y++) put(x, y, z, "stone");
        for (int x = 4; x <= 12; x++) for (int y = 6; y <= 8; y++) put(x, y, 4, "stone");   // one wall holds it up
        int before = world.size();
        run(box(16, 20), Mode.AUTO, 4);
        assertTrue(solid(8, 10, 8), "the slab is still there");
        assertFalse(solid(8, 7, 8), "the space under it is not filled");
        assertTrue(Math.abs(world.size() - before) <= Math.max(2, before / 100));
    }

    @Test
    void roundSpheresAreAlreadySmooth() {
        for (double r : new double[] {4, 6.5, 9, 12}) {
            int c = 20;
            sphere(r, c);
            int surface = 0;
            for (BlockPos3i p : world.keySet()) {
                int x = p.getX(), y = p.getY(), z = p.getZ();
                if (!solid(x + 1, y, z) || !solid(x - 1, y, z) || !solid(x, y + 1, z) || !solid(x, y - 1, z)
                    || !solid(x, y, z + 1) || !solid(x, y, z - 1)) surface++;
            }
            int span = (int) Math.ceil(r) + 1;
            int changed = run(TerrainArea.box(c - span, c - span, c - span, c + span, c + span, c + span, 0), Mode.VOLUME, 4);
            assertTrue(changed <= Math.max(1, surface / 100), "r " + r + ": " + changed + " of " + surface);
            assertSmooth(c, span, "r " + r);
        }
    }

    /** A solid ball of stone by the round-shape rule ({@code SphereShape}), centred on ({@code c, c, c}). */
    private void sphere(double r, int c) {
        world.clear();
        new SphereShape(r, false, BlockPos3i.of(c, c, c)).generatePositions().forEach(p -> world.put(p, b("stone")));
    }

    /** The round-shape rule tests' smoothness checks ({@code SurfaceChecks}) on the box of {@code span} around c. */
    private void assertSmooth(int c, int span, String what) {
        int lo = c - span, hi = c + span;
        assertEquals(0, SurfaceChecks.isolatedBlocks(this::solid, lo, lo, lo, hi, hi, hi), what + ": isolated blocks");
        assertEquals(0, SurfaceChecks.isolatedBlocks((x, y, z) -> !solid(x, y, z), lo, lo, lo, hi, hi, hi),
            what + ": lone pits");
        assertEquals(0, SurfaceChecks.topPitsAndPimples(tops(lo, hi)), what + ": pits or pimples on top");
    }

    /** Top heights over x, z in [lo, hi], indexed from lo; MIN_VALUE where a column is empty. */
    private int[][] tops(int lo, int hi) {
        int[][] t = new int[hi - lo + 1][hi - lo + 1];
        for (int x = lo; x <= hi; x++) {
            for (int z = lo; z <= hi; z++) {
                t[x - lo][z - lo] = Integer.MIN_VALUE;
                for (int y = hi + 2; y >= lo - 2; y--) if (solid(x, y, z)) { t[x - lo][z - lo] = y; break; }
            }
        }
        return t;
    }

    @Test
    void boxEdgesAndCornersStay() {
        world.clear();
        for (int x = 5; x <= 14; x++) for (int y = 5; y <= 10; y++) for (int z = 5; z <= 12; z++) put(x, y, z, "stone");
        assertEquals(0, run(TerrainArea.box(3, 3, 3, 16, 12, 14, 0), Mode.VOLUME, 4));
    }

    @Test
    void thinWallsPillarsAndTunnelsStay() {
        world.clear();
        for (int x = 0; x <= 20; x++) for (int z = 0; z <= 20; z++) for (int y = 0; y <= 4; y++) put(x, y, z, "stone");
        for (int z = 2; z <= 10; z++) for (int y = 5; y <= 9; y++) put(4, y, z, "stone_bricks");   // wall, 1 thick
        for (int y = 5; y <= 9; y++) put(14, y, 14, "oak_planks");                                  // pillar 1x1
        for (int x = 0; x <= 20; x++) { world.remove(BlockPos3i.of(x, 2, 16)); world.remove(BlockPos3i.of(x, 3, 16)); }
        for (int x = 0; x <= 20; x++) { world.remove(BlockPos3i.of(x, 2, 17)); world.remove(BlockPos3i.of(x, 3, 17)); }
        Map<BlockPos3i, Block> start = new HashMap<>(world);
        run(TerrainArea.box(0, 0, 0, 20, 12, 20, 0), Mode.VOLUME, 4);
        for (int z = 2; z <= 10; z++) for (int y = 5; y <= 9; y++) assertTrue(solid(4, y, z), "wall at " + y + "," + z);
        for (int y = 5; y <= 9; y++) assertTrue(solid(14, y, 14), "pillar at " + y);
        for (int x = 2; x <= 18; x++) assertFalse(solid(x, 2, 16), "tunnel at " + x);
        assertEquals(start.keySet(), world.keySet(), () -> "changed: " + diff(start));
    }

    private String diff(Map<BlockPos3i, Block> start) {
        StringBuilder s = new StringBuilder();
        for (BlockPos3i p : start.keySet()) if (!world.containsKey(p)) s.append(" -").append(p);
        for (BlockPos3i p : world.keySet()) if (!start.containsKey(p)) s.append(" +").append(p);
        return s.toString();
    }

    @Test
    void aLoneBumpAndPitOnASculptAreRemovedIn3d() {
        world.clear();
        for (int x = 4; x <= 20; x++) for (int y = 4; y <= 12; y++) for (int z = 4; z <= 20; z++) put(x, y, z, "sandstone");
        put(12, 13, 12, "sandstone");
        world.remove(BlockPos3i.of(8, 12, 8));
        put(21, 8, 12, "sandstone");   // on a side face
        run(TerrainArea.box(0, 0, 0, 24, 16, 24, 0), Mode.VOLUME, 4);
        assertFalse(solid(12, 13, 12), "bump on top");
        assertTrue(solid(8, 12, 8), "pit on top");
        assertEquals("sandstone", id(8, 12, 8));
        assertFalse(solid(21, 8, 12), "bump on the side");
        assertTrue(solid(20, 12, 20) && solid(4, 4, 4), "corners");
    }

    @Test
    void aRoughSculptGetsSmootherAndASecondPassChangesLittle() {
        int c = 16, r = 9;
        sphere(r, c);
        java.util.Set<BlockPos3i> ball = new java.util.HashSet<>(world.keySet());
        Random rnd = new Random(5);
        for (int x = c - r - 1; x <= c + r + 1; x++) for (int y = c - r - 1; y <= c + r + 1; y++) for (int z = c - r - 1; z <= c + r + 1; z++) {
            BlockPos3i p = BlockPos3i.of(x, y, z);
            boolean in = ball.contains(p);
            boolean surface = in != ball.contains(BlockPos3i.of(x + 1, y, z)) || in != ball.contains(BlockPos3i.of(x, y + 1, z))
                || in != ball.contains(BlockPos3i.of(x, y, z + 1));
            if (surface && rnd.nextInt(8) == 0) { if (in) world.remove(p); else put(x, y, z, "stone"); }
        }
        int before = world.size();
        int span = r + 3, lo = c - span, hi = c + span;
        assertTrue(SurfaceChecks.isolatedBlocks(this::solid, lo, lo, lo, hi, hi, hi)
            + SurfaceChecks.isolatedBlocks((x, y, z) -> !solid(x, y, z), lo, lo, lo, hi, hi, hi) > 0, "the noise made lone bumps and pits");
        TerrainArea area = TerrainArea.box(lo, lo, lo, hi, hi, hi, 0);
        int first = run(area, Mode.VOLUME, 4);
        assertTrue(first > 0);
        assertSmooth(c, span, "rough sculpt");
        assertTrue(Math.abs(world.size() - before) <= Math.max(2, before / 100), "volume " + before + " -> " + world.size());
        int second = run(area, Mode.VOLUME, 4);
        assertTrue(second <= Math.max(2, first / 20), "first " + first + ", second " + second);
    }

    /** The 3D mode computes only the rows around the surface; hills, caves and tall columns must come out the same. */
    @Test
    void rowsAroundTheSurfaceGiveTheSameResultAsTheWholeHeight() {
        int cut = 0;
        for (int seed = 0; seed < 12; seed++) {
            world.clear();
            Random r = new Random(seed);
            int size = 20;
            int relief = seed % 4 == 3 ? 14 : seed % 4 == 2 ? 2 : 0;   // 0: rough flat ground, all of it at the outermost rows
            for (int x = -4; x < size + 4; x++) {
                for (int z = -4; z < size + 4; z++) {
                    int top = 30 + (int) Math.round(relief * Math.sin(x * 0.4 + seed) * Math.cos(z * 0.3)) + r.nextInt(3) - 1;
                    for (int y = -4; y <= top; y++) {
                        double cave = Math.hypot(Math.hypot(x - 10, z - 10), y - (24 - seed));
                        if (cave < 4.3 && seed % 3 == 1) continue;
                        put(x, y, z, y == top ? "grass_block" : r.nextInt(9) == 0 ? "gravel" : "stone");
                    }
                    if (r.nextInt(25) == 0) put(x, top + 1, z, "poppy");
                }
            }
            Map<BlockPos3i, Block> before = new HashMap<BlockPos3i, Block>(world);
            TerrainArea area = TerrainArea.box(0, 0, 0, size - 1, 60, size - 1, 0);
            for (int passes : new int[] {1, 4, 10}) {
                Map<Boolean, Map<BlockPos3i, Block>> results = new HashMap<Boolean, Map<BlockPos3i, Block>>();
                int[] changed = new int[2];
                for (boolean on : new boolean[] {false, true}) {
                    world.clear();
                    world.putAll(before);
                    SurfaceSmoothing.cutToSurface = on;
                    try {
                        changed[on ? 1 : 0] = SurfaceSmoothing.apply(area, cells(), Mode.VOLUME, passes);
                    } finally {
                        SurfaceSmoothing.cutToSurface = true;
                    }
                    results.put(on, new HashMap<BlockPos3i, Block>(world));
                }
                assertEquals(changed[0], changed[1], "seed " + seed + " passes " + passes);
                assertEquals(results.get(false), results.get(true), "seed " + seed + " passes " + passes);
                cut += changed[1];
            }
        }
        assertTrue(cut > 1000, "the terrain gave the smoothing nothing to do");
    }

    @Test
    void aTooLargeAreaIsRefused() {
        assertEquals(-1, run(TerrainArea.box(0, 0, 0, 400, 100, 400, 0), Mode.HEIGHT, 1));
    }

    // ---------------------------------------------------------------- helpers

    /** A round hill with one in five tops nudged up or down a block. */
    private static int[][] hill(int size, Random rnd) {
        int[][] h = new int[size + 1][size + 1];
        double c = size / 2.0;
        for (int x = 0; x <= size; x++) for (int z = 0; z <= size; z++) {
            double d = Math.hypot(x - c, z - c);
            int base = 8 + (int) Math.round(Math.max(0, 10 - d * 0.9));
            int noise = rnd.nextInt(5) == 0 ? (rnd.nextBoolean() ? 1 : -1) : 0;
            h[x][z] = base + noise;
        }
        return h;
    }

    private static int peak(int[][] h) {
        int c = h.length / 2;
        return h[c][c];
    }

    /** Sum of squared 4-neighbour Laplacians of the tops, inside the border. */
    private double roughness(int size) {
        double e = 0;
        for (int x = 1; x < size; x++) for (int z = 1; z < size; z++) {
            double l = top(x + 1, z) + top(x - 1, z) + top(x, z + 1) + top(x, z - 1) - 4.0 * top(x, z);
            e += l * l;
        }
        return e;
    }
}
