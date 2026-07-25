package dev.buildpali.core.logic.shape;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;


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
 * <pre>/bp gen curve &lt;pattern&gt; [tension] [waypoints...]</pre>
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

        if (waypoints == null || waypoints.size() < 2) {
            throw new IllegalArgumentException("At least 2 waypoints are required");
        }

        tension = MathUtil.clamp(tension, 0.0, 1.0);

        // Pad endpoints: duplicate first and last point so the spline reaches them
        List<BlockPos3i> pts = new ArrayList<>();
        pts.add(waypoints.get(0));                          // phantom start
        pts.addAll(waypoints);
        pts.add(waypoints.get(waypoints.size() - 1));       // phantom end

        Set<BlockPos3i> visited = new LinkedHashSet<>();

        // For each segment between consecutive real waypoints
        for (int i = 1; i < pts.size() - 2; i++) {
            BlockPos3i p0 = pts.get(i - 1);
            BlockPos3i p1 = pts.get(i);
            BlockPos3i p2 = pts.get(i + 1);
            BlockPos3i p3 = pts.get(i + 2);

            // Estimate number of steps from segment length * 4 oversampling
            double segLen = distance(p1, p2);
            int steps = Math.max(4, (int) Math.ceil(segLen * 4));

            for (int s = 0; s <= steps; s++) {
                double t = s / (double) steps;
                double[] pos = catmullRomPoint(p0, p1, p2, p3, t, tension);
                int bx = (int) Math.round(pos[0]);
                int by = (int) Math.round(pos[1]);
                int bz = (int) Math.round(pos[2]);
                BlockPos3i bp = new BlockPos3i(bx, by, bz);
                addWithThickness(visited, bp, thickness);
            }
        }

        return new ArrayList<>(visited);
    }

    // -------------------------------------------------------------------------
    // Catmull-Rom math
    // -------------------------------------------------------------------------

    /**
     * Evaluates the Catmull-Rom spline at parameter {@code t} (0..1) for the
     * segment defined by four points.
     */
    private static double[] catmullRomPoint(
            BlockPos3i p0, BlockPos3i p1, BlockPos3i p2, BlockPos3i p3,
            double t, double tension) {

        double t2 = t * t;
        double t3 = t2 * t;
        double m1x = tension * (p2.getX() - p0.getX());
        double m1y = tension * (p2.getY() - p0.getY());
        double m1z = tension * (p2.getZ() - p0.getZ());
        double m2x = tension * (p3.getX() - p1.getX());
        double m2y = tension * (p3.getY() - p1.getY());
        double m2z = tension * (p3.getZ() - p1.getZ());

        // Hermite basis functions
        double h00 =  2*t3 - 3*t2 + 1;
        double h10 =    t3 - 2*t2 + t;
        double h01 = -2*t3 + 3*t2;
        double h11 =    t3 -   t2;

        return new double[]{
            h00 * p1.getX() + h10 * m1x + h01 * p2.getX() + h11 * m2x,
            h00 * p1.getY() + h10 * m1y + h01 * p2.getY() + h11 * m2y,
            h00 * p1.getZ() + h10 * m1z + h01 * p2.getZ() + h11 * m2z
        };
    }

    // -------------------------------------------------------------------------
    // Thickness (tube cross-section)
    // -------------------------------------------------------------------------

    /** Adds the center block plus a disc cross-section of radius {@code r}. */
    private static void addWithThickness(
            Set<BlockPos3i> out, BlockPos3i center, int r) {

        if (r <= 0) {
            out.add(center);
            return;
        }
        long r2 = (long) r * r;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                if ((long) dx * dx + (long) dy * dy <= r2) {
                    out.add(center.add(dx, dy, 0));
                    out.add(center.add(dx, 0, dy));
                    out.add(center.add(0, dx, dy));
                }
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

    /** Returns the number of waypoints for a player. */
    public static int waypointCount(String playerId) {
        List<BlockPos3i> list = PLAYER_WAYPOINTS.get(playerId);
        return list == null ? 0 : list.size();
    }
}


