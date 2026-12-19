package dev.buildpali.core.logic.edit.paint;

import java.util.SplittableRandom;

/**
 * The dither thresholds surface painting picks blocks with: one tiling 64x64 blue-noise table, made once from a fixed
 * seed by void-and-cluster, so thresholds scatter evenly with no axis pattern and never depend on the order of cells.
 */
public final class BlueNoise {

    /** Width and height of the tiling table. */
    public static final int SIZE = 64;
    private static final int N = SIZE * SIZE;
    private static final double SIGMA = 1.5;
    private static final float[] TABLE = build(0x5EED_B10EL);

    private BlueNoise() {}

    /** The threshold in [0, 1) at (u, v), the table repeating every {@link #SIZE} cells both ways. */
    public static double at(int u, int v) {
        return TABLE[Math.floorMod(v, SIZE) * SIZE + Math.floorMod(u, SIZE)];
    }

    /** Ranks every cell by void-and-cluster: a sparse random start, relaxed, then filled into the largest void each step. */
    static float[] build(long seed) {
        double[] kernel = new double[N];
        for (int dy = 0; dy < SIZE; dy++) {
            for (int dx = 0; dx < SIZE; dx++) {
                int ex = Math.min(dx, SIZE - dx), ey = Math.min(dy, SIZE - dy);
                kernel[dy * SIZE + dx] = Math.exp(-(ex * ex + ey * ey) / (2 * SIGMA * SIGMA));
            }
        }
        boolean[] on = new boolean[N];
        double[] energy = new double[N];
        SplittableRandom rnd = new SplittableRandom(seed);
        int start = N / 10;
        for (int placed = 0; placed < start; ) {
            int i = rnd.nextInt(N);
            if (!on[i]) {
                on[i] = true;
                spread(energy, kernel, i, 1);
                placed++;
            }
        }
        // relax: move the tightest cluster's point into the largest void until it lands where it was
        for (int guard = 0; guard < N; guard++) {
            int cluster = extreme(energy, on, true, true);
            on[cluster] = false;
            spread(energy, kernel, cluster, -1);
            int hole = extreme(energy, on, false, false);
            on[hole] = true;
            spread(energy, kernel, hole, 1);
            if (hole == cluster) break;
        }
        int[] rank = new int[N];
        boolean[] work = on.clone();
        double[] e = energy.clone();
        // phase 1: the start points, tightest cluster first, get the ranks below their count
        for (int r = start - 1; r >= 0; r--) {
            int cluster = extreme(e, work, true, true);
            work[cluster] = false;
            spread(e, kernel, cluster, -1);
            rank[cluster] = r;
        }
        // phase 2: every other cell, largest void first
        for (int r = start; r < N; r++) {
            int hole = extreme(energy, on, false, false);
            on[hole] = true;
            spread(energy, kernel, hole, 1);
            rank[hole] = r;
        }
        float[] table = new float[N];
        for (int i = 0; i < N; i++) table[i] = (rank[i] + 0.5f) / N;
        return table;
    }

    private static void spread(double[] energy, double[] kernel, int at, int sign) {
        int ax = at % SIZE, ay = at / SIZE;
        for (int y = 0; y < SIZE; y++) {
            int ky = Math.floorMod(y - ay, SIZE) * SIZE;
            for (int x = 0; x < SIZE; x++) energy[y * SIZE + x] += sign * kernel[ky + Math.floorMod(x - ax, SIZE)];
        }
    }

    /** The highest-energy cell among those {@code on == want} when {@code max}, else the lowest; ties to the lower index. */
    private static int extreme(double[] energy, boolean[] on, boolean want, boolean max) {
        int best = -1;
        for (int i = 0; i < N; i++) {
            if (on[i] != want) continue;
            if (best < 0 || (max ? energy[i] > energy[best] : energy[i] < energy[best])) best = i;
        }
        return best;
    }
}
