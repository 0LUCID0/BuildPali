package dev.buildpali.core.logic.edit.light;

import java.util.BitSet;

/**
 * Measures how evenly light falls on the surface, separately for convex and concave parts, since they light differently.
 *
 * <p>A surface cell is an open cell touching the build. Its part comes from the open space on its own side within a
 * ball of radius {@value #R}: a flat wall leaves about half the ball plus the cell's own layer; a convex surface leaves
 * more and a concave one less. Smooth lighting's darkened inner edges are a rendering effect and are not measured
 * here.</p>
 */
public final class SurfaceEvenness {

    static final int R = 4;
    /** Cells of slack around the flat-wall count before a cell counts as convex or concave. */
    static final int SLACK = 6;

    /** One part's light on the surface: cells, lowest level, mean and largest level step to an open neighbour. */
    public static final class Part {
        private final int cells, minLevel, maxStep;
        private final double meanStep;

        Part(int cells, int minLevel, double meanStep, int maxStep) {
            this.cells = cells;
            this.minLevel = minLevel;
            this.meanStep = meanStep;
            this.maxStep = maxStep;
        }

        public int cells() { return cells; }
        public int minLevel() { return minLevel; }
        public double meanStep() { return meanStep; }
        public int maxStep() { return maxStep; }

        @Override
        public String toString() {
            return String.format(java.util.Locale.ROOT, "%d cells, min %d, step %.2f/%d", cells, minLevel, meanStep, maxStep);
        }
    }

    /** Convex, concave and flat parts. */
    public static final class Report {
        private final Part convex, concave, flat;

        Report(Part convex, Part concave, Part flat) {
            this.convex = convex;
            this.concave = concave;
            this.flat = flat;
        }

        public Part convex() { return convex; }
        public Part concave() { return concave; }
        public Part flat() { return flat; }

        @Override
        public String toString() {
            return "convex " + convex + "; concave " + concave + "; flat " + flat;
        }
    }

    private SurfaceEvenness() {}

    /** Measures {@code levels} (block light per cell) over the surface cells among {@code cells}. */
    public static Report measure(LightGrid g, BitSet cells, byte[] levels) {
        byte[] side = g.sides();
        int[][] ball = ball();
        int flat = flatCount(ball);
        Acc convex = new Acc(), concave = new Acc(), plain = new Acc();
        int[] nb = new int[6];
        for (int i = cells.nextSetBit(0); i >= 0; i = cells.nextSetBit(i + 1)) {
            int k = g.neighbours(i, nb);
            boolean surface = false;
            for (int j = 0; j < k; j++) if (!g.open(nb[j])) surface = true;
            if (!surface) continue;
            int mine = 0, x = g.x(i), y = g.y(i), z = g.z(i);
            for (int[] o : ball) {
                int c = g.index(x + o[0], y + o[1], z + o[2]);
                if (c >= 0 && side[c] == side[i]) mine++;
            }
            Acc a = mine > flat + SLACK ? convex : mine < flat - SLACK ? concave : plain;
            a.cells++;
            a.min = Math.min(a.min, levels[i]);
            for (int j = 0; j < k; j++) {
                if (!g.open(nb[j])) continue;
                int step = Math.abs(levels[i] - levels[nb[j]]);
                a.steps += step;
                a.pairs++;
                a.max = Math.max(a.max, step);
            }
        }
        return new Report(convex.part(), concave.part(), plain.part());
    }

    /** Offsets of the Euclidean ball of radius {@link #R}. */
    static int[][] ball() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int dx = -R; dx <= R; dx++)
            for (int dy = -R; dy <= R; dy++)
                for (int dz = -R; dz <= R; dz++)
                    if (dx * dx + dy * dy + dz * dz <= R * R) out.add(new int[]{dx, dy, dz});
        return out.toArray(new int[0][]);
    }

    /** Open cells a cell next to a flat wall sees in the ball: its own layer and everything beyond it. */
    static int flatCount(int[][] ball) {
        int n = 0;
        for (int[] o : ball) if (o[1] >= 0) n++;
        return n;
    }

    private static final class Acc {
        int cells, min = 15, max;
        long steps, pairs;

        Part part() {
            return new Part(cells, cells == 0 ? 0 : min, pairs == 0 ? 0 : (double) steps / pairs, max);
        }
    }
}
