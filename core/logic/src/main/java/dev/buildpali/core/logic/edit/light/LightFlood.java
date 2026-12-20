package dev.buildpali.core.logic.edit.light;

/**
 * Spreads one source's block light over a {@link LightGrid} by the game's rule, so coverage comes from paths, not distance.
 *
 * <p>Light at level v reaches a neighbour at v - max(1, its opacity) unless the face between them is blocked; the
 * source cell holds its luminance whatever its own opacity. Levels are settled highest first (a bucket queue), which
 * gives each cell its best path. One instance reuses its arrays across floods and is not thread-safe.</p>
 */
final class LightFlood {

    /** Receives a reached cell and its level. */
    interface Visit {
        void at(int cell, int level);
    }

    private final LightGrid g;
    private final byte[] level;
    private final int[] stamp;
    private int epoch;
    private final int[][] buckets = new int[16][];
    private final int[] counts = new int[16];

    LightFlood(LightGrid g) {
        this.g = g;
        this.level = new byte[g.size()];
        this.stamp = new int[g.size()];
        for (int i = 0; i < 16; i++) buckets[i] = new int[64];
    }

    /**
     * Floods from cell {@code src} with {@code luminance} and calls {@code visit} once for every cell whose level is at
     * least {@code minLevel} (the source cell included).
     */
    void flood(int src, int luminance, int minLevel, Visit visit) {
        if (luminance < minLevel || luminance <= 0) return;
        if (++epoch == Integer.MAX_VALUE) {
            java.util.Arrays.fill(stamp, 0);
            epoch = 1;
        }
        java.util.Arrays.fill(counts, 0);
        int lum = Math.min(15, luminance);
        mark(src, lum);
        push(lum, src);
        int sx = g.sx, sy = g.sy, sz = g.sz, layer = sx * sz;
        for (int v = lum; v >= minLevel; v--) {
            for (int q = 0; q < counts[v]; q++) {
                int i = buckets[v][q];
                if (level[i] != v) continue; // settled higher by a later, better path
                visit.at(i, v);
                int lx = i % sx, ly = i / layer, lz = (i / sx) % sz;
                byte bl = g.blocked[i];
                if (lx > 0 && (g.blocked[i - 1] & 1) == 0) step(i - 1, v, minLevel);
                if (lx < sx - 1 && (bl & 1) == 0) step(i + 1, v, minLevel);
                if (ly > 0 && (g.blocked[i - layer] & 2) == 0) step(i - layer, v, minLevel);
                if (ly < sy - 1 && (bl & 2) == 0) step(i + layer, v, minLevel);
                if (lz > 0 && (g.blocked[i - sx] & 4) == 0) step(i - sx, v, minLevel);
                if (lz < sz - 1 && (bl & 4) == 0) step(i + sx, v, minLevel);
            }
        }
    }

    private void step(int n, int v, int minLevel) {
        int nv = v - Math.max(1, g.opacity[n]);
        if (nv < minLevel) return;
        if (stamp[n] == epoch && level[n] >= nv) return;
        mark(n, nv);
        push(nv, n);
    }

    private void mark(int i, int v) {
        stamp[i] = epoch;
        level[i] = (byte) v;
    }

    private void push(int v, int i) {
        int[] b = buckets[v];
        if (counts[v] == b.length) buckets[v] = b = java.util.Arrays.copyOf(b, b.length * 2);
        b[counts[v]++] = i;
    }
}
