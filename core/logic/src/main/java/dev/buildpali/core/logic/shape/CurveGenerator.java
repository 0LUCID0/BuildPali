package dev.buildpali.core.logic.shape;
import dev.buildpali.api.msg.InputException;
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
        for (double[] p : curve(waypoints, tension).samples) addWithThickness(visited::add, round(p), thickness);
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

        List<double[]> samples = new ArrayList<>();
        Set<Integer> points = new HashSet<>();

        // For each segment between consecutive real waypoints
        for (int i = 1; i < pts.size() - 2; i++) {
            BlockPos3i p0 = pts.get(i - 1);
            BlockPos3i p1 = pts.get(i);
            BlockPos3i p2 = pts.get(i + 1);
            BlockPos3i p3 = pts.get(i + 2);

            // Estimate number of steps from segment length * 4 oversampling
            double segLen = distance(p1, p2);
            int steps = Math.max(4, (int) Math.ceil(segLen * 4));

            double m1x = tension * (p2.getX() - p0.getX());
            double m1y = tension * (p2.getY() - p0.getY());
            double m1z = tension * (p2.getZ() - p0.getZ());
            double m2x = tension * (p3.getX() - p1.getX());
            double m2y = tension * (p3.getY() - p1.getY());
            double m2z = tension * (p3.getZ() - p1.getZ());

            int p1x = p1.getX(), p1y = p1.getY(), p1z = p1.getZ();
            int p2x = p2.getX(), p2y = p2.getY(), p2z = p2.getZ();
            double invSteps = 1.0 / steps;

            for (int s = 0; s <= steps; s++) {
                double t = s * invSteps;
                double t2 = t * t;
                double t3 = t2 * t;

                double h00 =  2 * t3 - 3 * t2 + 1;
                double h10 =      t3 - 2 * t2 + t;
                double h01 = -2 * t3 + 3 * t2;
                double h11 =      t3 -     t2;

                if (s == 0 || s == steps) points.add(samples.size());
                samples.add(new double[] {
                    h00 * p1x + h10 * m1x + h01 * p2x + h11 * m2x,
                    h00 * p1y + h10 * m1y + h01 * p2y + h11 * m2y,
                    h00 * p1z + h10 * m1z + h01 * p2z + h11 * m2z});
            }
        }

        return new Curve(samples, points);
    }

    /** A curve as samples less than about half a block apart. */
    public static final class Curve {
        /** Block coordinates x, y, z, not rounded. */
        public final List<double[]> samples;
        /** The samples that are the points the curve was made through. */
        public final Set<Integer> points;

        private Curve(List<double[]> samples, Set<Integer> points) {
            this.samples = samples;
            this.points = points;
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

    /** {@link #catmullRom}'s blocks, each with how far along the curve (0 to 1) the part of it nearest to the block is. */
    public static Map<BlockPos3i, Double> placesAlong(Curve curve, int thickness) {
        Map<BlockPos3i, double[]> nearest = new LinkedHashMap<>();
        double[] along = curve.along();
        for (int i = 0; i < along.length; i++) {
            double[] p = curve.samples.get(i);
            double t = along[i];
            addWithThickness(at -> {
                double d = distance(p, new double[] {at.getX(), at.getY(), at.getZ()});
                double[] had = nearest.get(at);
                if (had == null || d < had[0]) nearest.put(at, new double[] {d, t});
            }, round(p), thickness);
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
        double dx = b.getX() - a.getX();
        double dy = b.getY() - a.getY();
        double dz = b.getZ() - a.getZ();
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


