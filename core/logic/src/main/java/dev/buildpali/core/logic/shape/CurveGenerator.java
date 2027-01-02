package dev.buildpali.core.logic.shape;
import dev.buildpali.api.msg.InputException;
import java.util.AbstractList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Generates block positions along a smooth cubic Catmull-Rom spline through
 * a series of waypoints.
 *
 * <p>A Catmull-Rom spline passes <em>through</em> every control point
 * (unlike Bézier which only approximates them), making it the ideal choice
 * for user-defined path generation in a block-world context.</p>
 *
 * <h3>Usage</h3>
 * <pre>
 * List&lt;BlockPos3i&gt; waypoints = ...;   // at least 2 points
 * List&lt;BlockPos3i&gt; curve = CurveGenerator.catmullRom(waypoints, 1.0, 0.5);
 * // Place blocks at each position in curve
 * </pre>
 *
 * <h3>Command</h3>
 * <pre>/bp generate path line &lt;pattern&gt; [tension] [thickness] [points=x,y,z;...]</pre>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public final class CurveGenerator {

    private CurveGenerator() {}

    /**
     * Generates discrete block positions along a Catmull-Rom spline.
     *
     * <p>The spline is sampled at enough sub-positions that each block step is
     * at most 1 block apart (Bresenham-style walk), so no gaps appear.</p>
     *
     * @param waypoints control points (must be ≥ 2)
     * @param tension   Catmull-Rom tension parameter (0.0 = straight, 0.5 = default smooth)
     * @param thickness tube radius in blocks (0 = single-block line, 1+ = filled cylinder)
     * @return ordered list of unique block positions along the curve
     * @throws IllegalArgumentException if fewer than 2 waypoints are given
     */
    public static List<BlockPos3i> catmullRom(
            List<BlockPos3i> waypoints,
            double tension,
            int thickness) {

        Set<BlockPos3i> visited = new LinkedHashSet<>();
        BlockPos3i last = null;
        for (double[] p : curve(waypoints, tension).samples) {
            BlockPos3i at = round(p);
            if (!at.equals(last)) addWithThickness(visited::add, at, thickness);
            last = at;
        }
        return new ArrayList<>(visited);
    }

    /** The curve {@link #catmullRom} rounds to blocks: where it runs, and which of its samples are the points given. */
    public static Curve curve(List<BlockPos3i> waypoints, double tension) {
        if (waypoints == null || waypoints.size() < 2) {
            throw new InputException("msg.parse.shape.at_least_waypoints_are_required", "At least 2 waypoints are required");
        }

        tension = MathUtil.clamp(tension, 0.0, 1.0);

        // Pad endpoints: duplicate first and last point so the spline reaches them
        List<BlockPos3i> pts = new ArrayList<>();
        pts.add(waypoints.get(0));                          // phantom start
        pts.addAll(waypoints);
        pts.add(waypoints.get(waypoints.size() - 1));       // phantom end

        List<double[]> ends = new ArrayList<>();
        // For each segment between consecutive real waypoints
        for (int i = 1; i < pts.size() - 2; i++) {
            BlockPos3i p0 = pts.get(i - 1);
            BlockPos3i p1 = pts.get(i);
            BlockPos3i p2 = pts.get(i + 1);
            BlockPos3i p3 = pts.get(i + 2);
            ends.add(new double[] {
                p1.getX(), tension * (p2.getX() - p0.getX()), p2.getX(), tension * (p3.getX() - p1.getX()),
                p1.getY(), tension * (p2.getY() - p0.getY()), p2.getY(), tension * (p3.getY() - p1.getY()),
                p1.getZ(), tension * (p2.getZ() - p0.getZ()), p2.getZ(), tension * (p3.getZ() - p1.getZ()),
                // Estimate number of steps from segment length * 4 oversampling
                Math.max(4, Math.ceil(distance(p1, p2) * 4))});
        }
        return new Curve(ends);
    }

    /** Longest way through the points a curve is sampled for, in blocks: a path may go over the same blocks again and again. */
    private static final long MAX_LENGTH = 2_000_000;

    /**
     * Whether a path through {@code points} surely changes more than {@code limit} blocks, told without sampling it: it
     * has a block at least for every one between its farthest points ({@code flat}: seen from above). Also true for a
     * way too long to sample.
     */
    public static boolean surelyOver(List<BlockPos3i> points, boolean flat, int limit) {
        long[] low = {Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE}, high = {Long.MIN_VALUE, Long.MIN_VALUE, Long.MIN_VALUE};
        double length = 0;
        BlockPos3i last = null;
        for (BlockPos3i p : points) {
            long[] at = {p.getX(), p.getY(), p.getZ()};
            for (int k = 0; k < 3; k++) {
                low[k] = Math.min(low[k], at[k]);
                high[k] = Math.max(high[k], at[k]);
            }
            if (last != null) length += distance(last, p);
            last = p;
        }
        if (last == null) return false;
        long across = Math.max(high[0] - low[0], high[2] - low[2]);
        if (!flat) across = Math.max(across, high[1] - low[1]);
        return across + 1 > limit || length > MAX_LENGTH;
    }

    /** How far at most, seen from above, a curve runs out of the box of its points, in blocks. */
    public static int overshoot(List<BlockPos3i> points) {
        int x1 = Integer.MAX_VALUE, z1 = Integer.MAX_VALUE, x2 = Integer.MIN_VALUE, z2 = Integer.MIN_VALUE;
        for (BlockPos3i p : points) {
            x1 = Math.min(x1, p.getX());
            z1 = Math.min(z1, p.getZ());
            x2 = Math.max(x2, p.getX());
            z2 = Math.max(z2, p.getZ());
        }
        // a tangent is at most the box's side, and each of the two at a segment's ends counts 4/27 at most
        return (int) Math.ceil(Math.max((double) x2 - x1, (double) z2 - z1) * 8 / 27);
    }

    /** A curve as samples less than about half a block apart. */
    public static final class Curve {
        /** Block coordinates x, y, z, not rounded. */
        public final List<double[]> samples;
        /** The samples that are the points the curve was made through. */
        public final Set<Integer> points;

        private Curve(List<double[]> segments) {
            int[] first = new int[segments.size() + 1];
            Set<Integer> given = new HashSet<>();
            for (int s = 0; s < segments.size(); s++) {
                int steps = (int) segments.get(s)[STEPS];
                given.add(first[s]);
                given.add(first[s] + steps);
                first[s + 1] = first[s] + steps + 1;
            }
            this.points = given;
            this.samples = new Samples(segments, first);
        }

        /** How far along the curve each sample is, 0 at its start to 1 at its end. */
        public double[] along() {
            double[] out = new double[samples.size()];
            for (int i = 1; i < out.length; i++) out[i] = out[i - 1] + distance(samples.get(i - 1), samples.get(i));
            double length = out[out.length - 1];
            for (int i = 0; i < out.length && length > 0; i++) out[i] /= length;
            return out;
        }
    }

    /** Where a segment's numbers hold its steps, after start, start tangent, end and end tangent of x, y and z. */
    private static final int STEPS = 12;

    /** A curve's samples, each worked out when it is asked for: a long curve has millions. */
    private static final class Samples extends AbstractList<double[]> {
        private final List<double[]> segments;
        /** Each segment's first sample, and the number of samples after the last. */
        private final int[] first;

        private Samples(List<double[]> segments, int[] first) {
            this.segments = segments;
            this.first = first;
        }

        @Override
        public int size() {
            return first[first.length - 1];
        }

        @Override
        public double[] get(int i) {
            if (i < 0 || i >= size()) throw new IndexOutOfBoundsException("sample " + i + " of " + size());
            int at = Arrays.binarySearch(first, i);
            int segment = at >= 0 ? at : -at - 2;
            double[] c = segments.get(segment);
            double t = (i - first[segment]) * (1.0 / c[STEPS]);
            double t2 = t * t;
            double t3 = t2 * t;
            double h00 =  2 * t3 - 3 * t2 + 1;
            double h10 =      t3 - 2 * t2 + t;
            double h01 = -2 * t3 + 3 * t2;
            double h11 =      t3 -     t2;
            return new double[] {
                h00 * c[0] + h10 * c[1] + h01 * c[2] + h11 * c[3],
                h00 * c[4] + h10 * c[5] + h01 * c[6] + h11 * c[7],
                h00 * c[8] + h10 * c[9] + h01 * c[10] + h11 * c[11]};
        }
    }

    /**
     * {@link #catmullRom}'s blocks, each with how far along the curve (0 to 1) the part of it nearest to the block is; null when
     * there are more than {@code limit}.
     */
    public static Map<BlockPos3i, Double> placesAlong(Curve curve, int thickness, int limit) {
        Map<BlockPos3i, double[]> nearest = new LinkedHashMap<>();
        double[] along = curve.along();
        int next;
        for (int i = 0; i < along.length; i = next) {
            BlockPos3i centre = round(curve.samples.get(i));
            List<double[]> here = new ArrayList<>();   // the samples in this block cover the same blocks
            int start = i;
            for (next = i; next < along.length; next++) {
                double[] p = curve.samples.get(next);
                if (!round(p).equals(centre)) break;
                here.add(p);
            }
            addWithThickness(at -> {
                double[] had = nearest.get(at);
                double best = had == null ? Double.MAX_VALUE : had[0];
                int by = -1;
                for (int k = 0; k < here.size(); k++) {
                    double[] p = here.get(k);
                    double dx = at.getX() - p[0], dy = at.getY() - p[1], dz = at.getZ() - p[2];
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d < best) {
                        best = d;
                        by = k;
                    }
                }
                if (by >= 0) nearest.put(at, new double[] {best, along[start + by]});
            }, centre, thickness);
            if (nearest.size() > limit) return null;
        }
        Map<BlockPos3i, Double> out = new LinkedHashMap<>();
        for (Map.Entry<BlockPos3i, double[]> e : nearest.entrySet()) out.put(e.getKey(), e.getValue()[1]);
        return out;
    }

    private static BlockPos3i round(double[] p) {
        return new BlockPos3i((int) Math.round(p[0]), (int) Math.round(p[1]), (int) Math.round(p[2]));
    }

    private static double distance(double[] a, double[] b) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // -------------------------------------------------------------------------
    // Thickness (tube cross-section)
    // -------------------------------------------------------------------------

    /** Adds the center block plus a disc cross-section of radius {@code r}. */
    private static void addWithThickness(
            Consumer<BlockPos3i> out, BlockPos3i center, int r) {

        if (r <= 0) {
            out.accept(center);
            return;
        }
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        long r2 = (long) r * r;
        for (int dy = -r; dy <= r; dy++) {
            long dy2 = (long) dy * dy;
            int maxDx = (int) Math.sqrt(r2 - dy2);
            for (int dx = -maxDx; dx <= maxDx; dx++) {
                out.accept(new BlockPos3i(cx + dx, cy + dy, cz));
                out.accept(new BlockPos3i(cx + dx, cy, cz + dy));
                out.accept(new BlockPos3i(cx, cy + dx, cz + dy));
            }
        }
    }

    // -------------------------------------------------------------------------

    private static double distance(BlockPos3i a, BlockPos3i b) {
        double dx = (double) b.getX() - a.getX();
        double dy = (double) b.getY() - a.getY();
        double dz = (double) b.getZ() - a.getZ();
        return Math.sqrt(dx*dx + dy*dy + dz*dz);
    }

    // -------------------------------------------------------------------------
    // Waypoint management (per-player, thread-local style)
    // -------------------------------------------------------------------------

    private static final Map<String, List<BlockPos3i>> PLAYER_WAYPOINTS =
        new ConcurrentHashMap<>();

    /** Adds a waypoint for a player. Returns the new count. */
    public static int addWaypoint(String playerId, BlockPos3i pos) {
        List<BlockPos3i> list = PLAYER_WAYPOINTS.computeIfAbsent(playerId,
            k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(pos);
        return list.size();
    }

    /** Returns an immutable snapshot of the player's current waypoints. */
    public static List<BlockPos3i> getWaypoints(String playerId) {
        List<BlockPos3i> list = PLAYER_WAYPOINTS.get(playerId);
        return list == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(list));
    }

    /** Clears all waypoints for a player. */
    public static void clearWaypoints(String playerId) {
        PLAYER_WAYPOINTS.remove(playerId);
    }
}


