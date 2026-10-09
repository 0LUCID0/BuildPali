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

/**
 * A box-style maze cut to the selection's own shape (cylinder, ellipsoid, polygon, ...): the usual grid of cells
 * ({@code room} wide rooms with {@code wall} thick walls between) laid over the selection's box, keeping only the cells
 * whose whole block - room and the walls round it - lies inside the selection where people walk (the bottom two layers),
 * and of those the largest group joined side to side. A spanning tree of the kept cells is carved (dfs, prim, kruskal
 * or grow), so the edge of the shape is wall everywhere except where {@code -e} opens it.
 */
public final class RegionMaze {

    private RegionMaze() {}

    /** The kept cells: grid position for each id, and which cells share a wall. */
    public static final class Cells implements MazeGraph {
        final int gw, gh;
        final int[] idAt;        // gx * gh + gz -> id, or -1
        final int[] gx, gz;

        Cells(int gw, int gh, int[] idAt, int[] gx, int[] gz) {
            this.gw = gw;
            this.gh = gh;
            this.idAt = idAt;
            this.gx = gx;
            this.gz = gz;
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

        Result(MazeAlgorithm.MazeResult blocks, Cells cells, Set<Long> passages, String algorithm, int dropped,
               List<BlockPos3i> doors, List<BlockPos3i> roomMiddles, MazeGraph graph, List<BlockPos3i> climbs,
               MazeLevels levels) {
            this.graph = graph;
            this.climbs = climbs;
            this.levels = levels;
            this.blocks = blocks;
            this.cells = cells;
            this.passages = passages;
            this.algorithm = algorithm;
            this.dropped = dropped;
            this.doors = doors;
            this.roomMiddles = roomMiddles;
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
            MazeLevels.of(1, minY, maxY), random);
    }

    /**
     * {@link #generate} in {@code levels} levels (see {@link MazeLevels}); the ways in open on the ground level.
     */
    public static Result generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  Predicate<BlockPos3i> region, int room, int wall, String algorithm,
                                  MazeEntrances ways, MazeLevels levels, Random random) {
        if (ways.inner()) throw new IllegalArgumentException("in");
        if (region == null) region = p -> true;
        int w = maxX - minX + 1, d = maxZ - minZ + 1, cell = room + wall;
        int gw = (w - wall) / cell, gh = (d - wall) / cell;
        if (gw < 1 || gh < 1) return null;

        boolean[] in = new boolean[w * d];
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                boolean ok = true;
                for (int l = 0; ok && l < levels.count(); l++) ok = walkable(region, minX + x, minZ + z, levels.floor(l), levels.top(l));
                in[x * d + z] = ok;
            }
        }

        // cells whose whole block (room and the walls round it) is in the shape
        boolean[] fits = new boolean[gw * gh];
        for (int cx = 0; cx < gw; cx++) {
            for (int cz = 0; cz < gh; cz++) {
                boolean ok = true;
                for (int x = cx * cell; ok && x < cx * cell + cell + wall; x++) {
                    for (int z = cz * cell; z < cz * cell + cell + wall; z++) {
                        if (!in[x * d + z]) { ok = false; break; }
                    }
                }
                fits[cx * gh + cz] = ok;
            }
        }
        // the largest group of them joined side to side
        int[] group = new int[gw * gh];
        java.util.Arrays.fill(group, -1);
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
        java.util.Arrays.fill(idAt, -1);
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
        Cells cells = new Cells(gw, gh, idAt, gxs, gzs);
        String used = PolarMaze.algorithmFor(algorithm);
        MazeLevels.Graph all = new MazeLevels.Graph(cells, levels.count());
        Set<Long> open = PolarMaze.carve(levels.count() == 1 ? cells : all, used, random);

        List<BlockPos3i> middles = new ArrayList<>(bestSize);
        for (int id = 0; id < bestSize; id++) {
            middles.add(BlockPos3i.of(minX + gxs[id] * cell + wall + room / 2, minY, minZ + gzs[id] * cell + wall + room / 2));
        }
        List<BlockPos3i> walls = new ArrayList<>();
        List<BlockPos3i> floor = new ArrayList<>();
        List<BlockPos3i> climbs = new ArrayList<>();
        List<BlockPos3i> doors = new ArrayList<>();
        for (int l = 0; l < levels.count(); l++) {
            byte[] col = draw(cells, levels.count() == 1 ? open : all.onLevel(open, l), w, d, room, wall);
            if (l == 0) doors = openWays(cells, col, w, d, minX, levels.floor(0), minZ, room, wall, ways, random);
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
                    int hx = gxs[c] * cell + wall + room / 2, hz = gzs[c] * cell + wall + room / 2;
                    holes.add(PolarMaze.col(hx, hz));
                    for (int y = y0; y <= levels.slab(l); y++) climbs.add(BlockPos3i.of(minX + hx, y, minZ + hz));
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
        return new Result(blocks, cells, open, used, total - bestSize, doors, middles,
            levels.count() == 1 ? cells : all, climbs, levels);
    }

    /** One level's columns from its passages: 0 outside, 1 wall, 2 open. */
    static byte[] draw(Cells cells, Set<Long> open, int w, int d, int room, int wall) {
        int cell = room + wall, width = Math.min(2, room);
        byte[] col = new byte[w * d];
        for (int id = 0; id < cells.size(); id++) {
            int bx = cells.gx[id] * cell, bz = cells.gz[id] * cell;
            for (int x = bx; x < bx + cell + wall; x++) for (int z = bz; z < bz + cell + wall; z++) {
                if (col[x * d + z] == 0) col[x * d + z] = 1;
            }
        }
        for (int id = 0; id < cells.size(); id++) {
            int rx = cells.gx[id] * cell + wall, rz = cells.gz[id] * cell + wall;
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
     * side. Each door is as wide as the corridors (at most 2), cut through the side's wall.
     */
    static List<BlockPos3i> openWays(Cells cells, byte[] col, int w, int d, int minX, int minY, int minZ,
                                     int room, int wall, MazeEntrances ways, Random random) {
        int cell = room + wall;
        // the edge sides: cell id, direction 0..3 (+x, -x, +z, -z)
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        List<int[]> sides = new ArrayList<>();
        double mx = 0, mz = 0;
        for (int id = 0; id < cells.size(); id++) {
            mx += cells.gx[id] * cell + wall + room / 2.0;
            mz += cells.gz[id] * cell + wall + room / 2.0;
            for (int k = 0; k < 4; k++) {
                if (cells.at(cells.gx[id] + dirs[k][0], cells.gz[id] + dirs[k][1]) < 0) sides.add(new int[]{id, k});
            }
        }
        mx /= cells.size();
        mz /= cells.size();
        if (sides.isEmpty()) return new ArrayList<>();

        List<MazeEntrances.Place> asked = new ArrayList<>(ways.places());
        List<double[]> targets = new ArrayList<>();   // {bearing or NaN, x, z} in box-local coordinates
        if (ways.isRandom()) {
            int[] s = sides.get(random.nextInt(sides.size()));
            targets.add(new double[]{Double.NaN, Double.NaN, Double.NaN, s[0], s[1]});
        } else if (ways.count() > 0) {
            for (int k = 0; k < ways.count(); k++) targets.add(new double[]{k * 360.0 / ways.count(), Double.NaN, Double.NaN});
        }
        for (MazeEntrances.Place p : asked) {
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
                    double[] mid = sideMiddle(cells, s, room, wall);
                    double score = (mid[0] - mx) * dir[0] + (mid[1] - mz) * dir[1]
                        - 0.01 * Math.abs((mid[0] - mx) * dir[1] - (mid[1] - mz) * dir[0]);   // farthest out, nearest the line
                    if (score > bestScore) { bestScore = score; side = s; }
                }
                if (side == null) continue;
            } else {
                side = null;
                double bestDist = Double.MAX_VALUE;
                for (int[] s : sides) {
                    double[] mid = sideMiddle(cells, s, room, wall);
                    double dist = Math.hypot(mid[0] - t[1], mid[1] - t[2]);
                    if (dist < bestDist) { bestDist = dist; side = s; }
                }
                along = dirs[side[1]][0] != 0 ? t[2] : t[1];
            }
            if (!used.add(side[0] + ":" + side[1])) continue;
            BlockPos3i door = cutDoor(cells, col, d, side, along, room, wall, minX, minY, minZ);
            if (door != null) doors.add(door);
        }
        return doors;
    }

    /** The middle of a cell's side, box-local, on the outer face of its wall. */
    static double[] sideMiddle(Cells cells, int[] side, int room, int wall) {
        int cell = room + wall;
        double rx = cells.gx[side[0]] * cell + wall, rz = cells.gz[side[0]] * cell + wall;
        switch (side[1]) {
            case 0: return new double[]{rx + room + wall, rz + room / 2.0};
            case 1: return new double[]{rx - wall, rz + room / 2.0};
            case 2: return new double[]{rx + room / 2.0, rz + room + wall};
            default: return new double[]{rx + room / 2.0, rz - wall};
        }
    }

    /** Opens a door through a cell's side wall; returns its outermost floor column. */
    static BlockPos3i cutDoor(Cells cells, byte[] col, int d, int[] side, double along, int room, int wall,
                              int minX, int minY, int minZ) {
        int cell = room + wall, width = Math.min(2, room);
        int rx = cells.gx[side[0]] * cell + wall, rz = cells.gz[side[0]] * cell + wall;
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
