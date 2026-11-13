package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Random;

/**
 * Where a maze opens: {@code -e <list>}.
 *
 * <ul>
 *   <li>a lone number: that many ways in, spread evenly round the outside ({@code 0} closes the maze);</li>
 *   <li>otherwise, comma-separated places: a compass point ({@code n ne e se s sw w nw}), a bearing in degrees
 *       clockwise from north ({@code 45d}), a world block {@code X/Z} (the way in opens on the outer wall where it
 *       meets the line from the maze's centre to that block, or for a box maze the edge point nearest it), or
 *       {@code in} - a half or quarter round maze's way out through its flat side or corner, from the centre room.</li>
 *   <li>in a maze of several levels a place can name its level: {@code 3:n} (levels count from 1 at the bottom) or
 *       {@code top:n}; without one it is the ground level.</li>
 * </ul>
 * A place opens right there; where that is a wall between two rooms the doorway slides just far enough into the nearer
 * room to be walkable. Without {@code -e} a maze has one way in at a random place.
 */
public final class MazeEntrances {

    /** The most ways in a count asks for. */
    public static final int MAX_COUNT = 32;
    /** A place's level when it says {@code top:}. */
    public static final int TOP = -1;

    /** One place asked for: a bearing (degrees clockwise from north) or a world block column. */
    public static final class Place {
        final double bearing;    // NaN for a block
        final double x, z;       // the block's centre; NaN for a bearing
        final int level;         // 0 the ground, TOP the top level

        private Place(double bearing, double x, double z) {
            this(bearing, x, z, 0);
        }

        private Place(double bearing, double x, double z, int level) {
            this.bearing = bearing;
            this.x = x;
            this.z = z;
            this.level = level;
        }

        /** The level (0 the ground), {@link #TOP} for the top one. */
        public int level() { return level; }

        /** Whether it is on level {@code l} of {@code levels}. */
        public boolean on(int l, int levels) {
            return level == l || (level == TOP && l == levels - 1);
        }

        public boolean isBlock() { return Double.isNaN(bearing); }
        public double bearing() { return bearing; }
        public double x() { return x; }
        public double z() { return z; }

        /** How the refusal names it: "45" for a bearing, "120/-45" for a block. */
        public String label() {
            return isBlock() ? (long) Math.floor(x) + "/" + (long) Math.floor(z) : String.valueOf(Math.round(bearing));
        }
    }

    private final int count;            // -1: placed; -2: random
    private final List<Place> places;
    private final boolean inner;

    private MazeEntrances(int count, List<Place> places, boolean inner) {
        this.count = count;
        this.places = places;
        this.inner = inner;
    }

    /** One way in at a random place (the default). */
    public static MazeEntrances random() {
        return new MazeEntrances(-2, Collections.<Place>emptyList(), false);
    }

    /** {@code n} ways in spread evenly. */
    public static MazeEntrances count(int n) {
        return new MazeEntrances(n, Collections.<Place>emptyList(), false);
    }

    /**
     * Reads a {@code -e} value; null or blank gives {@link #random()}.
     *
     * @throws IllegalArgumentException naming the item it could not read
     */
    public static MazeEntrances parse(String spec) {
        if (spec == null || spec.trim().isEmpty()) return random();
        String[] items = spec.trim().toLowerCase(Locale.ROOT).split(",");
        if (items.length == 1 && items[0].trim().matches("\\d+")) {
            int n = Integer.parseInt(items[0].trim());
            if (n > MAX_COUNT) throw new IllegalArgumentException(items[0].trim());
            return count(n);
        }
        List<Place> places = new ArrayList<>();
        boolean inner = false;
        for (String raw : items) {
            String item = raw.trim();
            if (item.isEmpty()) continue;
            if (item.equals("in")) { inner = true; continue; }
            // a level in front: "3:n" (from 1 at the bottom) or "top:n"
            int level = 0;
            int colon = item.indexOf(':');
            if (colon > 0) {
                String lv = item.substring(0, colon);
                if (lv.equals("top")) level = TOP;
                else if (lv.matches("\\d{1,2}") && Integer.parseInt(lv) >= 1) level = Integer.parseInt(lv) - 1;
                else throw new IllegalArgumentException(item);
                item = item.substring(colon + 1);
            }
            if (item.matches("-?\\d+/-?\\d+")) {
                int slash = item.indexOf('/');
                places.add(new Place(Double.NaN, Long.parseLong(item.substring(0, slash)) + 0.5,
                    Long.parseLong(item.substring(slash + 1)) + 0.5, level));
                continue;
            }
            Double b = compass(item);
            if (b == null && item.matches("-?\\d+(\\.\\d+)?d")) b = Double.parseDouble(item.substring(0, item.length() - 1));
            if (b == null) throw new IllegalArgumentException(raw.trim());
            places.add(new Place(((b % 360) + 360) % 360, Double.NaN, Double.NaN, level));
        }
        return new MazeEntrances(-1, places, inner);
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
    /** The places asked for, in order. */
    public List<Place> places() { return places; }

    /**
     * The ways in on level {@code l} of {@code levels}: the random one and a count are the ground's, places their own
     * level's. Null when a place names a level the maze does not have.
     */
    public MazeEntrances onLevel(int l, int levels) {
        List<Place> here = new ArrayList<>();
        for (Place p : places) {
            if (p.level != TOP && p.level >= levels) return null;
            if (p.on(l, levels)) here.add(p);
        }
        if (l == 0) return new MazeEntrances(count, here, inner);
        return new MazeEntrances(-1, here, false);
    }

    /** The highest level a place names (0 when none name one above the ground; TOP counts as the top). */
    public int highestLevel(int levels) {
        int top = 0;
        for (Place p : places) top = Math.max(top, p.level == TOP ? levels - 1 : p.level);
        return top;
    }
    /** The bearings among the places, degrees clockwise from north. */
    public List<Double> bearings() {
        List<Double> out = new ArrayList<>();
        for (Place p : places) if (!p.isBlock()) out.add(p.bearing);
        return out;
    }
    /** The way out through a half or quarter's flat side or corner. */
    public boolean inner() { return inner; }

    /** The world direction of a bearing: north is -z, east +x. */
    public static double[] direction(double bearing) {
        double r = Math.toRadians(bearing);
        return new double[]{Math.sin(r), -Math.cos(r)};
    }

    /** A place that falls outside a half or quarter round maze's arc. */
    public static final class Outside extends IllegalArgumentException {
        public final Place place;

        public Outside(Place place) {
            super("outside " + place.label());
            this.place = place;
        }
    }

    // ------------------------------------------------------------------ box mazes

    /**
     * Opens the ways in of a box maze. Each place gives a point on the box's edge (a bearing: where the line from the
     * centre leaves the box; a block: the edge point nearest it); the doorway (the doorway width, within the room) is
     * cut there, straight out from the room behind that stretch of edge through every wall column - slid along the
     * edge into the nearest room when the point faces a wall between rooms. Returns the walls left and, through
     * {@code doors}, one floor column per doorway at the box edge.
     */
    public List<BlockPos3i> openBox(List<BlockPos3i> walls, List<MazeAlgorithm.Room> rooms,
                                    int minX, int minZ, int maxX, int maxZ, Random random,
                                    List<BlockPos3i> doors) {
        return openBox(walls, rooms, minX, minZ, maxX, maxZ, random, doors, MazeStyle.DEFAULT_DOOR);
    }

    /** {@link #openBox} with doorways {@code door} wide (kept within the room). */
    public List<BlockPos3i> openBox(List<BlockPos3i> walls, List<MazeAlgorithm.Room> rooms,
                                    int minX, int minZ, int maxX, int maxZ, Random random,
                                    List<BlockPos3i> doors, int doorWidth) {
        if (inner) throw new IllegalArgumentException("in");
        List<Place> asked = new ArrayList<>(places);
        if (isRandom()) asked.add(new Place(random.nextDouble() * 360, Double.NaN, Double.NaN));
        else if (count > 0) for (int k = 0; k < count; k++) asked.add(new Place(k * 360.0 / count, Double.NaN, Double.NaN));
        if (asked.isEmpty() || rooms == null || rooms.isEmpty()) return walls;

        double x0 = minX, z0 = minZ, x1 = maxX + 1, z1 = maxZ + 1;
        double cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        Set<Long> cut = new HashSet<>();
        Set<String> used = new HashSet<>();
        int y0 = walls.isEmpty() ? 0 : walls.get(0).getY();
        for (Place place : asked) {
            // the edge point and its side: xSide = the east or west side, sign = which of the two
            double hitX, hitZ;
            boolean xSide;
            int sign;
            if (place.isBlock()) {
                double[] gap = {place.z - z0, x1 - place.x, z1 - place.z, place.x - x0};   // n, e, s, w
                int side = 0;
                for (int s = 1; s < 4; s++) if (Math.abs(gap[s]) < Math.abs(gap[side])) side = s;
                xSide = side == 1 || side == 3;
                sign = side == 1 || side == 2 ? 1 : -1;
                hitX = Math.max(x0, Math.min(x1, place.x));
                hitZ = Math.max(z0, Math.min(z1, place.z));
            } else {
                double[] dir = direction(place.bearing);
                double tx = Math.abs(dir[0]) < 1e-12 ? Double.MAX_VALUE : (x1 - x0) / 2 / Math.abs(dir[0]);
                double tz = Math.abs(dir[1]) < 1e-12 ? Double.MAX_VALUE : (z1 - z0) / 2 / Math.abs(dir[1]);
                xSide = tx < tz;
                double t = Math.min(tx, tz);
                hitX = cx + dir[0] * t;
                hitZ = cz + dir[1] * t;
                sign = xSide ? (dir[0] > 0 ? 1 : -1) : (dir[1] > 0 ? 1 : -1);
            }
            double along = xSide ? hitZ : hitX;

            // the rooms nearest that side, and among them the one whose stretch of edge is nearest the point
            MazeAlgorithm.Room best = null;
            double bestScore = Double.MAX_VALUE;
            for (MazeAlgorithm.Room r : rooms) {
                double gap = xSide ? (sign > 0 ? maxX - (r.x + r.width - 1) : r.x - minX)
                                   : (sign > 0 ? maxZ - (r.z + r.depth - 1) : r.z - minZ);
                double lo = xSide ? r.z : r.x, hi = lo + (xSide ? r.depth : r.width);
                double off = along < lo ? lo - along : along > hi ? along - hi : 0;
                double score = gap * 1000 + off;
                if (score < bestScore) { bestScore = score; best = r; }
            }
            if (best == null) continue;

            int lo = xSide ? best.z : best.x, span = xSide ? best.depth : best.width;
            int width = Math.max(1, Math.min(doorWidth, span));
            // centred on the point, kept inside the room's stretch of edge
            int start = (int) Math.floor(along - width / 2.0 + 0.5);
            start = Math.max(lo, Math.min(lo + span - width, start));
            if (!used.add((xSide ? "x" : "z") + sign + ":" + start)) continue;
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
