package dev.buildpali.core.logic.edit;

import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * Operations that change a selection's shape, whatever the shape (a box, a sphere, a lasso loop, a magic select): grow
 * it, shrink it, smooth it, distort it with noise, its bounding box, its convex hull. Only the selection changes, never
 * the blocks in it. Each works on the shape's cells in a grid round its box (padded for what may grow), so it is
 * refused past {@link #MAX_CELLS}.
 */
public final class SelectionRefine {

    /** The most cells a grid may hold (the shape's box with its padding). */
    public static final long MAX_CELLS = 4_000_000L;
    /** The most a grow, shrink, smooth or distort may reach. */
    public static final int MAX_AMOUNT = 8;

    private SelectionRefine() {}

    /** Too big a shape for an operation: the box with its padding passes {@link #MAX_CELLS}. */
    public static final class TooBigException extends RuntimeException {
        public final long cells;

        TooBigException(long cells) {
            super("selection too big to reshape: " + cells + " cells");
            this.cells = cells;
        }
    }

    /** The shape's cells in a box with {@code pad} cells round it. */
    private static final class Grid {
        final int x0, y0, z0, sx, sy, sz;
        final boolean[] on;

        Grid(int x0, int y0, int z0, int sx, int sy, int sz) {
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
            this.on = new boolean[sx * sy * sz];
        }

        int idx(int x, int y, int z) {
            return (x * sy + y) * sz + z;
        }

        boolean get(int x, int y, int z) {
            return x >= 0 && y >= 0 && z >= 0 && x < sx && y < sy && z < sz && on[idx(x, y, z)];
        }

        static Grid of(Region r, int pad) {
            BlockPos3i lo = r.getMinimumPoint(), hi = r.getMaximumPoint();
            long sx = (long) hi.getX() - lo.getX() + 1 + 2L * pad, sy = (long) hi.getY() - lo.getY() + 1 + 2L * pad,
                sz = (long) hi.getZ() - lo.getZ() + 1 + 2L * pad;
            long cells = sx * sy * sz;
            if (cells > MAX_CELLS) throw new TooBigException(cells);
            Grid g = new Grid(lo.getX() - pad, lo.getY() - pad, lo.getZ() - pad, (int) sx, (int) sy, (int) sz);
            for (BlockPos3i p : r.positions()) g.on[g.idx(p.getX() - g.x0, p.getY() - g.y0, p.getZ() - g.z0)] = true;
            return g;
        }

        Grid blank() {
            return new Grid(x0, y0, z0, sx, sy, sz);
        }

        /** The cells on, as a region; null with none. */
        Region region() {
            List<BlockPos3i> out = new ArrayList<BlockPos3i>();
            for (int x = 0; x < sx; x++)
                for (int y = 0; y < sy; y++)
                    for (int z = 0; z < sz; z++)
                        if (on[idx(x, y, z)]) out.add(BlockPos3i.of(x + x0, y + y0, z + z0));
            return out.isEmpty() ? null : new BlockSetRegion(out);
        }
    }

    private static final int[][] FACES = { {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1} };
    private static final int[][] ALL26 = all26();

    private static int[][] all26() {
        int[][] out = new int[26][];
        int n = 0;
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                for (int z = -1; z <= 1; z++)
                    if (x != 0 || y != 0 || z != 0) out[n++] = new int[]{x, y, z};
        return out;
    }

    private static int clampAmount(int n) {
        return Math.max(1, Math.min(MAX_AMOUNT, n));
    }

    /**
     * The shape grown outward by {@code n} blocks all round. Steps alternate face and corner neighbours, so it grows
     * rounded (an octagon in section), not as a diamond or a box.
     */
    public static Region grow(Region r, int n) {
        int steps = clampAmount(n);
        Grid g = Grid.of(r, steps);
        for (int s = 0; s < steps; s++) {
            int[][] dirs = s % 2 == 0 ? FACES : ALL26;
            Grid next = g.blank();
            for (int x = 0; x < g.sx; x++)
                for (int y = 0; y < g.sy; y++)
                    for (int z = 0; z < g.sz; z++) {
                        if (g.on[g.idx(x, y, z)]) { next.on[next.idx(x, y, z)] = true; continue; }
                        for (int[] d : dirs) {
                            if (g.get(x + d[0], y + d[1], z + d[2])) { next.on[next.idx(x, y, z)] = true; break; }
                        }
                    }
            g = next;
        }
        return g.region();
    }

    /** The shape shrunk inward by {@code n} blocks all round; null when nothing is left. */
    public static Region shrink(Region r, int n) {
        int steps = clampAmount(n);
        Grid g = Grid.of(r, 1);
        for (int s = 0; s < steps; s++) {
            int[][] dirs = s % 2 == 0 ? FACES : ALL26;
            Grid next = g.blank();
            boolean any = false;
            for (int x = 0; x < g.sx; x++)
                for (int y = 0; y < g.sy; y++)
                    for (int z = 0; z < g.sz; z++) {
                        if (!g.on[g.idx(x, y, z)]) continue;
                        boolean keep = true;
                        for (int[] d : dirs) {
                            if (!g.get(x + d[0], y + d[1], z + d[2])) { keep = false; break; }
                        }
                        if (keep) { next.on[next.idx(x, y, z)] = true; any = true; }
                    }
            g = next;
            if (!any) return null;
        }
        return g.region();
    }

    /**
     * The shape smoothed: a Gaussian blur of {@code radius} over its cells, kept where the blur is at least
     * {@code threshold} (0..1; one half keeps the shape's size, more shrinks it, less swells it). Corners round off,
     * one-block spikes and dents go.
     */
    public static Region smooth(Region r, int radius, double threshold) {
        int k = clampAmount(radius);
        Grid g = Grid.of(r, k);
        double sigma = Math.max(0.5, k / 2.0);
        double[] kernel = new double[2 * k + 1];
        double sum = 0;
        for (int i = -k; i <= k; i++) {
            kernel[i + k] = Math.exp(-(i * i) / (2 * sigma * sigma));
            sum += kernel[i + k];
        }
        for (int i = 0; i < kernel.length; i++) kernel[i] /= sum;
        float[] a = new float[g.on.length];
        for (int i = 0; i < a.length; i++) a[i] = g.on[i] ? 1f : 0f;
        float[] b = new float[a.length];
        blur(a, b, g, kernel, k, 0);
        blur(b, a, g, kernel, k, 1);
        blur(a, b, g, kernel, k, 2);
        float t = (float) Math.max(0.01, Math.min(0.99, threshold));
        Grid out = g.blank();
        for (int i = 0; i < b.length; i++) out.on[i] = b[i] >= t;
        return out.region();
    }

    /** One pass of the blur along {@code axis} (0 x, 1 y, 2 z), from {@code src} into {@code dst}. */
    private static void blur(float[] src, float[] dst, Grid g, double[] kernel, int k, int axis) {
        for (int x = 0; x < g.sx; x++)
            for (int y = 0; y < g.sy; y++)
                for (int z = 0; z < g.sz; z++) {
                    double v = 0;
                    for (int i = -k; i <= k; i++) {
                        int xx = x + (axis == 0 ? i : 0), yy = y + (axis == 1 ? i : 0), zz = z + (axis == 2 ? i : 0);
                        if (xx < 0 || yy < 0 || zz < 0 || xx >= g.sx || yy >= g.sy || zz >= g.sz) continue;
                        v += src[g.idx(xx, yy, zz)] * kernel[i + k];
                    }
                    dst[g.idx(x, y, z)] = (float) v;
                }
    }

    /**
     * The shape distorted by noise: each cell takes the shape's value from a nearby cell, moved by smooth noise up
     * to {@code strength} blocks; {@code size} is how wide the noise's bumps are. The same {@code seed}, the same
     * result.
     */
    public static Region distort(Region r, int size, int strength, long seed) {
        int s = clampAmount(strength);
        double scale = 1.0 / Math.max(2, size);
        Grid g = Grid.of(r, s);
        Grid out = g.blank();
        for (int x = 0; x < g.sx; x++)
            for (int y = 0; y < g.sy; y++)
                for (int z = 0; z < g.sz; z++) {
                    double wx = x + g.x0, wy = y + g.y0, wz = z + g.z0;
                    int dx = (int) Math.round(s * noise(wx * scale, wy * scale, wz * scale, seed));
                    int dy = (int) Math.round(s * noise(wx * scale, wy * scale, wz * scale, seed + 1013));
                    int dz = (int) Math.round(s * noise(wx * scale, wy * scale, wz * scale, seed + 2027));
                    out.on[out.idx(x, y, z)] = g.get(x + dx, y + dy, z + dz);
                }
        return out.region();
    }

    /** Smooth value noise in -1..1 (trilinear between hashed lattice values). */
    static double noise(double x, double y, double z, long seed) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        double fx = fade(x - x0), fy = fade(y - y0), fz = fade(z - z0);
        double c000 = lattice(x0, y0, z0, seed), c100 = lattice(x0 + 1, y0, z0, seed);
        double c010 = lattice(x0, y0 + 1, z0, seed), c110 = lattice(x0 + 1, y0 + 1, z0, seed);
        double c001 = lattice(x0, y0, z0 + 1, seed), c101 = lattice(x0 + 1, y0, z0 + 1, seed);
        double c011 = lattice(x0, y0 + 1, z0 + 1, seed), c111 = lattice(x0 + 1, y0 + 1, z0 + 1, seed);
        double a = lerp(fx, c000, c100), b = lerp(fx, c010, c110), c = lerp(fx, c001, c101), d = lerp(fx, c011, c111);
        return lerp(fz, lerp(fy, a, b), lerp(fy, c, d));
    }

    private static double fade(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    private static double lattice(int x, int y, int z, long seed) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0xBF58476D1CE4E5B9L + y * 0x94D049BB133111EBL + z * 0x632BE59BD9B4E019L;
        h ^= h >>> 31;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return ((h & 0xFFFFFF) / (double) 0xFFFFFF) * 2 - 1;
    }

    /** The box round the shape. */
    public static Region boundingBox(Region r) {
        return new CuboidRegion(r.getMinimumPoint(), r.getMaximumPoint());
    }

    /** Directions the hull is cut along: every primitive whole vector with parts from -2 to 2 (49 after opposites). */
    private static final int[][] HULL_DIRS = hullDirs();

    private static int[][] hullDirs() {
        List<int[]> out = new ArrayList<int[]>();
        for (int x = -2; x <= 2; x++)
            for (int y = -2; y <= 2; y++)
                for (int z = -2; z <= 2; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    if (gcd(gcd(Math.abs(x), Math.abs(y)), Math.abs(z)) != 1) continue;
                    out.add(new int[]{x, y, z});
                }
        return out.toArray(new int[0][]);
    }

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    /**
     * The shape's convex hull, as blocks: hollows and dents filled, so a crescent becomes a disc segment. Cut along 98
     * directions, which at block size follows the true hull closely.
     */
    public static Region convexHull(Region r) {
        Grid g = Grid.of(r, 0);
        long[] most = new long[HULL_DIRS.length];
        java.util.Arrays.fill(most, Long.MIN_VALUE);
        for (int x = 0; x < g.sx; x++)
            for (int y = 0; y < g.sy; y++)
                for (int z = 0; z < g.sz; z++) {
                    if (!g.on[g.idx(x, y, z)]) continue;
                    for (int i = 0; i < HULL_DIRS.length; i++) {
                        int[] d = HULL_DIRS[i];
                        long v = (long) d[0] * x + (long) d[1] * y + (long) d[2] * z;
                        if (v > most[i]) most[i] = v;
                    }
                }
        Grid out = g.blank();
        for (int x = 0; x < g.sx; x++)
            for (int y = 0; y < g.sy; y++)
                for (int z = 0; z < g.sz; z++) {
                    boolean in = true;
                    for (int i = 0; i < HULL_DIRS.length && in; i++) {
                        int[] d = HULL_DIRS[i];
                        if ((long) d[0] * x + (long) d[1] * y + (long) d[2] * z > most[i]) in = false;
                    }
                    out.on[out.idx(x, y, z)] = in;
                }
        return out.region();
    }
}
