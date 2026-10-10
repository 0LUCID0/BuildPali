package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * A maze on rings instead of rows: a full round, a half round or a quarter round, fitted into the selection.
 *
 * <p>Ring 0 is one cell at the centre (the round one's goal room, the corner of a quarter). Ring {@code i} is split
 * into {@code counts[i]} cells, a multiple of the ring inside it, so every cell has exactly one inward neighbour; a ring
 * gets more cells once its inner edge is long enough for them to stay at least one cell wide. The cells and their
 * neighbours form a graph, a spanning tree of it is carved (each cell reachable from every other by exactly one way),
 * and the tree is drawn into block columns: a cell owns the wall band on its inner edge and the wall on its
 * counter-clockwise side, an open passage cuts a doorway (the {@link MazeStyle} width) through the wall it shares.
 * The outer wall opens where {@link MazeEntrances} says (one random place by default); a half or quarter can also open
 * from the centre room out through its flat side or corner.</p>
 */
public final class PolarMaze {

    private PolarMaze() {}

    /** The outline: a full turn, half a turn (flat side on a side of the box) or a quarter (corner of the box). */
    public enum Shape {
        CIRCLE(2 * Math.PI), HALF(Math.PI), QUARTER(Math.PI / 2);

        final double sweep;

        Shape(double sweep) { this.sweep = sweep; }

        /** {@code circle}/{@code round}, {@code half}/{@code semicircle}, {@code quarter}; null for anything else. */
        public static Shape parse(String name) {
            if (name == null) return null;
            switch (name.trim().toLowerCase(Locale.ROOT)) {
                case "circle": case "round": case "polar": case "theta": return CIRCLE;
                case "half": case "semicircle": case "semi": return HALF;
                case "quarter": case "sector": return QUARTER;
                default: return null;
            }
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /**
     * The narrowest corridor a ring maze takes: a 1-block path drawn along a curve turns into a staircase whose steps touch
     * only at corners, which cannot be walked; 2 always leaves a side-by-side step.
     */
    public static final int MIN_ROOM = 2;

    /** The algorithms that work on any cell graph; the others ({@code div}, {@code eller}, {@code bsp}) need rows. */
    public static final List<String> ALGORITHMS = Collections.unmodifiableList(Arrays.asList("dfs", "prim", "kruskal", "grow"));

    /** The algorithm actually used for {@code requested}: itself if it works on rings, dfs otherwise. */
    public static String algorithmFor(String requested) {
        String a = requested == null ? "dfs" : requested.trim().toLowerCase(Locale.ROOT);
        if (a.equals("backtracker") || a.equals("growing")) a = a.equals("growing") ? "grow" : "dfs";
        return ALGORITHMS.contains(a) ? a : "dfs";
    }

    // ------------------------------------------------------------------ cell graph

    /** Rings of cells; cell ids run ring by ring, ring 0 (one cell) first. */
    public static final class Grid implements MazeGraph {
        final int[] counts;
        final int[] first;
        final boolean wrap;
        final double sweep;

        Grid(int[] counts, double sweep, boolean wrap) {
            this.counts = counts;
            this.sweep = sweep;
            this.wrap = wrap;
            this.first = new int[counts.length + 1];
            for (int i = 0; i < counts.length; i++) first[i + 1] = first[i] + counts[i];
        }

        public int rings() { return counts.length; }
        public int size() { return first[counts.length]; }
        public int count(int ring) { return counts[ring]; }
        public int id(int ring, int index) { return first[ring] + index; }

        public int ring(int id) {
            int r = 0;
            while (first[r + 1] <= id) r++;
            return r;
        }

        public int index(int id) { return id - first[ring(id)]; }

        /** The one cell inside this one; -1 for the centre. */
        public int parent(int id) {
            int r = ring(id);
            if (r == 0) return -1;
            int ratio = counts[r] / counts[r - 1];
            return id(r - 1, index(id) / ratio);
        }

        /** Every cell sharing a wall with this one: inward, outward and on both sides. */
        public List<Integer> neighbours(int id) {
            int r = ring(id), j = index(id);
            List<Integer> out = new ArrayList<>(6);
            if (r > 0) out.add(parent(id));
            if (r + 1 < counts.length) {
                int ratio = counts[r + 1] / counts[r];
                for (int k = 0; k < ratio; k++) out.add(id(r + 1, j * ratio + k));
            }
            int n = counts[r];
            if (n > 1) {
                if (j + 1 < n) out.add(id(r, j + 1));
                else if (wrap && n > 2) out.add(id(r, 0));
                if (j > 0) out.add(id(r, j - 1));
                else if (wrap && n > 2) out.add(id(r, n - 1));
            }
            return out;
        }

        /** Every wall between two cells once, as edge keys. */
        public List<Long> edges() {
            List<Long> out = new ArrayList<>();
            for (int c = 0; c < size(); c++) {
                for (int n : neighbours(c)) if (n > c) out.add(key(c, n));
            }
            return out;
        }
    }

    /** The rings with some cells left out (cut by a mask or the selection's shape): those have no neighbours. */
    static final class Kept implements MazeGraph {
        final Grid g;
        final boolean[] keep;
        final int count;

        Kept(Grid g, boolean[] keep) {
            this.g = g;
            this.keep = keep;
            int c = 0;
            for (boolean k : keep) if (k) c++;
            this.count = c;
        }

        public int size() { return g.size(); }

        public boolean has(int id) { return keep[id]; }

        public List<Integer> neighbours(int id) {
            List<Integer> out = new ArrayList<>(6);
            if (!keep[id]) return out;
            for (int n : g.neighbours(id)) if (keep[n]) out.add(n);
            return out;
        }

        public int start(Random random) {
            int k = random.nextInt(count);
            for (int c = 0; c < keep.length; c++) if (keep[c] && k-- == 0) return c;
            throw new IllegalStateException("no cell");
        }
    }

    /** The key of the wall (or passage) between cells {@code a} and {@code b}. */
    public static long key(int a, int b) {
        return a < b ? ((long) a << 32) | b : ((long) b << 32) | a;
    }

    /**
     * The rings: one centre cell, then each ring a multiple of the one inside it with as many cells as its inner edge
     * ({@code sweep × inner radius} long) holds at one cell ({@code cell} blocks) each.
     */
    public static Grid grid(int rings, Shape shape, double core, int cell, int wall) {
        int[] counts = new int[rings];
        counts[0] = 1;
        for (int i = 1; i < rings; i++) {
            int prev = counts[i - 1];
            double inner = core + (i - 1) * (double) cell;
            // a half or quarter ring's last cell also has the straight wall on its far side, and the cells share the
            // angle evenly: each is sized for that one more wall so the last one keeps its full room
            double each = cell + (shape == Shape.CIRCLE ? 0 : wall);
            int ratio = Math.max(1, (int) Math.floor(shape.sweep * inner / each / prev));
            counts[i] = prev * ratio;
        }
        return new Grid(counts, shape.sweep, shape == Shape.CIRCLE);
    }

    /**
     * The centre cell's radius: one cell, and for a half or quarter enough that the room left between its straight
     * walls still holds a block column.
     */
    public static double core(Shape shape, int cell, int wall) {
        return shape == Shape.CIRCLE ? cell : Math.max(cell, Math.sqrt(2) * (wall + 1));
    }

    /** A spanning tree of the grid by {@code algorithm} (see {@link #algorithmFor}): the set of open passages. */
    public static Set<Long> carve(MazeGraph g, String algorithm, Random random) {
        if (g instanceof RegionMaze.Cells) {
            Set<Long> rows = ((RegionMaze.Cells) g).carveGrid(algorithm, random);
            if (rows != null) return rows;
        }
        switch (algorithmFor(algorithm)) {
            case "prim": return prim(g, random);
            case "kruskal": return kruskal(g, random);
            case "grow": return growingTree(g, random, 0.5);
            default: return growingTree(g, random, 1.0);
        }
    }

    /** Growing tree: take the newest cell with probability {@code newest}, a random one otherwise (1 = backtracker). */
    private static Set<Long> growingTree(MazeGraph g, Random random, double newest) {
        Set<Long> open = new HashSet<>();
        boolean[] seen = new boolean[g.size()];
        List<Integer> active = new ArrayList<>();
        int start = g.start(random);
        seen[start] = true;
        active.add(start);
        while (!active.isEmpty()) {
            int at = random.nextDouble() < newest ? active.size() - 1 : random.nextInt(active.size());
            int cell = active.get(at);
            List<Integer> fresh = new ArrayList<>();
            for (int n : g.neighbours(cell)) if (!seen[n]) fresh.add(n);
            if (fresh.isEmpty()) {
                // the last cell fills the gap instead of shifting the list (O(1)); the backtracker always takes the last, so
                // it is unchanged, and the growing tree's newest cell just moves into the gap of a random pick
                active.set(at, active.get(active.size() - 1));
                active.remove(active.size() - 1);
                continue;
            }
            int next = fresh.get(random.nextInt(fresh.size()));
            seen[next] = true;
            open.add(key(cell, next));
            active.add(next);
        }
        return open;
    }

    /** Prim: grow from one cell, each step joining a random cell next to the tree to a random tree cell beside it. */
    private static Set<Long> prim(MazeGraph g, Random random) {
        Set<Long> open = new HashSet<>();
        boolean[] in = new boolean[g.size()];
        boolean[] queued = new boolean[g.size()];
        List<Integer> frontier = new ArrayList<>();
        int start = g.start(random);
        in[start] = true;
        for (int n : g.neighbours(start)) { queued[n] = true; frontier.add(n); }
        while (!frontier.isEmpty()) {
            int cell = frontier.remove(random.nextInt(frontier.size()));
            List<Integer> inside = new ArrayList<>();
            for (int n : g.neighbours(cell)) {
                if (in[n]) inside.add(n);
                else if (!queued[n]) { queued[n] = true; frontier.add(n); }
            }
            open.add(key(cell, inside.get(random.nextInt(inside.size()))));
            in[cell] = true;
        }
        return open;
    }

    /** Kruskal: every wall in random order, opened when it joins two parts not yet joined. */
    private static Set<Long> kruskal(MazeGraph g, Random random) {
        int[] root = new int[g.size()];
        for (int i = 0; i < root.length; i++) root[i] = i;
        List<Long> edges = g.edges();
        Collections.shuffle(edges, random);
        Set<Long> open = new HashSet<>();
        for (long e : edges) {
            int a = find(root, (int) (e >>> 32)), b = find(root, (int) e);
            if (a != b) {
                root[a] = b;
                open.add(e);
            }
        }
        return open;
    }

    private static int find(int[] root, int i) {
        while (root[i] != i) {
            root[i] = root[root[i]];
            i = root[i];
        }
        return i;
    }

    // ------------------------------------------------------------------ geometry

    /**
     * Where the rings sit in the box: the centre point (block-corner coordinates), the angle the sweep starts at
     * (0 = +x, π/2 = +z) and the radius the maze may use.
     */
    public static final class Layout {
        private final Shape shape;
        private final double ox, oz, start, radius;

        Layout(Shape shape, double ox, double oz, double start, double radius) {
            this.shape = shape;
            this.ox = ox;
            this.oz = oz;
            this.start = start;
            this.radius = radius;
        }

        public Shape shape() { return shape; }
        public double ox() { return ox; }
        public double oz() { return oz; }
        public double start() { return start; }
        public double radius() { return radius; }

        /**
         * The layout for {@code shape} in the box {@code minX..maxX × minZ..maxZ}: a round one centred, a half one with
         * its flat side on the box side nearest {@code (towardX, towardZ)}, a quarter one with its corner on the box
         * corner nearest it (NaN: the north side, the north-west corner).
         */
        public static Layout fit(Shape shape, int minX, int minZ, int maxX, int maxZ, double towardX, double towardZ) {
            double x0 = minX, z0 = minZ, x1 = maxX + 1, z1 = maxZ + 1;
            double w = x1 - x0, d = z1 - z0;
            boolean aimed = !Double.isNaN(towardX) && !Double.isNaN(towardZ);
            if (shape == Shape.CIRCLE) return new Layout(shape, x0 + w / 2, z0 + d / 2, 0, Math.min(w, d) / 2);
            if (shape == Shape.QUARTER) {
                boolean east = aimed && Math.abs(towardX - x1) < Math.abs(towardX - x0);
                boolean south = aimed && Math.abs(towardZ - z1) < Math.abs(towardZ - z0);
                double start = !east && !south ? 0 : east && !south ? Math.PI / 2 : east ? Math.PI : 3 * Math.PI / 2;
                return new Layout(shape, east ? x1 : x0, south ? z1 : z0, start, Math.min(w, d));
            }
            // side 0 north (flat side z0, sweep into +z), 1 east, 2 south, 3 west
            int side = 0;
            if (aimed) {
                double[] gap = {Math.abs(towardZ - z0), Math.abs(towardX - x1), Math.abs(towardZ - z1), Math.abs(towardX - x0)};
                for (int s = 1; s < 4; s++) if (gap[s] < gap[side]) side = s;
            }
            switch (side) {
                case 1: return new Layout(shape, x1, z0 + d / 2, Math.PI / 2, Math.min(d / 2, w));
                case 2: return new Layout(shape, x0 + w / 2, z1, Math.PI, Math.min(w / 2, d));
                case 3: return new Layout(shape, x0, z0 + d / 2, 3 * Math.PI / 2, Math.min(d / 2, w));
                default: return new Layout(shape, x0 + w / 2, z0, 0, Math.min(w / 2, d));
            }
        }

        /** How many rings (centre included) fit with cells {@code cell} blocks deep and an outer wall {@code wall} thick. */
        public int rings(int cell, int wall) {
            double core = core(shape, cell, wall);
            if (radius - wall < core) return 0;
            return 1 + (int) Math.floor((radius - wall - core) / cell);
        }
    }

    /** What one block column is. */
    enum Column { OUTSIDE, WALL, OPEN }

    /** Draws the carved grid into columns. */
    static final class Drawing {
        final Grid g;
        final Set<Long> open;
        final Layout at;
        final int room, wall, cell;
        final double core;
        final java.util.Map<Integer, Double> entrances;   // outer-ring cell -> the arc angle its door opens at (NaN: middle)
        final boolean inner;            // the centre room opens through the flat side or corner

        final int door;                 // doorway width
        Cut cut;                        // cells left out (null: none)

        Drawing(Grid g, Set<Long> open, Layout at, int room, int wall, java.util.Map<Integer, Double> entrances, boolean inner) {
            this(g, open, at, room, wall, entrances, inner, MazeStyle.DEFAULT.curvedDoorFor(room));
        }

        Drawing(Grid g, Set<Long> open, Layout at, int room, int wall, java.util.Map<Integer, Double> entrances, boolean inner,
                int door) {
            this.door = door;
            this.g = g;
            this.open = open;
            this.at = at;
            this.room = room;
            this.wall = wall;
            this.cell = room + wall;
            this.core = core(at.shape(), cell, wall);
            this.entrances = entrances;
            this.inner = inner;
        }

        /** The angle of a point measured from the sweep's start, in [0, 2π). */
        double angle(double px, double pz) {
            double a = Math.atan2(pz - at.oz(), px - at.ox()) - at.start();
            a %= 2 * Math.PI;
            return a < 0 ? a + 2 * Math.PI : a;
        }

        /** Distance from a point at radius {@code d} and angle {@code a} past a ray to that ray (behind it: d). */
        static double offRay(double d, double a) {
            return a >= Math.PI / 2 ? d : d * Math.sin(a);
        }

        Column at(double px, double pz) {
            double d = Math.hypot(px - at.ox(), pz - at.oz());
            double a = angle(px, pz);
            int rings = g.rings();
            double outer = inner(rings);
            if (d >= outer + wall) return Column.OUTSIDE;
            if (!g.wrap && a > g.sweep) return Column.OUTSIDE;
            if (cut != null) {
                // a cell left out: nothing, but a wall where it borders the maze (so no room opens onto it)
                int idx = cut.index((int) Math.floor(px), (int) Math.floor(pz));
                int c = idx >= 0 ? cut.owner[idx] : cellAt(px, pz);
                if (c >= 0 && !cut.keep[c]) return idx >= 0 && cut.edge[idx] ? Column.WALL : Column.OUTSIDE;
            }

            // the way out of the centre room: along the middle of the arc, through the flat side or the corner
            if (innerDoor(d, a)) return Column.OPEN;

            // the straight sides of a half or quarter
            if (!g.wrap && (offRay(d, a) < wall || offRay(d, g.sweep - a) < wall)) return Column.WALL;

            if (d >= outer) {
                int n = g.count(rings - 1);
                double span = g.sweep / n;
                int j = Math.min(n - 1, (int) (a / span));
                Double asked = entrances.get(g.id(rings - 1, j));
                if (asked == null) return Column.WALL;
                return d * Math.abs(a - doorAngle(rings - 1, j, d, asked)) <= door / 2.0 ? Column.OPEN : Column.WALL;
            }

            int ring = d < core ? 0 : Math.min(rings - 1, 1 + (int) ((d - core) / cell));
            int n = g.count(ring);
            double span = g.sweep / n;
            int j = Math.min(n - 1, (int) (a / span));
            int id = g.id(ring, j);
            double t = d - inner(ring);

            // the band on the inner edge, with a doorway into the cell inside when that passage is open
            if (ring > 0 && t < wall) {
                boolean doorway = open.contains(key(id, g.parent(id)))
                    && d * Math.abs(a - roomMid(ring, j, d)) <= door / 2.0;
                if (!doorway) return Column.WALL;
            }

            // the wall on the counter-clockwise side, open along the room when that passage is open
            if (n > 1 && (j > 0 || (g.wrap && n > 2))) {
                double past = a - j * span;
                if (offRay(d, past) < wall) {
                    int side = g.id(ring, j > 0 ? j - 1 : n - 1);
                    boolean doorway = open.contains(key(id, side)) && sideDoor(t);
                    if (!doorway) return Column.WALL;
                }
            } else if (n == 2 && j == 0 && g.wrap) {
                // two cells in a full ring share both sides: the wall at angle 0 too
                if (offRay(d, a) < wall && !(open.contains(key(id, g.id(ring, 1))) && sideDoor(t))) return Column.WALL;
            }
            return Column.OPEN;
        }

        /** The cell a point's column belongs to (its room or the walls it owns), -1 outside the maze. */
        int cellAt(double px, double pz) {
            double d = Math.hypot(px - at.ox(), pz - at.oz());
            double a = angle(px, pz);
            int rings = g.rings();
            double outer = inner(rings);
            if (d >= outer + wall || (!g.wrap && a > g.sweep)) return -1;
            int ring = d >= outer ? rings - 1 : d < core ? 0 : Math.min(rings - 1, 1 + (int) ((d - core) / cell));
            int n = g.count(ring);
            return g.id(ring, Math.min(n - 1, (int) (a / (g.sweep / n))));
        }

        /**
         * The angle through the middle of cell {@code j}'s room at radius {@code d}: past the wall on its counter-clockwise
         * side (every cell has one but a lone cell in a full ring) and, for the last cell of a half or quarter, short of
         * the straight side, so doorways are not pinched by either.
         */
        double roomMid(int ring, int j, double d) {
            double span = g.sweep / g.count(ring);
            int n = g.count(ring);
            double low = n > 1 || !g.wrap ? wall / d : 0;
            double high = !g.wrap && j == n - 1 ? wall / d : 0;   // the straight side of a half or quarter
            return j * span + (span + low - high) / 2;
        }

        /**
         * Where cell {@code j}'s outer doorway is centred at radius {@code d}: at {@code asked} (an arc angle; NaN for
         * the room's middle), slid just inside the room's open stretch - past its counter-clockwise wall and, for the
         * last cell of a half or quarter, short of the straight side - so a place on a wall still gives a walkable door.
         */
        double doorAngle(int ring, int j, double d, double asked) {
            if (Double.isNaN(asked)) return roomMid(ring, j, d);
            int n = g.count(ring);
            double span = g.sweep / n;
            double half = door / 2.0 / d;
            double lo = j * span + (n > 1 || !g.wrap ? wall / d : 0) + half;
            double hi = (j + 1) * span - (!g.wrap && j == n - 1 ? wall / d : 0) - half;
            if (lo > hi) return roomMid(ring, j, d);
            // a full ring's cell 0 starts at angle 0: an angle just under a full turn belongs to it from below
            double a = asked;
            if (g.wrap && j == 0 && a > Math.PI) a -= 2 * Math.PI;
            return Math.max(lo, Math.min(hi, a));
        }

        /** Whether a point {@code t} out from a ring's inner edge is in the doorway through a side wall (centred in the room). */
        boolean sideDoor(double t) {
            double from = wall + (room - door) / 2.0;
            return t >= from && t < from + door;
        }

        /** Whether a point is on the centre room's way out (a half or quarter with {@code in}). */
        boolean innerDoor(double d, double a) {
            return inner && (cut == null || cut.keep[0]) && !g.wrap && d < core && d * Math.abs(Math.sin(a - g.sweep / 2)) <= door / 2.0;
        }

        /** Where ring {@code i} starts, out from the centre. */
        double inner(int i) {
            return i == 0 ? 0 : core + (i - 1) * (double) cell;
        }

        /** A point well inside cell {@code id}'s room: mid-angle, mid-depth of the part past its inner wall. */
        double[] middle(int id) {
            int r = g.ring(id);
            double span = g.sweep / g.count(r);
            double d = r == 0 ? 0 : inner(r) + wall + room / 2.0;
            double a = at.start() + (r == 0 ? (g.index(id) + 0.5) * span : roomMid(r, g.index(id), d));
            if (r == 0 && !g.wrap) {
                // between the straight walls: past them (at the middle angle) and short of the first ring
                double clear = wall / Math.sin(g.sweep / 2);
                d = (clear + core) / 2;
            }
            return new double[]{at.ox() + d * Math.cos(a), at.oz() + d * Math.sin(a)};
        }
    }

    // ------------------------------------------------------------------ the whole thing

    /** A finished maze: its columns' blocks, plus the graph it was drawn from (for checks and reports). */
    public static final class Result {
        private final MazeAlgorithm.MazeResult blocks;
        private final Grid grid;
        private final Set<Long> passages;
        private final String algorithm;
        private final Layout layout;
        private final List<Integer> entrances;
        private final java.util.Map<Integer, Double> doorAt;
        private final List<BlockPos3i> doors;
        private final boolean inner;
        private final BlockPos3i innerAt;
        private final MazeGraph graph;
        private final List<BlockPos3i> climbs;
        private final MazeLevels levels;
        private int door = MazeStyle.DEFAULT_DOOR;
        private BlockPos3i goal;
        private int startCell;
        private int kept;
        private boolean cut, cutRimOnly;

        Result(MazeAlgorithm.MazeResult blocks, Grid grid, Set<Long> passages, String algorithm,
               Layout layout, java.util.LinkedHashMap<Integer, Double> doorAt, List<BlockPos3i> doors, boolean inner,
               BlockPos3i innerAt, MazeGraph graph, List<BlockPos3i> climbs, MazeLevels levels) {
            this.graph = graph;
            this.climbs = climbs;
            this.levels = levels;
            this.blocks = blocks;
            this.grid = grid;
            this.passages = passages;
            this.algorithm = algorithm;
            this.layout = layout;
            this.entrances = new ArrayList<>(doorAt.keySet());
            this.doorAt = doorAt;
            this.doors = doors;
            this.inner = inner;
            this.innerAt = innerAt;
        }

        public MazeAlgorithm.MazeResult blocks() { return blocks; }
        public Grid grid() { return grid; }
        public Set<Long> passages() { return passages; }
        /** The algorithm used (a row-only one asked for falls back to dfs). */
        public String algorithm() { return algorithm; }
        public Layout layout() { return layout; }
        /** The outer-ring cells the ways in open from, in the order asked. */
        public List<Integer> entrances() { return entrances; }
        /** Each way-in cell's door angle along the arc (NaN: the room's middle), for redrawing. */
        public java.util.Map<Integer, Double> doorAngles() { return doorAt; }
        /** One floor column in each outer opening, in the order of {@link #entrances()}. */
        public List<BlockPos3i> doors() { return doors; }
        /** The first way in's cell, or -1 for a closed outer wall. */
        public int entrance() { return entrances.isEmpty() ? -1 : entrances.get(0); }
        /** A floor column in the first outer opening, or null. */
        public BlockPos3i entranceAt() { return doors.isEmpty() ? null : doors.get(0); }
        /** Whether the centre room opens through the flat side or corner. */
        public boolean inner() { return inner; }
        /** The floor column of that way out nearest the corner or flat side, or null. */
        public BlockPos3i innerAt() { return innerAt; }
        /** The graph carved: the rings, or for several levels every level's rings. */
        public MazeGraph graph() { return graph; }
        /** Scaffolding: each passage up is a column from the lower floor up through the hole in the slab. */
        public List<BlockPos3i> climbs() { return climbs; }
        /** The levels' heights. */
        public MazeLevels levels() { return levels; }
        /** The doorway width used. */
        public int door() { return door; }
        /** The middle of the room farthest from the first way in, on its level's floor layer. */
        public BlockPos3i goal() { return goal; }
        /** The cell the way to the goal starts from: the first way in's, else a cell of the maze. */
        public int startCell() { return startCell; }
        /** Rooms on one level (every level has the same plan), as the other shapes count them. */
        public int roomCount() { return kept; }
        /** Whether cells were left out because the mask or the selection's shape cuts them. */
        public boolean cut() { return cut; }
        /** Whether only rim cells were cut (pulling the outline in may then avoid the cut). */
        public boolean cutRimOnly() { return cutRimOnly; }
    }

    /** Thrown when a mask or the selection's shape leaves fewer than two rooms of a round maze, or none on its rim. */
    public static final class CutAway extends RuntimeException {
        CutAway() { super("cut", null, false, false); }
    }

    /**
     * A {@code shape} maze in the box, walls the full box height; null when fewer than two rings fit. Corridors narrower
     * than {@link #MIN_ROOM} are widened to it.
     *
     * @param towardX,towardZ where the half or quarter faces (a point; NaN for the default side or corner)
     */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Shape shape, int room, int wall, String algorithm,
                                  double towardX, double towardZ, Random random) {
        return generate(minX, minY, minZ, maxX, maxY, maxZ, shape, room, wall, algorithm, towardX, towardZ,
            MazeEntrances.random(), random);
    }

    /**
     * {@link #generate} with the ways in from {@code ways}.
     *
     * @throws MazeEntrances.Outside for a bearing outside a half or quarter's arc
     * @throws IllegalArgumentException ("in") for {@code in} on a round maze, which has no flat side or corner
     */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Shape shape, int room, int wall, String algorithm,
                                  double towardX, double towardZ, MazeEntrances ways, Random random) {
        return generate(minX, minY, minZ, maxX, maxY, maxZ, shape, room, wall, algorithm, towardX, towardZ, ways,
            MazeLevels.of(1, minY, maxY), random);
    }

    /** {@link #generate} in {@code levels} levels (see {@link MazeLevels}); the ways in open on the ground level. */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Shape shape, int room, int wall, String algorithm,
                                  double towardX, double towardZ, MazeEntrances ways, MazeLevels levels, Random random) {
        return generate(minX, minY, minZ, maxX, maxY, maxZ, shape, room, wall, algorithm, towardX, towardZ, ways, levels,
            MazeStyle.DEFAULT, random);
    }

    /** {@link #generate} in {@code levels} levels, doorways and ways up as {@code style} says; ways in on the ground. */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Shape shape, int room, int wall, String algorithm,
                                  double towardX, double towardZ, MazeEntrances ways, MazeLevels levels, MazeStyle style,
                                  Random random) {
        return generate(minX, minY, minZ, maxX, maxY, maxZ, shape, room, wall, algorithm, towardX, towardZ, ways, levels,
            style, null, random);
    }

    /**
     * {@link #generate} where only {@code region} may be built (the selection's shape and the masks; null: the whole
     * box). Cells the region cuts - any of their columns, or one beside them, left out on a walking layer or a slab -
     * are left out, as is any part of the rest no longer joined to its largest part; a left-out cell next to the maze
     * keeps the wall it shares with it, so no room opens onto the gap. Ways in that fall on a left-out cell move to the
     * nearest rim cell still there.
     *
     * @throws CutAway when fewer than two rooms, or no rim room, are left
     */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Shape shape, int room, int wall, String algorithm,
                                  double towardX, double towardZ, MazeEntrances ways, MazeLevels levels, MazeStyle style,
                                  java.util.function.Predicate<BlockPos3i> region, Random random) {
        if (ways.inner() && shape == Shape.CIRCLE) throw new IllegalArgumentException("in");
        room = Math.max(MIN_ROOM, room);
        Layout at = Layout.fit(shape, minX, minZ, maxX, maxZ, towardX, towardZ);
        int cell = room + wall;
        int rings = at.rings(cell, wall);
        if (rings < 2) return null;
        Grid g = grid(rings, shape, core(shape, cell, wall), cell, wall);
        Cut cutOut = null;
        if (region != null) {
            Drawing probe = new Drawing(g, Collections.<Long>emptySet(), at, room, wall, Collections.<Integer, Double>emptyMap(), false, 1);
            cutOut = Cut.of(probe, levels, region, minX, minZ, maxX, maxZ);
        }
        boolean[] keep = cutOut == null ? null : cutOut.keep;
        MazeGraph plan = keep == null ? g : new Kept(g, keep);
        String used = algorithmFor(algorithm);
        MazeLevels.Graph all = new MazeLevels.Graph(plan, levels.count());
        Set<Long> open = levels.count() == 1 ? carve(plan, used, random) : all.carve(used, style.upShare(), random);
        // loops: dead ends opened into a neighbour on their own level (the ways up stay as asked)
        open = MazePaths.braid(levels.count() == 1 ? plan : all, open, style.braid(), random,
            (a, b) -> levels.count() == 1 || !all.vertical(a, b));
        int door = style.curvedDoorFor(room);
        // the ways in of each level (a place can name its level; the ground has the random one and counts)
        List<java.util.LinkedHashMap<Integer, Double>> doorsByLevel = new ArrayList<>();
        for (int l = 0; l < levels.count(); l++) {
            MazeEntrances wl = ways.onLevel(l, levels.count());
            if (wl == null) throw new IllegalArgumentException("level");
            doorsByLevel.add(entranceCells(g, at, wl, random, keep));
        }
        java.util.LinkedHashMap<Integer, Double> doorAt = doorsByLevel.get(0);
        List<Integer> entrances = new ArrayList<>(doorAt.keySet());

        List<BlockPos3i> walls = new ArrayList<>();
        List<BlockPos3i> floor = new ArrayList<>();
        List<BlockPos3i> climbs = new ArrayList<>();
        java.util.Map<Integer, BlockPos3i> doorOf = new java.util.HashMap<>();
        BlockPos3i innerAt = null;
        double innerBest = Double.MAX_VALUE;
        for (int l = 0; l < levels.count(); l++) {
            // the way out through the flat side or corner is the ground level's
            Drawing draw = new Drawing(g, levels.count() == 1 ? open : all.onLevel(open, l), at, room, wall,
                doorsByLevel.get(l), l == 0 && ways.inner(), door);
            draw.cut = cutOut;
            int y0 = levels.floor(l), y1 = levels.top(l);
            Set<Long> holes = new HashSet<>();
            if (l + 1 < levels.count()) {
                for (int c : all.upFrom(open, l)) {
                    double[] m = draw.middle(c);
                    int hx = (int) Math.floor(m[0]), hz = (int) Math.floor(m[1]);
                    holes.add(col(hx, hz));
                    for (int y = y0; y <= levels.slab(l); y++) climbs.add(BlockPos3i.of(hx, y, hz));
                }
            }
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Column c = draw.at(x + 0.5, z + 0.5);
                    if (c == Column.OUTSIDE) continue;
                    if (l + 1 < levels.count() && !holes.contains(col(x, z))) addIn(walls, BlockPos3i.of(x, levels.slab(l), z), region);
                    if (c == Column.WALL) {
                        for (int y = y0; y <= y1; y++) addIn(walls, BlockPos3i.of(x, y, z), region);
                        continue;
                    }
                    floor.add(BlockPos3i.of(x, y0, z));
                    double d = Math.hypot(x + 0.5 - at.ox(), z + 0.5 - at.oz());
                    double a = draw.angle(x + 0.5, z + 0.5);
                    if (d >= draw.inner(rings)) {
                        int n = g.count(rings - 1);
                        int j = Math.min(n - 1, (int) (a / (g.sweep / n)));
                        doorOf.putIfAbsent(l * g.size() + g.id(rings - 1, j), BlockPos3i.of(x, y0, z));
                    } else if (l == 0 && draw.innerDoor(d, a) && d < innerBest) {
                        innerBest = d;
                        innerAt = BlockPos3i.of(x, y0, z);
                    }
                }
            }
        }
        MazeAlgorithm.MazeResult blocks = new MazeAlgorithm.MazeResult(walls, floor, new ArrayList<>(), null);
        blocks.withActualSize(room, room, String.valueOf(room), false);
        List<BlockPos3i> doors = new ArrayList<>();
        for (int e : entrances) doors.add(doorOf.get(e));
        // ways in on the upper levels come after the ground's
        for (int l = 1; l < levels.count(); l++) for (int e : doorsByLevel.get(l).keySet()) doors.add(doorOf.get(l * g.size() + e));
        Result result = new Result(blocks, g, open, used, at, doorAt, doors, ways.inner(), innerAt,
            levels.count() == 1 ? plan : all, climbs, levels);
        result.door = door;
        result.cut = keep != null;
        result.cutRimOnly = cutOut != null && cutOut.rimOnly;
        result.kept = keep == null ? g.size() : ((Kept) plan).count;
        // the goal: the room farthest from the first way in, along the passages (from the centre - or the first cell
        // left - with none)
        result.startCell = !entrances.isEmpty() ? entrances.get(0) : keep == null ? 0 : plan.start(new Random(0));
        int far = MazePaths.farthest(levels.count() == 1 ? plan : all, open, result.startCell);
        Drawing plain = new Drawing(g, open, at, room, wall, java.util.Collections.<Integer, Double>emptyMap(), false, door);
        double[] mid = plain.middle(far % g.size());
        result.goal = BlockPos3i.of((int) Math.floor(mid[0]), levels.floor(far / g.size()), (int) Math.floor(mid[1]));
        return result;
    }

    /**
     * The outer-ring cells {@code ways} opens, each once, in the order asked, with the arc angle to open at: a random
     * cell or a count spread evenly (a round maze from north round clockwise, a half or quarter across its arc) open in
     * the room's middle (NaN); a bearing or a block opens where its line from the centre crosses the outer wall.
     *
     * @throws MazeEntrances.Outside for a place off a half or quarter's arc
     */
    static java.util.LinkedHashMap<Integer, Double> entranceCells(Grid g, Layout at, MazeEntrances ways, Random random) {
        return entranceCells(g, at, ways, random, null);
    }

    /** {@link #entranceCells} where only the {@code keep} cells are in the maze: a way in moves to the nearest rim cell kept. */
    static java.util.LinkedHashMap<Integer, Double> entranceCells(Grid g, Layout at, MazeEntrances ways, Random random,
                                                                 boolean[] keep) {
        int last = g.rings() - 1, n = g.count(last);
        double span = g.sweep / n;
        java.util.LinkedHashMap<Integer, Double> cells = new java.util.LinkedHashMap<>();
        if (ways.isRandom()) {
            cells.put(g.id(last, kept(g, last, random.nextInt(n), keep)), Double.NaN);
        } else if (ways.count() >= 0) {
            for (int k = 0; k < ways.count(); k++) {
                double a = g.wrap ? arcAngle(at, k * 360.0 / ways.count()) : (k + 0.5) * g.sweep / ways.count();
                cells.putIfAbsent(g.id(last, kept(g, last, Math.min(n - 1, (int) (a / span)), keep)), Double.NaN);
            }
        } else {
            for (MazeEntrances.Place place : ways.places()) {
                double a = place.isBlock() ? blockAngle(at, place.x(), place.z()) : arcAngle(at, place.bearing());
                if (!g.wrap && a > g.sweep + 1e-9) throw new MazeEntrances.Outside(place);
                int j = Math.min(n - 1, (int) (a / span)), k = kept(g, last, j, keep);
                // moved to another cell: open in that one's middle
                cells.putIfAbsent(g.id(last, k), k == j ? Math.min(a, g.sweep) : Double.NaN);
            }
        }
        return cells;
    }

    /** Rim cell {@code j}, or the nearest one {@code keep} has (round the ring for a full one). */
    private static int kept(Grid g, int ring, int j, boolean[] keep) {
        if (keep == null || keep[g.id(ring, j)]) return j;
        int n = g.count(ring);
        for (int step = 1; step < n; step++) {
            for (int k : new int[]{j + step, j - step}) {
                int m = g.wrap ? Math.floorMod(k, n) : k;
                if (m >= 0 && m < n && keep[g.id(ring, m)]) return m;
            }
        }
        throw new CutAway();
    }

    /** Adds {@code p} unless {@code region} leaves it out. */
    private static void addIn(List<BlockPos3i> out, BlockPos3i p, java.util.function.Predicate<BlockPos3i> region) {
        if (region == null || region.test(p)) out.add(p);
    }

    /**
     * The cells {@code region} leaves whole and the columns drawn round the gap, worked out once over the box: which
     * cell owns each column, the cells kept, and the left-out cells' columns within a cell's width of a kept cell,
     * drawn as wall: that closes the maze and fills the left-out rooms beside it, which would otherwise stand as
     * hollow rooms no one can reach (12 of 155 open spots in a round maze round a 3 x 3 pillar).
     */
    static final class Cut {
        final int minX, minZ, w, d;
        final int[] owner;
        final boolean[] keep, edge;
        /** Only cells of the outer ring were cut. */
        final boolean rimOnly;

        private Cut(int minX, int minZ, int w, int d, int[] owner, boolean[] keep, boolean[] edge, boolean rimOnly) {
            this.minX = minX;
            this.minZ = minZ;
            this.w = w;
            this.d = d;
            this.owner = owner;
            this.keep = keep;
            this.edge = edge;
            this.rimOnly = rimOnly;
        }

        /** The column's index in the box, -1 outside it. */
        int index(int x, int z) {
            int ix = x - minX, iz = z - minZ;
            return ix < 0 || iz < 0 || ix >= w || iz >= d ? -1 : ix * d + iz;
        }

        /**
         * A cell is cut when any column it owns, or one beside them in the maze, is left out on a walking layer or a
         * slab; of the rest, the largest joined part is kept. Null when nothing is cut.
         *
         * @throws CutAway when fewer than two cells are left
         */
        static Cut of(Drawing probe, MazeLevels levels, java.util.function.Predicate<BlockPos3i> region,
                      int minX, int minZ, int maxX, int maxZ) {
            Grid g = probe.g;
            int w = maxX - minX + 1, d = maxZ - minZ + 1;
            int[] owner = new int[w * d];
            boolean[] ok = new boolean[w * d];
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < d; z++) {
                    int c = probe.cellAt(minX + x + 0.5, minZ + z + 0.5);
                    owner[x * d + z] = c;
                    ok[x * d + z] = c < 0 || columnAllowed(minX + x, minZ + z, levels, region);
                }
            }
            boolean[] cut = new boolean[g.size()];
            boolean any = false;
            int[][] steps = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < d; z++) {
                    int c = owner[x * d + z];
                    if (c < 0 || cut[c]) continue;
                    for (int[] s : steps) {
                        int nx = x + s[0], nz = z + s[1];
                        if (nx < 0 || nz < 0 || nx >= w || nz >= d) continue;
                        if (!ok[nx * d + nz]) { cut[c] = true; any = true; break; }
                    }
                }
            }
            if (!any) return null;
            boolean rimOnly = true;
            int rim = g.rings() - 1;
            for (int c = 0; c < cut.length && rimOnly; c++) if (cut[c] && g.ring(c) != rim) rimOnly = false;
            // the largest joined part of what is left
            int[] part = new int[g.size()];
            Arrays.fill(part, -1);
            int parts = 0, best = -1, bestSize = 0;
            ArrayDeque<Integer> todo = new ArrayDeque<>();
            for (int s = 0; s < g.size(); s++) {
                if (cut[s] || part[s] >= 0) continue;
                int size = 0;
                part[s] = parts;
                todo.add(s);
                while (!todo.isEmpty()) {
                    int c = todo.poll();
                    size++;
                    for (int m : g.neighbours(c)) if (!cut[m] && part[m] < 0) { part[m] = parts; todo.add(m); }
                }
                if (size > bestSize) { bestSize = size; best = parts; }
                parts++;
            }
            if (bestSize < 2) throw new CutAway();
            boolean[] keep = new boolean[g.size()];
            for (int c = 0; c < keep.length; c++) keep[c] = part[c] == best;
            // left-out columns within a cell's width (any way, corners too) of a kept cell's column
            int wall = probe.cell;
            boolean[] edge = new boolean[w * d];
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < d; z++) {
                    int c = owner[x * d + z];
                    if (c < 0 || keep[c]) continue;
                    search:
                    for (int dx = -wall; dx <= wall; dx++) {
                        int nx = x + dx;
                        if (nx < 0 || nx >= w) continue;
                        for (int dz = -wall; dz <= wall; dz++) {
                            int nz = z + dz;
                            if (nz < 0 || nz >= d) continue;
                            int m = owner[nx * d + nz];
                            if (m >= 0 && keep[m]) { edge[x * d + z] = true; break search; }
                        }
                    }
                }
            }
            return new Cut(minX, minZ, w, d, owner, keep, edge, rimOnly);
        }
    }

    /** Whether people can rely on column {@code (x, z)}: its walking layers and slabs are all in {@code region}. */
    static boolean columnAllowed(int x, int z, MazeLevels levels, java.util.function.Predicate<BlockPos3i> region) {
        for (int l = 0; l < levels.count(); l++) {
            for (int y = levels.floor(l); y <= Math.min(levels.top(l), levels.floor(l) + 1); y++) {
                if (!region.test(BlockPos3i.of(x, y, z))) return false;
            }
            if (l + 1 < levels.count() && !region.test(BlockPos3i.of(x, levels.slab(l), z))) return false;
        }
        return true;
    }

    /** The arc angle of the line from the maze's centre to a world point, in [0, 2π). */
    static double blockAngle(Layout at, double x, double z) {
        double a = Math.atan2(z - at.oz(), x - at.ox()) - at.start();
        a %= 2 * Math.PI;
        if (a < 0) a += 2 * Math.PI;
        return 2 * Math.PI - a < 1e-9 ? 0 : a;
    }

    /** A compass bearing as an angle along the maze's arc (from where its sweep starts), in [0, 2π). */
    static double arcAngle(Layout at, double bearing) {
        double[] dir = MazeEntrances.direction(bearing);
        double a = Math.atan2(dir[1], dir[0]) - at.start();
        a %= 2 * Math.PI;
        if (a < 0) a += 2 * Math.PI;
        // east comes out as -6e-17 (cos 90 is not quite 0): a hair under a full turn is the start of the arc
        return 2 * Math.PI - a < 1e-9 ? 0 : a;
    }

    /** The open columns reachable from {@code (sx, sz)} by side steps, as {@code x,z} keys (for checks). */
    static Set<Long> reach(Drawing draw, int minX, int minZ, int maxX, int maxZ, int sx, int sz) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        if (draw.at(sx + 0.5, sz + 0.5) != Column.OPEN) return seen;
        seen.add(col(sx, sz));
        todo.add(new int[]{sx, sz});
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!todo.isEmpty()) {
            int[] p = todo.poll();
            for (int[] s : steps) {
                int x = p[0] + s[0], z = p[1] + s[1];
                if (x < minX || x > maxX || z < minZ || z > maxZ) continue;
                if (draw.at(x + 0.5, z + 0.5) != Column.OPEN) continue;
                if (seen.add(col(x, z))) todo.add(new int[]{x, z});
            }
        }
        return seen;
    }

    static long col(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }
}
