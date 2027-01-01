package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.lang.ref.SoftReference;
import java.util.concurrent.atomic.AtomicReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Smooths a surface's small defects (a lone raised or missing block, uneven terrace steps) without shrinking it, keeping
 * edges and materials: the one rule behind the smooth brush and {@code edit smooth} (SMOOTH_BRUSH_DESIGN).
 *
 * <p>Parts:
 * <ul>
 *   <li>snapshot and fixed cells: read once with a read-only halo; block entities, fluids and fixtures never change</li>
 *   <li>heightmap mode: column tops low-passed in 2D, each column's top layers rebuilt from its own profile</li>
 *   <li>3D mode: signed distance low-passed near the surface, thin parts kept, new cells take the commonest neighbour</li>
 *   <li>passes: repeated while the roughness drops; only cells that differ from the snapshot are written</li>
 * </ul>
 */
public final class SurfaceSmoothing {

    /** How the surface is read: decided from the area, as column heights, or as a solid in 3D. */
    public enum Mode {
        AUTO, HEIGHT, VOLUME;

        /** {@code auto}, {@code height} or {@code 3d}; null for anything else. */
        public static Mode parse(String s) {
            if (s == null) return null;
            switch (s.toLowerCase(Locale.ROOT)) {
                case "auto": return AUTO;
                case "height": return HEIGHT;
                case "3d": return VOLUME;
                default: return null;
            }
        }
    }

    /** Cells read past the area on each side, read-only, so the rim has neighbours and leaves no seam. */
    public static final int HALO = 3;
    /** Only cells this close to the surface (in cells) may change. */
    static final float BAND = 3f;
    /** The cut level moves at most this far from the surface to keep the volume. */
    static final double MAX_SHIFT = 0.15;
    /** Neighbouring columns this many blocks apart or more are a cliff, an edge to keep. */
    static final int EDGE_STEP = 3;
    /** Top layers of a column (grass, dirt...) rebuilt from its profile after its height changes. */
    static final int LAYER_DEPTH = 4;
    /** Taubin λ/μ pairs per pass. */
    static final int PAIRS = 6;
    /** In 3D a cell flips only when its smoothed value is this far past the cut: creases and corners move less. */
    static final float MARGIN = 0.25f;
    /** Reading more cells than this is refused. */
    public static final int MAX_CELLS = 2_000_000;
    /** The 3D mode refuses more cells than this (it keeps several fields). */
    public static final int MAX_3D_CELLS = 700_000;

    private static final int OPEN = 0, FLUID = 2, PLANT = 3;
    static final int GROUND = 1, FIXTURE = 4;

    private SurfaceSmoothing() {}

    /**
     * Smooths the surface in {@code area} (a sphere or a box), at most {@code maxPasses} passes.
     *
     * @return the blocks changed, or -1 when the area is too large to read
     */
    public static int apply(TerrainArea area, TerrainCells cells, Mode mode, int maxPasses) {
        Grid g = Grid.read(area, cells);
        if (g == null) return -1;
        boolean height = mode == Mode.HEIGHT || (mode == Mode.AUTO && !g.hasOverhang());
        if (!height && g.size() > MAX_3D_CELLS) return -1;
        Map<Integer, Block> writes = height ? heightmap(g, Math.max(1, maxPasses)) : volume(g, Math.max(1, maxPasses));
        int changed = 0;
        for (Map.Entry<Integer, Block> e : writes.entrySet()) {
            int i = e.getKey();
            if (TerrainFaces.same(g.snap[i], e.getValue())) continue;
            cells.set(g.pos(i), e.getValue());
            changed++;
        }
        return changed;
    }

    // ---------------------------------------------------------------- heightmap mode

    private static Map<Integer, Block> heightmap(Grid g, int maxPasses) {
        int nx = g.nx, ny = g.ny, nz = g.nz;
        int cols = nx * nz;
        int[] top = new int[cols];
        boolean[] has = new boolean[cols];
        boolean[] active = new boolean[cols];
        double[] strength = new double[cols];
        for (int x = 0; x < nx; x++) {
            for (int z = 0; z < nz; z++) {
                int c = x * nz + z;
                top[c] = -1;
                for (int y = ny - 1; y >= 0; y--) {
                    if (g.kind[g.index(x, y, z)] == GROUND) { top[c] = y; break; }
                }
                int t = top[c];
                has[c] = t > 0 && t < ny - 1;
                if (!has[c]) continue;
                strength[c] = Math.max(g.strength[g.index(x, t, z)], g.strength[g.index(x, t + 1, z)]);
                active[c] = strength[c] > 0 && !columnPinned(g, x, z, t);
            }
        }
        int[] h = top.clone();
        long target = 0;
        for (int c = 0; c < cols; c++) if (active[c]) target += h[c];
        double energy = roughness2d(toDouble(h), has, active, top, nx, nz);
        for (int pass = 0; pass < maxPasses; pass++) {
            double[] f = toDouble(h);
            SmoothingField.taubin2d(f, has, active, strength, top, EDGE_STEP, nx, nz, PAIRS);
            double shift = SmoothingField.heightShift(f, active, target, MAX_SHIFT);
            int[] next = h.clone();
            boolean moved = false;
            for (int c = 0; c < cols; c++) {
                if (!active[c]) continue;
                int v = (int) Math.round(f[c] + shift);
                v = Math.max(1, Math.min(ny - 2, Math.min(v, ceiling(g, c / nz, c % nz, top[c]))));
                if (v != next[c]) { next[c] = v; moved = true; }
            }
            if (!moved) break;
            double e = roughness2d(toDouble(next), has, active, top, nx, nz);
            if (e >= energy) break;
            boolean small = e > energy * 0.98;
            h = next;
            energy = e;
            if (small) break;
        }
        Map<Integer, Block> writes = new TreeMap<Integer, Block>();
        for (int c = 0; c < cols; c++) {
            if (active[c] && h[c] != top[c]) rebuildColumn(g, top, has, c / nz, c % nz, top[c], h[c], writes);
        }
        return writes;
    }

    /** A column stays as it is when a block that must not move is near its top: a block entity, fluid, fixture. */
    private static boolean columnPinned(Grid g, int x, int z, int t) {
        for (int y = Math.max(0, t - LAYER_DEPTH); y <= Math.min(g.ny - 1, t + 2); y++) {
            int i = g.index(x, y, z);
            if ((g.flags[i] & (Grid.FLAG_BE | Grid.FLAG_FLUID)) != 0 || (g.flags[i] & Grid.FLAG_IN_BOUNDS) == 0 || g.kind[i] == FLUID || g.kind[i] == FIXTURE) {
                return true;
            }
        }
        return false;
    }

    /** The highest top a column may rise to: two below the first block above it that is neither open nor a plant. */
    private static int ceiling(Grid g, int x, int z, int t) {
        for (int y = t + 1; y < g.ny; y++) {
            int k = g.kind[g.index(x, y, z)];
            if (k != OPEN && k != PLANT) return y - 2;
        }
        return g.ny - 2;
    }

    /**
     * Moves a column's top from {@code from} to {@code to}: the top {@link #LAYER_DEPTH} blocks (plus any new ones)
     * take the old ground profile by depth (the commonest of this column and its eight neighbours, this column winning
     * a tie), so grass stays on top and stone below, and a dug pit gets its grass back; a plant on top moves with it.
     */
    private static void rebuildColumn(Grid g, int[] top, boolean[] has, int x, int z, int from, int to,
                                      Map<Integer, Block> writes) {
        Block[] profile = new Block[LAYER_DEPTH + Math.max(0, to - from)];
        for (int k = 0; k < profile.length; k++) profile[k] = profileAt(g, top, has, x, z, k);
        for (int k = 0; k < profile.length; k++) {
            if (profile[k] != null) continue;
            // nothing spreadable at this depth (an ore, a pocket): reuse the nearest depth that has one
            for (int j = k - 1; j >= 0 && profile[k] == null; j--) profile[k] = profile[j];
            for (int j = k + 1; j < profile.length && profile[k] == null; j++) profile[k] = profile[j];
        }
        for (int y = to + 1; y <= from; y++) {
            int i = g.index(x, y, z);
            if ((g.flags[i] & Grid.FLAG_BE) == 0) writes.put(i, null);
        }
        for (int k = 0; k < profile.length; k++) {
            int y = to - k;
            if (y < 0 || profile[k] == null) continue;
            int i = g.index(x, y, z);
            if ((g.flags[i] & Grid.FLAG_BE) != 0 || (g.kind[i] == GROUND && g.mat[i] < 0)) continue;
            writes.put(i, profile[k]);
        }
        int above = g.index(x, from + 1, z);
        if (g.kind[above] == PLANT) {
            if (to < from) writes.put(above, null);
            if (to + 1 < g.ny) writes.put(g.index(x, to + 1, z), g.snap[above]);
        }
    }

    /** The commonest spreadable ground block {@code depth} below the tops of a column and its neighbours. */
    private static Block profileAt(Grid g, int[] top, boolean[] has, int x, int z, int depth) {
        int[] count = new int[g.materials.length];
        int own = -1;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int xx = x + dx, zz = z + dz;
                if (xx < 0 || zz < 0 || xx >= g.nx || zz >= g.nz) continue;
                int c = xx * g.nz + zz;
                if (!has[c] || top[c] - depth < 0) continue;
                int m = g.mat[g.index(xx, top[c] - depth, zz)];
                if (m < 0) continue;
                count[m]++;
                if (dx == 0 && dz == 0) own = m;
            }
        }
        // this column wins a tie; among the others the first in material order (the old key order) wins
        int best = own, bestCount = own < 0 ? 0 : count[own];
        for (int m = 0; m < count.length; m++) {
            if (count[m] > bestCount) { best = m; bestCount = count[m]; }
        }
        return best < 0 ? null : g.materials[best];
    }

    private static double roughness2d(double[] h, boolean[] has, boolean[] active, int[] edgeRef, int nx, int nz) {
        double e = 0;
        for (int x = 0; x < nx; x++) {
            for (int z = 0; z < nz; z++) {
                if (!active[x * nz + z]) continue;
                double l = SmoothingField.laplacian2d(h, has, edgeRef, EDGE_STEP, x, z, nx, nz);
                e += l * l;
            }
        }
        return e;
    }

    private static double[] toDouble(int[] a) {
        double[] d = new double[a.length];
        for (int i = 0; i < a.length; i++) d[i] = a[i];
        return d;
    }

    // ---------------------------------------------------------------- 3D mode

    private static final class VolumeScratch {
        boolean[] occ;
        boolean[] movable;
        boolean[] next;
        int[] list;
        float[] f;
        float[] bufB;
        float[] phi;
        float[] phiNormals;
        float[] nextPhi;
        float[] nextNormals;
        boolean[] subOcc;
        float[] subNrm;
        int[] taubinMasks;
        float[] taubinInvTotals;

        void ensure(int n, boolean needNext) {
            if (occ == null || occ.length < n) {
                occ = new boolean[n];
                movable = new boolean[n];
                next = new boolean[n];
                list = new int[n];
                f = new float[n];
                bufB = new float[n];
                phi = new float[n];
                phiNormals = new float[n * 3];
                taubinMasks = new int[n];
                taubinInvTotals = new float[n];
            }
            if (needNext && (nextPhi == null || nextPhi.length < n)) {
                nextPhi = new float[n];
                nextNormals = new float[n * 3];
            }
        }
    }

    private static final AtomicReference<SoftReference<VolumeScratch>> VOLUME_SCRATCH =
        new AtomicReference<SoftReference<VolumeScratch>>();

    private static VolumeScratch borrowVolumeScratch(int n, boolean needNext) {
        SoftReference<VolumeScratch> ref = VOLUME_SCRATCH.getAndSet(null);
        VolumeScratch sc = ref == null ? null : ref.get();
        if (sc == null) sc = new VolumeScratch();
        sc.ensure(n, needNext);
        return sc;
    }

    private static void returnVolumeScratch(VolumeScratch sc) {
        VOLUME_SCRATCH.set(new SoftReference<VolumeScratch>(sc));
    }

    /**
     * Rows above and below the surface the 3D mode computes, and how many of them must stay between a changed cell and
     * the cut. A cell's result depends on the field within {@link #BAND} of the surface, on normals one cell further
     * (built from two more) and on runs of up to five cells, so {@code CUT_GUARD} rows make the cut invisible; the rest
     * is room for the surface to move.
     */
    static final int CUT_MARGIN = 10, CUT_GUARD = 7;
    /** Off only in tests, to compare with the whole height. */
    static volatile boolean cutToSurface = true;

    /** The 3D mode over the rows around the surface: farther rows are all ground or all open, at the field's clamp. */
    private static Map<Integer, Block> volume(Grid g, int maxPasses) {
        int[] rows = cutToSurface ? g.surfaceRows() : null;
        if (rows != null) {
            int lo = Math.max(0, rows[0] - CUT_MARGIN), hi = Math.min(g.ny - 1, rows[1] + CUT_MARGIN);
            if (lo > 0 || hi < g.ny - 1) {
                Grid part = g.rows(lo, hi);
                Map<Integer, Block> cut = volumeOf(part, maxPasses, lo > 0 ? CUT_GUARD : 0,
                    hi < g.ny - 1 ? part.ny - 1 - CUT_GUARD : part.ny - 1);
                if (cut != null) {
                    Map<Integer, Block> writes = new TreeMap<Integer, Block>();
                    for (Map.Entry<Integer, Block> e : cut.entrySet()) {
                        int i = e.getKey();
                        writes.put(g.index(part.x(i), part.y(i) + lo, part.z(i)), e.getValue());
                    }
                    return writes;
                }
            }
        }
        return volumeOf(g, maxPasses, 0, g.ny - 1);
    }

    /** Null when a changed cell leaves rows {@code [minRow, maxRow]}. */
    private static Map<Integer, Block> volumeOf(Grid g, int maxPasses, int minRow, int maxRow) {
        int n = g.size();
        VolumeScratch sc = borrowVolumeScratch(n, maxPasses > 0);
        try {
            return volumeWithScratch(g, maxPasses, n, sc, minRow, maxRow);
        } finally {
            returnVolumeScratch(sc);
        }
    }

    private static Map<Integer, Block> volumeWithScratch(Grid g, int maxPasses, int n, VolumeScratch sc,
                                                         int minRow, int maxRow) {
        boolean[] occ = sc.occ;
        boolean[] movable = sc.movable;
        for (int i = 0; i < n; i++) {
            occ[i] = g.kind[i] == GROUND;
            movable[i] = !g.fixed(i);
        }
        float clamp = BAND + 1;
        float[] f = sc.f;
        float[] bufB = sc.bufB;
        float[] phi = sc.phi;
        float[] phiNormals = sc.phiNormals;
        SmoothingField.signedDistanceInto(occ, g.nx, g.ny, g.nz, clamp, phi, bufB);
        SmoothingField.blurredNormalsInto(phi, g.nx, g.ny, g.nz, 1, phiNormals, f, bufB);
        double energy = roughness3d(g, phi, phiNormals, movable);
        int[] list = sc.list;
        boolean[] next = sc.next;
        float[] nextPhi = maxPasses > 0 ? sc.nextPhi : null;
        float[] nextNormals = maxPasses > 0 ? sc.nextNormals : null;
        boolean[] subOcc = sc.subOcc;
        float[] subNrm = sc.subNrm;
        for (int pass = 0; pass < maxPasses; pass++) {
            float[] normals = phiNormals;   // the field's normals, kept from the roughness check that made it
            int count = 0, solid = 0;
            for (int i = 0; i < n; i++) {
                if (movable[i] && Math.abs(phi[i]) <= BAND) {
                    list[count++] = i;
                    if (occ[i]) solid++;
                }
            }
            if (count == 0) break;
            System.arraycopy(phi, 0, f, 0, n);
            SmoothingField.taubin3d(f, list, count, g.strength, normals, g.nx, g.ny, g.nz, PAIRS, bufB,
                sc.taubinMasks, sc.taubinInvTotals);
            double cut = SmoothingField.cutLevel(f, list, count, solid, MAX_SHIFT);
            System.arraycopy(occ, 0, next, 0, n);
            boolean moved = false;
            for (int k = 0; k < count; k++) {
                int i = list[k];
                if (lone(g, occ, i)) continue;   // handled below, outside the roughness check
                boolean want = occ[i] ? f[i] < cut + MARGIN : f[i] < cut - MARGIN;
                if (want == occ[i] || !onSurface(g, occ, i) || keptThin(g, occ, i)) continue;
                if (want && fillWith(g, i) == null) continue;
                next[i] = want;
                moved = true;
            }
            boolean loneFixed = fixLoneNear(g, occ, next, movable, phi, 2.0f);
            if (!moved && !loneFixed) break;
            // Exact dirty-box update when only a small region changed: phi is clamped to [-clamp, clamp],
            // and blurredNormals has radius 2 (box blur 1 + central diff 1), so nothing farther changes.
            int minX = g.nx, maxX = -1, minY = g.ny, maxY = -1, minZ = g.nz, maxZ = -1;
            for (int i = 0; i < n; i++) {
                if (next[i] == occ[i]) continue;
                int x = g.x(i), y = g.y(i), z = g.z(i);
                if (x < minX) minX = x; if (x > maxX) maxX = x;
                if (y < minY) minY = y; if (y > maxY) maxY = y;
                if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
            }
            if (maxX >= 0 && (minY < minRow || maxY > maxRow)) return null;
            int padPhi = (int) Math.ceil(clamp);
            int padCopy = padPhi + 2; // phi changes within padPhi; blurredNormals (blur 1 + diff 1) within padPhi + 2
            int padAll = padCopy + padPhi + 2; // extra margin so subOcc has exact boundaries for subPhi and subNrm
            int x0 = Math.max(0, minX - padAll), x1 = Math.min(g.nx - 1, maxX + padAll);
            int y0 = Math.max(0, minY - padAll), y1 = Math.min(g.ny - 1, maxY + padAll);
            int z0 = Math.max(0, minZ - padAll), z1 = Math.min(g.nz - 1, maxZ + padAll);
            int subVol = (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
            if (maxX >= 0 && subVol < n / 2) {
                int sx = x1 - x0 + 1, sy = y1 - y0 + 1, sz = z1 - z0 + 1;
                if (subOcc == null || subOcc.length < subVol) { subOcc = new boolean[subVol]; sc.subOcc = subOcc; }
                if (subNrm == null || subNrm.length < subVol * 3) { subNrm = new float[subVol * 3]; sc.subNrm = subNrm; }
                int si = 0;
                for (int x = x0; x <= x1; x++) {
                    int xBase = x * g.ny * g.nz;
                    for (int y = y0; y <= y1; y++) {
                        System.arraycopy(next, xBase + y * g.nz + z0, subOcc, si, sz);
                        si += sz;
                    }
                }
                // Reuse f, bufB, and nextPhi as sub-grid scratch (subVol < n / 2).
                SmoothingField.signedDistanceInto(subOcc, sx, sy, sz, clamp, f, bufB);
                SmoothingField.blurredNormalsInto(f, sx, sy, sz, 1, subNrm, nextPhi, bufB);
                System.arraycopy(phi, 0, nextPhi, 0, n);
                System.arraycopy(phiNormals, 0, nextNormals, 0, n * 3);
                // Copy back only the inner box guaranteed to have exact boundary values from the padded sub-grid.
                int ix0 = Math.max(0, minX - padCopy), ix1 = Math.min(g.nx - 1, maxX + padCopy);
                int iy0 = Math.max(0, minY - padCopy), iy1 = Math.min(g.ny - 1, maxY + padCopy);
                int iz0 = Math.max(0, minZ - padCopy), iz1 = Math.min(g.nz - 1, maxZ + padCopy);
                for (int x = ix0; x <= ix1; x++) {
                    int dxBase = x * g.ny * g.nz;
                    int sxBase = (x - x0) * sy * sz;
                    for (int y = iy0; y <= iy1; y++) {
                        int dRow = dxBase + y * g.nz + iz0;
                        int sRow = sxBase + (y - y0) * sz + (iz0 - z0);
                        int len = iz1 - iz0 + 1;
                        System.arraycopy(f, sRow, nextPhi, dRow, len);
                        System.arraycopy(subNrm, sRow * 3, nextNormals, dRow * 3, len * 3);
                    }
                }
            } else {
                SmoothingField.signedDistanceInto(next, g.nx, g.ny, g.nz, clamp, nextPhi, bufB);
                SmoothingField.blurredNormalsInto(nextPhi, g.nx, g.ny, g.nz, 1, nextNormals, f, bufB);
            }
            double e = roughness3d(g, nextPhi, nextNormals, movable);
            if (moved && e >= energy) {
                // the field's changes made it rougher: keep only the lone-cell fixes, then stop
                System.arraycopy(occ, 0, next, 0, n);
                if (!fixLone(g, occ, next, movable)) break;
                occ = next;
                break;
            }
            boolean small = e > energy * 0.98;
            boolean[] tmp = occ;
            occ = next;
            next = tmp;
            float[] tmpPhi = phi;
            phi = nextPhi;
            nextPhi = tmpPhi;
            float[] tmpNrm = phiNormals;
            phiNormals = nextNormals;
            nextNormals = tmpNrm;
            energy = e;
            if (small) break;
        }
        for (int k = 0; k < 4; k++) {
            // the last field pass can leave a new lone cell: clear those too
            System.arraycopy(occ, 0, next, 0, n);
            if (!fixLoneNear(g, occ, next, movable, phi, 2.0f + k)) break;
            boolean[] tmp = occ;
            occ = next;
            next = tmp;
        }
        Map<Integer, Block> writes = new TreeMap<Integer, Block>();
        for (int i = 0; i < n; i++) {
            boolean was = g.kind[i] == GROUND;
            if (occ[i] == was) continue;
            if (g.y(i) < minRow || g.y(i) > maxRow) return null;
            writes.put(i, occ[i] ? fillWith(g, i) : null);
        }
        return writes;
    }

    /**
     * A one-cell defect: a block with at most one solid face (a lone bump, or a block floating on its own), or an open
     * cell with five or more (a lone pit). Told apart by faces, not by the field: the field moves a lone bump about as
     * far as it moves a box corner.
     */
    private static boolean lone(Grid g, boolean[] occ, int i) {
        int faces = solidFaces(g, occ, i);
        return occ[i] ? faces <= 1 : faces >= 5;
    }

    /** Flips into {@code next} every movable lone cell of {@code occ} that is not part of a thin piece. */
    private static boolean fixLone(Grid g, boolean[] occ, boolean[] next, boolean[] movable) {
        return fixLoneNear(g, occ, next, movable, null, Float.MAX_VALUE);
    }

    /** Same as {@link #fixLone}, skipping cells farther than {@code maxPhi} from the surface when {@code phi} is provided. */
    private static boolean fixLoneNear(Grid g, boolean[] occ, boolean[] next, boolean[] movable, float[] phi, float maxPhi) {
        int n = g.size();
        boolean moved = false;
        for (int i = 0; i < n; i++) {
            if (!movable[i]) continue;
            if (phi != null && Math.abs(phi[i]) > maxPhi) continue;
            if (!lone(g, occ, i) || pillarTip(g, occ, i)) continue;
            if (!occ[i] && fillWith(g, i) == null) continue;
            next[i] = !occ[i];
            moved = true;
        }
        return moved;
    }

    /**
     * Whether a lone cell is the end of a thin line at least three long (a pillar's top, a deep narrow hole's bottom):
     * its one face neighbour of its own kind and the next cell on in that direction are both thin. A two-block spike
     * is not one, and goes.
     */
    private static boolean pillarTip(Grid g, boolean[] occ, int i) {
        int x = g.x(i), y = g.y(i), z = g.z(i);
        for (int[] f : TerrainFaces.FACES) {
            int x1 = x + f[0], y1 = y + f[1], z1 = z + f[2], x2 = x1 + f[0], y2 = y1 + f[1], z2 = z1 + f[2];
            if (!g.contains(x1, y1, z1) || !g.contains(x2, y2, z2)) continue;
            int j = g.index(x1, y1, z1), k = g.index(x2, y2, z2);
            if (occ[j] == occ[i] && occ[k] == occ[i] && thin(g, occ, j) && thin(g, occ, k)) return true;
        }
        return false;
    }

    /** How many of the cell's six faces are against a solid cell. */
    private static int solidFaces(Grid g, boolean[] occ, int i) {
        int x = g.x(i), y = g.y(i), z = g.z(i), n = 0;
        for (int[] f : TerrainFaces.FACES) {
            int xx = x + f[0], yy = y + f[1], zz = z + f[2];
            if (g.contains(xx, yy, zz) && occ[g.index(xx, yy, zz)]) n++;
        }
        return n;
    }

    /** Whether the cell has a face against the other kind (solid against open), i.e. it is on the surface. */
    private static boolean onSurface(Grid g, boolean[] occ, int i) {
        int x = g.x(i), y = g.y(i), z = g.z(i);
        for (int[] f : TerrainFaces.FACES) {
            int xx = x + f[0], yy = y + f[1], zz = z + f[2];
            if (!g.contains(xx, yy, zz)) continue;
            if (occ[g.index(xx, yy, zz)] != occ[i]) return true;
        }
        return false;
    }

    /**
     * Whether the cell is part of a thin piece worth keeping: at most two cells across along some axis, with a face
     * neighbour of its own kind that is thin too. A wall, a pillar or a tunnel is kept; a lone bump or pit is not.
     */
    private static boolean keptThin(Grid g, boolean[] occ, int i) {
        if (!thin(g, occ, i)) return false;
        int x = g.x(i), y = g.y(i), z = g.z(i);
        for (int[] f : TerrainFaces.FACES) {
            int xx = x + f[0], yy = y + f[1], zz = z + f[2];
            if (!g.contains(xx, yy, zz)) continue;
            int j = g.index(xx, yy, zz);
            if (occ[j] == occ[i] && thin(g, occ, j)) return true;
        }
        return false;
    }

    private static boolean thin(Grid g, boolean[] occ, int i) {
        int x = g.x(i), y = g.y(i), z = g.z(i);
        for (int axis = 0; axis < 3; axis++) {
            int run = 1;
            boolean bounded = true;
            for (int dir = -1; dir <= 1; dir += 2) {
                int s = 1;
                while (true) {
                    int xx = x + (axis == 0 ? dir * s : 0), yy = y + (axis == 1 ? dir * s : 0), zz = z + (axis == 2 ? dir * s : 0);
                    if (!g.contains(xx, yy, zz)) { bounded = false; break; }
                    if (occ[g.index(xx, yy, zz)] != occ[i]) break;
                    run++;
                    s++;
                    if (run > 2) break;
                }
                if (run > 2) break;
            }
            if (bounded && run <= 2) return true;
        }
        return false;
    }

    /**
     * The block a newly filled cell takes: the commonest spreadable block among the 26 cells around it that were
     * ground before; the lowest id wins a tie. Null when there is none.
     */
    private static Block fillWith(Grid g, int i) {
        int x = g.x(i), y = g.y(i), z = g.z(i);
        int[] count = new int[g.materials.length];
        boolean openBelow = y == 0 || g.kind[g.index(x, y - 1, z)] != GROUND;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    int xx = x + dx, yy = y + dy, zz = z + dz;
                    if (!g.contains(xx, yy, zz)) continue;
                    int m = g.mat[g.index(xx, yy, zz)];
                    if (m < 0 || (openBelow && g.materialFalls[m])) continue;
                    count[m]++;
                }
            }
        }
        int best = -1, bestCount = 0;
        for (int m = 0; m < count.length; m++) {
            if (count[m] > bestCount) { best = m; bestCount = count[m]; }
        }
        return best < 0 ? null : g.materials[best];
    }

    private static double roughness3d(Grid g, float[] phi, float[] normals, boolean[] movable) {
        final int nx = g.nx, ny = g.ny, nz = g.nz;
        final int nyNz = ny * nz;
        final double[] sliceSum = new double[nx];
        SmoothingField.forEach(nx, nx * nyNz, x -> {
            double s = 0;
            int xBase = x * nyNz;
            for (int y = 0; y < ny; y++) {
                int row = xBase + y * nz;
                for (int z = 0; z < nz; z++) {
                    int i = row + z;
                    if (!movable[i] || Math.abs(phi[i]) > 1.5f) continue;
                    double l = SmoothingField.laplacian3d(phi, normals, x, y, z, nx, ny, nz);
                    s += l * l;
                }
            }
            sliceSum[x] = s;
        });
        double e = 0;
        for (int x = 0; x < nx; x++) e += sliceSum[x];
        return e;
    }

    // ---------------------------------------------------------------- blocks

    /** May be copied into a new cell: not an ore, not a block entity. */
    static boolean spreadable(Block b) {
        if (b == null || b.getDataKey() != null) return false;
        return !name(b).endsWith("_ore") && !name(b).equals("ancient_debris");
    }

    private static boolean falls(Block b) {
        String n = name(b);
        return n.endsWith("sand") || n.equals("gravel") || n.endsWith("concrete_powder");
    }

    static String name(Block b) {
        String id = b.getId();
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }

    /** Ground the smoothing may move and surface painting may recolour (not a plant, fixture, fluid or air). */
    public static boolean isGround(Block b) {
        return kind(b) == GROUND;
    }

    /** Fills its cell for a surface: ground or a fixture (a log, leaves, a torch); plants, fluids and air leave it open. */
    public static boolean fillsCell(Block b) {
        int k = kind(b);
        return k == GROUND || k == FIXTURE;
    }

    /** What a block is to the smoothing: open, ground, fluid, a plant that moves with the ground, or a fixture. */
    static int kind(Block b) {
        if (TerrainFaces.isAir(b)) return OPEN;
        String n = name(b);
        if (n.equals("water") || n.equals("lava") || n.equals("bubble_column")
            || "true".equals(b.getProperties().get("waterlogged"))) {
            return FLUID;
        }
        return dryKind(n);
    }

    /** {@link #kind} of a block by its name alone (no namespace), fluids and waterlogging aside. */
    static int dryKind(String n) {
        if (n.endsWith("grass") || n.endsWith("fern") || n.endsWith("flower") || n.endsWith("tulip")
            || n.endsWith("_bush") || n.equals("dead_bush") || n.endsWith("sapling") || n.equals("snow")
            || n.equals("poppy") || n.equals("dandelion") || n.equals("blue_orchid") || n.equals("allium")
            || n.equals("azure_bluet") || n.equals("oxeye_daisy") || n.equals("cornflower")
            || n.equals("lily_of_the_valley") || n.endsWith("_carpet") || n.endsWith("mushroom")
            || n.endsWith("_roots") || n.equals("pink_petals")) {
            return PLANT;
        }
        if (n.endsWith("_log") || n.endsWith("_leaves") || n.endsWith("_wood") || n.endsWith("_stem")
            || n.endsWith("_hyphae") || n.endsWith("mushroom_block") || n.contains("torch") || n.contains("lantern")
            || n.endsWith("_button") || n.equals("lever") || n.endsWith("pressure_plate") || n.endsWith("rail")
            || n.equals("vine") || n.equals("sugar_cane") || n.equals("cactus") || n.equals("bamboo")
            || n.equals("kelp") || n.equals("kelp_plant") || n.endsWith("seagrass") || n.equals("lily_pad")
            || n.equals("cobweb") || n.equals("ladder")) {
            return FIXTURE;
        }
        return GROUND;
    }

    /** The snapshot: the area plus a halo, each cell's block, kind, strength and whether it may change. */
    /** The block last met and what it is: blocks repeat (one instance per state), mostly in runs. */
    private static final class Classifier {
        /** Kind in the low 3 bits, 1 + index in {@link #grounds} above. */
        private final Map<Block, Integer> known = new IdentityHashMap<Block, Integer>();
        /** The distinct spreadable ground blocks. */
        final List<Block> grounds = new ArrayList<Block>();
        Block last;
        byte kind = (byte) kind(null);
        short mat = -1;
        byte flags;
        boolean anyFluid;

        void enter(Block block) {
            last = block;
            mat = -1;
            flags = 0;
            if (block == null) {
                kind = (byte) kind(null);
                return;
            }
            if (block.getDataKey() != null) flags = Grid.FLAG_BE;
            Integer code = known.get(block);
            if (code == null) {
                int k = kind(block);
                int ground = 0;
                if (k == GROUND && spreadable(block)) {
                    grounds.add(block);
                    ground = grounds.size();
                }
                code = k | ground << 3;
                known.put(block, code);
            }
            kind = (byte) (code & 7);
            mat = (short) ((code >> 3) - 1);
            anyFluid |= kind == FLUID;
        }
    }

    private static final class Grid {
        final int x0, y0, z0, nx, ny, nz;
        static final byte FLAG_BE = 1;
        static final byte FLAG_FLUID = 2;
        static final byte FLAG_IN_BOUNDS = 4;

        final Block[] snap;
        final byte[] kind;
        final float[] strength;
        final byte[] flags;
        /** Per cell: the rank of its spreadable ground material in {@link #materials}, or -1. */
        final short[] mat;
        /** The distinct spreadable ground materials, sorted by id and properties (the tie-break order). */
        Block[] materials = new Block[0];
        boolean[] materialFalls = new boolean[0];

        private Grid(int x0, int y0, int z0, int nx, int ny, int nz) {
            this.x0 = x0; this.y0 = y0; this.z0 = z0; this.nx = nx; this.ny = ny; this.nz = nz;
            int n = nx * ny * nz;
            snap = new Block[n];
            kind = new byte[n];
            strength = new float[n];
            flags = new byte[n];
            mat = new short[n];
        }

        static Grid read(TerrainArea area, TerrainCells cells) {
            int minX, minY, minZ, maxX, maxY, maxZ;
            if (area.isBox()) {
                minX = area.minX(); minY = area.bottomY(); minZ = area.minZ();
                maxX = area.maxX(); maxY = area.topY(); maxZ = area.maxZ();
            } else {
                final int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                    Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
                area.forEachCell((x, y, z, w) -> {
                    b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], y); b[2] = Math.min(b[2], z);
                    b[3] = Math.max(b[3], x); b[4] = Math.max(b[4], y); b[5] = Math.max(b[5], z);
                });
                minX = b[0]; minY = b[1]; minZ = b[2];
                maxX = b[3]; maxY = b[4]; maxZ = b[5];
            }
            if (minX > maxX || minY > maxY || minZ > maxZ) return null;
            long nx = maxX - minX + 1L + 2 * HALO, ny = maxY - minY + 1L + 2 * HALO, nz = maxZ - minZ + 1L + 2 * HALO;
            if (nx * ny * nz > MAX_CELLS) return null;
            final Grid g = new Grid(minX - HALO, minY - HALO, minZ - HALO, (int) nx, (int) ny, (int) nz);
            if (area.isUniformBox()) {
                int bx = maxX - minX, by = maxY - minY, bz = maxZ - minZ + 1;
                for (int x = 0; x <= bx; x++) {
                    int xBase = (x + HALO) * g.ny * g.nz;
                    for (int y = 0; y <= by; y++) {
                        int row = xBase + (y + HALO) * g.nz + HALO;
                        java.util.Arrays.fill(g.strength, row, row + bz, 1.0f);
                    }
                }
            } else if (area.isBox()) {
                int bx = maxX - minX, by = maxY - minY, bz = maxZ - minZ;
                int edge = area.edge();
                for (int x = 0; x <= bx; x++) {
                    int xDist = Math.min(x, bx - x);
                    int xBase = (x + HALO) * g.ny * g.nz;
                    for (int z = 0; z <= bz; z++) {
                        int fromBorder = Math.min(xDist, Math.min(z, bz - z));
                        float s = (float) Math.min(1.0, 2.0 * TerrainArea.edgeWeight(fromBorder, edge));
                        int col = xBase + z + HALO;
                        for (int y = 0; y <= by; y++) {
                            g.strength[col + (y + HALO) * g.nz] = s;
                        }
                    }
                }
            } else {
                area.forEachCell((x, y, z, w) -> {
                    // the outer half of a falloff fades 1 to 0; the inner half is full strength
                    g.strength[g.index(x - g.x0, y - g.y0, z - g.z0)] = (float) Math.min(1.0, 2.0 * w);
                });
            }
            cells.readBox(g.x0, g.y0, g.z0, g.nx, g.ny, g.nz, g.snap);
            Classifier classifier = new Classifier();
            for (int x = 0; x < g.nx; x++) {
                for (int y = 0; y < g.ny; y++) g.classifyRow(x, y, cells, classifier);
            }
            g.rankMaterials(classifier.grounds);
            for (int i = 0; classifier.anyFluid && i < g.size(); i++) {
                if (g.kind[i] != FLUID) continue;
                int x = g.x(i), y = g.y(i), z = g.z(i);
                for (int[] f : TerrainFaces.FACES) {
                    if (g.contains(x + f[0], y + f[1], z + f[2])) g.flags[g.index(x + f[0], y + f[1], z + f[2])] |= FLAG_FLUID;
                }
            }
            return g;
        }

        /** Sets kind, material and flags along z: a method of its own so it is compiled early in a one-off edit. */
        private void classifyRow(int x, int y, TerrainCells cells, Classifier c) {
            int wx = x0 + x, wy = y0 + y;
            int idx = index(x, y, 0);
            for (int z = 0; z < nz; z++, idx++) {
                Block block = snap[idx];
                if (block != c.last) c.enter(block);
                kind[idx] = c.kind;
                mat[idx] = c.mat;
                flags[idx] = cells.inBounds(wx, wy, z0 + z) ? (byte) (c.flags | FLAG_IN_BOUNDS) : c.flags;
            }
        }

        /** Ranks the spreadable materials by id and properties and turns each cell's index in {@code grounds} into its rank. */
        void rankMaterials(List<Block> grounds) {
            String[] keys = new String[grounds.size()];
            for (int b = 0; b < keys.length; b++) keys[b] = grounds.get(b).getId() + grounds.get(b).getProperties();
            List<String> sorted = new ArrayList<String>(new java.util.TreeSet<String>(java.util.Arrays.asList(keys)));
            materials = new Block[sorted.size()];
            materialFalls = new boolean[sorted.size()];
            short[] rankOf = new short[keys.length];
            for (int b = 0; b < keys.length; b++) {
                int r = java.util.Collections.binarySearch(sorted, keys[b]);
                rankOf[b] = (short) r;
                if (materials[r] == null) { materials[r] = grounds.get(b); materialFalls[r] = falls(grounds.get(b)); }
            }
            for (int i = 0; i < mat.length; i++) if (mat[i] >= 0) mat[i] = rankOf[mat[i]];
        }

        /** The lowest and highest row next to a change between ground and the rest; null when there is none. */
        int[] surfaceRows() {
            int[] ground = new int[ny];
            for (int i = 0, x = 0; x < nx; x++) {
                for (int y = 0; y < ny; y++) {
                    int c = 0;
                    for (int z = 0; z < nz; z++, i++) if (kind[i] == GROUND) c++;
                    ground[y] += c;
                }
            }
            int full = nx * nz, lo = -1, hi = -1;
            for (int y = 0; y < ny; y++) {
                boolean mixed = ground[y] != 0 && ground[y] != full;
                boolean step = y + 1 < ny && ground[y] != ground[y + 1];
                if (!mixed && !step) continue;
                if (lo < 0) lo = y;
                hi = step ? y + 1 : y;
            }
            return lo < 0 ? null : new int[] {lo, hi};
        }

        /** Rows {@code [lo, hi]} as a grid of their own. */
        Grid rows(int lo, int hi) {
            Grid part = new Grid(x0, y0 + lo, z0, nx, hi - lo + 1, nz);
            int len = part.ny * nz;
            for (int x = 0; x < nx; x++) {
                int from = index(x, lo, 0), to = x * len;
                System.arraycopy(snap, from, part.snap, to, len);
                System.arraycopy(kind, from, part.kind, to, len);
                System.arraycopy(strength, from, part.strength, to, len);
                System.arraycopy(flags, from, part.flags, to, len);
                System.arraycopy(mat, from, part.mat, to, len);
            }
            part.materials = materials;
            part.materialFalls = materialFalls;
            return part;
        }

        /** Whether the 3D mode must leave this cell as it is. */
        boolean fixed(int i) {
            if (strength[i] <= 0 || (flags[i] & (FLAG_BE | FLAG_FLUID)) != 0 || (flags[i] & FLAG_IN_BOUNDS) == 0) return true;
            if (kind[i] != OPEN && kind[i] != GROUND) return true;
            int above = y(i) + 1 < ny ? i + nz : -1;
            return above >= 0 && kind[above] != OPEN && kind[above] != GROUND;   // holds up a plant or a fixture
        }

        /** Whether some column has open space under ground inside the area (an overhang, arch or cave). */
        boolean hasOverhang() {
            for (int x = 0; x < nx; x++) {
                for (int z = 0; z < nz; z++) {
                    boolean groundAbove = false, gapBelowGround = false, inArea = false;
                    for (int y = ny - 1; y >= 0; y--) {
                        int i = index(x, y, z);
                        if (strength[i] > 0) inArea = true;
                        boolean ground = kind[i] == GROUND;
                        if (ground && gapBelowGround && inArea) return true;
                        if (ground) groundAbove = true;
                        else if (groundAbove && kind[i] == OPEN && strength[i] > 0) gapBelowGround = true;
                    }
                }
            }
            return false;
        }

        int size() { return nx * ny * nz; }
        int index(int x, int y, int z) { return SmoothingField.index(x, y, z, ny, nz); }
        int x(int i) { return i / (ny * nz); }
        int y(int i) { return (i / nz) % ny; }
        int z(int i) { return i % nz; }
        boolean contains(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < nx && y < ny && z < nz; }
        BlockPos3i pos(int i) { return BlockPos3i.of(x0 + x(i), y0 + y(i), z0 + z(i)); }
    }
}
