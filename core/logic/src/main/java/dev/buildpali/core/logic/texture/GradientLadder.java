package dev.buildpali.core.logic.texture;

import java.util.Arrays;
import java.util.List;

/**
 * A ladder of blocks from one block to another in a set number of rungs, each step as small as the blocks at
 * hand allow. A step's cost looks at the whole face, not only its colour:
 * <pre>
 *   cost(A, B) = ΔE(colour) / {@link #SIGMA_C} + |roughness A − roughness B| / {@link #SIGMA_D} + max(0, ln C_boundary)
 *   C_boundary = S_AB / max(½(S_seam A + S_seam B), {@link #EPSILON})
 * </pre>
 * where S_AB is the mean distance between the cells either side of the line where A and B meet (all four ways
 * round, the same measure as a face's own wrapped seam S_seam), so C_boundary is 1 when the two meet as smoothly
 * as each meets itself. A junction smoother than that is never seen, so only a rougher one costs.
 *
 * <p>The ladder minimises the sum of squared step costs over exactly the asked number of rungs: with a plain sum
 * one big jump costs no more than the small steps it skips (colour distance obeys the triangle inequality), while
 * squares favour even steps. No block is used twice.
 *
 * <p>A ladder between colourful ends keeps its colour: at each rung the colourfulness (Oklab chroma) to expect runs
 * straight from the start's to the end's, and a block with less than {@link #KEEP_CHROMA} of it is left out there,
 * so sand to orange terracotta doesn't dip through grey stone, nor yellow to blue through grey. Where the expected
 * chroma is under {@link #GREY_CHROMA} the ladder is grey anyway (white to black) and anything goes. When the
 * colourful blocks can't make the ladder, the rule is dropped ({@link Result#greyAllowed}).
 */
public final class GradientLadder {

    /** Colour distance (Oklab ×100) worth one unit of cost. */
    public static final double SIGMA_C = 15;
    /** Roughness difference worth one unit of cost. */
    public static final double SIGMA_D = 5;
    /**
     * Floor of the seam a junction is compared with, so flat blocks (seam about 0) don't blow the ratio up: about
     * 1.5 times the smallest difference the eye sees, below which a junction doesn't show. Lower values make the
     * boundary term the log of the colour step for flat blocks, and a log favours uneven steps.
     */
    public static final double EPSILON = 3;
    /** Expected chroma (Oklab ×100) under which a rung may be grey: about twice the smallest step the eye sees. */
    public static final double GREY_CHROMA = 4;
    /** Share of the expected chroma a rung must keep. */
    public static final double KEEP_CHROMA = 0.5;

    private GradientLadder() {}

    /** A ladder: the rungs as indexes into the faces given, and each step's cost. */
    public static final class Result {
        public final int[] rungs;
        public final double[] stepCosts;
        /** Whether the colour rule had to be dropped (no colourful enough blocks for the rungs). */
        public final boolean greyAllowed;

        Result(int[] rungs, double[] stepCosts, boolean greyAllowed) {
            this.rungs = rungs;
            this.stepCosts = stepCosts;
            this.greyAllowed = greyAllowed;
        }

        /** The sum of squared step costs: what the ladder minimises. */
        public double squaredTotal() {
            double s = 0;
            for (double c : stepCosts) s += c * c;
            return s;
        }

        /** The largest single step. */
        public double maxStep() {
            double m = 0;
            for (double c : stepCosts) m = Math.max(m, c);
            return m;
        }
    }

    /** The cost of a step from {@code a} to {@code b} (symmetric). */
    public static double cost(FaceFeatures a, FaceFeatures b) {
        double dl = a.l - b.l, da = a.a - b.a, db = a.b - b.b;
        double colour = Math.sqrt(dl * dl + da * da + db * db) / SIGMA_C;
        double rough = Math.abs(a.dInternal - b.dInternal) / SIGMA_D;
        double c = boundary(a, b);
        return colour + rough + (c > 1 ? Math.log(c) : 0);
    }

    /** C_boundary: how much rougher A and B meet than each meets itself (1 = as smoothly). */
    public static double boundary(FaceFeatures a, FaceFeatures b) {
        return junction(a, b) / Math.max(0.5 * (a.sSeam + b.sSeam), EPSILON);
    }

    /**
     * S_AB: the mean distance between the cells either side of the line where A and B meet, B to A's right, below,
     * left and above (each cell against the one it touches).
     */
    public static double junction(FaceFeatures a, FaceFeatures b) {
        double sum = 0;
        int k = 0;
        FaceFeatures.Edge[][] pairs = {
            {FaceFeatures.Edge.RIGHT, FaceFeatures.Edge.LEFT}, {FaceFeatures.Edge.BOTTOM, FaceFeatures.Edge.TOP},
            {FaceFeatures.Edge.LEFT, FaceFeatures.Edge.RIGHT}, {FaceFeatures.Edge.TOP, FaceFeatures.Edge.BOTTOM}};
        for (FaceFeatures.Edge[] p : pairs) {
            float[] ea = a.edgeBand(p[0], 1), eb = b.edgeBand(p[1], 1);
            for (int i = 0; i < ea.length; i += 3) {
                if (Float.isNaN(ea[i]) || Float.isNaN(eb[i])) continue;
                double dl = ea[i] - eb[i], da = ea[i + 1] - eb[i + 1], db = ea[i + 2] - eb[i + 2];
                sum += Math.sqrt(dl * dl + da * da + db * db);
                k++;
            }
        }
        return k == 0 ? 0 : sum / k;
    }

    /**
     * The ladder of {@code rungs} blocks (both ends included) from {@code faces[start]} to {@code faces[end]};
     * fewer when there aren't enough blocks. Null faces are skipped.
     */
    public static Result ladder(List<FaceFeatures> faces, int start, int end, int rungs) {
        int n = faces.size();
        if (start < 0 || start >= n || end < 0 || end >= n || start == end || faces.get(start) == null || faces.get(end) == null) {
            throw new IllegalArgumentException("start and end must be two different faces");
        }
        int usable = 0;
        for (FaceFeatures f : faces) if (f != null) usable++;
        rungs = Math.max(2, Math.min(rungs, usable));
        double[][] cost = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (faces.get(i) == null || faces.get(j) == null) continue;
                cost[i][j] = cost[j][i] = cost(faces.get(i), faces.get(j));
            }
        }
        int steps = rungs - 1;
        Result kept = solveWithoutRepeats(faces, cost, start, end, steps, colourRule(faces, start, end, steps));
        if (kept != null) return kept;
        Result any = solveWithoutRepeats(faces, cost, start, end, steps, new boolean[steps + 1][n]);
        if (any != null) return new Result(any.rungs, any.stepCosts, true);
        return new Result(new int[]{start, end}, new double[]{cost[start][end]}, false);
    }

    /** Chroma (colourfulness, Oklab ×100) of a face's colour. */
    public static double chroma(FaceFeatures f) {
        return Math.sqrt(f.a * f.a + f.b * f.b);
    }

    /** banned[s][v] for the colour rule: v is too grey for the rung reached after s steps. */
    static boolean[][] colourRule(List<FaceFeatures> faces, int start, int end, int steps) {
        int n = faces.size();
        boolean[][] banned = new boolean[steps + 1][n];
        double c0 = chroma(faces.get(start)), c1 = chroma(faces.get(end));
        for (int s = 1; s < steps; s++) {
            double t = s / (double) steps, expected = c0 + (c1 - c0) * t;
            if (expected < GREY_CHROMA) continue;
            for (int v = 0; v < n; v++) {
                if (faces.get(v) != null && chroma(faces.get(v)) < KEEP_CHROMA * expected) banned[s][v] = true;
            }
        }
        return banned;
    }

    /** The best ladder within {@code banned}, banning more until no block repeats; null when there is none. */
    private static Result solveWithoutRepeats(List<FaceFeatures> faces, double[][] cost, int start, int end, int steps,
                                              boolean[][] banned) {
        for (int attempt = 0; attempt <= faces.size(); attempt++) {
            int[] path = solve(faces, cost, start, end, steps, banned);
            if (path == null) return null;
            int dup = firstRepeat(path);
            if (dup < 0) {
                double[] sc = new double[steps];
                for (int s = 0; s < steps; s++) sc[s] = cost[path[s]][path[s + 1]];
                return new Result(path, sc, false);
            }
            banned[dup][path[dup]] = true;
        }
        return null;
    }

    /** Layered shortest path of exactly {@code steps} steps by squared cost; null when none. */
    private static int[] solve(List<FaceFeatures> faces, double[][] cost, int start, int end, int steps, boolean[][] banned) {
        int n = faces.size();
        double[] best = new double[n];
        Arrays.fill(best, Double.POSITIVE_INFINITY);
        best[start] = 0;
        int[][] from = new int[steps + 1][n];
        for (int s = 1; s <= steps; s++) {
            double[] next = new double[n];
            Arrays.fill(next, Double.POSITIVE_INFINITY);
            for (int v = 0; v < n; v++) {
                if (faces.get(v) == null || banned[s][v]) continue;
                boolean last = s == steps;
                if (last != (v == end)) continue;           // the end only as the last rung
                if (v == start) continue;                   // the start only as the first
                for (int u = 0; u < n; u++) {
                    if (u == v || best[u] == Double.POSITIVE_INFINITY) continue;
                    double c = best[u] + cost[u][v] * cost[u][v];
                    if (c < next[v]) {
                        next[v] = c;
                        from[s][v] = u;
                    }
                }
            }
            best = next;
        }
        if (best[end] == Double.POSITIVE_INFINITY) return null;
        int[] path = new int[steps + 1];
        path[steps] = end;
        for (int s = steps; s > 0; s--) path[s - 1] = from[s][path[s]];
        return path;
    }

    /** The step index of the first rung that repeats an earlier one, or -1. */
    private static int firstRepeat(int[] path) {
        for (int i = 1; i < path.length; i++) {
            for (int j = 0; j < i; j++) if (path[i] == path[j]) return i;
        }
        return -1;
    }
}
