package dev.buildpali.core.logic.edit.terrain;

import java.util.Arrays;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/**
 * The numbers behind surface smoothing, kept apart from the block rules in {@link SurfaceSmoothing}: a signed distance
 * field from occupancy, a Taubin low-pass that leaves planes and broad curves alone, and the cut level that keeps volume.
 * Surface painting reads the same distance field and normals, so both tools see one surface.
 *
 * <p>Parts:
 * <ul>
 *   <li>distance: exact squared Euclidean distance transform (separable, one axis at a time)</li>
 *   <li>3D low-pass: Taubin steps on a field, neighbours across a sharp normal change left out</li>
 *   <li>2D low-pass: the same on column heights, neighbours across a cliff left out</li>
 *   <li>cut level: the shift, within a bound, whose rounding keeps the count closest to the original</li>
 * </ul>
 */
public final class SmoothingField {

    /** Taubin's shrinking step and the slightly larger inflating step that undoes the shrink of broad shapes. */
    static final double LAMBDA = 0.6;
    static final double MU = -0.63;
    /** Neighbours whose smoothed normals differ by more than 30 degrees are on the other side of an edge. */
    static final double EDGE_COS = Math.cos(Math.toRadians(30));

    private static final float INF = 1e20f;

    private SmoothingField() {}

    /** Cell index in an {@code nx * ny * nz} grid, z fastest. */
    public static int index(int x, int y, int z, int ny, int nz) {
        return (x * ny + y) * nz + z;
    }

    /**
     * Signed distance in cells, negative inside: a solid cell touching an open one is -0.5, an open cell touching a
     * solid one is +0.5, so the surface sits at 0. Clamped to {@code [-clamp, clamp]}.
     */
    public static float[] signedDistance(boolean[] solid, int nx, int ny, int nz, float clamp) {
        int n = solid.length;
        float[] toOpen = new float[n];
        float[] toSolid = new float[n];
        for (int i = 0; i < n; i++) {
            toOpen[i] = solid[i] ? INF : 0f;
            toSolid[i] = solid[i] ? 0f : INF;
        }
        squaredDistance(toOpen, nx, ny, nz);
        squaredDistance(toSolid, nx, ny, nz);
        float[] phi = new float[n];
        for (int i = 0; i < n; i++) {
            float d = solid[i] ? -((float) Math.sqrt(toOpen[i]) - 0.5f) : (float) Math.sqrt(toSolid[i]) - 0.5f;
            phi[i] = Math.max(-clamp, Math.min(clamp, d));
        }
        return phi;
    }

    /**
     * Runs {@code body} for each index below {@code count}, on all cores when the grid is large. Each index must write
     * only its own cells, so the result is the same either way.
     */
    static void forEach(int count, int cells, IntConsumer body) {
        if (cells < parallelCells) {
            for (int i = 0; i < count; i++) body.accept(i);
        } else {
            IntStream.range(0, count).parallel().forEach(body);
        }
    }

    /** Grids at least this large spread their sweeps over all cores (tests lower it to compare both paths). */
    static volatile int parallelCells = 32_768;

    /** Replaces each value (0 at targets, INF elsewhere) by the squared distance to the nearest target, axis by axis. */
    private static void squaredDistance(float[] f, int nx, int ny, int nz) {
        int maxLen = Math.max(nx, Math.max(ny, nz));
        int n = f.length;
        forEach(nx, n, x -> {
            float[] line = new float[maxLen], out = new float[maxLen], zb = new float[maxLen + 1];
            int[] v = new int[maxLen];
            for (int y = 0; y < ny; y++) {
                int base = index(x, y, 0, ny, nz);
                for (int z = 0; z < nz; z++) line[z] = f[base + z];
                transform(line, nz, out, v, zb);
                for (int z = 0; z < nz; z++) f[base + z] = out[z];
            }
        });
        forEach(nx, n, x -> {
            float[] line = new float[maxLen], out = new float[maxLen], zb = new float[maxLen + 1];
            int[] v = new int[maxLen];
            for (int z = 0; z < nz; z++) {
                for (int y = 0; y < ny; y++) line[y] = f[index(x, y, z, ny, nz)];
                transform(line, ny, out, v, zb);
                for (int y = 0; y < ny; y++) f[index(x, y, z, ny, nz)] = out[y];
            }
        });
        forEach(ny, n, y -> {
            float[] line = new float[maxLen], out = new float[maxLen], zb = new float[maxLen + 1];
            int[] v = new int[maxLen];
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) line[x] = f[index(x, y, z, ny, nz)];
                transform(line, nx, out, v, zb);
                for (int x = 0; x < nx; x++) f[index(x, y, z, ny, nz)] = out[x];
            }
        });
    }

    /** One-dimensional squared distance transform (lower envelope of parabolas, Felzenszwalb and Huttenlocher). */
    private static void transform(float[] f, int n, float[] d, int[] v, float[] zb) {
        int k = -1;
        for (int q = 0; q < n; q++) {
            if (f[q] >= INF) continue;
            if (k < 0) {
                k = 0;
                v[0] = q;
                zb[0] = -INF;
                zb[1] = INF;
                continue;
            }
            float s;
            while (true) {
                int p = v[k];
                s = ((f[q] + (float) q * q) - (f[p] + (float) p * p)) / (2f * q - 2f * p);
                if (s <= zb[k] && k > 0) k--; else break;
            }
            if (s <= zb[k]) {
                v[k] = q;   // k == 0 and the new parabola is below the old one everywhere
                zb[k] = -INF;
            } else {
                k++;
                v[k] = q;
                zb[k] = s;
            }
            zb[k + 1] = INF;
        }
        if (k < 0) {
            Arrays.fill(d, 0, n, INF);
            return;
        }
        int j = 0;
        for (int q = 0; q < n; q++) {
            while (zb[j + 1] < q) j++;
            float dq = q - v[j];
            d[q] = dq * dq + f[v[j]];
        }
    }

    /** Unit normals (3 floats per cell) of the field after a 3x3x3 box blur, so a lone bump barely tilts them. */
    static float[] blurredNormals(float[] f, int nx, int ny, int nz) {
        return blurredNormals(f, nx, ny, nz, 1);
    }

    /**
     * The same after {@code passes} 3x3x3 box blurs (reach {@code passes} cells): two keep a terrace step from tilting
     * the normal at its edge, which surface painting needs so material edges do not follow the steps.
     */
    public static float[] blurredNormals(float[] f, int nx, int ny, int nz, int passes) {
        float[] a = f.clone();
        float[] b = new float[f.length];
        for (int pass = 0; pass < 3 * Math.max(1, passes); pass++) {
            final int axis = pass % 3;
            final float[] src = a, dst = b;
            forEach(nx, f.length, x -> {
                for (int y = 0; y < ny; y++) {
                    for (int z = 0; z < nz; z++) {
                        float sum = 0;
                        int count = 0;
                        for (int o = -1; o <= 1; o++) {
                            int xx = axis == 0 ? x + o : x, yy = axis == 1 ? y + o : y, zz = axis == 2 ? z + o : z;
                            if (xx < 0 || yy < 0 || zz < 0 || xx >= nx || yy >= ny || zz >= nz) continue;
                            sum += src[index(xx, yy, zz, ny, nz)];
                            count++;
                        }
                        dst[index(x, y, z, ny, nz)] = sum / count;
                    }
                }
            });
            float[] t = a; a = b; b = t;
        }
        final float[] blurred = a;
        float[] normals = new float[f.length * 3];
        forEach(nx, f.length, x -> {
            for (int y = 0; y < ny; y++) {
                for (int z = 0; z < nz; z++) {
                    float gx = blurred[index(Math.min(nx - 1, x + 1), y, z, ny, nz)] - blurred[index(Math.max(0, x - 1), y, z, ny, nz)];
                    float gy = blurred[index(x, Math.min(ny - 1, y + 1), z, ny, nz)] - blurred[index(x, Math.max(0, y - 1), z, ny, nz)];
                    float gz = blurred[index(x, y, Math.min(nz - 1, z + 1), ny, nz)] - blurred[index(x, y, Math.max(0, z - 1), ny, nz)];
                    float len = (float) Math.sqrt(gx * gx + gy * gy + gz * gz);
                    int i = index(x, y, z, ny, nz) * 3;
                    if (len > 1e-6f) {
                        normals[i] = gx / len;
                        normals[i + 1] = gy / len;
                        normals[i + 2] = gz / len;
                    }
                }
            }
        });
        return normals;
    }

    /**
     * The 26-neighbour weighted mean of {@code f} minus {@code f} at cell {@code i}, leaving out neighbours across an
     * edge (normals over 30 degrees apart; a zero normal never excludes).
     */
    static float laplacian3d(float[] f, float[] normals, int x, int y, int z, int nx, int ny, int nz) {
        int i = index(x, y, z, ny, nz);
        float sum = 0, total = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    int xx = x + dx, yy = y + dy, zz = z + dz;
                    if (xx < 0 || yy < 0 || zz < 0 || xx >= nx || yy >= ny || zz >= nz) continue;
                    int j = index(xx, yy, zz, ny, nz);
                    if (!sameSide(normals, i, j)) continue;
                    int dist = dx * dx + dy * dy + dz * dz;
                    float w = dist == 1 ? 1f : dist == 2 ? 0.70710678f : 0.57735027f;
                    sum += w * (f[j] - f[i]);
                    total += w;
                }
            }
        }
        return total == 0 ? 0 : sum / total;
    }

    private static boolean sameSide(float[] normals, int i, int j) {
        float ax = normals[i * 3], ay = normals[i * 3 + 1], az = normals[i * 3 + 2];
        float bx = normals[j * 3], by = normals[j * 3 + 1], bz = normals[j * 3 + 2];
        if ((ax == 0 && ay == 0 && az == 0) || (bx == 0 && by == 0 && bz == 0)) return true;
        return ax * bx + ay * by + az * bz >= EDGE_COS;
    }

    /** {@code pairs} Taubin λ/μ pairs on the {@code active} cells, each step scaled by the cell's strength. */
    static void taubin3d(float[] f, boolean[] active, float[] strength, float[] normals, int nx, int ny, int nz, int pairs) {
        float[] next = new float[f.length];
        for (int step = 0; step < pairs * 2; step++) {
            double k = step % 2 == 0 ? LAMBDA : MU;
            System.arraycopy(f, 0, next, 0, f.length);
            forEach(nx, f.length, x -> {
                for (int y = 0; y < ny; y++) {
                    for (int z = 0; z < nz; z++) {
                        int i = index(x, y, z, ny, nz);
                        if (!active[i]) continue;
                        next[i] = (float) (f[i] + strength[i] * k * laplacian3d(f, normals, x, y, z, nx, ny, nz));
                    }
                }
            });
            System.arraycopy(next, 0, f, 0, f.length);
        }
    }

    /**
     * The 8-neighbour weighted mean of the heights minus the column's own, leaving out columns without a surface and
     * columns across a cliff ({@code edgeRef} heights {@code edgeStep} or more apart).
     */
    static double laplacian2d(double[] h, boolean[] has, int[] edgeRef, int edgeStep, int x, int z, int nx, int nz) {
        int c = x * nz + z;
        double sum = 0, total = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                int xx = x + dx, zz = z + dz;
                if (xx < 0 || zz < 0 || xx >= nx || zz >= nz) continue;
                int n = xx * nz + zz;
                if (!has[n] || Math.abs(edgeRef[n] - edgeRef[c]) >= edgeStep) continue;
                double w = dx == 0 || dz == 0 ? 1.0 : 0.70710678;
                sum += w * (h[n] - h[c]);
                total += w;
            }
        }
        return total == 0 ? 0 : sum / total;
    }

    /** {@code pairs} Taubin λ/μ pairs on the {@code active} columns' heights, each scaled by the column's strength. */
    static void taubin2d(double[] h, boolean[] has, boolean[] active, double[] strength, int[] edgeRef, int edgeStep,
                         int nx, int nz, int pairs) {
        double[] next = new double[h.length];
        for (int step = 0; step < pairs * 2; step++) {
            double k = step % 2 == 0 ? LAMBDA : MU;
            System.arraycopy(h, 0, next, 0, h.length);
            for (int x = 0; x < nx; x++) {
                for (int z = 0; z < nz; z++) {
                    int c = x * nz + z;
                    if (!active[c]) continue;
                    next[c] = h[c] + strength[c] * k * laplacian2d(h, has, edgeRef, edgeStep, x, z, nx, nz);
                }
            }
            System.arraycopy(next, 0, h, 0, h.length);
        }
    }

    /** Candidate shifts in a fixed order: 0, +0.01, -0.01, +0.02 ... up to {@code bound}, so ties go to the smallest. */
    private static double shift(int step) {
        int m = (step + 1) / 2;
        return (step % 2 == 1 ? m : -m) / 100.0;
    }

    /**
     * The shift {@code t} within {@code ±bound} for which the count of {@code values[i] < t} over {@code cells} is
     * closest to {@code target}.
     */
    static double cutLevel(float[] values, int[] cells, int count, int target, double bound) {
        float[] sorted = new float[count];
        for (int k = 0; k < count; k++) sorted[k] = values[cells[k]];
        Arrays.sort(sorted);
        double best = 0;
        long bestGap = Long.MAX_VALUE;
        int steps = (int) Math.round(bound * 100) * 2;
        for (int s = 0; s <= steps; s++) {
            double t = shift(s);
            int below = lowerBound(sorted, (float) t);
            long gap = Math.abs((long) below - target);
            if (gap < bestGap) { bestGap = gap; best = t; }
        }
        return best;
    }

    private static int lowerBound(float[] sorted, float t) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] < t) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    /**
     * The shift {@code c} within {@code ±bound} for which the sum of {@code round(h + c)} over the {@code active}
     * columns is closest to {@code target}.
     */
    static double heightShift(double[] h, boolean[] active, long target, double bound) {
        double best = 0;
        long bestGap = Long.MAX_VALUE;
        int steps = (int) Math.round(bound * 100) * 2;
        for (int s = 0; s <= steps; s++) {
            double c = shift(s);
            long sum = 0;
            for (int i = 0; i < h.length; i++) if (active[i]) sum += Math.round(h[i] + c);
            long gap = Math.abs(sum - target);
            if (gap < bestGap) { bestGap = gap; best = c; }
        }
        return best;
    }
}
