package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.core.logic.shape.CurveGenerator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The columns a flat path covers: across a curve at every place, as wide as asked there, with the height, steepness and
 * place along the path each one has.
 */
public final class PathRibbon {

    /** A curve that leaves a column for more samples than this and comes back passes it a second time. */
    private static final int SAME_PASS = 4;
    /** A turn sharper than this between two samples (cosine) leaves a wedge outside: a round corner fills it. */
    private static final double CORNER = 0.95;
    private static final double EDGE = 1e-9;

    /** One column of the path; a path that crosses itself on another level has two for the same x and z. */
    public static final class Column {
        public final int x;
        public final int z;
        /** The y of the surface over its middle. */
        public double height;
        /** Blocks up per block east and south. */
        public double riseX;
        public double riseZ;
        /** From 0 at the start of the path to 1 at its end. */
        public double along;
        /** The curve's sample nearest to it. */
        public int sample;
        private double distance = Double.MAX_VALUE;
        private int lastSample;

        private Column(int x, int z) {
            this.x = x;
            this.z = z;
        }
    }

    private PathRibbon() {}

    /**
     * The columns of a path along the curve {@code path}, {@code from} columns wide at its start and {@code to} at its end.
     */
    public static List<Column> columns(CurveGenerator.Curve path, int from, int to) {
        List<double[]> curve = path.samples;
        int n = curve.size();
        double[] along = path.along();
        Map<Long, List<Column>> columns = new LinkedHashMap<Long, List<Column>>();
        // an even width has no middle column: the extra one goes to the right, as on a slope
        double shift = from == to && from % 2 == 0 ? 0.5 : 0;
        double tx = 1, tz = 0;
        for (int i = 0; i < n; i++) {
            double[] p = curve.get(i), a = curve.get(Math.max(0, i - 1)), b = curve.get(Math.min(n - 1, i + 1));
            double dx = b[0] - a[0], dz = b[2] - a[2], run = Math.sqrt(dx * dx + dz * dz);
            boolean corner = false;
            double rise = 0;
            if (run > EDGE) {
                corner = i > 0 && i < n - 1 && (dx * tx + dz * tz) / run < CORNER;
                tx = dx / run;
                tz = dz / run;
                rise = Math.max(-1, Math.min(1, (b[1] - a[1]) / run));
            }
            double half = (from + (to - from) * along[i]) / 2.0;
            int reach = (int) Math.ceil(half + 1), cx = (int) Math.round(p[0]), cz = (int) Math.round(p[2]);
            for (int x = cx - reach; x <= cx + reach; x++) {
                for (int z = cz - reach; z <= cz + reach; z++) {
                    double ox = x - p[0], oz = z - p[2];
                    double on = ox * tx + oz * tz, across = oz * tx - ox * tz - shift;
                    double far = ox * ox + oz * oz;
                    boolean strip = Math.abs(on) <= 0.5 + EDGE && Math.abs(across) < half - EDGE;
                    if (!strip && !(corner && far < (half - EDGE) * (half - EDGE))) continue;
                    Column c = pass(columns, x, z, i);
                    c.lastSample = i;
                    if (far >= c.distance) continue;
                    c.distance = far;
                    c.sample = i;
                    c.along = along[i];
                    c.height = p[1] + 1 + rise * Math.max(-0.5, Math.min(0.5, on));
                    c.riseX = rise * tx;
                    c.riseZ = rise * tz;
                }
            }
        }
        List<Column> out = new ArrayList<Column>();
        for (List<Column> passes : columns.values()) {
            for (Column c : passes) if (!hidden(c, passes)) out.add(c);
        }
        return out;
    }

    private static Column pass(Map<Long, List<Column>> columns, int x, int z, int sample) {
        long key = (long) x << 32 | z & 0xffffffffL;
        List<Column> passes = columns.get(key);
        if (passes == null) columns.put(key, passes = new ArrayList<Column>(1));
        for (Column c : passes) if (sample - c.lastSample <= SAME_PASS) return c;
        Column c = new Column(x, z);
        passes.add(c);
        return c;
    }

    /** Whether another pass over the same column lies within a block of this one and nearer to the curve. */
    private static boolean hidden(Column c, List<Column> passes) {
        for (Column o : passes) {
            if (o == c || Math.abs(o.height - c.height) >= 1) continue;
            if (o.distance < c.distance || o.distance == c.distance && o.sample < c.sample) return true;
        }
        return false;
    }
}
