package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

/**
 * Axiom's modelling surfaces, through clicked control points:
 * <ul>
 *   <li><b>flat</b> — the plane that fits the points best, filled over their outline (convex hull);</li>
 *   <li><b>smart</b> — a smooth sheet through every point: a thin-plate spline height over that
 *       plane, filled over the same outline;</li>
 *   <li><b>bezier</b> — a Bézier patch with the points as its control net (rows of the grid in the
 *       order clicked), passing through the corners;</li>
 *   <li><b>catmull</b> — a Catmull-Rom patch through every point of the grid.</li>
 * </ul>
 * The grid surfaces need a points count that makes a grid of at least 2×2 (4, 6, 8, 9, ...);
 * any other count falls back to smart. {@code thickness} blocks are laid along the surface's
 * normal.
 */
public final class SurfaceGenerator {

    /** The most sample points one surface takes. */
    private static final int MAX_SAMPLES = 4_000_000;

    private SurfaceGenerator() {}

    /** The surface's blocks; null when there are more than {@code limit}, or it is too large to sample. */
    public static Set<BlockPos3i> generate(String type, List<BlockPos3i> points, int thickness, int limit) {
        if (points == null || points.size() < 3) return Collections.emptySet();
        String t = type == null ? "smart" : type.trim().toLowerCase(Locale.ROOT);
        int[] grid = grid(points.size());
        if (("bezier".equals(t) || "catmull".equals(t) || "catmull-rom".equals(t)) && grid != null) {
            return patch(points, grid[0], grid[1], "bezier".equals(t), Math.max(1, thickness), limit);
        }
        return planar(points, "flat".equals(t), Math.max(1, thickness), limit);
    }

    /** rows × cols with rows as close to √n as divides it, both ≥ 2; null when n isn't a grid. */
    static int[] grid(int n) {
        for (int rows = (int) Math.floor(Math.sqrt(n)); rows >= 2; rows--) {
            if (n % rows == 0 && n / rows >= 2) return new int[]{rows, n / rows};
        }
        return null;
    }

    // ------------------------------------------------------------------ flat and smart

    private static Set<BlockPos3i> planar(List<BlockPos3i> points, boolean flat, int thickness, int limit) {
        int n = points.size();
        double[] c = new double[3];
        for (BlockPos3i p : points) { c[0] += p.getX() + 0.5; c[1] += p.getY() + 0.5; c[2] += p.getZ() + 0.5; }
        c[0] /= n; c[1] /= n; c[2] /= n;
        double[][] cov = new double[3][3];
        for (BlockPos3i p : points) {
            double[] d = {p.getX() + 0.5 - c[0], p.getY() + 0.5 - c[1], p.getZ() + 0.5 - c[2]};
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) cov[i][j] += d[i] * d[j];
        }
        double[][] axes = eigenvectors(cov);   // columns, by eigenvalue, largest first
        double[] u = column(axes, 0), v = column(axes, 1), w = column(axes, 2);
        double[] pu = new double[n], pv = new double[n], pw = new double[n];
        for (int i = 0; i < n; i++) {
            BlockPos3i p = points.get(i);
            double[] d = {p.getX() + 0.5 - c[0], p.getY() + 0.5 - c[1], p.getZ() + 0.5 - c[2]};
            pu[i] = dot(d, u); pv[i] = dot(d, v); pw[i] = dot(d, w);
        }
        double[][] hull = convexHull(pu, pv);
        if (hull.length < 3) return Collections.emptySet();
        double[] spline = flat ? null : thinPlate(pu, pv, pw);
        double minU = Double.MAX_VALUE, maxU = -Double.MAX_VALUE, minV = Double.MAX_VALUE, maxV = -Double.MAX_VALUE;
        for (double[] h : hull) { minU = Math.min(minU, h[0]); maxU = Math.max(maxU, h[0]); minV = Math.min(minV, h[1]); maxV = Math.max(maxV, h[1]); }
        double step = 0.35;
        Set<BlockPos3i> out = new LinkedHashSet<BlockPos3i>();
        long samples = (long) ((maxU - minU) / step + 1) * (long) ((maxV - minV) / step + 1) * thickness;
        if (samples < 0 || samples > MAX_SAMPLES) return null;
        for (double a = minU; a <= maxU + 1e-9; a += step) {
            if (out.size() > limit) return null;
            for (double b = minV; b <= maxV + 1e-9; b += step) {
                if (!inside(hull, a, b)) continue;
                double h = spline == null ? 0 : evalThinPlate(spline, pu, pv, a, b);
                for (int k = 0; k < thickness; k++) {
                    double off = h + k - (thickness - 1) / 2.0;
                    out.add(voxel(c[0] + a * u[0] + b * v[0] + off * w[0], c[1] + a * u[1] + b * v[1] + off * w[1],
                        c[2] + a * u[2] + b * v[2] + off * w[2]));
                }
            }
        }
        return out;
    }

    /** Thin-plate spline through (u, v) -> w: the n weights, then a0, a1, a2. */
    private static double[] thinPlate(double[] u, double[] v, double[] w) {
        int n = u.length, m = n + 3;
        double[][] a = new double[m][m + 1];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) a[i][j] = phi(Math.hypot(u[i] - u[j], v[i] - v[j]));
            a[i][n] = 1; a[i][n + 1] = u[i]; a[i][n + 2] = v[i];
            a[n][i] = 1; a[n + 1][i] = u[i]; a[n + 2][i] = v[i];
            a[i][m] = w[i];
        }
        return solve(a);
    }

    private static double evalThinPlate(double[] s, double[] u, double[] v, double a, double b) {
        int n = u.length;
        double f = s[n] + s[n + 1] * a + s[n + 2] * b;
        for (int i = 0; i < n; i++) f += s[i] * phi(Math.hypot(a - u[i], b - v[i]));
        return f;
    }

    private static double phi(double r) {
        return r < 1e-12 ? 0 : r * r * Math.log(r);
    }

    /** Gaussian elimination with partial pivoting on an augmented matrix; zeros where singular. */
    private static double[] solve(double[][] a) {
        int m = a.length;
        for (int col = 0; col < m; col++) {
            int piv = col;
            for (int r = col + 1; r < m; r++) if (Math.abs(a[r][col]) > Math.abs(a[piv][col])) piv = r;
            double[] tmp = a[col]; a[col] = a[piv]; a[piv] = tmp;
            if (Math.abs(a[col][col]) < 1e-12) continue;
            for (int r = 0; r < m; r++) {
                if (r == col) continue;
                double f = a[r][col] / a[col][col];
                for (int k = col; k <= m; k++) a[r][k] -= f * a[col][k];
            }
        }
        double[] x = new double[m];
        for (int i = 0; i < m; i++) x[i] = Math.abs(a[i][i]) < 1e-12 ? 0 : a[i][m] / a[i][i];
        return x;
    }

    /** Andrew's monotone chain, counter-clockwise; duplicate points collapse. */
    static double[][] convexHull(double[] u, double[] v) {
        int n = u.length;
        double[][] p = new double[n][];
        for (int i = 0; i < n; i++) p[i] = new double[]{u[i], v[i]};
        Arrays.sort(p, (a, b) -> a[0] != b[0] ? Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
        double[][] h = new double[2 * n][];
        int k = 0;
        for (int i = 0; i < n; i++) {
            while (k >= 2 && cross(h[k - 2], h[k - 1], p[i]) <= 1e-9) k--;
            h[k++] = p[i];
        }
        for (int i = n - 2, lo = k + 1; i >= 0; i--) {
            while (k >= lo && cross(h[k - 2], h[k - 1], p[i]) <= 1e-9) k--;
            h[k++] = p[i];
        }
        return Arrays.copyOf(h, Math.max(0, k - 1));
    }

    private static double cross(double[] o, double[] a, double[] b) {
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
    }

    /** Inside (or on) a counter-clockwise convex polygon. */
    private static boolean inside(double[][] hull, double a, double b) {
        double[] q = {a, b};
        for (int i = 0; i < hull.length; i++) {
            if (cross(hull[i], hull[(i + 1) % hull.length], q) < -1e-6) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ Bézier and Catmull-Rom patches

    private static Set<BlockPos3i> patch(List<BlockPos3i> points, int rows, int cols, boolean bezier, int thickness, int limit) {
        double[][][] net = new double[rows][cols][];
        double span = 0;
        for (int r = 0; r < rows; r++) {
            for (int q = 0; q < cols; q++) {
                BlockPos3i p = points.get(r * cols + q);
                net[r][q] = new double[]{p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5};
                if (q > 0) span = Math.max(span, dist(net[r][q], net[r][q - 1]) * (cols - 1));
                if (r > 0) span = Math.max(span, dist(net[r][q], net[r - 1][q]) * (rows - 1));
            }
        }
        int steps = (int) Math.min(2000, Math.ceil(span * 3) + 2);
        Set<BlockPos3i> out = new LinkedHashSet<BlockPos3i>();
        if ((long) steps * steps * thickness > MAX_SAMPLES) return null;
        double e = 1.0 / steps;
        for (int i = 0; i <= steps; i++) {
            if (out.size() > limit) return null;
            for (int j = 0; j <= steps; j++) {
                double s = (double) i / steps, t = (double) j / steps;
                double[] p = bezier ? bezierAt(net, s, t) : catmullAt(net, s, t);
                if (thickness == 1) {
                    out.add(voxel(p[0], p[1], p[2]));
                    continue;
                }
                double[] ds = sub(bezier ? bezierAt(net, Math.min(1, s + e), t) : catmullAt(net, Math.min(1, s + e), t),
                    bezier ? bezierAt(net, Math.max(0, s - e), t) : catmullAt(net, Math.max(0, s - e), t));
                double[] dt = sub(bezier ? bezierAt(net, s, Math.min(1, t + e)) : catmullAt(net, s, Math.min(1, t + e)),
                    bezier ? bezierAt(net, s, Math.max(0, t - e)) : catmullAt(net, s, Math.max(0, t - e)));
                double[] nrm = normalize(crossV(ds, dt));
                for (int k = 0; k < thickness; k++) {
                    double off = k - (thickness - 1) / 2.0;
                    out.add(voxel(p[0] + off * nrm[0], p[1] + off * nrm[1], p[2] + off * nrm[2]));
                }
            }
        }
        return out;
    }

    private static double[] bezierAt(double[][][] net, double s, double t) {
        int rows = net.length, cols = net[0].length;
        double[] p = new double[3];
        for (int r = 0; r < rows; r++) {
            double br = bernstein(r, rows - 1, s);
            for (int q = 0; q < cols; q++) {
                double b = br * bernstein(q, cols - 1, t);
                for (int k = 0; k < 3; k++) p[k] += b * net[r][q][k];
            }
        }
        return p;
    }

    private static double bernstein(int i, int n, double x) {
        return binomial(n, i) * Math.pow(x, i) * Math.pow(1 - x, n - i);
    }

    private static double binomial(int n, int k) {
        double r = 1;
        for (int i = 1; i <= k; i++) r = r * (n - k + i) / i;
        return r;
    }

    /** Uniform Catmull-Rom across the rows, then across the columns (ends clamped): through every point. */
    private static double[] catmullAt(double[][][] net, double s, double t) {
        int rows = net.length, cols = net[0].length;
        double[][] col = new double[rows][];
        for (int r = 0; r < rows; r++) col[r] = catmull1(net[r], t);
        return catmull1(col, s);
    }

    private static double[] catmull1(double[][] pts, double x) {
        int n = pts.length;
        double f = x * (n - 1);
        int i = Math.min(n - 2, (int) Math.floor(f));
        double t = f - i;
        double[] p0 = pts[Math.max(0, i - 1)], p1 = pts[i], p2 = pts[i + 1], p3 = pts[Math.min(n - 1, i + 2)];
        double t2 = t * t, t3 = t2 * t;
        double[] out = new double[3];
        for (int k = 0; k < 3; k++) {
            out[k] = 0.5 * (2 * p1[k] + (-p0[k] + p2[k]) * t + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t2
                + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * t3);
        }
        return out;
    }

    // ------------------------------------------------------------------ vectors

    private static BlockPos3i voxel(double x, double y, double z) {
        return BlockPos3i.of((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] crossV(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double[] normalize(double[] a) {
        double l = Math.sqrt(dot(a, a));
        return l < 1e-12 ? new double[]{0, 1, 0} : new double[]{a[0] / l, a[1] / l, a[2] / l};
    }

    private static double dist(double[] a, double[] b) {
        double[] d = sub(a, b);
        return Math.sqrt(dot(d, d));
    }

    private static double[] column(double[][] m, int c) {
        return new double[]{m[0][c], m[1][c], m[2][c]};
    }

    /** Eigenvectors (as columns) of a symmetric 3×3 by Jacobi rotations, sorted by eigenvalue, largest first. */
    static double[][] eigenvectors(double[][] sym) {
        double[][] a = new double[3][3], vec = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
        for (int i = 0; i < 3; i++) a[i] = sym[i].clone();
        for (int sweep = 0; sweep < 50; sweep++) {
            double off = Math.abs(a[0][1]) + Math.abs(a[0][2]) + Math.abs(a[1][2]);
            if (off < 1e-12) break;
            for (int p = 0; p < 2; p++) {
                for (int q = p + 1; q < 3; q++) {
                    if (Math.abs(a[p][q]) < 1e-15) continue;
                    double theta = (a[q][q] - a[p][p]) / (2 * a[p][q]);
                    double t = Math.signum(theta) / (Math.abs(theta) + Math.sqrt(theta * theta + 1));
                    if (theta == 0) t = 1;
                    double cs = 1 / Math.sqrt(t * t + 1), sn = t * cs;
                    for (int k = 0; k < 3; k++) {   // A = J^T A J
                        double akp = a[k][p], akq = a[k][q];
                        a[k][p] = cs * akp - sn * akq;
                        a[k][q] = sn * akp + cs * akq;
                    }
                    for (int k = 0; k < 3; k++) {
                        double apk = a[p][k], aqk = a[q][k];
                        a[p][k] = cs * apk - sn * aqk;
                        a[q][k] = sn * apk + cs * aqk;
                    }
                    for (int k = 0; k < 3; k++) {
                        double vkp = vec[k][p], vkq = vec[k][q];
                        vec[k][p] = cs * vkp - sn * vkq;
                        vec[k][q] = sn * vkp + cs * vkq;
                    }
                }
            }
        }
        final double[] ev = {a[0][0], a[1][1], a[2][2]};
        List<Integer> order = new ArrayList<Integer>(Arrays.asList(0, 1, 2));
        Collections.sort(order, (x, y) -> Double.compare(ev[y], ev[x]));
        double[][] out = new double[3][3];
        for (int c = 0; c < 3; c++) for (int r = 0; r < 3; r++) out[r][c] = vec[r][order.get(c)];
        return out;
    }
}
