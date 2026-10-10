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
        return MazeCarvers.carve(g, algorithm, random);
    }

    // ------------------------------------------------------------------ the whole thing

    /** A finished maze: its columns' blocks, plus the graph it was drawn from (for checks and reports). */
    public static final class Result {
        private final MazeAlgorithm.MazeResult blocks;
        private final Grid grid;
        private final Set<Long> passages;
        private final String algorithm;
        private final PolarLayout layout;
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
               PolarLayout layout, java.util.LinkedHashMap<Integer, Double> doorAt, List<BlockPos3i> doors, boolean inner,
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
        public PolarLayout layout() { return layout; }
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
        PolarLayout at = PolarLayout.fit(shape, minX, minZ, maxX, maxZ, towardX, towardZ);
        int cell = room + wall;
        int rings = at.rings(cell, wall);
        if (rings < 2) return null;
        Grid g = grid(rings, shape, core(shape, cell, wall), cell, wall);
        PolarCut cutOut = null;
        if (region != null) {
            PolarDrawing probe = new PolarDrawing(g, Collections.<Long>emptySet(), at, room, wall, Collections.<Integer, Double>emptyMap(), false, 1);
            cutOut = PolarCut.of(probe, levels, region, minX, minZ, maxX, maxZ);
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
            PolarDrawing draw = new PolarDrawing(g, levels.count() == 1 ? open : all.onLevel(open, l), at, room, wall,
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
                    PolarColumn c = draw.at(x + 0.5, z + 0.5);
                    if (c == PolarColumn.OUTSIDE) continue;
                    if (l + 1 < levels.count() && !holes.contains(col(x, z))) addIn(walls, BlockPos3i.of(x, levels.slab(l), z), region);
                    if (c == PolarColumn.WALL) {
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
        PolarDrawing plain = new PolarDrawing(g, open, at, room, wall, java.util.Collections.<Integer, Double>emptyMap(), false, door);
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
    static java.util.LinkedHashMap<Integer, Double> entranceCells(Grid g, PolarLayout at, MazeEntrances ways, Random random) {
        return entranceCells(g, at, ways, random, null);
    }

    /** {@link #entranceCells} where only the {@code keep} cells are in the maze: a way in moves to the nearest rim cell kept. */
    static java.util.LinkedHashMap<Integer, Double> entranceCells(Grid g, PolarLayout at, MazeEntrances ways, Random random,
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

    /** The arc angle of the line from the maze's centre to a world point, in [0, 2π). */
    static double blockAngle(PolarLayout at, double x, double z) {
        double a = Math.atan2(z - at.oz(), x - at.ox()) - at.start();
        a %= 2 * Math.PI;
        if (a < 0) a += 2 * Math.PI;
        return 2 * Math.PI - a < 1e-9 ? 0 : a;
    }

    /** A compass bearing as an angle along the maze's arc (from where its sweep starts), in [0, 2π). */
    static double arcAngle(PolarLayout at, double bearing) {
        double[] dir = MazeEntrances.direction(bearing);
        double a = Math.atan2(dir[1], dir[0]) - at.start();
        a %= 2 * Math.PI;
        if (a < 0) a += 2 * Math.PI;
        // east comes out as -6e-17 (cos 90 is not quite 0): a hair under a full turn is the start of the arc
        return 2 * Math.PI - a < 1e-9 ? 0 : a;
    }

    /** The open columns reachable from {@code (sx, sz)} by side steps, as {@code x,z} keys (for checks). */
    static Set<Long> reach(PolarDrawing draw, int minX, int minZ, int maxX, int maxZ, int sx, int sz) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        if (draw.at(sx + 0.5, sz + 0.5) != PolarColumn.OPEN) return seen;
        seen.add(col(sx, sz));
        todo.add(new int[]{sx, sz});
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!todo.isEmpty()) {
            int[] p = todo.poll();
            for (int[] s : steps) {
                int x = p[0] + s[0], z = p[1] + s[1];
                if (x < minX || x > maxX || z < minZ || z > maxZ) continue;
                if (draw.at(x + 0.5, z + 0.5) != PolarColumn.OPEN) continue;
                if (seen.add(col(x, z))) todo.add(new int[]{x, z});
            }
        }
        return seen;
    }

    static long col(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }
}
