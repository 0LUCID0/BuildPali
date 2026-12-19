package dev.buildpali.core.logic.edit.light;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;

/**
 * Picks the light sources that bring every target cell to the target level with as few sources as it can find.
 *
 * <p>Block light takes the brightest source, so a cell is lit when one source alone reaches it: the problem is a set
 * cover, each candidate covering the targets its {@link LightFlood} reaches at the target level. Exact cover is
 * NP-hard; this greedy pick is within ln n of the best and usually close, and a lower bound is reported beside it.</p>
 *
 * <p>Parts: lazy greedy pick (a gain only shrinks, and only when a pick lands within reach); ties broken by nearness;
 * dropping redundant sources; moving sources apart while coverage holds; lower bound and predicted
 * light.</p>
 */
public final class LightCover {

    /** How far (taxicab) a source may move while spreading. */
    static final int MOVE_RADIUS = 3;
    /** Rounds of moving sources apart. */
    static final int MOVE_ROUNDS = 2;
    /** Most tied best picks weighed on nearness per step. */
    static final int POOL = 1024;
    /** Most target cells kept in the per-candidate cache (4 bytes each); beyond it candidates are flooded again. */
    static final long CACHE_LIMIT = 16_000_000L;

    /**
     * The result: chosen source positions, how many target cells there were, the ones no candidate can light (with
     * their positions), a lower bound on the source count and the most targets one candidate lights.
     */
    public static final class Result {
        private final List<BlockPos3i> sources, uncoverableCells;
        private final int targets, uncoverable, lowerBound, bestCover;

        Result(List<BlockPos3i> sources, int targets, int uncoverable, List<BlockPos3i> uncoverableCells, int lowerBound,
               int bestCover) {
            this.sources = Collections.unmodifiableList(new ArrayList<>(sources));
            this.uncoverableCells = Collections.unmodifiableList(new ArrayList<>(uncoverableCells));
            this.targets = targets;
            this.uncoverable = uncoverable;
            this.lowerBound = lowerBound;
            this.bestCover = bestCover;
        }

        public List<BlockPos3i> sources() { return sources; }
        public int targets() { return targets; }
        public int uncoverable() { return uncoverable; }
        public List<BlockPos3i> uncoverableCells() { return uncoverableCells; }
        public int lowerBound() { return lowerBound; }
        /** The most target cells one candidate lights. */
        public int bestCover() { return bestCover; }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Result)) return false;
            Result r = (Result) o;
            return targets == r.targets && uncoverable == r.uncoverable && lowerBound == r.lowerBound
                && sources.equals(r.sources) && uncoverableCells.equals(r.uncoverableCells);
        }

        @Override
        public int hashCode() { return sources.hashCode() * 31 + targets; }

        @Override
        public String toString() {
            return "Result{sources=" + sources.size() + ", targets=" + targets + ", uncoverable=" + uncoverable
                + ", lowerBound=" + lowerBound + "}";
        }
    }

    private final LightGrid g;
    private final LightFlood flood;
    private final int luminance, target, reach;
    private final BitSet targets;
    private final int[] coverCount;
    private final BitSet uncovered;
    private final List<Integer> chosen = new ArrayList<>();
    private final java.util.Map<Integer, int[]> cache = new java.util.HashMap<>();
    private long cached;

    private LightCover(LightGrid g, BitSet targets, int luminance, int target) {
        this.g = g;
        this.flood = new LightFlood(g);
        this.luminance = Math.min(15, luminance);
        this.target = target;
        this.reach = Math.max(0, this.luminance - target);
        this.targets = targets;
        this.coverCount = new int[g.size()];
        this.uncovered = (BitSet) targets.clone();
    }

    /**
     * Chooses sources of {@code luminance} among {@code candidates} so every cell of {@code targets} reaches
     * {@code target} (1..15). Same input, same result.
     */
    public static Result solve(LightGrid g, BitSet targets, BitSet candidates, int luminance, int target) {
        return solve(g, targets, candidates, luminance, target, true);
    }

    /** The same with the move-apart step optional (tests compare with and without it). */
    static Result solve(LightGrid g, BitSet targets, BitSet candidates, int luminance, int target,
                        boolean move) {
        if (target < 1 || target > 15) throw new IllegalArgumentException("target must be 1..15");
        LightCover c = new LightCover(g, targets, luminance, target);
        int best = c.greedy(candidates);
        c.prune();
        if (move) c.spread(candidates);
        int total = targets.cardinality();
        int uncoverable = c.uncovered.cardinality();
        List<BlockPos3i> dark = new ArrayList<>();
        for (int i = c.uncovered.nextSetBit(0); i >= 0; i = c.uncovered.nextSetBit(i + 1)) dark.add(c.pos(i));
        int coverable = total - uncoverable;
        int bound = coverable == 0 || best <= 0 ? 0 : (coverable + best - 1) / best;
        List<BlockPos3i> sources = new ArrayList<>(c.chosen.size());
        for (int i : c.chosen) sources.add(c.pos(i));
        return new Result(sources, total, uncoverable, dark, bound, best);
    }

    /**
     * The block light every cell would have with {@code sources} of {@code luminance} added to the grid's current
     * light (the brightest wins).
     */
    public static byte[] predictedLight(LightGrid g, List<BlockPos3i> sources, int luminance) {
        byte[] out = g.light.clone();
        LightFlood f = new LightFlood(g);
        for (BlockPos3i p : sources) {
            int src = g.index(p.getX(), p.getY(), p.getZ());
            if (src >= 0) f.flood(src, luminance, 1, (i, lvl) -> { if (lvl > out[i]) out[i] = (byte) lvl; });
        }
        return out;
    }

    // ---- greedy ----------------------------------------------------------------------------------------------

    /** Runs the lazy greedy pick until no candidate lights an unlit target; returns the most targets one candidate lights. */
    private int greedy(BitSet candidates) {
        int n = candidates.cardinality();
        LongMaxHeap heap = new LongMaxHeap(Math.max(16, n));
        int[] computedAt = new int[g.size()];
        int first = 0;
        for (int i = candidates.nextSetBit(0); i >= 0; i = candidates.nextSetBit(i + 1)) {
            int gi = firstGain(i);
            first = Math.max(first, gi);
            if (gi > 0) heap.push(key(gi, i));
        }
        List<Long> pool = new ArrayList<>();
        while (!heap.isEmpty() && !uncovered.isEmpty()) {
            // pop until the next stale bound is below the best fresh gain; keep every tie, up to the pool size
            int bestGain = -1;
            pool.clear();
            while (!heap.isEmpty()) {
                long top = heap.peek();
                int bound = gainOf(top);
                if (bestGain >= 0 && (bound < bestGain || pool.size() >= POOL)) break;
                heap.pop();
                int cand = candOf(top);
                int fresh = fresh(cand, bound, computedAt);
                if (fresh > bestGain) bestGain = fresh;
                pool.add(key(fresh, cand));
            }
            if (bestGain <= 0) break;
            // among the best, the one nearest the sources so far: the lit area grows as one piece, leaving no slivers
            long pick = -1;
            int pickDist = Integer.MAX_VALUE, pickCand = Integer.MAX_VALUE;
            for (long k : pool) {
                int ck = candOf(k);
                if (gainOf(k) < bestGain) continue;
                int d = chosen.isEmpty() ? 0 : minDistance(ck, -1);
                if (d < pickDist || (d == pickDist && ck < pickCand)) {
                    pick = k; pickDist = d; pickCand = ck;
                }
            }
            for (long k : pool) {
                if (k != pick && gainOf(k) > 0) heap.push(k);
            }
            add(candOf(pick));
        }
        return first;
    }

    /**
     * The current gain of {@code cand}: its stored gain still holds when no source picked since it was computed lies
     * within twice the reach (their lit cells cannot overlap); otherwise flood again.
     */
    private int fresh(int cand, int stored, int[] computedAt) {
        int since = computedAt[cand];
        int x = g.x(cand), y = g.y(cand), z = g.z(cand), far = 2 * reach;
        boolean touched = false;
        for (int k = since; k < chosen.size(); k++) {
            int s = chosen.get(k);
            if (Math.abs(g.x(s) - x) + Math.abs(g.y(s) - y) + Math.abs(g.z(s) - z) <= far) {
                touched = true;
                break;
            }
        }
        computedAt[cand] = chosen.size();
        return touched ? gain(cand) : stored;
    }

    /** Unlit targets {@code cand} would light. */
    private int gain(int cand) {
        int n = 0;
        for (int i : lit(cand)) if (uncovered.get(i)) n++;
        return n;
    }

    /** First look at {@code cand}: its lit targets go into the cache while it has room. */
    private int firstGain(int cand) {
        int[] lit = floodTargets(cand);
        if (cached + lit.length <= CACHE_LIMIT) {
            cache.put(cand, lit);
            cached += lit.length;
        }
        int n = 0;
        for (int i : lit) if (uncovered.get(i)) n++;
        return n;
    }

    /** The targets {@code cand} lights at the target level: from the cache, or flooded again. */
    private int[] lit(int cand) {
        int[] c = cache.get(cand);
        return c != null ? c : floodTargets(cand);
    }

    private int[] floodTargets(int cand) {
        IntList out = new IntList();
        flood.flood(cand, luminance, target, (i, lvl) -> { if (targets.get(i)) out.add(i); });
        return out.toArray();
    }

    /** A growable list of ints. */
    private static final class IntList {
        int[] data = new int[256];
        int size;

        void add(int v) {
            if (size == data.length) data = java.util.Arrays.copyOf(data, size * 2);
            data[size++] = v;
        }

        int[] toArray() { return java.util.Arrays.copyOf(data, size); }
    }

    private void add(int cand) {
        chosen.add(cand);
        for (int i : lit(cand)) {
            coverCount[i]++;
            uncovered.clear(i);
        }
    }

    private void remove(int cand) {
        chosen.remove((Integer) cand);
        for (int i : lit(cand)) if (--coverCount[i] == 0) uncovered.set(i);
    }

    // ---- prune and spread ------------------------------------------------------------------------------------

    /** Drops, last pick first, every source whose targets are all lit by another source too. */
    private void prune() {
        for (int k = chosen.size() - 1; k >= 0; k--) {
            int cand = chosen.get(k);
            boolean needed = false;
            for (int i : lit(cand)) if (coverCount[i] == 1) { needed = true; break; }
            if (!needed) remove(cand);
        }
    }

    /** Moves each source to a nearby candidate that keeps every target lit and lies farther from its neighbours. */
    private void spread(BitSet candidates) {
        if (chosen.size() < 2) return;
        int[][] offsets = diamond(MOVE_RADIUS);
        BitSet mark = new BitSet(g.size());
        for (int round = 0; round < MOVE_ROUNDS; round++) {
            boolean moved = false;
            for (int k = 0; k < chosen.size(); k++) {
                int s = chosen.get(k);
                int here = minDistance(s, s);
                // targets only this source lights: the new place must light them all
                IntList sole = new IntList();
                for (int i : lit(s)) if (coverCount[i] == 1) sole.add(i);
                int best = -1, bestDist = here;
                int x = g.x(s), y = g.y(s), z = g.z(s);
                for (int[] o : offsets) {
                    int c = g.index(x + o[0], y + o[1], z + o[2]);
                    if (c < 0 || !candidates.get(c) || chosen.contains(c)) continue;
                    int d = minDistance(c, s);
                    if (d <= bestDist) continue;
                    if (lightsAll(c, sole, mark)) {
                        best = c;
                        bestDist = d;
                    }
                }
                if (best >= 0) {
                    add(best);
                    remove(s);
                    // the new source takes the old one's slot, so the order stays stable
                    chosen.remove((Integer) best);
                    chosen.add(k, best);
                    moved = true;
                }
            }
            if (!moved) break;
        }
    }

    private boolean lightsAll(int cand, IntList cells, BitSet mark) {
        if (cells.size == 0) return true;
        int[] lit = lit(cand);
        for (int i : lit) mark.set(i);
        boolean all = true;
        for (int k = 0; k < cells.size && all; k++) all = mark.get(cells.data[k]);
        for (int i : lit) mark.clear(i);
        return all;
    }

    /** Smallest taxicab distance from {@code cell} to a chosen source other than {@code except}. */
    private int minDistance(int cell, int except) {
        int x = g.x(cell), y = g.y(cell), z = g.z(cell), best = Integer.MAX_VALUE;
        for (int s : chosen) {
            if (s == except) continue;
            int d = Math.abs(g.x(s) - x) + Math.abs(g.y(s) - y) + Math.abs(g.z(s) - z);
            if (d < best) best = d;
        }
        return best;
    }

    /** Offsets with taxicab length 1..r, nearest first, in a fixed order. */
    static int[][] diamond(int r) {
        List<int[]> out = new ArrayList<>();
        for (int d = 1; d <= r; d++) {
            for (int dx = -d; dx <= d; dx++) {
                int ry = d - Math.abs(dx);
                for (int dy = -ry; dy <= ry; dy++) {
                    int rest = ry - Math.abs(dy);
                    out.add(new int[]{dx, dy, -rest});
                    if (rest != 0) out.add(new int[]{dx, dy, rest});
                }
            }
        }
        return out.toArray(new int[0][]);
    }

    private BlockPos3i pos(int i) {
        return BlockPos3i.of(g.x(i), g.y(i), g.z(i));
    }

    // ---- heap keys: gain high, then candidate index low -------------------------------------------------------

    private static long key(int gain, int cand) {
        return ((long) gain << 32) | (0xFFFFFFFFL & (Integer.MAX_VALUE - cand));
    }

    private static int gainOf(long key) { return (int) (key >>> 32); }

    private static int candOf(long key) { return Integer.MAX_VALUE - (int) (key & 0xFFFFFFFFL); }

    /** A binary max-heap of longs. */
    private static final class LongMaxHeap {
        private long[] a;
        private int n;

        LongMaxHeap(int cap) { a = new long[cap]; }

        boolean isEmpty() { return n == 0; }

        long peek() { return a[0]; }

        void push(long v) {
            if (n == a.length) a = java.util.Arrays.copyOf(a, n * 2);
            int i = n++;
            while (i > 0) {
                int p = (i - 1) >>> 1;
                if (a[p] >= v) break;
                a[i] = a[p];
                i = p;
            }
            a[i] = v;
        }

        long pop() {
            long top = a[0];
            long last = a[--n];
            int i = 0;
            while (true) {
                int l = 2 * i + 1;
                if (l >= n) break;
                int c = l + 1 < n && a[l + 1] > a[l] ? l + 1 : l;
                if (a[c] <= last) break;
                a[i] = a[c];
                i = c;
            }
            if (n > 0) a[i] = last;
            return top;
        }
    }
}
