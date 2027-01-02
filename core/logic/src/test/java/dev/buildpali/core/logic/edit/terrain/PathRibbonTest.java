package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CurveGenerator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The columns of a flat path: the strip looked at is enough, and a path too large is given up. */
class PathRibbonTest {

    /** A column as the whole square round a sample gives it, without leaving out what lies off the strip. */
    private static final class Cell {
        int x, z, sample, last;
        double height, riseX, riseZ, along, distance = Double.MAX_VALUE;
    }

    private static List<String> byWholeSquares(CurveGenerator.Curve path, int from, int to) {
        List<double[]> curve = path.samples;
        int n = curve.size();
        double[] along = path.along();
        Map<String, List<Cell>> cells = new LinkedHashMap<>();
        double shift = from == to && from % 2 == 0 ? 0.5 : 0, tx = 1, tz = 0, e = 1e-9;
        for (int i = 0; i < n; i++) {
            double[] p = curve.get(i), a = curve.get(Math.max(0, i - 1)), b = curve.get(Math.min(n - 1, i + 1));
            double dx = b[0] - a[0], dz = b[2] - a[2], run = Math.sqrt(dx * dx + dz * dz), rise = 0;
            boolean corner = false;
            if (run > e) {
                corner = i > 0 && i < n - 1 && (dx * tx + dz * tz) / run < 0.95;
                tx = dx / run;
                tz = dz / run;
                rise = Math.max(-1, Math.min(1, (b[1] - a[1]) / run));
            }
            double half = (from + (to - from) * along[i]) / 2.0;
            int reach = (int) Math.ceil(half + 1), cx = (int) Math.round(p[0]), cz = (int) Math.round(p[2]);
            for (int x = cx - reach; x <= cx + reach; x++) for (int z = cz - reach; z <= cz + reach; z++) {
                double ox = x - p[0], oz = z - p[2], on = ox * tx + oz * tz, far = ox * ox + oz * oz;
                boolean strip = Math.abs(on) <= 0.5 + e && Math.abs(oz * tx - ox * tz - shift) < half - e;
                if (!strip && !(corner && far < (half - e) * (half - e))) continue;
                List<Cell> here = cells.computeIfAbsent(x + "," + z, k -> new ArrayList<>());
                Cell c = null;
                for (Cell o : here) if (c == null && i - o.last <= 4) c = o;
                if (c == null) here.add(c = new Cell());
                c.x = x;
                c.z = z;
                c.last = i;
                if (far >= c.distance) continue;
                c.distance = far;
                c.sample = i;
                c.along = along[i];
                c.height = p[1] + 1 + rise * Math.max(-0.5, Math.min(0.5, on));
                c.riseX = rise * tx;
                c.riseZ = rise * tz;
            }
        }
        List<String> out = new ArrayList<>();
        for (List<Cell> here : cells.values()) for (Cell c : here) {
            boolean hidden = false;
            for (Cell o : here) {
                hidden |= o != c && Math.abs(o.height - c.height) < 1
                    && (o.distance < c.distance || o.distance == c.distance && o.sample < c.sample);
            }
            if (!hidden) out.add(text(c.x, c.z, c.height, c.riseX, c.riseZ, c.along, c.sample));
        }
        return out;
    }

    private static String text(int x, int z, double height, double riseX, double riseZ, double along, int sample) {
        return x + " " + z + " " + height + " " + riseX + " " + riseZ + " " + along + " " + sample;
    }

    private static void compare(List<BlockPos3i> points, double tension, int from, int to) {
        CurveGenerator.Curve curve = CurveGenerator.curve(points, tension);
        List<String> strip = new ArrayList<>();
        List<PathRibbon.Column> columns = PathRibbon.columns(curve, from, to, 1_000_000);
        assertNotNull(columns);
        for (PathRibbon.Column c : columns) strip.add(text(c.x, c.z, c.height, c.riseX, c.riseZ, c.along, c.sample));
        assertEquals(byWholeSquares(curve, from, to), strip, points + " " + tension + " " + from + ".." + to);
    }

    @Test
    void theStripGivesTheSameColumnsAsWholeSquares() {
        Random random = new Random(20270102);
        for (int round = 0; round < 300; round++) {
            List<BlockPos3i> points = new ArrayList<>();
            int reach = 2 + random.nextInt(60);
            for (int k = 2 + random.nextInt(4); k > 0; k--) {
                points.add(BlockPos3i.of(random.nextInt(reach) - reach / 2, random.nextInt(20), random.nextInt(reach) - reach / 2));
            }
            int from = 1 + random.nextInt(24), to = random.nextBoolean() ? from : 1 + random.nextInt(24);
            compare(points, random.nextInt(3) / 2.0, from, to);
        }
    }

    @Test
    void alongTheAxesAndRoundSharpCornersToo() {
        for (int width : new int[] {1, 2, 5, 8, 128}) {
            for (int[] d : new int[][] {{30, 0}, {0, 30}, {-30, 0}, {0, -30}, {30, 30}, {30, -1}, {1, 30}}) {
                BlockPos3i start = BlockPos3i.of(3, 64, -7), turn = BlockPos3i.of(3 + d[0], 70, -7 + d[1]);
                compare(Arrays.asList(start, turn), 0.5, width, width);
                compare(Arrays.asList(start, turn, BlockPos3i.of(3 + d[0] + d[1], 64, -7 + d[1] - d[0])), 0, width, width);
                compare(Arrays.asList(start, turn, start), 0, width, width);
            }
        }
    }

    @Test
    void givesUpAPathOfMoreColumnsThanTheLimit() {
        CurveGenerator.Curve curve = CurveGenerator.curve(Arrays.asList(BlockPos3i.of(0, 0, 0), BlockPos3i.of(99, 0, 0)), 0.5);
        assertEquals(500, PathRibbon.columns(curve, 5, 5, 500).size());
        assertNull(PathRibbon.columns(curve, 5, 5, 499));
    }
}
