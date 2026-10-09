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

    /** The cell farthest from {@code from} along the passages (the lowest id among equals). */
    public static int farthest(MazeGraph g, Set<Long> open, int from) {
        int[] dist = distances(g, open, from);
        int best = from;
        for (int c = 0; c < dist.length; c++) if (dist[c] > dist[best]) best = c;
        return best;
    }
}
