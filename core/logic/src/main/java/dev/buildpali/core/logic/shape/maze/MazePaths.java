package dev.buildpali.core.logic.shape.maze;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiPredicate;

import dev.buildpali.api.world.BlockPos3i;
import java.util.HashMap;
import java.util.Map;

/** Walking a carved maze's graph: loops added to dead ends, and how far every room is from one. */
public final class MazePaths {

    private MazePaths() {}

    /** How many passages each cell has. */
    static int[] degrees(MazeGraph g, Set<Long> open) {
        int[] deg = new int[g.size()];
        for (long e : open) {
            deg[(int) (e >>> 32)]++;
            deg[(int) e]++;
        }
        return deg;
    }

    /** Cells with one passage. */
    public static int deadEnds(MazeGraph g, Set<Long> open) {
        int n = 0;
        for (int d : degrees(g, open)) if (d == 1) n++;
        return n;
    }

    /**
     * Opens {@code share} of the dead ends (rounded) into a neighbour they are not joined to - another dead end when
     * one is beside it, which removes two at once - making loops: more than one way between rooms, so a wrong turn can
     * come back round. Only passages {@code allowed} says yes to (a maze in levels keeps its ways up as they were).
     */
    public static Set<Long> braid(MazeGraph g, Set<Long> open, double share, Random random, BiPredicate<Integer, Integer> allowed) {
        if (share <= 0) return open;
        Set<Long> out = new HashSet<>(open);
        int[] deg = degrees(g, out);
        List<Integer> dead = new ArrayList<>();
        for (int c = 0; c < deg.length; c++) if (deg[c] == 1) dead.add(c);
        int target = (int) Math.round(share * dead.size());
        Collections.shuffle(dead, random);
        int opened = 0;
        for (int c : dead) {
            if (opened >= target) break;
            if (deg[c] != 1) continue;   // opened by an earlier one
            List<Integer> any = new ArrayList<>(), deadToo = new ArrayList<>();
            for (int n : g.neighbours(c)) {
                if (out.contains(PolarMaze.key(c, n)) || !allowed.test(c, n)) continue;
                any.add(n);
                if (deg[n] == 1) deadToo.add(n);
            }
            List<Integer> pick = deadToo.isEmpty() ? any : deadToo;
            if (pick.isEmpty()) continue;
            int n = pick.get(random.nextInt(pick.size()));
            out.add(PolarMaze.key(c, n));
            deg[c]++;
            deg[n]++;
            opened++;
        }
        return out;
    }

    /** Passages from {@code from} to every cell (-1: not joined). */
    public static int[] distances(MazeGraph g, Set<Long> open, int from) {
        List<List<Integer>> adj = new ArrayList<>(g.size());
        for (int i = 0; i < g.size(); i++) adj.add(new ArrayList<>(4));
        for (long e : open) {
            int a = (int) (e >>> 32), b = (int) e;
            adj.get(a).add(b);
            adj.get(b).add(a);
        }
        int[] dist = new int[g.size()];
        Arrays.fill(dist, -1);
        dist[from] = 0;
        ArrayDeque<Integer> todo = new ArrayDeque<>(Collections.singletonList(from));
        while (!todo.isEmpty()) {
            int c = todo.poll();
            for (int m : adj.get(c)) if (dist[m] < 0) { dist[m] = dist[c] + 1; todo.add(m); }
        }
        return dist;
    }

    /**
     * How hard the way from {@code from} to the farthest cell is: its length times the wrong turns offered on it (at
     * each cell on the way, every passage but the one in and the one on).
     */
    public static double difficulty(MazeGraph g, Set<Long> open, int from) {
        int[] dist = distances(g, open, from);
        int far = from;
        for (int c = 0; c < dist.length; c++) if (dist[c] > dist[far]) far = c;
        int[] deg = degrees(g, open);
        int wrong = 0;
        for (int c = far; c != from; ) {
            if (deg[c] >= 3) wrong += deg[c] - 2;
            int next = -1;
            for (int n : g.neighbours(c)) {
                if (open.contains(PolarMaze.key(c, n)) && dist[n] == dist[c] - 1) { next = n; break; }
            }
            if (next < 0) break;
            c = next;
        }
        return dist[far] * (double) Math.max(1, wrong);
    }

    /**
     * The shortest way from {@code goal} out of the maze, block by block on the walking layers, from the goal to the
     * spot in the way in (the walls' open side): what {@code -p} marks. Steps go to a side spot on the same level, or up
     * and down where a scaffolding column or ladder crosses the slab. Empty when the goal is not on a walking layer or
     * there is no way in.
     *
     * @param floors the walking layer's open spots of every level
     * @param walls  the wall blocks (a spot beside the maze is neither a wall nor a floor)
     * @param climbs scaffolding and ladder blocks
     */
    public static List<BlockPos3i> solution(List<BlockPos3i> floors, List<BlockPos3i> walls, List<BlockPos3i> climbs,
                                            MazeLevels levels, BlockPos3i goal) {
        return solution(floors, walls, climbs, levels, goal, null);
    }

    /**
     * {@link #solution} to {@code to} (a floor spot: the first way in) instead of the nearest way out; null for the
     * nearest. Empty when {@code to} cannot be reached.
     */
    public static List<BlockPos3i> solution(List<BlockPos3i> floors, List<BlockPos3i> walls, List<BlockPos3i> climbs,
                                            MazeLevels levels, BlockPos3i goal, BlockPos3i to) {
        if (goal == null) return Collections.emptyList();
        Set<BlockPos3i> floor = new HashSet<>(floors), wall = new HashSet<>(walls), climb = new HashSet<>(climbs);
        if (!floor.contains(goal)) return Collections.emptyList();
        Map<BlockPos3i, BlockPos3i> from = new HashMap<>();
        from.put(goal, goal);
        ArrayDeque<BlockPos3i> todo = new ArrayDeque<>(Collections.singletonList(goal));
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        BlockPos3i out = null;
        while (!todo.isEmpty() && out == null) {
            BlockPos3i p = todo.poll();
            if (to != null && p.equals(to)) { out = p; break; }
            List<BlockPos3i> next = new ArrayList<>(6);
            for (int[] s : sides) {
                BlockPos3i n = BlockPos3i.of(p.getX() + s[0], p.getY(), p.getZ() + s[1]);
                if (to == null && !floor.contains(n) && !wall.contains(n)) { out = p; break; }   // past the wall: outside
                next.add(n);
            }
            if (out != null) break;
            int l = levelOf(levels, p.getY());
            if (l + 1 < levels.count() && climb.contains(BlockPos3i.of(p.getX(), levels.slab(l), p.getZ()))) {
                next.add(BlockPos3i.of(p.getX(), levels.floor(l + 1), p.getZ()));
            }
            if (l > 0 && climb.contains(BlockPos3i.of(p.getX(), levels.slab(l - 1), p.getZ()))) {
                next.add(BlockPos3i.of(p.getX(), levels.floor(l - 1), p.getZ()));
            }
            for (BlockPos3i n : next) {
                if (floor.contains(n) && !from.containsKey(n)) {
                    from.put(n, p);
                    todo.add(n);
                }
            }
        }
        if (out == null) return Collections.emptyList();
        List<BlockPos3i> path = new ArrayList<>();
        for (BlockPos3i p = out; ; p = from.get(p)) {
            path.add(p);
            if (p.equals(goal)) break;
        }
        Collections.reverse(path);
        return path;
    }

    private static int levelOf(MazeLevels levels, int y) {
        for (int l = levels.count() - 1; l > 0; l--) if (y >= levels.floor(l)) return l;
        return 0;
    }

    /** The cell farthest from {@code from} along the passages (the lowest id among equals). */
    public static int farthest(MazeGraph g, Set<Long> open, int from) {
        int[] dist = distances(g, open, from);
        int best = from;
        for (int c = 0; c < dist.length; c++) if (dist[c] > dist[best]) best = c;
        return best;
    }
}
