package dev.buildpali.core.logic.edit.paint;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.SurfacePaintPattern;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Surface painting is deterministic, seamless across strokes and physical, and its blue-noise dither beats plain
 * rounding on banding, terrace-edge alignment and colour error (SURFACE_PAINT_DESIGN, 검증).
 */
class SurfacePaintTest {

    private static final Function<String, Block> BLOCKS = SimpleBlock::new;
    private static final PatternParser.BlockResolver RESOLVER =
        name -> new SimpleBlock(name.contains(":") ? name : "minecraft:" + name);

    // ---------------------------------------------------------------- worlds

    /** A block world keyed by packed position; everything not set is air. */
    private static final class World implements SurfacePaint.Cells {
        final Map<Long, Block> blocks = new ConcurrentHashMap<Long, Block>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        static long key(int x, int y, int z) {
            return ((long) (x & 0xFFFFF) << 40) | ((long) (y & 0xFFFFF) << 20) | (z & 0xFFFFF);
        }

        void put(int x, int y, int z, String id) {
            blocks.put(key(x, y, z), new SimpleBlock("minecraft:" + id));
            minX = Math.min(minX, x); minY = Math.min(minY, y); minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); maxZ = Math.max(maxZ, z);
        }

        @Override
        public Block at(int x, int y, int z) {
            Block b = blocks.get(key(x, y, z));
            return b != null ? b : new SimpleBlock("minecraft:air");
        }

        String id(int x, int y, int z) {
            String id = at(x, y, z).getId();
            return id.substring(id.indexOf(':') + 1);
        }

        boolean fills(int x, int y, int z) {
            String id = id(x, y, z);
            return !id.equals("air") && !id.equals("water");
        }

        World copy() {
            World w = new World();
            w.blocks.putAll(blocks);
            w.minX = minX; w.minY = minY; w.minZ = minZ; w.maxX = maxX; w.maxY = maxY; w.maxZ = maxZ;
            return w;
        }

        List<int[]> cells() {
            List<int[]> out = new ArrayList<int[]>();
            for (int x = minX; x <= maxX; x++)
                for (int y = minY; y <= maxY; y++)
                    for (int z = minZ; z <= maxZ; z++) out.add(new int[]{x, y, z});
            return out;
        }
    }

    /** Fills every block centre inside {@code f} (the round-shape rule) within the box with {@code id}. */
    private static void fill(World w, Sdf f, int r, String id) {
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++)
                    if (BlockSampling.solid(f, x, y, z, 0, 0, 0)) w.put(x, y, z, id);
    }

    /** A broad hill: a slab of ground with a spherical cap on it, so its slopes are terraces of every width. */
    private static World hill() {
        World w = new World();
        Sdf ground = (x, y, z) -> Math.max(y, Math.max(Math.abs(x) - 26, Math.abs(z) - 26));
        Sdf base = (x, y, z) -> Math.max(-y - 5, ground.at(x, y, z));
        Sdf cap = Sdf.sphere(BlockSampling.halfExtent(24)).offset(0);
        Sdf shifted = (x, y, z) -> cap.at(x, y + 14, z);
        fill(w, base.union(shifted), 27, "stone");
        return w;
    }

    private static World sphere(int r) {
        World w = new World();
        fill(w, Sdf.sphere(BlockSampling.halfExtent(r)), r, "stone");
        return w;
    }

    /** Paints every cell of the world's box with {@code p} into a copy. */
    private static World paint(World w, SurfacePaint p) {
        World out = w.copy();
        for (int[] c : w.cells()) {
            Block b = p.paint(w, c[0], c[1], c[2]);
            if (b != null) out.blocks.put(World.key(c[0], c[1], c[2]), b);
        }
        return out;
    }

    private static SurfacePaint painter(String preset, boolean dither) {
        return new SurfacePaint(PaintPreset.named(preset), 7, 1, false, COLORS, BLOCKS, dither);
    }

    // ---------------------------------------------------------------- colours

    private static final BlockColorTable COLORS;

    static {
        Map<String, int[]> faces = new HashMap<String, int[]>();
        color(faces, "stone", 0x7F7F7F); color(faces, "cobblestone", 0x6E6E6E);
        color(faces, "mossy_cobblestone", 0x5F6E4F); color(faces, "moss_block", 0x4D6A2A);
        color(faces, "grass_block", 0x6E9A44); color(faces, "coarse_dirt", 0x77553B); color(faces, "dirt", 0x866043);
        color(faces, "andesite", 0x888889); color(faces, "tuff", 0x6C6D66);
        COLORS = BlockColorTable.of(faces);
    }

    private static void color(Map<String, int[]> faces, String id, int rgb) {
        faces.put("minecraft:" + id, new int[]{rgb, rgb, rgb, -1, -1});
    }

    // ---------------------------------------------------------------- tests

    @Test
    void onlyNamedPresetsAndBoundedOptionsParse() {
        Pattern p = PatternParser.parse("surfacepaint(natural_hill, seed=3, depth=2, shade=compensate)", RESOLVER);
        assertTrue(p instanceof SurfacePaintPattern, String.valueOf(p));
        assertEquals(SurfacePaint.READ_DISTANCE, p.readDistance());
        assertThrows(RuntimeException.class, () -> PatternParser.parse("surfacepaint(nope)", RESOLVER));
        assertThrows(RuntimeException.class, () -> PatternParser.parse("surfacepaint(natural_hill,depth=9)", RESOLVER));
        assertThrows(RuntimeException.class, () -> PatternParser.parse("surfacepaint(natural_hill,shade=x)", RESOLVER));
        assertEquals(Arrays.asList("natural_hill", "mossy_stone", "sandstone_mesa"), new ArrayList<String>(PaintPreset.names()));
    }

    @Test
    void blueNoiseIsAnEvenPermutation() {
        double[] seen = new double[BlueNoise.SIZE * BlueNoise.SIZE];
        int i = 0;
        for (int v = 0; v < BlueNoise.SIZE; v++) for (int u = 0; u < BlueNoise.SIZE; u++) seen[i++] = BlueNoise.at(u, v);
        Arrays.sort(seen);
        for (int k = 0; k < seen.length; k++) assertEquals((k + 0.5) / seen.length, seen[k], 1e-6);
        // blue noise: the lowest 10% of thresholds never sit next to each other more than white noise would
        int close = 0, low = 0;
        for (int v = 0; v < BlueNoise.SIZE; v++) {
            for (int u = 0; u < BlueNoise.SIZE; u++) {
                if (BlueNoise.at(u, v) >= 0.1) continue;
                low++;
                if (BlueNoise.at(u + 1, v) < 0.1 || BlueNoise.at(u, v + 1) < 0.1) close++;
            }
        }
        assertTrue(close < low * 0.05, "low thresholds clump: " + close + " of " + low);
    }

    @Test
    void sameResultInAnyOrderOnAnyThread() {
        World w = hill();
        World once = paint(w, painter("natural_hill", true));
        SurfacePaint p = painter("natural_hill", true);
        List<int[]> order = w.cells();
        Collections.shuffle(order, new Random(42));
        Map<Long, Block> got = new ConcurrentHashMap<Long, Block>();
        order.parallelStream().forEach(c -> {
            Block b = p.paint(w, c[0], c[1], c[2]);
            if (b != null) got.put(World.key(c[0], c[1], c[2]), b);
        });
        World parallel = w.copy();
        parallel.blocks.putAll(got);
        assertEquals(ids(once), ids(parallel));
        assertTrue(got.size() > 500, "painted " + got.size());
    }

    @Test
    void overlappingStrokesMeetWithoutASeam() {
        World w = hill();
        World whole = paint(w, painter("natural_hill", true));
        // stroke one paints x < 4, stroke two (a new painter, reading the painted world) paints x >= -4
        World strokes = w.copy();
        SurfacePaint one = painter("natural_hill", true);
        for (int[] c : w.cells()) {
            if (c[0] >= 4) continue;
            Block b = one.paint(w, c[0], c[1], c[2]);
            if (b != null) strokes.blocks.put(World.key(c[0], c[1], c[2]), b);
        }
        World before = strokes.copy();
        SurfacePaint two = painter("natural_hill", true);
        for (int[] c : w.cells()) {
            if (c[0] < -4) continue;
            Block b = two.paint(before, c[0], c[1], c[2]);
            if (b != null) strokes.blocks.put(World.key(c[0], c[1], c[2]), b);
        }
        assertEquals(ids(whole), ids(strokes));
    }

    @Test
    void physicsLeavesNoViolations() {
        // a floating ball over water: its underside is an overhang, its sides touch water, its top is covered
        World w = sphere(9);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) w.put(x, -10, z, "water");
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) w.put(x, 10, z, "oak_planks");
        w.put(0, -10, 0, "water");
        PaintPreset unsafe = new PaintPreset("unsafe", 4, 0, new double[]{0, 1, 0},
            new PaintPreset.Layer(Double.MAX_VALUE, Arrays.asList("minecraft:grass_block", "minecraft:red_sand",
                "minecraft:white_concrete_powder", "minecraft:gravel"), false, 0,
                new PaintPreset.Weight(PaintPreset.Term.STEEP, 1.0, 0, 2)));
        World painted = paint(w, new SurfacePaint(unsafe, 1, 1, false, null, BLOCKS));
        int falling = 0, covered = 0, setting = 0, fallers = 0;
        for (int[] c : w.cells()) {
            String id = painted.id(c[0], c[1], c[2]);
            boolean water = false;
            for (int[] f : FACES) water |= painted.id(c[0] + f[0], c[1] + f[1], c[2] + f[2]).equals("water");
            if (PaintPhysics.falls(id)) fallers++;
            if (PaintPhysics.falls(id) && !painted.fills(c[0], c[1] - 1, c[2])) falling++;
            if (id.equals("grass_block") && (painted.fills(c[0], c[1] + 1, c[2])
                || painted.id(c[0], c[1] + 1, c[2]).equals("water"))) covered++;
            if (id.endsWith("concrete_powder") && water) setting++;
        }
        assertEquals(0, falling + covered + setting, "falling " + falling + ", covered " + covered + ", setting " + setting);
        assertTrue(fallers > 0, "the ramp still places gravity blocks where they hold");
        assertTrue(ids(painted).containsValue("minecraft:dirt"), "covered grass became dirt somewhere");
        assertTrue(painted.id(0, -9, 0).endsWith("_sandstone") || painted.id(0, -9, 0).equals("cobblestone")
            || painted.id(0, -9, 0).equals("white_concrete"), "bottom: " + painted.id(0, -9, 0));
    }

    @Test
    void onlyGroundIsPaintedAndShapeNeverChanges() {
        World w = hill();
        w.put(0, 11, 0, "oak_log");
        w.put(3, 11, 3, "short_grass");
        World painted = paint(w, painter("natural_hill", true));
        assertEquals("oak_log", painted.id(0, 11, 0));
        assertEquals("short_grass", painted.id(3, 11, 3));
        for (int[] c : w.cells()) assertEquals(w.fills(c[0], c[1], c[2]), painted.fills(c[0], c[1], c[2]));
        // depth 1 paints only cells open to air: the core stays stone
        assertEquals("stone", painted.id(0, -3, 0));
    }

    @Test
    void lightnessRampsFollowThePaintersColours() {
        List<String> ramp = PaintPreset.named("mossy_stone").layers.get(0).ramp;
        List<String> sorted = SurfacePaint.byLightness(ramp, COLORS);
        for (int i = 1; i < sorted.size(); i++) {
            assertTrue(Oklab.lightness(COLORS.top(sorted.get(i - 1))) >= Oklab.lightness(COLORS.top(sorted.get(i))));
        }
        // a table that does not know every block keeps the preset's own order
        assertEquals(ramp, SurfacePaint.byLightness(ramp, BlockColorTable.of(new HashMap<String, int[]>())));
    }

    @Test
    void ditherBreaksBandsAndTerraceEdges() {
        World w = hill();
        World dithered = paint(w, painter("natural_hill", true));
        World rounded = paint(w, painter("natural_hill", false));
        int[] runsD = topRuns(dithered), runsR = topRuns(rounded);
        assertTrue(p95(runsD) < p95(runsR), "p95 run " + p95(runsD) + " vs rounded " + p95(runsR));
        double liftD = terraceLift(dithered), liftR = terraceLift(rounded), liftStep = terraceLift(stepRule(w));
        System.out.printf("terrace lift: dithered %.2f, rounded %.2f, per-cell step rule %.2f%n", liftD, liftR, liftStep);
        assertTrue(liftD < liftStep, "lift " + liftD + " vs per-cell step rule " + liftStep);
        assertTrue(liftD <= 1.3, "material edges follow terraces: lift " + liftD);
    }

    @Test
    void ditherKeepsTheTargetColourCloserThanRounding() {
        // two far-apart colours and a score that sweeps the hill from its flat top to its steep flank
        World w = hill();
        PaintPreset two = new PaintPreset("two", 7, 0, new double[]{0, 1, 0},
            new PaintPreset.Layer(Double.MAX_VALUE, Arrays.asList("minecraft:andesite", "minecraft:moss_block"), false, 0,
                new PaintPreset.Weight(PaintPreset.Term.STEEP, 1.0, 0, 1)));
        double errD = colourError(w, new SurfacePaint(two, 7, 1, false, COLORS, BLOCKS, true));
        double errR = colourError(w, new SurfacePaint(two, 7, 1, false, COLORS, BLOCKS, false));
        System.out.printf("colour error: dithered %.2f, rounded %.2f%n", errD, errR);
        assertTrue(errD < errR, "dithered " + errD + " vs rounded " + errR);
    }

    @Test
    void shadeCompensationLightensSideFaces() {
        World w = sphere(12);
        PaintPreset mossy = PaintPreset.named("mossy_stone");
        World off = paint(w, new SurfacePaint(mossy, 7, 1, false, COLORS, BLOCKS));
        World on = paint(w, new SurfacePaint(mossy, 7, 1, true, COLORS, BLOCKS));
        assertTrue(sideLightness(on) > sideLightness(off) + 0.5,
            "sides " + sideLightness(on) + " vs " + sideLightness(off));
    }

    // ---------------------------------------------------------------- metrics

    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private static Map<Long, String> ids(World w) {
        Map<Long, String> out = new HashMap<Long, String>();
        for (Map.Entry<Long, Block> e : w.blocks.entrySet()) out.put(e.getKey(), e.getValue().getId());
        return out;
    }

    /** The highest filled y of the column, or MIN_VALUE. */
    private static int top(World w, int x, int z) {
        for (int y = w.maxY; y >= w.minY; y--) if (w.fills(x, y, z)) return y;
        return Integer.MIN_VALUE;
    }

    /** Lengths of same-block runs along X over the column tops. */
    private static int[] topRuns(World w) {
        List<Integer> runs = new ArrayList<Integer>();
        for (int z = w.minZ; z <= w.maxZ; z++) {
            String last = null;
            int run = 0;
            for (int x = w.minX; x <= w.maxX; x++) {
                int y = top(w, x, z);
                String id = y == Integer.MIN_VALUE ? null : w.id(x, y, z);
                if (id != null && id.equals(last)) {
                    run++;
                } else {
                    if (run > 0) runs.add(run);
                    run = id == null ? 0 : 1;
                }
                last = id;
            }
            if (run > 0) runs.add(run);
        }
        int[] out = new int[runs.size()];
        for (int i = 0; i < out.length; i++) out[i] = runs.get(i);
        return out;
    }

    private static int p95(int[] runs) {
        int[] s = runs.clone();
        Arrays.sort(s);
        return s[(int) Math.floor(0.95 * (s.length - 1))];
    }

    /**
     * How much likelier a material edge between neighbouring column tops is on a terrace edge (the tops differ in
     * height) than a random neighbour pair: 1 is no relation, 2 is twice as likely.
     */
    private static double terraceLift(World w) {
        int pairs = 0, edges = 0, boundaries = 0, both = 0;
        for (int x = w.minX; x < w.maxX; x++) {
            for (int z = w.minZ; z < w.maxZ; z++) {
                int y = top(w, x, z);
                if (y == Integer.MIN_VALUE) continue;
                for (int[] d : new int[][]{{1, 0}, {0, 1}}) {
                    int y2 = top(w, x + d[0], z + d[1]);
                    if (y2 == Integer.MIN_VALUE) continue;
                    pairs++;
                    boolean edge = y != y2;
                    boolean boundary = !w.id(x, y, z).equals(w.id(x + d[0], y2, z + d[1]));
                    if (edge) edges++;
                    if (boundary) boundaries++;
                    if (edge && boundary) both++;
                }
            }
        }
        if (boundaries == 0 || edges == 0) return 0;
        return (both / (double) boundaries) / (edges / (double) pairs);
    }

    /** The per-cell rule the old texture brush uses: grass where the cell has no open side, stone on a step. */
    private static World stepRule(World w) {
        World out = w.copy();
        for (int x = w.minX; x <= w.maxX; x++) {
            for (int z = w.minZ; z <= w.maxZ; z++) {
                int y = top(w, x, z);
                if (y == Integer.MIN_VALUE) continue;
                boolean step = !w.fills(x + 1, y, z) || !w.fills(x - 1, y, z) || !w.fills(x, y, z + 1) || !w.fills(x, y, z - 1);
                out.put(x, y, z, step ? "stone" : "grass_block");
            }
        }
        return out;
    }

    /**
     * Mean Oklab distance, over 5x5x5 neighbourhoods of the painted surface, between the average painted colour and
     * the average colour the continuous score asks for (the ramp read between its two nearest blocks).
     */
    private static double colourError(World w, SurfacePaint p) {
        World painted = paint(w, p);
        List<String> ramp = p.ramp(0);
        Map<Long, Double> scores = new HashMap<Long, Double>();
        for (int[] c : w.cells()) {
            double s = p.score(w, c[0], c[1], c[2]);
            if (!Double.isNaN(s)) scores.put(World.key(c[0], c[1], c[2]), s);
        }
        double total = 0;
        int count = 0;
        for (int[] c : w.cells()) {
            if (!scores.containsKey(World.key(c[0], c[1], c[2])) || Math.floorMod(c[0] + c[1] + c[2], 3) != 0) continue;
            double[] got = new double[3], aim = new double[3];
            int n = 0;
            for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
                Double s = scores.get(World.key(c[0] + dx, c[1] + dy, c[2] + dz));
                if (s == null) continue;
                addLinear(got, COLORS.top(painted.at(c[0] + dx, c[1] + dy, c[2] + dz).getId()), 1);
                double pos = s * (ramp.size() - 1);
                int lo = (int) Math.floor(pos), hi = Math.min(ramp.size() - 1, lo + 1);
                addLinear(aim, COLORS.top(ramp.get(lo)), 1 - (pos - lo));
                addLinear(aim, COLORS.top(ramp.get(hi)), pos - lo);
                n++;
            }
            double[] a = Oklab.fromLinear(got[0] / n, got[1] / n, got[2] / n);
            double[] b = Oklab.fromLinear(aim[0] / n, aim[1] / n, aim[2] / n);
            total += Math.sqrt(Oklab.distanceSq(a, b));
            count++;
        }
        return total / count;
    }

    private static void addLinear(double[] acc, int rgb, double weight) {
        for (int i = 0; i < 3; i++) acc[i] += weight * Oklab.toLinear((rgb >> (16 - 8 * i)) & 0xFF);
    }


    /** Mean lightness of painted cells whose open side is horizontal (the sphere's flanks). */
    private static double sideLightness(World w) {
        double sum = 0;
        int n = 0;
        for (int[] c : w.cells()) {
            if (!w.fills(c[0], c[1], c[2]) || Math.abs(c[1]) > 3) continue;
            if (w.fills(c[0] + 1, c[1], c[2]) && w.fills(c[0] - 1, c[1], c[2])
                && w.fills(c[0], c[1], c[2] + 1) && w.fills(c[0], c[1], c[2] - 1)) continue;
            int rgb = COLORS.top(w.at(c[0], c[1], c[2]).getId());
            if (rgb < 0) continue;
            sum += Oklab.lightness(rgb);
            n++;
        }
        assertNotNull(w);
        return sum / Math.max(1, n);
    }
}
