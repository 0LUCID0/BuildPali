package dev.buildpali.core.logic.texture;

import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;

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
 * squares favour even steps. No block is used twice. The cost alone still trades colour evenness for texture (a few
 * look-alikes, then one big jump), so first the smallest largest colour jump any ladder can manage is found and no
 * step may go past {@link #SLACK} times it.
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
    /**
     * How far past the smallest possible largest colour jump a step may go. Measured on five vanilla pairs against a
     * colour-only ladder (straight colour line, nearest block per rung): with 1.25 the largest jump came out 0.88 of
     * that ladder's at about a third of its texture cost; lowering the colour sigma instead (15 to 7) reached only 1.06.
     */
    public static final double SLACK = 1.25;
    /**
     * At most this many blocks go into the search (it compares every pair: with another mod's 5,000 blocks that was
     * 16 million pairs and 20 s). The kept ones are those whose colour goes least out of the way between the two ends
     * (ΔE start→block + ΔE block→end − ΔE start→end), among those the colour rule lets stand on some rung (yellow to
     * blue runs straight through grey, so the nearest to that line are greys the rule leaves out); vanilla's 300
     * building blocks all stay.
     */
    public static final int MAX_CANDIDATES = 600;

    private GradientLadder() {}

    /**
     * Knobs of a ladder. {@code sigmaC}: colour distance worth one unit of cost. {@code slack}: when above 0, no step
     * may jump further in colour than {@code slack} times the smallest largest-jump any ladder of these rungs can
     * manage (found first), so the colour steps stay near even while the cost picks among the blocks that allows.
     */
    public static final class Params {
        public static final Params DEFAULT = new Params(SIGMA_C, SLACK);
        public final double sigmaC;
        public final double slack;

        public Params(double sigmaC, double slack) {
            this.sigmaC = sigmaC;
            this.slack = slack;
        }
    }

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
        return cost(a, b, SIGMA_C);
    }

    /** The colour distance (Oklab ×100) between two faces' colours. */
    public static double colourStep(FaceFeatures a, FaceFeatures b) {
        double dl = a.l - b.l, da = a.a - b.a, db = a.b - b.b;
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    /** {@link #cost(FaceFeatures, FaceFeatures)} with colour distance {@code sigmaC} worth one unit. */
    public static double cost(FaceFeatures a, FaceFeatures b, double sigmaC) {
        double colour = colourStep(a, b) / sigmaC;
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
        return ladder(faces, start, end, rungs, Params.DEFAULT);
    }

    /** As {@link #ladder(List, int, int, int)}, with {@code params}. */
    public static Result ladder(List<FaceFeatures> faces, int start, int end, int rungs, Params params) {
        int n = faces.size();
        if (start < 0 || start >= n || end < 0 || end >= n || start == end || faces.get(start) == null || faces.get(end) == null) {
            throw new IllegalArgumentException("start and end must be two different faces");
        }
        int usable = 0;
        for (FaceFeatures f : faces) if (f != null) usable++;
        if (usable > MAX_CANDIDATES) {
            int want = Math.max(2, Math.min(rungs, usable));
            boolean[] ruled = ruledOut(faces, start, end, want - 1);
            int left = 0;
            for (int i = 0; i < n; i++) if (faces.get(i) != null && !ruled[i]) left++;
            // too few colourful blocks for the rungs would only shorten the ladder: let the greys in instead
            if (left >= want) {
                Result kept = cut(faces, start, end, rungs, params, ruled);
                if (!kept.greyAllowed) return kept;
            }
            // the colourful blocks can't make it: the nearest of all, greys too
            Result any = cut(faces, start, end, rungs, params, null);
            return new Result(any.rungs, any.stepCosts, true);
        }
        rungs = Math.max(2, Math.min(rungs, usable));
        double[][] cost = new double[n][n], colour = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (faces.get(i) == null || faces.get(j) == null) continue;
                cost[i][j] = cost[j][i] = cost(faces.get(i), faces.get(j), params.sigmaC);
                colour[i][j] = colour[j][i] = colourStep(faces.get(i), faces.get(j));
            }
        }
        int steps = rungs - 1;
        Result kept = withLimit(faces, cost, colour, start, end, steps, colourRule(faces, start, end, steps), params.slack);
        if (kept != null) return kept;
        Result any = withLimit(faces, cost, colour, start, end, steps, new boolean[steps + 1][n], params.slack);
        if (any != null) return new Result(any.rungs, any.stepCosts, true);
        return new Result(new int[]{start, end}, new double[]{cost[start][end]}, false);
    }

    /** The ladder over the {@link #MAX_CANDIDATES} faces least out of the way, leaving out {@code skip}; indexes into {@code faces}. */
    private static Result cut(List<FaceFeatures> faces, int start, int end, int rungs, Params params, boolean[] skip) {
        int[] keep = leastDetour(faces, start, end, MAX_CANDIDATES, skip);
        List<FaceFeatures> sub = new ArrayList<FaceFeatures>(keep.length);
        int s0 = -1, e0 = -1;
        for (int i = 0; i < keep.length; i++) {
            sub.add(faces.get(keep[i]));
            if (keep[i] == start) s0 = i;
            if (keep[i] == end) e0 = i;
        }
        Result r = ladder(sub, s0, e0, rungs, params);
        int[] mapped = new int[r.rungs.length];
        for (int i = 0; i < mapped.length; i++) mapped[i] = keep[r.rungs[i]];
        return new Result(mapped, r.stepCosts, r.greyAllowed);
    }

    /** Faces the colour rule leaves out of every middle rung ({@link #colourRule}); start and end never. */
    static boolean[] ruledOut(List<FaceFeatures> faces, int start, int end, int steps) {
        boolean[][] banned = colourRule(faces, start, end, steps);
        boolean[] out = new boolean[faces.size()];
        if (steps < 2) return out;
        for (int v = 0; v < out.length; v++) {
            if (v == start || v == end || faces.get(v) == null) continue;
            boolean all = true;
            for (int s = 1; s < steps && all; s++) all = banned[s][v];
            out[v] = all;
        }
        return out;
    }

    /**
     * The indexes (ascending) of the {@code count} faces whose colour goes least out of the way between start and end,
     * start and end always among them.
     */
    static int[] leastDetour(List<FaceFeatures> faces, int start, int end, int count) {
        return leastDetour(faces, start, end, count, null);
    }

    /** As {@link #leastDetour(List, int, int, int)}, leaving out the faces {@code skip} marks (may be null). */
    static int[] leastDetour(List<FaceFeatures> faces, int start, int end, int count, boolean[] skip) {
        FaceFeatures s = faces.get(start), e = faces.get(end);
        double direct = colourStep(s, e);
        List<double[]> scored = new ArrayList<double[]>();
        for (int i = 0; i < faces.size(); i++) {
            FaceFeatures f = faces.get(i);
            if (f == null || i == start || i == end || (skip != null && skip[i])) continue;
            scored.add(new double[]{colourStep(s, f) + colourStep(f, e) - direct, i});
        }
        scored.sort((x, y) -> Double.compare(x[0], y[0]));
        int take = Math.min(count - 2, scored.size());
        int[] out = new int[take + 2];
        for (int i = 0; i < take; i++) out[i] = (int) scored.get(i)[1];
        out[take] = start;
        out[take + 1] = end;
        Arrays.sort(out);
        return out;
    }

    /** The best ladder within {@code banned} and, with a slack, the colour-jump limit; without the limit if it can't be met. */
    private static Result withLimit(List<FaceFeatures> faces, double[][] cost, double[][] colour, int start, int end, int steps,
                                    boolean[][] banned, double slack) {
        if (slack > 0) {
            double t = bottleneck(faces, colour, start, end, steps, banned);
            if (t < Double.POSITIVE_INFINITY) {
                Result r = solveWithoutRepeats(faces, cost, colour, start, end, steps, copy(banned), t * slack);
                if (r != null) return r;
            }
        }
        return solveWithoutRepeats(faces, cost, colour, start, end, steps, copy(banned), Double.POSITIVE_INFINITY);
    }

    private static boolean[][] copy(boolean[][] m) {
        boolean[][] out = new boolean[m.length][];
        for (int i = 0; i < m.length; i++) out[i] = m[i].clone();
        return out;
    }

    /** The smallest largest colour step of any ladder of exactly {@code steps} steps within {@code banned}; infinite if none. */
    static double bottleneck(List<FaceFeatures> faces, double[][] colour, int start, int end, int steps, boolean[][] banned) {
        int n = faces.size();
        double[] values = new double[n * (n - 1) / 2];
        int k = 0;
        for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) values[k++] = colour[i][j];
        values = Arrays.copyOf(values, k);
        Arrays.sort(values);
        if (k == 0 || !reachable(faces, colour, start, end, steps, banned, values[k - 1])) return Double.POSITIVE_INFINITY;
        int lo = 0, hi = k - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (reachable(faces, colour, start, end, steps, banned, values[mid])) hi = mid;
            else lo = mid + 1;
        }
        return values[lo];
    }

    /** Whether some ladder of exactly {@code steps} steps within {@code banned} keeps every colour step to {@code limit}. */
    private static boolean reachable(List<FaceFeatures> faces, double[][] colour, int start, int end, int steps,
                                     boolean[][] banned, double limit) {
        int n = faces.size();
        boolean[] at = new boolean[n];
        at[start] = true;
        for (int s = 1; s <= steps; s++) {
            boolean[] next = new boolean[n];
            for (int v = 0; v < n; v++) {
                if (faces.get(v) == null || banned[s][v] || v == start || (s == steps) != (v == end)) continue;
                for (int u = 0; u < n; u++) {
                    if (at[u] && u != v && colour[u][v] <= limit) {
                        next[v] = true;
                        break;
                    }
                }
            }
            at = next;
        }
        return at[end];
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
    private static Result solveWithoutRepeats(List<FaceFeatures> faces, double[][] cost, double[][] colour, int start, int end,
                                              int steps, boolean[][] banned, double limit) {
        for (int attempt = 0; attempt <= faces.size(); attempt++) {
            int[] path = solve(faces, cost, colour, start, end, steps, banned, limit);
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

    /** Layered shortest path of exactly {@code steps} steps by squared cost, no colour step past {@code limit}; null when none. */
    private static int[] solve(List<FaceFeatures> faces, double[][] cost, double[][] colour, int start, int end, int steps,
                               boolean[][] banned, double limit) {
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
                    if (u == v || best[u] == Double.POSITIVE_INFINITY || colour[u][v] > limit) continue;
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
