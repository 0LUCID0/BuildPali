package dev.buildpali.core.logic.shape.maze;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The carvers every maze graph is carved with ({@link MazeGraph}: rings, a grid cut to a selection, levels): each makes a
 * spanning tree - every cell reachable from every other by exactly one way. A full grid can carve by rows instead
 * ({@link RegionMaze.Cells#carveGrid}).
 */
public final class MazeCarvers {

    private MazeCarvers() {}

    /** A spanning tree of {@code g} by {@code algorithm} (see {@link PolarMaze#algorithmFor}): the set of open passages. */
    public static Set<Long> carve(MazeGraph g, String algorithm, Random random) {
        if (g instanceof RegionMaze.Cells) {
            Set<Long> rows = ((RegionMaze.Cells) g).carveGrid(algorithm, random);
            if (rows != null) return rows;
        }
        switch (PolarMaze.algorithmFor(algorithm)) {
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
            open.add(PolarMaze.key(cell, next));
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
            open.add(PolarMaze.key(cell, inside.get(random.nextInt(inside.size()))));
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
}
