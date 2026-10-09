package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Where a maze opens: {@code -e <list>}.
 *
 * <ul>
 *   <li>a lone number: that many ways in, spread evenly round the outside ({@code 0} closes the maze);</li>
 *   <li>otherwise, comma-separated places: a compass point ({@code n ne e se s sw w nw}), a bearing in degrees
 *       clockwise from north ({@code 45d}), or {@code in} - a half or quarter round maze's way out through its flat
 *       side or corner, from the centre room.</li>
 * </ul>
 * Without {@code -e} a maze has one way in at a random place.
 */
public final class MazeEntrances {

    /** The most ways in a count asks for. */
    public static final int MAX_COUNT = 32;

    private final int count;            // -1: placed by bearings
    private final List<Double> bearings;
    private final boolean inner;

    private MazeEntrances(int count, List<Double> bearings, boolean inner) {
        this.count = count;
        this.bearings = bearings;
        this.inner = inner;
    }

    /** One way in at a random place (the default). */
    public static MazeEntrances random() {
        return new MazeEntrances(-2, Collections.<Double>emptyList(), false);
    }

    /** {@code n} ways in spread evenly. */
    public static MazeEntrances count(int n) {
        return new MazeEntrances(n, Collections.<Double>emptyList(), false);
    }

    /**
     * Reads a {@code -e} value; null or blank gives {@link #random()}.
     *
     * @throws IllegalArgumentException naming the item it could not read
     */
    public static MazeEntrances parse(String spec) {
        if (spec == null || spec.trim().isEmpty()) return random();
        String[] items = spec.trim().toLowerCase(Locale.ROOT).split(",");
        if (items.length == 1 && items[0].matches("\\d+")) {
            int n = Integer.parseInt(items[0]);
            if (n > MAX_COUNT) throw new IllegalArgumentException(items[0]);
            return count(n);
        }
        List<Double> bearings = new ArrayList<>();
        boolean inner = false;
        for (String raw : items) {
            String item = raw.trim();
            if (item.isEmpty()) continue;
            if (item.equals("in")) { inner = true; continue; }
            Double b = compass(item);
            if (b == null && item.matches("-?\\d+(\\.\\d+)?d")) b = Double.parseDouble(item.substring(0, item.length() - 1));
            if (b == null) throw new IllegalArgumentException(item);
            bearings.add(((b % 360) + 360) % 360);
        }
        return new MazeEntrances(-1, bearings, inner);
    }

    private static Double compass(String s) {
        switch (s) {
            case "n": case "north": return 0.0;
            case "ne": return 45.0;
            case "e": case "east": return 90.0;
            case "se": return 135.0;
            case "s": case "south": return 180.0;
            case "sw": return 225.0;
            case "w": case "west": return 270.0;
            case "nw": return 315.0;
            default: return null;
        }
    }

    /** Whether the places are random (no {@code -e}). */
    public boolean isRandom() { return count == -2; }
    /** The evenly spread count, or -1 when places are given. */
    public int count() { return count < 0 ? -1 : count; }
    /** The bearings asked for, degrees clockwise from north. */
    public List<Double> bearings() { return bearings; }
    /** The way out through a half or quarter's flat side or corner. */
    public boolean inner() { return inner; }

    /** The world direction of a bearing: north is -z, east +x. */
    public static double[] direction(double bearing) {
        double r = Math.toRadians(bearing);
        return new double[]{Math.sin(r), -Math.cos(r)};
    }

    /** A bearing that falls outside a half or quarter round maze's arc. */
    public static final class Outside extends IllegalArgumentException {
        public final double bearing;

        public Outside(double bearing) {
            super("bearing " + bearing);
            this.bearing = bearing;
        }
    }

    // ------------------------------------------------------------------ box mazes

    /**
     * Opens the ways in of a box maze: for each place, the room nearest that point of the box's edge gets a doorway
     * (as wide as the corridors, at most 2) cut straight out through every wall column to the outside. Returns the
     * walls left and, through {@code doors}, one floor column per doorway at the box edge.
     */
    public List<BlockPos3i> openBox(List<BlockPos3i> walls, List<MazeAlgorithm.Room> rooms,
                                    int minX, int minZ, int maxX, int maxZ, java.util.Random random,
                                    List<BlockPos3i> doors) {
        if (inner) throw new IllegalArgumentException("in");
        List<Double> places = new ArrayList<>(bearings);
        if (isRandom()) places.add(random.nextDouble() * 360);
        else if (count > 0) for (int k = 0; k < count; k++) places.add(k * 360.0 / count);
        if (places.isEmpty() || rooms == null || rooms.isEmpty()) return walls;

        double cx = (minX + maxX + 1) / 2.0, cz = (minZ + maxZ + 1) / 2.0;
        double hw = (maxX + 1 - minX) / 2.0, hd = (maxZ + 1 - minZ) / 2.0;
        Set<Long> cut = new HashSet<>();
        Set<String> used = new HashSet<>();
        int y0 = walls.isEmpty() ? 0 : walls.get(0).getY();
        for (double bearing : places) {
            double[] dir = direction(bearing);
            // where the ray from the centre leaves the box, and which side that is
            double tx = dir[0] == 0 ? Double.MAX_VALUE : hw / Math.abs(dir[0]);
            double tz = dir[1] == 0 ? Double.MAX_VALUE : hd / Math.abs(dir[1]);
            boolean xSide = tx < tz;   // leaves through the east or west side
            double t = Math.min(tx, tz);
            double hitX = cx + dir[0] * t, hitZ = cz + dir[1] * t;
            int sign = xSide ? (dir[0] > 0 ? 1 : -1) : (dir[1] > 0 ? 1 : -1);

            MazeAlgorithm.Room best = null;
            double bestScore = Double.MAX_VALUE;
            for (MazeAlgorithm.Room r : rooms) {
                double gap = xSide ? (sign > 0 ? maxX - (r.x + r.width - 1) : r.x - minX)
                                   : (sign > 0 ? maxZ - (r.z + r.depth - 1) : r.z - minZ);
                double along = xSide ? Math.abs(r.z + r.depth / 2.0 - hitZ) : Math.abs(r.x + r.width / 2.0 - hitX);
                double score = gap * 1000 + along;
                if (score < bestScore) { bestScore = score; best = r; }
            }
            if (best == null || !used.add(best.x + "," + best.z + "," + xSide + sign)) continue;

            int span = xSide ? best.depth : best.width;
            int width = Math.min(2, span);
            int start = (xSide ? best.z : best.x) + (span - width) / 2;
            BlockPos3i door = null;
            for (int w = 0; w < width; w++) {
                int across = start + w;
                if (xSide) {
                    int from = sign > 0 ? best.x + best.width : best.x - 1;
                    for (int x = from; sign > 0 ? x <= maxX : x >= minX; x += sign) {
                        cut.add(col(x, across));
                        if (door == null && (x == maxX || x == minX)) door = BlockPos3i.of(x, y0, across);
                    }
                } else {
                    int from = sign > 0 ? best.z + best.depth : best.z - 1;
                    for (int z = from; sign > 0 ? z <= maxZ : z >= minZ; z += sign) {
                        cut.add(col(across, z));
                        if (door == null && (z == maxZ || z == minZ)) door = BlockPos3i.of(across, y0, z);
                    }
                }
            }
            if (door != null && doors != null) doors.add(door);
        }
        if (cut.isEmpty()) return walls;
        List<BlockPos3i> kept = new ArrayList<>(walls.size());
        for (BlockPos3i p : walls) if (!cut.contains(col(p.getX(), p.getZ()))) kept.add(p);
        return kept;
    }

    static long col(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }
}
