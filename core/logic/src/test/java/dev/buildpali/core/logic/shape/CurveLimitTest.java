package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A curve or surface larger than the limit is refused before it is worked out, and one that fits never is. */
class CurveLimitTest {

    private static final int MOST = 2_000_000;

    private static BlockPos3i p(int x, int y, int z) {
        return BlockPos3i.of(x, y, z);
    }

    @Test
    void pointsAcrossTheWorldAreTooFarApart() {
        assertTrue(CurveGenerator.surelyOver(Arrays.asList(p(0, 64, 0), p(30_000_000, 64, 30_000_000)), true, MOST));
        assertTrue(CurveGenerator.surelyOver(Arrays.asList(p(Integer.MIN_VALUE, 0, 0), p(Integer.MAX_VALUE, 0, 0)), false, Integer.MAX_VALUE));
        // one column seen from above, but a way too long to go along
        assertTrue(CurveGenerator.surelyOver(Arrays.asList(p(0, 0, 0), p(0, 30_000_000, 0)), true, MOST));
    }

    @Test
    void whatFitsIsNotRefused() {
        Random random = new Random(7);
        for (int round = 0; round < 300; round++) {
            List<BlockPos3i> points = new ArrayList<>();
            for (int k = 2 + random.nextInt(5); k > 0; k--) points.add(p(random.nextInt(60), random.nextInt(60), random.nextInt(60)));
            double tension = random.nextInt(3) / 2.0;
            int blocks = new HashSet<>(CurveGenerator.catmullRom(points, tension, 0)).size();
            assertFalse(CurveGenerator.surelyOver(points, false, blocks), points + " at " + tension);
        }
        // there and back is a way of 300 blocks over 101
        assertFalse(CurveGenerator.surelyOver(Arrays.asList(p(0, 0, 0), p(100, 0, 0), p(0, 0, 0), p(100, 0, 0)), false, 101));
        assertTrue(CurveGenerator.surelyOver(Arrays.asList(p(0, 0, 0), p(100, 0, 0)), false, 100));
    }

    @Test
    void theRoundPathsPlacesAreTheNearestSamples() {
        Random random = new Random(11);
        for (int round = 0; round < 60; round++) {
            List<BlockPos3i> points = new ArrayList<>();
            for (int k = 2 + random.nextInt(3); k > 0; k--) points.add(p(random.nextInt(30), random.nextInt(30), random.nextInt(30)));
            int thick = random.nextInt(4);
            CurveGenerator.Curve curve = CurveGenerator.curve(points, 0.5);
            Map<BlockPos3i, Double> places = CurveGenerator.placesAlong(curve, thick, MOST);
            assertEquals(new HashSet<>(CurveGenerator.catmullRom(points, 0.5, thick)), places.keySet());
            double[] along = curve.along();
            Map<BlockPos3i, double[]> want = new HashMap<>();
            for (int i = 0; i < along.length; i++) {
                double[] s = curve.samples.get(i);
                BlockPos3i centre = p((int) Math.round(s[0]), (int) Math.round(s[1]), (int) Math.round(s[2]));
                for (BlockPos3i at : CurveGenerator.catmullRom(Arrays.asList(centre, centre), 0, thick)) {
                    double x = at.getX() - s[0], y = at.getY() - s[1], z = at.getZ() - s[2], d = Math.sqrt(x * x + y * y + z * z);
                    double[] had = want.get(at);
                    if (had == null || d < had[0]) want.put(at, new double[] {d, along[i]});
                }
            }
            for (Map.Entry<BlockPos3i, Double> e : places.entrySet()) assertEquals(want.get(e.getKey())[1], e.getValue(), 0, points + "");
            assertNull(CurveGenerator.placesAlong(curve, thick, places.size() - 1));
            assertEquals(places, CurveGenerator.placesAlong(curve, thick, places.size()));
        }
    }

    @Test
    void aCurveStaysInItsOvershoot() {
        Random random = new Random(5);
        boolean out = false;
        for (int round = 0; round < 300; round++) {
            List<BlockPos3i> points = new ArrayList<>();
            for (int k = 2 + random.nextInt(6); k > 0; k--) points.add(p(random.nextInt(200), 0, random.nextInt(60)));
            int by = CurveGenerator.overshoot(points);
            for (double[] s : CurveGenerator.curve(points, 1).samples) {
                for (int axis = 0; axis < 3; axis += 2) {
                    boolean x = axis == 0;
                    int low = points.stream().mapToInt(q -> x ? q.getX() : q.getZ()).min().getAsInt();
                    int high = points.stream().mapToInt(q -> x ? q.getX() : q.getZ()).max().getAsInt();
                    out |= s[axis] < low - 1 || s[axis] > high + 1;
                    assertTrue(s[axis] >= low - by && s[axis] <= high + by, points + " at " + Arrays.toString(s));
                }
            }
        }
        assertTrue(out, "none of them left its points' box: the test proves nothing");
    }

    @Test
    void aSurfaceOverTheLimitIsRefusedNotEmpty() {
        List<BlockPos3i> square = Arrays.asList(p(0, 0, 0), p(99, 0, 0), p(0, 0, 99), p(99, 0, 99));
        for (String type : new String[] {"flat", "smart", "bezier", "catmull"}) {
            assertNull(SurfaceGenerator.generate(type, square, 1, 2_000), type);
            assertFalse(SurfaceGenerator.generate(type, square, 1, 20_000).isEmpty(), type);
            assertNull(SurfaceGenerator.generate(type, Arrays.asList(p(0, 0, 0), p(30_000_000, 0, 0), p(0, 0, 30_000_000),
                p(30_000_000, 0, 30_000_000)), 1, MOST), type);
        }
    }
}
