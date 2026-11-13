package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.Arrays;
import java.util.Locale;

/**
 * A box-style maze cut to the selection's own shape (cylinder, ellipsoid, polygon, ...): the usual grid of cells
 * ({@code room} wide rooms with {@code wall} thick walls between), centred on the selection's box, keeping only the cells
 * whose whole block - room and the walls round it - lies inside the selection where people walk (the bottom two layers
 * of every level), and of those the largest group joined side to side. A spanning tree of the kept cells is carved
 * (dfs, prim, kruskal or grow), so the edge of the shape is wall everywhere except where {@code -e} opens it.
 */
public final class RegionMaze {

    private RegionMaze() {}

    /** The kept cells: grid position for each id, which cells share a wall, and where the grid sits in the box. */
    public static final class Cells implements MazeGraph {
        final int gw, gh;
        final int[] idAt;        // gx * gh + gz -> id, or -1
        final int[] gx, gz;
        final int ox, oz;        // box-local offset of the grid (it is centred)
        final int room, wall, door;

        Cells(int gw, int gh, int[] idAt, int[] gx, int[] gz, int ox, int oz, int room, int wall, int door) {
            this.gw = gw;
            this.gh = gh;
            this.idAt = idAt;
            this.gx = gx;
            this.gz = gz;
            this.ox = ox;
            this.oz = oz;
            this.room = room;
            this.wall = wall;
            this.door = door;
        }

        public int size() { return gx.length; }

        int at(int x, int z) {
            return x < 0 || z < 0 || x >= gw || z >= gh ? -1 : idAt[x * gh + z];
        }

        public List<Integer> neighbours(int id) {
            List<Integer> out = new ArrayList<>(4);
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] s : steps) {
                int n = at(gx[id] + s[0], gz[id] + s[1]);
                if (n >= 0) out.add(n);
            }
            return out;
        }

        /** Whether every cell of the grid was kept (a plain box): the row algorithms can carve it. */
        public boolean fullGrid() {
            return size() == gw * gh;
        }

        /**
         * Recursive division and Eller's algorithm on a full grid, as the box generator carves them (they work on rows,
         * not on any graph): the passages, or null when the algorithm is another one or the grid is not full.
         */
        Set<Long> carveGrid(String algorithm, Random random) {
            String a = gridAlgorithm(algorithm);
            if (a == null || !fullGrid()) return null;
            MazeStrategy.MazeGrid grid = MazeStrategyFactory.get(a).generate(gw, gh, random);
            Set<Long> open = new HashSet<>();
            for (int x = 0; x < gw; x++) {
                for (int z = 0; z < gh; z++) {
                    int id = at(x, z);
                    if (x + 1 < gw && !grid.hasRightWall(x, z)) open.add(PolarMaze.key(id, at(x + 1, z)));
                    if (z + 1 < gh && !grid.hasBottomWall(x, z)) open.add(PolarMaze.key(id, at(x, z + 1)));
                }
            }
            return open;
        }

        /** Box-local x and z of cell {@code id}'s room corner. */
        int roomX(int id) { return ox + gx[id] * (room + wall) + wall; }
        int roomZ(int id) { return oz + gz[id] * (room + wall) + wall; }
    }

    /** A finished maze: its blocks, the cells and passages it was drawn from, and its ways in. */
    public static final class Result {
        private final MazeAlgorithm.MazeResult blocks;
        private final Cells cells;
        private final Set<Long> passages;
        private final String algorithm;
        private final int dropped;
        private final List<BlockPos3i> doors;
        private final List<BlockPos3i> roomMiddles;
        private final MazeGraph graph;
        private final List<BlockPos3i> climbs;
        private final MazeLevels levels;
        List<BlockPos3i> ladders = new ArrayList<>();
        BlockPos3i goal;
        int firstDoorCell;

        Result(MazeAlgorithm.MazeResult blocks, Cells cells, Set<Long> passages, String algorithm, int dropped,
               List<BlockPos3i> doors, List<BlockPos3i> roomMiddles, MazeGraph graph, List<BlockPos3i> climbs,
               MazeLevels levels) {
            this.blocks = blocks;
            this.cells = cells;
            this.passages = passages;
            this.algorithm = algorithm;
            this.dropped = dropped;
            this.doors = doors;
            this.roomMiddles = roomMiddles;
            this.graph = graph;
            this.climbs = climbs;
            this.levels = levels;
        }

        public MazeAlgorithm.MazeResult blocks() { return blocks; }
        public Cells cells() { return cells; }
        public Set<Long> passages() { return passages; }
        /** The algorithm used (a grid-only one asked for falls back to dfs). */
        public String algorithm() { return algorithm; }
        /** Cells that fitted the shape but were cut off from the main group (left out). */
        public int dropped() { return dropped; }
        /** One floor column in each way in, at its outer end. */
        public List<BlockPos3i> doors() { return doors; }
        /** A floor column in the middle of each kept cell's room, by id (on the ground level). */
        public List<BlockPos3i> roomMiddles() { return roomMiddles; }
        /** The graph carved: the cells, or for several levels every level's cells. */
        public MazeGraph graph() { return graph; }
        /** Scaffolding: each passage up is a column from the lower floor up through the hole in the slab. */
        public List<BlockPos3i> climbs() { return climbs; }
        /** The levels' heights. */
        public MazeLevels levels() { return levels; }
        /** The doorway width used. */
        public int door() { return cells.door; }
        /** Ladders (facing east, against the wall west of them): ways up when ladders were asked for. */
        public List<BlockPos3i> ladders() { return ladders; }
        /** The middle of the room farthest from the first way in, on its level's floor layer. */
        public BlockPos3i goal() { return goal; }
        /** The graph cell the first way in opens from (0 when there is none). */
        public int firstDoorCell() { return firstDoorCell; }
    }

    /** "div" or "eller" for the row algorithms (by any of their names), else null. */
    static String gridAlgorithm(String algorithm) {
        String a = algorithm == null ? "" : algorithm.trim().toLowerCase(Locale.ROOT);
        if (a.equals("div") || a.equals("division")) return "div";
        if (a.equals("eller")) return "eller";
        return null;
    }

    /** Whether the selection fills its whole box where people walk (then it is a plain box maze). */
    public static boolean fillsBox(Predicate<BlockPos3i> region, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (region == null) return true;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!walkable(region, x, z, minY, maxY)) return false;
            }
        }
        return true;
    }

    /** Whether column (x, z) is in the selection on the floor layer and the one above it (as far as the box goes). */
    static boolean walkable(Predicate<BlockPos3i> region, int x, int z, int minY, int maxY) {
        int top = Math.min(maxY, minY + 1);
        for (int y = minY; y <= top; y++) if (!region.test(BlockPos3i.of(x, y, z))) return false;
        return true;
    }

    /**
     * The maze for the selection {@code region} within its box, walls the box height; null when fewer than two cells
     * fit.
     *
     * @throws IllegalArgumentException ("in") for {@code in}, which only a half or quarter round maze has
     */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Predicate<BlockPos3i> region, int room, int wall, String algorithm,
                                  MazeEntrances ways, Random random) {
        return generate(minX, minY, minZ, maxX, maxY, maxZ, region, room, wall, algorithm, ways,
            MazeLevels.of(1, minY, maxY), MazeStyle.DEFAULT, random);
    }

    /** {@link #generate} in {@code levels} levels (see {@link MazeLevels}) with the default style. */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Predicate<BlockPos3i> region, int room, int wall, String algorithm,
                                  MazeEntrances ways, MazeLevels levels, Random random) {
        return generate(minX, minY, minZ, maxX, maxY, maxZ, region, room, wall, algorithm, ways, levels,
            MazeStyle.DEFAULT, random);
    }

    /** {@link #generate} in {@code levels} levels, doorways and ways up as {@code style} says; ways in on the ground. */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Predicate<BlockPos3i> region, int room, int wall, String algorithm,
                                  MazeEntrances ways, MazeLevels levels, MazeStyle style, Random random) {
        if (ways.inner()) throw new IllegalArgumentException("in");
        if (region == null) region = p -> true;
        int w = maxX - minX + 1, d = maxZ - minZ + 1, cell = room + wall;
        int gw = (w - wall) / cell, gh = (d - wall) / cell;
        if (gw < 1 || gh < 1) return null;
        // the grid centred in the box: what does not divide into cells is split between the two sides
        int ox = (w - (gw * cell + wall)) / 2, oz = (d - (gh * cell + wall)) / 2;

        boolean[] in = new boolean[w * d];
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                // where people walk on every level, and the slabs between (a gap in a slab is a way down nobody made)
                boolean ok = true;
                for (int l = 0; ok && l < levels.count(); l++) {
                    ok = walkable(region, minX + x, minZ + z, levels.floor(l), levels.top(l));
                    if (ok && l + 1 < levels.count()) ok = region.test(BlockPos3i.of(minX + x, levels.slab(l), minZ + z));
                }
                in[x * d + z] = ok;
            }
        }

        // cells whose whole block (room and the walls round it) is in the shape
        boolean[] fits = new boolean[gw * gh];
        for (int cx = 0; cx < gw; cx++) {
            for (int cz = 0; cz < gh; cz++) {
                boolean ok = true;
                for (int x = ox + cx * cell; ok && x < ox + cx * cell + cell + wall; x++) {
                    for (int z = oz + cz * cell; z < oz + cz * cell + cell + wall; z++) {
                        if (!in[x * d + z]) { ok = false; break; }
                    }
                }
                fits[cx * gh + cz] = ok;
            }
        }
        // the largest group of them joined side to side
        int[] group = new int[gw * gh];
        Arrays.fill(group, -1);
        int best = -1, bestSize = 0, total = 0, groups = 0;
        for (int i = 0; i < gw * gh; i++) {
            if (!fits[i] || group[i] >= 0) continue;
            int size = 0;
            ArrayDeque<Integer> todo = new ArrayDeque<>(Collections.singletonList(i));
            group[i] = groups;
            while (!todo.isEmpty()) {
                int c = todo.poll();
                size++;
                int cx = c / gh, cz = c % gh;
                int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] s : steps) {
                    int nx = cx + s[0], nz = cz + s[1];
                    if (nx < 0 || nz < 0 || nx >= gw || nz >= gh) continue;
                    int n = nx * gh + nz;
                    if (fits[n] && group[n] < 0) { group[n] = groups; todo.add(n); }
                }
            }
            total += size;
            if (size > bestSize) { bestSize = size; best = groups; }
            groups++;
        }
        if (bestSize < 2) return null;
        int[] idAt = new int[gw * gh];
        Arrays.fill(idAt, -1);
        int[] gxs = new int[bestSize], gzs = new int[bestSize];
        int n = 0;
        for (int i = 0; i < gw * gh; i++) {
            if (group[i] == best) {
                idAt[i] = n;
                gxs[n] = i / gh;
                gzs[n] = i % gh;
                n++;
            }
        }
        Cells cells = new Cells(gw, gh, idAt, gxs, gzs, ox, oz, room, wall, style.doorFor(room));
        // the row algorithms on a full grid, the graph ones otherwise (div and eller fall back to dfs on a cut shape)
        String used = cells.fullGrid() && gridAlgorithm(algorithm) != null ? gridAlgorithm(algorithm) : PolarMaze.algorithmFor(algorithm);
        MazeLevels.Graph all = new MazeLevels.Graph(cells, levels.count());
        Set<Long> open = levels.count() == 1 ? PolarMaze.carve(cells, used, random) : all.carve(used, style.upShare(), random);
        // loops: dead ends opened into a neighbour on their own level (the ways up stay as asked)
        open = MazePaths.braid(levels.count() == 1 ? cells : all, open, style.braid(), random,
            (a, b) -> levels.count() == 1 || !all.vertical(a, b));

        List<BlockPos3i> middles = new ArrayList<>(bestSize);
        for (int id = 0; id < bestSize; id++) {
            middles.add(BlockPos3i.of(minX + cells.roomX(id) + room / 2, minY, minZ + cells.roomZ(id) + room / 2));
        }
        List<BlockPos3i> walls = new ArrayList<>();
        List<BlockPos3i> floor = new ArrayList<>();
        List<BlockPos3i> climbs = new ArrayList<>();
        List<BlockPos3i> doors = new ArrayList<>();
        List<BlockPos3i> ladders = new ArrayList<>();
        List<Integer> doorCells = new ArrayList<>();
        for (int l = 0; l < levels.count(); l++) {
            Set<Long> here = levels.count() == 1 ? open : all.onLevel(open, l);
            byte[] col = draw(cells, here, w, d);
            MazeEntrances wl = ways.onLevel(l, levels.count());
            if (wl == null) throw new IllegalArgumentException("level");
            List<Integer> cellsHere = new ArrayList<>();
            doors.addAll(openWays(cells, col, d, minX, levels.floor(l), minZ, wl, random, cellsHere));
            for (int c : cellsHere) doorCells.add(l * bestSize + c);
            int y0 = levels.floor(l), y1 = levels.top(l);
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < d; z++) {
                    if (col[x * d + z] == 1) {
                        for (int y = y0; y <= y1; y++) walls.add(BlockPos3i.of(minX + x, y, minZ + z));
                    } else if (col[x * d + z] == 2) {
                        floor.add(BlockPos3i.of(minX + x, y0, minZ + z));
                    }
                }
            }
            if (l + 1 < levels.count()) {
                // the slab over this level, with a hole and a scaffolding column at each passage up
                Set<Long> holes = new HashSet<>();
                for (int c : all.upFrom(open, l)) {
                    int[] ladder = style.climb() == MazeStyle.Climb.LADDER ? ladderSpot(cells, c, col, d) : null;
                    int hx = ladder != null ? ladder[0] : cells.roomX(c) + room / 2;
                    int hz = ladder != null ? ladder[1] : cells.roomZ(c) + room / 2;
                    holes.add(PolarMaze.col(hx, hz));
                    for (int y = y0; y <= levels.slab(l); y++) (ladder != null ? ladders : climbs).add(BlockPos3i.of(minX + hx, y, minZ + hz));
                }
                for (int x = 0; x < w; x++) {
                    for (int z = 0; z < d; z++) {
                        if (col[x * d + z] != 0 && !holes.contains(PolarMaze.col(x, z))) {
                            walls.add(BlockPos3i.of(minX + x, levels.slab(l), minZ + z));
                        }
                    }
                }
            }
        }
        MazeAlgorithm.MazeResult blocks = new MazeAlgorithm.MazeResult(walls, floor, new ArrayList<BlockPos3i>(), null);
        blocks.withActualSize(room, room, String.valueOf(room), false);
        Result result = new Result(blocks, cells, open, used, total - bestSize, doors, middles,
            levels.count() == 1 ? cells : all, climbs, levels);
        result.ladders = ladders;
        // the goal: the room farthest from the first way in, along the passages (from the first room with none)
        MazeGraph graph = levels.count() == 1 ? cells : all;
        result.firstDoorCell = doorCells.isEmpty() ? 0 : doorCells.get(0);
        int far = MazePaths.farthest(graph, open, result.firstDoorCell);
        int fl = far / bestSize, fc = far % bestSize;
        result.goal = BlockPos3i.of(minX + cells.roomX(fc) + room / 2, levels.floor(fl), minZ + cells.roomZ(fc) + room / 2);
        return result;
    }

    /**
     * Where a ladder up from cell {@code c} goes: the room's west column, on a row whose west wall is solid (not a
     * doorway) on this level - the ladder faces east against it. Null when every row of that wall is a doorway.
     */
    static int[] ladderSpot(Cells cells, int c, byte[] col, int d) {
        int x = cells.roomX(c), z0 = cells.roomZ(c);
        for (int z = z0; z < z0 + cells.room; z++) {
            boolean solid = true;
            for (int k = 1; k <= cells.wall && solid; k++) solid = col[(x - k) * d + z] == 1;
            if (solid) return new int[]{x, z};
        }
        return null;
    }

    /** One level's columns from its passages: 0 outside, 1 wall, 2 open. */
    static byte[] draw(Cells cells, Set<Long> open, int w, int d) {
        int room = cells.room, wall = cells.wall, width = cells.door;
        byte[] col = new byte[w * d];
        for (int id = 0; id < cells.size(); id++) {
            int bx = cells.roomX(id) - wall, bz = cells.roomZ(id) - wall;
            for (int x = bx; x < bx + room + 2 * wall; x++) for (int z = bz; z < bz + room + 2 * wall; z++) {
                if (col[x * d + z] == 0) col[x * d + z] = 1;
            }
        }
        for (int id = 0; id < cells.size(); id++) {
            int rx = cells.roomX(id), rz = cells.roomZ(id);
            for (int x = rx; x < rx + room; x++) for (int z = rz; z < rz + room; z++) col[x * d + z] = 2;
            int east = cells.at(cells.gx[id] + 1, cells.gz[id]);
            if (east >= 0 && open.contains(PolarMaze.key(id, east))) {
                int z0 = rz + (room - width) / 2;
                for (int x = rx + room; x < rx + room + wall; x++) for (int z = z0; z < z0 + width; z++) col[x * d + z] = 2;
            }
            int south = cells.at(cells.gx[id], cells.gz[id] + 1);
            if (south >= 0 && open.contains(PolarMaze.key(id, south))) {
                int x0 = rx + (room - width) / 2;
                for (int z = rz + room; z < rz + room + wall; z++) for (int x = x0; x < x0 + width; x++) col[x * d + z] = 2;
            }
        }
        return col;
    }

    /**
     * Opens the ways in on the shape's edge: every side of a kept cell with no kept cell beyond it is a place a door can
     * go. A bearing takes the side farthest out that way from the maze's middle (and facing that way), a block the side
     * nearest it, with the door slid along to face the block; a count spreads bearings evenly, no {@code -e} one random
     * side. Each door is the doorway width, cut through the side's wall.
     */
    static List<BlockPos3i> openWays(Cells cells, byte[] col, int d, int minX, int minY, int minZ,
                                     MazeEntrances ways, Random random, List<Integer> doorCells) {
        int room = cells.room;
        // the edge sides: cell id, direction 0..3 (+x, -x, +z, -z)
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        List<int[]> sides = new ArrayList<>();
        double mx = 0, mz = 0;
        for (int id = 0; id < cells.size(); id++) {
            mx += cells.roomX(id) + room / 2.0;
            mz += cells.roomZ(id) + room / 2.0;
            for (int k = 0; k < 4; k++) {
                if (cells.at(cells.gx[id] + dirs[k][0], cells.gz[id] + dirs[k][1]) < 0) sides.add(new int[]{id, k});
            }
        }
        mx /= cells.size();
        mz /= cells.size();
        if (sides.isEmpty()) return new ArrayList<>();

        List<double[]> targets = new ArrayList<>();   // {bearing or NaN, x, z} in box-local coordinates
        if (ways.isRandom()) {
            int[] s = sides.get(random.nextInt(sides.size()));
            targets.add(new double[]{Double.NaN, Double.NaN, Double.NaN, s[0], s[1]});
        } else if (ways.count() > 0) {
            for (int k = 0; k < ways.count(); k++) targets.add(new double[]{k * 360.0 / ways.count(), Double.NaN, Double.NaN});
        }
        for (MazeEntrances.Place p : ways.places()) {
            targets.add(p.isBlock() ? new double[]{Double.NaN, p.x() - minX, p.z() - minZ} : new double[]{p.bearing(), Double.NaN, Double.NaN});
        }

        List<BlockPos3i> doors = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (double[] t : targets) {
            int[] side;
            double along = Double.NaN;   // where along the side the door is centred (box-local), NaN: the middle
            if (t.length == 5) {
                side = new int[]{(int) t[3], (int) t[4]};
            } else if (!Double.isNaN(t[0])) {
                double[] dir = MazeEntrances.direction(t[0]);
                side = null;
                double bestScore = -Double.MAX_VALUE;
                for (int[] s : sides) {
                    int[] o = dirs[s[1]];
                    if (o[0] * dir[0] + o[1] * dir[1] <= 1e-9) continue;   // faces away
                    double[] mid = sideMiddle(cells, s);
                    double score = (mid[0] - mx) * dir[0] + (mid[1] - mz) * dir[1]
                        - 0.01 * Math.abs((mid[0] - mx) * dir[1] - (mid[1] - mz) * dir[0]);   // farthest out, nearest the line
                    if (score > bestScore) { bestScore = score; side = s; }
                }
                if (side == null) continue;
            } else {
                side = null;
                double bestDist = Double.MAX_VALUE;
                for (int[] s : sides) {
                    double[] mid = sideMiddle(cells, s);
                    double dist = Math.hypot(mid[0] - t[1], mid[1] - t[2]);
                    if (dist < bestDist) { bestDist = dist; side = s; }
                }
                along = dirs[side[1]][0] != 0 ? t[2] : t[1];
            }
            if (!used.add(side[0] + ":" + side[1])) continue;
            BlockPos3i door = cutDoor(cells, col, d, side, along, minX, minY, minZ);
            if (door != null) {
                doors.add(door);
                doorCells.add(side[0]);
            }
        }
        return doors;
    }

    /** The middle of a cell's side, box-local, on the outer face of its wall. */
    static double[] sideMiddle(Cells cells, int[] side) {
        int room = cells.room, wall = cells.wall;
        double rx = cells.roomX(side[0]), rz = cells.roomZ(side[0]);
        switch (side[1]) {
            case 0: return new double[]{rx + room + wall, rz + room / 2.0};
            case 1: return new double[]{rx - wall, rz + room / 2.0};
            case 2: return new double[]{rx + room / 2.0, rz + room + wall};
            default: return new double[]{rx + room / 2.0, rz - wall};
        }
    }

    /** Opens a door through a cell's side wall; returns its outermost floor column. */
    static BlockPos3i cutDoor(Cells cells, byte[] col, int d, int[] side, double along, int minX, int minY, int minZ) {
        int room = cells.room, wall = cells.wall, width = cells.door;
        int rx = cells.roomX(side[0]), rz = cells.roomZ(side[0]);
        boolean xSide = side[1] < 2;
        int lo = xSide ? rz : rx;
        int start = Double.isNaN(along) ? lo + (room - width) / 2 : (int) Math.floor(along - width / 2.0 + 0.5);
        start = Math.max(lo, Math.min(lo + room - width, start));
        BlockPos3i door = null;
        for (int k = 0; k < wall; k++) {
            for (int a = start; a < start + width; a++) {
                int x, z;
                switch (side[1]) {
                    case 0: x = rx + room + k; z = a; break;
                    case 1: x = rx - 1 - k; z = a; break;
                    case 2: x = a; z = rz + room + k; break;
                    default: x = a; z = rz - 1 - k; break;
                }
                col[x * d + z] = 2;
                if (k == wall - 1 && door == null) door = BlockPos3i.of(minX + x, minY, minZ + z);
            }
        }
        return door;
    }
}
