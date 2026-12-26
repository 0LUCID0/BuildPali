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
    private static final float LAMBDA_F = (float) LAMBDA;
    private static final float MU_F = (float) MU;
    /** Neighbours whose smoothed normals differ by more than 30 degrees are on the other side of an edge. */
    static final double EDGE_COS = Math.cos(Math.toRadians(30));
    private static final float EDGE_COS_F = (float) EDGE_COS;

    private static final float W_FACE = 1f;
    private static final float W_EDGE = 0.70710678f;
    private static final float W_CORNER = 0.57735027f;

    /** Fixed (dx, dy, dz) offsets and weights matching laplacian3d iteration order (26 neighbours, index 0..25). */
    private static final int[] OFF_DX = new int[26];
    private static final int[] OFF_DY = new int[26];
    private static final int[] OFF_DZ = new int[26];
    private static final float[] OFF_W = new float[26];

    static {
        int b = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    OFF_DX[b] = dx;
                    OFF_DY[b] = dy;
                    OFF_DZ[b] = dz;
                    int dist = dx * dx + dy * dy + dz * dz;
                    OFF_W[b] = dist == 1 ? W_FACE : dist == 2 ? W_EDGE : W_CORNER;
                    b++;
                }
            }
        }
    }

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
        signedDistanceInto(solid, nx, ny, nz, clamp, toOpen, toSolid);
        return toOpen;
    }

    /** Writes {@link #signedDistance} into {@code out}, using {@code scratch} (length >= {@code nx * ny * nz}) as work space. */
    static void signedDistanceInto(boolean[] solid, int nx, int ny, int nz, float clamp, float[] out, float[] scratch) {
        int n = nx * ny * nz;
        for (int i = 0; i < n; i++) {
            out[i] = solid[i] ? INF : 0f;
            scratch[i] = solid[i] ? 0f : INF;
        }
        squaredDistance(out, nx, ny, nz);
        squaredDistance(scratch, nx, ny, nz);
        for (int i = 0; i < n; i++) {
            float d = solid[i] ? -((float) Math.sqrt(out[i]) - 0.5f) : (float) Math.sqrt(scratch[i]) - 0.5f;
            out[i] = Math.max(-clamp, Math.min(clamp, d));
        }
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

    private static final class Scratch {
        float[] line;
        float[] out;
        float[] zb;
        int[] v;
        float[] slab;

        void ensure(int maxLen, int slabLen) {
            if (line == null || line.length < maxLen) {
                line = new float[maxLen];
                out = new float[maxLen];
                zb = new float[maxLen + 1];
                v = new int[maxLen];
            }
            if (slabLen > 0 && (slab == null || slab.length < slabLen)) {
                slab = new float[slabLen];
            }
        }
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    /** Replaces each value (0 at targets, INF elsewhere) by the squared distance to the nearest target, axis by axis. */
    private static void squaredDistance(float[] f, int nx, int ny, int nz) {
        final int maxLen = Math.max(nx, Math.max(ny, nz));
        final int n = nx * ny * nz;
        final int nyNz = ny * nz;
        forEach(nx, n, x -> {
            Scratch sc = SCRATCH.get();
            sc.ensure(maxLen, 0);
            float[] line = sc.line, out = sc.out, zb = sc.zb;
            int[] v = sc.v;
            int base = x * nyNz;
            for (int y = 0; y < ny; y++, base += nz) {
                System.arraycopy(f, base, line, 0, nz);
                transform(line, nz, out, v, zb);
                System.arraycopy(out, 0, f, base, nz);
            }
        });
        forEach(nx, n, x -> {
            int slabNeed = nyNz <= 32_768 ? nyNz : 0;
            Scratch sc = SCRATCH.get();
            sc.ensure(maxLen, slabNeed);
            float[] line = sc.line, out = sc.out, zb = sc.zb;
            int[] v = sc.v;
            int xBase = x * nyNz;
            // For normal grids (e.g. 81*25 = 8 KiB) copy the x-slice into L1 once instead of strided writes into f.
            if (slabNeed > 0) {
                float[] slab = sc.slab;
                System.arraycopy(f, xBase, slab, 0, nyNz);
                for (int z = 0; z < nz; z++) {
                    int idx = z;
                    for (int y = 0; y < ny; y++, idx += nz) line[y] = slab[idx];
                    transform(line, ny, out, v, zb);
                    idx = z;
                    for (int y = 0; y < ny; y++, idx += nz) slab[idx] = out[y];
                }
                System.arraycopy(slab, 0, f, xBase, nyNz);
            } else {
                for (int z = 0; z < nz; z++) {
                    int idx = xBase + z;
                    for (int y = 0; y < ny; y++, idx += nz) line[y] = f[idx];
                    transform(line, ny, out, v, zb);
                    idx = xBase + z;
                    for (int y = 0; y < ny; y++, idx += nz) f[idx] = out[y];
                }
            }
        });
        forEach(ny, n, y -> {
            int tileZ = Math.min(16, nz);
            int tileLen = nx * tileZ;
            Scratch sc = SCRATCH.get();
            sc.ensure(maxLen, tileLen);
            float[] line = sc.line, out = sc.out, zb = sc.zb, tile = sc.slab;
            int[] v = sc.v;
            int yOff = y * nz;
            for (int z0 = 0; z0 < nz; z0 += tileZ) {
                int zLen = Math.min(tileZ, nz - z0);
                for (int x = 0; x < nx; x++) {
                    System.arraycopy(f, x * nyNz + yOff + z0, tile, x * zLen, zLen);
                }
                for (int dz = 0; dz < zLen; dz++) {
                    int tIdx = dz;
                    for (int x = 0; x < nx; x++, tIdx += zLen) line[x] = tile[tIdx];
                    transform(line, nx, out, v, zb);
                    tIdx = dz;
                    for (int x = 0; x < nx; x++, tIdx += zLen) tile[tIdx] = out[x];
                }
                for (int x = 0; x < nx; x++) {
                    System.arraycopy(tile, x * zLen, f, x * nyNz + yOff + z0, zLen);
                }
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
        float[] a = new float[f.length];
        float[] b = new float[f.length];
        float[] normals = new float[f.length * 3];
        blurredNormalsInto(f, nx, ny, nz, passes, normals, a, b);
        return normals;
    }

    /** Writes {@link #blurredNormals} into {@code normals} using {@code a} and {@code b} (length >= {@code nx * ny * nz}) as scratch. */
    static void blurredNormalsInto(float[] f, int nx, int ny, int nz, int passes, float[] normals, float[] a, float[] b) {
        final int n = nx * ny * nz;
        System.arraycopy(f, 0, a, 0, n);
        int totalPasses = Math.max(1, passes);
        final int nyNz = ny * nz;
        for (int p = 0; p < totalPasses; p++) {
            final float[] xSrc = a, xDst = b;
            forEach(nx, n, x -> {
                int base = x * nyNz;
                if (x > 0 && x + 1 < nx) {
                    int baseM = base - nyNz;
                    int baseP = base + nyNz;
                    for (int idx = 0; idx < nyNz; idx++) {
                        xDst[base + idx] = (xSrc[base + idx] + xSrc[baseM + idx] + xSrc[baseP + idx]) * (1f / 3f);
                    }
                } else if (nx == 1) {
                    System.arraycopy(xSrc, base, xDst, base, nyNz);
                } else {
                    int nb = x == 0 ? base + nyNz : base - nyNz;
                    for (int idx = 0; idx < nyNz; idx++) {
                        xDst[base + idx] = (xSrc[base + idx] + xSrc[nb + idx]) * 0.5f;
                    }
                }
            });
            // Fuse Y and Z blur passes per X-slice so each slice stays resident in L1 cache.
            final float[] yzSrc = b, yzDst = a;
            forEach(nx, n, x -> {
                int xBase = x * nyNz;
                float[] tmp = null;
                if (nyNz <= 32_768) {
                    Scratch sc = SCRATCH.get();
                    sc.ensure(1, nyNz);
                    tmp = sc.slab;
                }
                if (tmp != null) {
                    if (ny == 1) {
                        System.arraycopy(yzSrc, xBase, tmp, 0, nz);
                    } else {
                        for (int z = 0; z < nz; z++) {
                            tmp[z] = (yzSrc[xBase + z] + yzSrc[xBase + nz + z]) * 0.5f;
                        }
                        for (int y = 1; y < ny - 1; y++) {
                            int yOff = y * nz;
                            int sBase = xBase + yOff;
                            int sM = sBase - nz;
                            int sP = sBase + nz;
                            for (int z = 0; z < nz; z++) {
                                tmp[yOff + z] = (yzSrc[sBase + z] + yzSrc[sM + z] + yzSrc[sP + z]) * (1f / 3f);
                            }
                        }
                        int lastOff = (ny - 1) * nz;
                        int lastSrc = xBase + lastOff;
                        for (int z = 0; z < nz; z++) {
                            tmp[lastOff + z] = (yzSrc[lastSrc + z] + yzSrc[lastSrc - nz + z]) * 0.5f;
                        }
                    }
                    for (int y = 0; y < ny; y++) {
                        int yOff = y * nz;
                        int dBase = xBase + yOff;
                        if (nz == 1) {
                            yzDst[dBase] = tmp[yOff];
                        } else {
                            yzDst[dBase] = (tmp[yOff] + tmp[yOff + 1]) * 0.5f;
                            for (int z = 1; z < nz - 1; z++) {
                                yzDst[dBase + z] = (tmp[yOff + z - 1] + tmp[yOff + z] + tmp[yOff + z + 1]) * (1f / 3f);
                            }
                            yzDst[dBase + nz - 1] = (tmp[yOff + nz - 2] + tmp[yOff + nz - 1]) * 0.5f;
                        }
                    }
                } else {
                    if (ny == 1) {
                        System.arraycopy(yzSrc, xBase, yzDst, xBase, nz);
                    } else {
                        for (int z = 0; z < nz; z++) {
                            yzDst[xBase + z] = (yzSrc[xBase + z] + yzSrc[xBase + nz + z]) * 0.5f;
                        }
                        for (int y = 1; y < ny - 1; y++) {
                            int yBase = xBase + y * nz;
                            int yM = yBase - nz;
                            int yP = yBase + nz;
                            for (int z = 0; z < nz; z++) {
                                yzDst[yBase + z] = (yzSrc[yBase + z] + yzSrc[yM + z] + yzSrc[yP + z]) * (1f / 3f);
                            }
                        }
                        int lastBase = xBase + (ny - 1) * nz;
                        for (int z = 0; z < nz; z++) {
                            yzDst[lastBase + z] = (yzSrc[lastBase + z] + yzSrc[lastBase - nz + z]) * 0.5f;
                        }
                    }
                    for (int y = 0; y < ny; y++) {
                        int yBase = xBase + y * nz;
                        if (nz == 1) {
                            continue;
                        }
                        float prev = yzDst[yBase];
                        float curr = yzDst[yBase + 1];
                        yzDst[yBase] = (prev + curr) * 0.5f;
                        for (int z = 1; z < nz - 1; z++) {
                            float next = yzDst[yBase + z + 1];
                            yzDst[yBase + z] = (prev + curr + next) * (1f / 3f);
                            prev = curr;
                            curr = next;
                        }
                        yzDst[yBase + nz - 1] = (prev + curr) * 0.5f;
                    }
                }
            });
        }
        final float[] blurred = a;
        forEach(nx, n, x -> {
            int xm = Math.max(0, x - 1) * nyNz;
            int xp = Math.min(nx - 1, x + 1) * nyNz;
            int xBase = x * nyNz;
            for (int y = 0; y < ny; y++) {
                int yOff = y * nz;
                int xpRow = xp + yOff;
                int xmRow = xm + yOff;
                int ymRow = xBase + Math.max(0, y - 1) * nz;
                int ypRow = xBase + Math.min(ny - 1, y + 1) * nz;
                int row = xBase + yOff;
                for (int z = 0; z < nz; z++) {
                    float gx = blurred[xpRow + z] - blurred[xmRow + z];
                    float gy = blurred[ypRow + z] - blurred[ymRow + z];
                    int zm = z > 0 ? z - 1 : 0;
                    int zp = z + 1 < nz ? z + 1 : nz - 1;
                    float gz = blurred[row + zp] - blurred[row + zm];
                    float lenSq = gx * gx + gy * gy + gz * gz;
                    int i = (row + z) * 3;
                    if (lenSq > 1e-12f) {
                        float inv = 1f / (float) Math.sqrt(lenSq);
                        normals[i] = gx * inv;
                        normals[i + 1] = gy * inv;
                        normals[i + 2] = gz * inv;
                    } else {
                        normals[i] = 0f;
                        normals[i + 1] = 0f;
                        normals[i + 2] = 0f;
                    }
                }
            }
        });
    }

    /**
     * The 26-neighbour weighted mean of {@code f} minus {@code f} at cell {@code i}, leaving out neighbours across an
     * edge (normals over 30 degrees apart; a zero normal never excludes).
     */
    static float laplacian3d(float[] f, float[] normals, int x, int y, int z, int nx, int ny, int nz) {
        final int nyNz = ny * nz;
        final int i = x * nyNz + y * nz + z;
        final int i3 = i * 3;
        final float ax = normals[i3], ay = normals[i3 + 1], az = normals[i3 + 2];
        final boolean aZero = (ax == 0 && ay == 0 && az == 0);
        final float fi = f[i];
        float sum = 0, total = 0;
        int dxMin = x > 0 ? -1 : 0, dxMax = x + 1 < nx ? 1 : 0;
        int dyMin = y > 0 ? -1 : 0, dyMax = y + 1 < ny ? 1 : 0;
        int dzMin = z > 0 ? -1 : 0, dzMax = z + 1 < nz ? 1 : 0;
        for (int dx = dxMin; dx <= dxMax; dx++) {
            int dxSq = dx * dx;
            int xOff = (x + dx) * nyNz;
            for (int dy = dyMin; dy <= dyMax; dy++) {
                int dxySq = dxSq + dy * dy;
                int xyOff = xOff + (y + dy) * nz;
                for (int dz = dzMin; dz <= dzMax; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    int j = xyOff + z + dz;
                    if (!aZero) {
                        int j3 = j * 3;
                        float bx = normals[j3], by = normals[j3 + 1], bz = normals[j3 + 2];
                        if ((bx != 0 || by != 0 || bz != 0) && ax * bx + ay * by + az * bz < EDGE_COS_F) continue;
                    }
                    int dist = dxySq + dz * dz;
                    float w = dist == 1 ? W_FACE : dist == 2 ? W_EDGE : W_CORNER;
                    sum += w * (f[j] - fi);
                    total += w;
                }
            }
        }
        return total == 0 ? 0 : sum / total;
    }

    /** {@code pairs} Taubin λ/μ pairs on the {@code active} cells, each step scaled by the cell's strength. */
    static void taubin3d(float[] f, boolean[] active, float[] strength, float[] normals, int nx, int ny, int nz, int pairs) {
        int count = 0;
        for (boolean a : active) if (a) count++;
        int[] list = new int[count];
        int k = 0;
        for (int i = 0; i < active.length; i++) if (active[i]) list[k++] = i;
        taubin3d(f, list, count, strength, normals, nx, ny, nz, pairs);
    }

    /** {@code pairs} Taubin λ/μ pairs over the indexed {@code activeList[0..activeCount)}, swapping buffers in place. */
    static void taubin3d(float[] f, int[] activeList, int activeCount, float[] strength, float[] normals,
                         int nx, int ny, int nz, int pairs) {
        taubin3d(f, activeList, activeCount, strength, normals, nx, ny, nz, pairs, f.clone());
    }

    /** Same as {@link #taubin3d(float[], int[], int, float[], float[], int, int, int, int)}, reusing {@code dst} (length >= {@code nx * ny * nz}). */
    static void taubin3d(float[] f, int[] activeList, int activeCount, float[] strength, float[] normals,
                         int nx, int ny, int nz, int pairs, float[] dst) {
        taubin3d(f, activeList, activeCount, strength, normals, nx, ny, nz, pairs, dst,
            new int[activeCount], new float[activeCount]);
    }

    /** Same as above, also reusing {@code masks} and {@code invTotals} (length >= {@code activeCount}). */
    static void taubin3d(float[] f, int[] activeList, int activeCount, float[] strength, float[] normals,
                         int nx, int ny, int nz, int pairs, float[] dst, int[] masks, float[] invTotals) {
        if (activeCount == 0 || pairs <= 0) return;
        final int n = nx * ny * nz;
        final int nyNz = ny * nz;
        if (dst != f) System.arraycopy(f, 0, dst, 0, n);
        // Precompute the 26-bit compatible-neighbour mask and inverse weight sum once per cell across all pairs * 2 steps.
        final int[] relOff = new int[26];
        for (int b = 0; b < 26; b++) {
            relOff[b] = OFF_DX[b] * nyNz + OFF_DY[b] * nz + OFF_DZ[b];
        }
        forEach(activeCount, activeCount * 8, idx -> {
            int i = activeList[idx];
            int x = i / nyNz;
            int rem = i - x * nyNz;
            int y = rem / nz;
            int z = rem - y * nz;
            int i3 = i * 3;
            float ax = normals[i3], ay = normals[i3 + 1], az = normals[i3 + 2];
            boolean aZero = (ax == 0f && ay == 0f && az == 0f);
            int mask = 0;
            float total = 0f;
            if (x > 0 && x + 1 < nx && y > 0 && y + 1 < ny && z > 0 && z + 1 < nz) {
                for (int b = 0; b < 26; b++) {
                    if (!aZero) {
                        int j3 = (i + relOff[b]) * 3;
                        float bx = normals[j3], by = normals[j3 + 1], bz = normals[j3 + 2];
                        if ((bx != 0f || by != 0f || bz != 0f) && ax * bx + ay * by + az * bz < EDGE_COS_F) continue;
                    }
                    mask |= 1 << b;
                    total += OFF_W[b];
                }
            } else {
                for (int b = 0; b < 26; b++) {
                    int xx = x + OFF_DX[b], yy = y + OFF_DY[b], zz = z + OFF_DZ[b];
                    if (xx < 0 || xx >= nx || yy < 0 || yy >= ny || zz < 0 || zz >= nz) continue;
                    if (!aZero) {
                        int j3 = (i + relOff[b]) * 3;
                        float bx = normals[j3], by = normals[j3 + 1], bz = normals[j3 + 2];
                        if ((bx != 0f || by != 0f || bz != 0f) && ax * bx + ay * by + az * bz < EDGE_COS_F) continue;
                    }
                    mask |= 1 << b;
                    total += OFF_W[b];
                }
            }
            masks[idx] = mask;
            invTotals[idx] = total == 0f ? 0f : 1f / total;
        });
        float[] src = f;
        for (int step = 0; step < pairs * 2; step++) {
            final float k = step % 2 == 0 ? LAMBDA_F : MU_F;
            final float[] read = src;
            final float[] write = dst;
            forEach(activeCount, activeCount * 8, idx -> {
                int i = activeList[idx];
                int m = masks[idx];
                float inv = invTotals[idx];
                if (inv == 0f) {
                    write[i] = read[i];
                    return;
                }
                float fi = read[i];
                float sum = 0f;
                while (m != 0) {
                    int b = Integer.numberOfTrailingZeros(m);
                    m &= m - 1;
                    sum += OFF_W[b] * (read[i + relOff[b]] - fi);
                }
                write[i] = fi + strength[i] * k * (sum * inv);
            });
            src = write;
            dst = read;
        }
        if (src != f) {
            for (int idx = 0; idx < activeCount; idx++) {
                int i = activeList[idx];
                f[i] = src[i];
            }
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
