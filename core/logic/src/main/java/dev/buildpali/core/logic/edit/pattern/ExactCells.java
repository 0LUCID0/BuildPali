package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * One edit's cells for its {@link ExactPattern}s: collects them, then shares them out by the rank of each cell's hash.
 *
 * <p>The edit evaluates every cell twice with this in the pattern context: the first time each pattern notes the cells it
 * is asked for, then {@link #decide} fixes the counts, and the second time each cell gets its entry. Ranks do not depend
 * on the order the cells came in. Not for several threads.</p>
 */
public final class ExactCells {

    private static final String KEY = "buildpali.exact_cells";

    private final Map<ExactPattern, Share> shares = new IdentityHashMap<>();
    private boolean decided;
    private boolean asked;

    /** Starts collecting in {@code ctx}. */
    public static ExactCells open(PatternContext ctx) {
        ExactCells cells = new ExactCells();
        ctx.getParameters().put(KEY, cells);
        return cells;
    }

    static ExactCells of(PatternContext ctx) {
        return ctx == null || ctx.getParameters() == null ? null : (ExactCells) ctx.getParameters().get(KEY);
    }

    public void close(PatternContext ctx) {
        ctx.getParameters().remove(KEY);
    }

    /** Whether an exact pattern was asked since the last call: the cell just evaluated has to be evaluated again. */
    public boolean asked() {
        boolean was = asked;
        asked = false;
        return was;
    }

    /** Every cell is known: fixes how many each entry gets and which. */
    public void decide() {
        for (Map.Entry<ExactPattern, Share> e : shares.entrySet()) e.getValue().decide(e.getKey().weights());
        decided = true;
    }

    /** The entry the cell gets, or -1 while cells are collected. */
    int entryAt(ExactPattern pattern, PatternContext ctx, BlockPos3i pos) {
        asked = true;
        Share share = shares.get(pattern);
        if (share == null) {
            if (decided) throw new IllegalStateException("A cell was not collected: " + pos);
            shares.put(pattern, share = new Share());
        }
        long hash = pattern.hash(ctx, pos);
        long cell = PackedPos.pack(pos.getX(), pos.getY(), pos.getZ());
        if (decided) return share.entryAt(hash, cell);
        share.add(hash, cell);
        return -1;
    }

    /**
     * How many of {@code cells} each weight gets (largest remainder): everyone the whole part of its quota, then one more
     * for the largest fractions, the earlier entry first when they are equal. 1:1:1 over 10 cells is 4, 3, 3.
     */
    static int[] counts(double[] weights, int cells) {
        double total = 0;
        for (double w : weights) total += w;
        int[] out = new int[weights.length];
        double[] fraction = new double[weights.length];
        int left = cells;
        for (int i = 0; i < weights.length; i++) {
            double quota = cells * (weights[i] / total);
            // 0.3 of 10 may come out as 2.9999999999999996
            double whole = Math.floor(quota + 1e-9 * Math.max(1, quota));
            out[i] = (int) Math.min(whole, left);
            fraction[i] = Math.max(0, quota - whole);
            left -= out[i];
        }
        while (left > 0) {
            int most = 0;
            for (int i = 1; i < fraction.length; i++) {
                if (fraction[i] > fraction[most] + 1e-9) most = i;
            }
            out[most]++;
            fraction[most] -= 1;
            left--;
        }
        return out;
    }

    /** The cells one pattern was asked for. */
    static final class Share {
        private long[] hashes = new long[256];
        private long[] cells = new long[256];
        private int size;
        private long[] ranked;
        /** The first rank past each entry's cells. */
        private int[] ends;

        void add(long hash, long cell) {
            if (size == hashes.length) {
                hashes = Arrays.copyOf(hashes, size * 2);
                cells = Arrays.copyOf(cells, size * 2);
            }
            hashes[size] = hash;
            cells[size++] = cell;
        }

        void decide(double[] weights) {
            ranked = Arrays.copyOf(hashes, size);
            Arrays.sort(ranked);
            ends = counts(weights, size);
            for (int i = 1; i < ends.length; i++) ends[i] += ends[i - 1];
        }

        int entryAt(long hash, long cell) {
            int rank = Arrays.binarySearch(ranked, hash);
            if (rank < 0) throw new IllegalStateException("A cell was not collected");
            while (rank > 0 && ranked[rank - 1] == hash) rank--;
            if (rank + 1 < size && ranked[rank + 1] == hash) {
                // cells that hash alike are ranked by position
                for (int i = 0; i < size; i++) {
                    if (hashes[i] == hash && cells[i] < cell) rank++;
                }
            }
            int entry = 0;
            while (rank >= ends[entry]) entry++;
            return entry;
        }
    }
}
