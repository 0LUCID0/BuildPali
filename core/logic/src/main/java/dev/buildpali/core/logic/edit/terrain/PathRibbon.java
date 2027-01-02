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
    /** Most columns worked out, one that is passed again counted again. */
    private static final int MAX_PASSES = 2_000_000;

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
     * The columns of a path along the curve {@code path}, {@code from} columns wide at its start and {@code to} at its end;
     * null when there are more than {@code limit}, or when it passes over its own columns far too often to work out.
     */
    public static List<Column> columns(CurveGenerator.Curve path, int from, int to, int limit) {
        List<double[]> curve = path.samples;
        int n = curve.size();
        double[] along = path.along();
        int passes = 0;
        Map<Long, List<Column>> columns = new LinkedHashMap<Long, List<Column>>();
        // an even width has no middle column: the extra one goes to the right, as on a slope
        double shift = from == to && from % 2 == 0 ? 0.5 : 0;
        double tx = 1, tz = 0;
        double[] a, p = curve.get(0), b = p;
        for (int i = 0; i < n; i++) {
            a = p;
            p = b;
            b = curve.get(Math.min(n - 1, i + 1));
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
            // the strip's box in x, and for each x its two long and two short sides in z: only the test below decides
            int wide = corner ? reach : Math.min(reach, (int) Math.ceil(Math.abs(tx) * 0.5 + Math.abs(tz) * (half + shift)) + 1);
            for (int x = cx - wide; x <= cx + wide; x++) {
                int firstZ = cz - reach, lastZ = cz + reach;
                if (!corner) {
                    double[] cut = {-reach, reach};
                    between(cut, tz, (x - p[0]) * tx, 0.5);
                    between(cut, tx, -(x - p[0]) * tz - shift, half);
                    firstZ = Math.max(firstZ, (int) Math.floor(p[2] + cut[0]) - 1);
                    lastZ = Math.min(lastZ, (int) Math.ceil(p[2] + cut[1]) + 1);
                }
                for (int z = firstZ; z <= lastZ; z++) {
                    double ox = x - p[0], oz = z - p[2];
                    double on = ox * tx + oz * tz, across = oz * tx - ox * tz - shift;
                    double far = ox * ox + oz * oz;
                    boolean strip = Math.abs(on) <= 0.5 + EDGE && Math.abs(across) < half - EDGE;
                    if (!strip && !(corner && far < (half - EDGE) * (half - EDGE))) continue;
                    List<Column> here = columns.computeIfAbsent(key(x, z), k -> new ArrayList<Column>(1));
                    Column c = pass(here, i);
                    if (c == null) {
                        here.add(c = new Column(x, z));
                        passes++;
                    }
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
            if (columns.size() > limit || passes > MAX_PASSES) return null;
        }
        List<Column> out = new ArrayList<Column>();
        for (List<Column> here : columns.values()) {
            for (Column c : here) if (!hidden(c, here)) out.add(c);
        }
        return out;
    }

    /** One number for each column, spread out: x and z side by side give a hash map the same few places again and again. */
    static long key(int x, int z) {
        return ((long) x << 32 | z & 0xffffffffL) * 0x9E3779B97F4A7C15L;
    }

    /** Narrows {@code cut} to the oz with |factor * oz + rest| <= half; a factor near 0 narrows nothing. */
    private static void between(double[] cut, double factor, double rest, double half) {
        if (Math.abs(factor) < 1e-3) return;
        double one = (-half - rest) / factor, other = (half - rest) / factor;
        cut[0] = Math.max(cut[0], Math.min(one, other));
        cut[1] = Math.min(cut[1], Math.max(one, other));
    }

    /** The pass over this column that is still going on, or null. */
    private static Column pass(List<Column> here, int sample) {
        for (Column c : here) if (sample - c.lastSample <= SAME_PASS) return c;
        return null;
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
