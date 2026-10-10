package dev.buildpali.core.logic.shape.maze;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * A maze in several levels ({@code -l}): the selection's height split into floors, each a copy of the same floor plan.
 * The cells of all levels form one graph - a cell's neighbours on its own level plus the same cell on the level above
 * and below - so the carvers make one tree through all of them: any two rooms, on any levels, are joined by exactly one
 * way. A passage up is a hole in the floor slab with a scaffolding column from the lower floor up through the hole.
 *
 * <p>Heights: each level is {@code levelHeight} layers - walls, then the slab that is the next level's floor - and the
 * top level takes what is left, walls to the top of the selection with no slab over it.</p>
 */
public final class MazeLevels {

    /** The most levels {@code -l} takes. */
    public static final int MAX_LEVELS = 16;
    /** Layers a level needs: two to walk in and the slab above. */
    public static final int MIN_LEVEL_HEIGHT = 3;

    private final int levels, minY, maxY, levelHeight;

    private MazeLevels(int levels, int minY, int maxY) {
        this.levels = levels;
        this.minY = minY;
        this.maxY = maxY;
        this.levelHeight = (maxY - minY + 1) / levels;
    }

    /** {@code levels} levels in {@code minY..maxY}, or null when a level would be lower than {@link #MIN_LEVEL_HEIGHT}. */
    public static MazeLevels of(int levels, int minY, int maxY) {
        if (levels < 1 || levels > MAX_LEVELS) return null;
        if (levels > 1 && (maxY - minY + 1) / levels < MIN_LEVEL_HEIGHT) return null;
        return new MazeLevels(levels, minY, maxY);
    }

    public int count() { return levels; }

    /** The layer people walk in on level {@code l} (its lowest wall layer). */
    public int floor(int l) { return minY + l * levelHeight; }

    /** The top wall layer of level {@code l}. */
    public int top(int l) { return l == levels - 1 ? maxY : slab(l) - 1; }

    /** The slab over level {@code l} (the next one's floor); only below the top level. */
    public int slab(int l) { return floor(l) + levelHeight - 1; }

    /** The level layer {@code y} belongs to (the slab over a level is that level's). */
    public int levelOf(int y) {
        for (int l = levels - 1; l > 0; l--) if (y >= floor(l)) return l;
        return 0;
    }

    /** The cell graph of every level: id {@code level * n + cell}. */
    public static final class Graph implements MazeGraph {
        final MazeGraph plan;
        final int levels, n;

        public Graph(MazeGraph plan, int levels) {
            this.plan = plan;
            this.levels = levels;
            this.n = plan.size();
        }

        public int size() { return n * levels; }

        public List<Integer> neighbours(int id) {
            int l = id / n, c = id % n;
            List<Integer> out = new ArrayList<>();
            for (int m : plan.neighbours(c)) out.add(l * n + m);
            if (!plan.has(c)) return out;
            if (l > 0) out.add(id - n);
            if (l + 1 < levels) out.add(id + n);
            return out;
        }

        public boolean has(int id) {
            return plan.has(id % n);
        }

        /** The passages on level {@code l}, as plan edge keys. */
        public Set<Long> onLevel(Set<Long> open, int l) {
            Set<Long> out = new HashSet<>();
            for (long e : open) {
                int a = (int) (e >>> 32), b = (int) e;
                if (a / n == l && b / n == l) out.add(PolarMaze.key(a % n, b % n));
            }
            return out;
        }

        /** Whether a passage between {@code a} and {@code b} goes up or down. */
        public boolean vertical(int a, int b) {
            return a / n != b / n;
        }

        /** Rooms with a way up, as a share of the rooms on every level but the top. */
        public double upShare(Set<Long> open) {
            if (levels < 2) return 0;
            int up = 0;
            for (long e : open) if (vertical((int) (e >>> 32), (int) e)) up++;
            return up / (double) (n * (levels - 1));
        }

        /**
         * A tree through every level with {@code share} of the rooms on each level but the top having a way up (rounded
         * to whole rooms, at least one so the levels join). Each level is carved on its own by {@code algorithm}, so it
         * looks as that algorithm makes it; then the ways up are picked - that many rooms per level, at random - and
         * everything is joined with the ways up first: they never close a loop among themselves, and each level's
         * passages, tried in random order, are kept unless they would. That drops one level passage for each way up past
         * the first between two levels, and leaves one tree.
         */
        public Set<Long> carve(String algorithm, double share, Random random) {
            if (levels < 2) return PolarMaze.carve(plan, algorithm, random);
            List<Long> along = new ArrayList<>();
            for (int l = 0; l < levels; l++) {
                for (long e : PolarMaze.carve(plan, algorithm, random)) {
                    int a = (int) (e >>> 32), b = (int) e;
                    along.add(PolarMaze.key(l * n + a, l * n + b));
                }
            }
            // the rooms of the plan (a round maze cut by a mask has fewer than its rings)
            int kept = 0;
            for (int i = 0; i < n; i++) if (plan.has(i)) kept++;
            int[] cells = new int[kept];
            for (int i = 0, k = 0; i < n; i++) if (plan.has(i)) cells[k++] = i;
            int perLevel = Math.max(1, Math.min(kept, (int) Math.round(share * kept)));
            int[] root = new int[size()];
            for (int i = 0; i < root.length; i++) root[i] = i;
            Set<Long> open = new HashSet<>();
            for (int l = 0; l + 1 < levels; l++) {
                // a random perLevel of the rooms (the first perLevel of a shuffle)
                for (int i = 0; i < perLevel; i++) {
                    int j = i + random.nextInt(kept - i);
                    int t = cells[i]; cells[i] = cells[j]; cells[j] = t;
                    int lower = l * n + cells[i];
                    union(root, lower, lower + n);
                    open.add(PolarMaze.key(lower, lower + n));
                }
            }
            Collections.shuffle(along, random);
            for (long e : along) {
                if (union(root, (int) (e >>> 32), (int) e)) open.add(e);
            }
            return open;
        }

        private static boolean union(int[] root, int a, int b) {
            int ra = find(root, a), rb = find(root, b);
            if (ra == rb) return false;
            root[ra] = rb;
            return true;
        }

        private static int find(int[] root, int i) {
            while (root[i] != i) {
                root[i] = root[root[i]];
                i = root[i];
            }
            return i;
        }

        /** The plan cells with a passage up from level {@code l}. */
        public Set<Integer> upFrom(Set<Long> open, int l) {
            Set<Integer> out = new HashSet<>();
            for (long e : open) {
                int a = (int) (e >>> 32), b = (int) e;
                if (a / n == l && b == a + n) out.add(a % n);
            }
            return out;
        }
    }
}
