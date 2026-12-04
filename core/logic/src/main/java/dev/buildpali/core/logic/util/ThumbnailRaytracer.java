package dev.buildpali.core.logic.util;

import java.util.Arrays;
import java.util.List;

/**
 * Renders the preview thumbnails of blueprints and voxel objects by tracing parallel rays through their block grid.
 *
 * <p>Parts: render options and block geometry (cubes, boxes, triangles) · best-corner camera pick · ray march ·
 * box and triangle hits · ambient occlusion and supersampling
 *
 * <p>Casts parallel rays through a voxel grid supporting three geometry tiers per palette entry:</p>
 * <ul>
 *   <li>Full opaque cubes (fast single-entry-face sampling)</li>
 *   <li>Axis-aligned bounding box lists (e.g. server {@code VoxelShape} or entity-block fallback)</li>
 *   <li>Triangulated model quads (client {@code BakedQuad} geometry with UVs, cutout alpha, and translucency)</li>
 * </ul>
 *
 * <p>Optionally computes smooth voxel ambient occlusion, evaluates the 4 horizontal corners to pick
 * the most detailed facade, and refines non-full/silhouette pixels with adaptive 2x2 premultiplied-alpha
 * supersampling.</p>
 */
public final class ThumbnailRaytracer {

    public static final int FACE_EAST = 0;   // +X
    public static final int FACE_TOP = 1;    // +Y
    public static final int FACE_SOUTH = 2;  // +Z
    public static final int FACE_WEST = 3;   // -X
    public static final int FACE_BOTTOM = 4; // -Y
    public static final int FACE_NORTH = 5;  // -Z

    private static final double EPS = 1e-5;
    private static final int MAX_CELL_HITS = 64;
    private static final int ALPHA_CUTOFF = 16;
    private static final int ALPHA_OPAQUE = 250;
    private static final int PROBE_GRID = 16;

    private ThumbnailRaytracer() {}

    /** Rendering options controlling AA scope, voxel ambient occlusion, and camera ray direction. */
    public static final class RenderOptions {
        public final boolean smoothSilhouette;
        public final boolean ambientOcclusion;
        public final double dx;
        public final double dy;
        public final double dz;

        public RenderOptions(
            boolean smoothSilhouette,
            boolean ambientOcclusion,
            double dx,
            double dy,
            double dz
        ) {
            this.smoothSilhouette = smoothSilhouette;
            this.ambientOcclusion = ambientOcclusion;
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-6) {
                this.dx = -1.0;
                this.dy = -1.0;
                this.dz = -1.0;
            } else {
                // Normalize to keep DDA t-bounds well-conditioned
                this.dx = dx / len;
                this.dy = dy / len;
                this.dz = dz / len;
            }
        }

        public static RenderOptions classic() {
            return new RenderOptions(false, false, -1.0, -1.0, -1.0);
        }

        public static RenderOptions enhanced(double dx, double dy, double dz) {
            return new RenderOptions(true, true, dx, dy, dz);
        }
    }

    /**
     * Precomputed triangle from a model quad, with Möller–Trumbore constants invariant
     * to ray origin precalculated for a fixed ray direction {@code (dx, dy, dz)}.
     */
    public static final class Tri {
        public final float ax, ay, az;
        public final float e1x, e1y, e1z;
        public final float e2x, e2y, e2z;
        public final float px, py, pz;
        public final float nx, ny, nz;
        public final float invDet;
        public final float tu0, tv0, dTu1, dTv1, dTu2, dTv2;
        public final float shade;
        public final int texId;
        public final int quadOrder;

        private Tri(
            float ax, float ay, float az,
            float e1x, float e1y, float e1z,
            float e2x, float e2y, float e2z,
            float px, float py, float pz,
            float nx, float ny, float nz,
            float invDet,
            float tu0, float tv0, float dTu1, float dTv1, float dTu2, float dTv2,
            float shade, int texId, int quadOrder
        ) {
            this.ax = ax; this.ay = ay; this.az = az;
            this.e1x = e1x; this.e1y = e1y; this.e1z = e1z;
            this.e2x = e2x; this.e2y = e2y; this.e2z = e2z;
            this.px = px; this.py = py; this.pz = pz;
            this.nx = nx; this.ny = ny; this.nz = nz;
            this.invDet = invDet;
            this.tu0 = tu0; this.tv0 = tv0;
            this.dTu1 = dTu1; this.dTv1 = dTv1;
            this.dTu2 = dTu2; this.dTv2 = dTv2;
            this.shade = shade;
            this.texId = texId;
            this.quadOrder = quadOrder;
        }

        /** Creates a front-facing triangle against classic isometric ray {@code (-1, -1, -1)}. */
        public static Tri createFrontFacing(
            float ax, float ay, float az, float tua, float tva,
            float bx, float by, float bz, float tub, float tvb,
            float cx, float cy, float cz, float tuc, float tvc,
            int texId, int quadOrder
        ) {
            return createFrontFacing(
                ax, ay, az, tua, tva,
                bx, by, bz, tub, tvb,
                cx, cy, cz, tuc, tvc,
                -1.0, -1.0, -1.0,
                texId, quadOrder
            );
        }

        /**
         * Creates a front-facing triangle against ray direction {@code (dx, dy, dz)},
         * or returns {@code null} if degenerate or back-facing.
         */
        public static Tri createFrontFacing(
            float ax, float ay, float az, float tua, float tva,
            float bx, float by, float bz, float tub, float tvb,
            float cx, float cy, float cz, float tuc, float tvc,
            double dx, double dy, double dz,
            int texId, int quadOrder
        ) {
            float e1x = bx - ax, e1y = by - ay, e1z = bz - az;
            float e2x = cx - ax, e2y = cy - ay, e2z = cz - az;
            double[] dir = normalizeRay(dx, dy, dz);
            // P = D x e2 using unit D so invDet/tHit scale matches CameraBasis identically
            float fdx = (float) dir[0], fdy = (float) dir[1], fdz = (float) dir[2];
            float px = fdy * e2z - fdz * e2y;
            float py = fdz * e2x - fdx * e2z;
            float pz = fdx * e2y - fdy * e2x;
            float det = e1x * px + e1y * py + e1z * pz;
            if (det <= 1e-6f) {
                return null;
            }
            float nx = e1y * e2z - e1z * e2y;
            float ny = e1z * e2x - e1x * e2z;
            float nz = e1x * e2y - e1y * e2x;
            float lenSq = nx * nx + ny * ny + nz * nz;
            if (lenSq <= 1e-12f) {
                return null;
            }
            double invLen = 1.0 / Math.sqrt(lenSq);
            double ux = nx * invLen, uy = ny * invLen, uz = nz * invLen;
            float shade = (float) (
                ux * ux * (ux >= 0 ? 0.68 : 0.64)
                    + uy * uy * (uy >= 0 ? 1.00 : 0.54)
                    + uz * uz * (uz >= 0 ? 0.82 : 0.78)
            );
            return new Tri(
                ax, ay, az,
                e1x, e1y, e1z,
                e2x, e2y, e2z,
                px, py, pz,
                (float) ux, (float) uy, (float) uz,
                1.0f / det,
                tua, tva, tub - tua, tvb - tva, tuc - tua, tvc - tva,
                shade, texId, quadOrder
            );
        }
    }

    /**
     * Sub-voxel geometry for one palette entry.
     * Index 0 in the palette is unused (empty cell).
     */
    public static final class BlockGeometry {
        public final boolean fullOpaqueCube;
        /** Flat {@code [minX, minY, minZ, maxX, maxY, maxZ, ...]} boxes in {@code [0,1]} cell space, or null. */
        public final double[] boxes;
        /** Front-facing triangles in {@code [0,1]} cell space, or null. */
        public final Tri[] tris;
        /** Used when {@link #boxes} or {@link #fullOpaqueCube} samples a single particle/face shader. */
        public final boolean translucent;

        private BlockGeometry(boolean fullOpaqueCube, double[] boxes, Tri[] tris, boolean translucent) {
            this.fullOpaqueCube = fullOpaqueCube;
            this.boxes = boxes;
            this.tris = tris;
            this.translucent = translucent;
        }

        public static BlockGeometry fullCube() {
            return new BlockGeometry(true, null, null, false);
        }

        public static BlockGeometry ofBoxes(double[] boxes, boolean translucent) {
            return new BlockGeometry(false, boxes, null, translucent);
        }

        public static BlockGeometry ofTris(Tri[] tris) {
            return new BlockGeometry(false, null, tris, true);
        }
    }

    /** Supplies ABGR texels/colors for a palette entry or triangle hit. */
    public interface Shader {
        /** Samples an axis-aligned cube or box face at local face coordinates {@code (u, v)} in {@code [0, 1]}. */
        int sampleBoxFace(int paletteIdx, int face, double u, double v);

        /** Samples a triangle texel at normalized sprite coordinates {@code (u, v)} with precomputed {@code shade}. */
        default int sampleTri(int paletteIdx, Tri tri, double u, double v) {
            return 0;
        }
    }

    private static final class CameraBasis {
        final double dx, dy, dz;
        final double invAbsDx, invAbsDy, invAbsDz;
        final int stepX, stepY, stepZ;
        final double rx, rz;       // Right axis (ry == 0)
        final double ux, uy, uz;   // Up axis
        final double cx, cy, cz;
        final double scale;
        final double reach;

        CameraBasis(int gw, int gh, int gl, double rawDx, double rawDy, double rawDz, int size) {
            double[] dir = normalizeRay(rawDx, rawDy, rawDz);
            this.dx = dir[0];
            this.dy = dir[1];
            this.dz = dir[2];
            this.invAbsDx = 1.0 / Math.abs(this.dx);
            this.invAbsDy = 1.0 / Math.abs(this.dy);
            this.invAbsDz = 1.0 / Math.abs(this.dz);
            this.stepX = this.dx >= 0.0 ? 1 : -1;
            this.stepY = this.dy >= 0.0 ? 1 : -1;
            this.stepZ = this.dz >= 0.0 ? 1 : -1;

            // Right = normalize(F x UP(0,1,0)) = normalize(-dz, 0, dx)
            double rLen = Math.sqrt(this.dz * this.dz + this.dx * this.dx);
            this.rx = -this.dz / rLen;
            this.rz = this.dx / rLen;

            // Up = R x F (with ry == 0)
            this.ux = -this.rz * this.dy;
            this.uy = this.rz * this.dx - this.rx * this.dz;
            this.uz = this.rx * this.dy;

            this.cx = gw / 2.0;
            this.cy = gh / 2.0;
            this.cz = gl / 2.0;
            double spanRight = gw * Math.abs(this.rx) + gl * Math.abs(this.rz);
            double spanUp = gw * Math.abs(this.ux) + gh * Math.abs(this.uy) + gl * Math.abs(this.uz);
            this.scale = Math.max(spanRight, spanUp) / (size * 0.94);
            this.reach = Math.sqrt((double) gw * gw + (double) gh * gh + (double) gl * gl) + 2.0;
        }
    }

    private static final class RayScratch {
        boolean touchedNonFull;
        double rAcc, gAcc, bAcc, aAcc;
        final double[] hitT = new double[MAX_CELL_HITS];
        final int[] hitOrder = new int[MAX_CELL_HITS];
        final Tri[] hitTri = new Tri[MAX_CELL_HITS];
        final double[] hitU = new double[MAX_CELL_HITS];
        final double[] hitV = new double[MAX_CELL_HITS];
        final double[] hitX = new double[MAX_CELL_HITS];
        final double[] hitY = new double[MAX_CELL_HITS];
        final double[] hitZ = new double[MAX_CELL_HITS];

        void reset() {
            touchedNonFull = false;
            rAcc = 0.0;
            gAcc = 0.0;
            bAcc = 0.0;
            aAcc = 0.0;
        }

        boolean accumulate(int abgr) {
            int alpha = (abgr >>> 24) & 0xFF;
            if (alpha < ALPHA_CUTOFF) return false;
            double remain = 1.0 - aAcc;
            double fa = alpha / 255.0;
            rAcc += remain * fa * (abgr & 0xFF);
            gAcc += remain * fa * ((abgr >> 8) & 0xFF);
            bAcc += remain * fa * ((abgr >> 16) & 0xFF);
            aAcc += remain * fa;
            return aAcc >= 0.98;
        }
    }

    /**
     * Probes all 4 diagonal corners ({@code 0=SE, 1=SW, 2=NW, 3=NE}) on the voxel grid to choose
     * the view with the richest visible palette variety, non-full detail, and depth relief.
     * Ties prefer corner {@code 0} (SE).
     */
    public static int pickBestCorner(
        int[] grid,
        int gw,
        int gh,
        int gl,
        boolean[] fullCubePalette
    ) {
        if (grid == null || gw <= 0 || gh <= 0 || gl <= 0 || fullCubePalette == null) {
            return 0;
        }
        int paletteCap = fullCubePalette.length;
        boolean[] seenPalette = new boolean[paletteCap];
        int bestCorner = 0;
        double bestScore = -1.0;
        double seScore = 0.0;

        for (int corner = 0; corner < 4; corner++) {
            double[] dir = tiltedRayForCorner(corner);
            CameraBasis cam = new CameraBasis(gw, gh, gl, dir[0], dir[1], dir[2], PROBE_GRID);
            Arrays.fill(seenPalette, false);

            int uniqueSeen = 0;
            int nonFullHits = 0;
            int totalHits = 0;
            double depthRelief = 0.0;
            double prevDepth = -1.0;

            for (int py = 0; py < PROBE_GRID; py++) {
                prevDepth = -1.0;
                for (int px = 0; px < PROBE_GRID; px++) {
                    double a = (px + 0.5 - PROBE_GRID / 2.0) * cam.scale;
                    double b = (PROBE_GRID / 2.0 - (py + 0.5)) * cam.scale;
                    double ox = cam.cx + a * cam.rx + b * cam.ux - cam.reach * cam.dx;
                    double oy = cam.cy + b * cam.uy - cam.reach * cam.dy;
                    double oz = cam.cz + a * cam.rz + b * cam.uz - cam.reach * cam.dz;

                    long hit = probeFirstCell(grid, gw, gh, gl, cam, ox, oy, oz);
                    if (hit < 0) {
                        prevDepth = -1.0;
                        continue;
                    }
                    int palIdx = (int) (hit & 0xFFFFFFFFL);
                    int depthBits = (int) (hit >>> 32);
                    double depth = Float.intBitsToFloat(depthBits);

                    totalHits++;
                    if (palIdx > 0 && palIdx < paletteCap) {
                        if (!seenPalette[palIdx]) {
                            seenPalette[palIdx] = true;
                            uniqueSeen++;
                        }
                        if (!fullCubePalette[palIdx]) {
                            nonFullHits++;
                        }
                    }
                    if (prevDepth >= 0.0) {
                        depthRelief += Math.min(4.0, Math.abs(depth - prevDepth));
                    }
                    prevDepth = depth;
                }
            }

            double score = totalHits * 0.25 + uniqueSeen * 12.0 + nonFullHits * 1.5 + depthRelief * 1.0;
            if (corner == 0) {
                seScore = score;
                bestScore = score;
                bestCorner = 0;
            } else if (score > seScore * 1.06 && score > bestScore) {
                // Keep classic SE when corners are essentially symmetric
                bestScore = score;
                bestCorner = corner;
            }
        }
        return bestCorner;
    }

    /**
     * Returns a slightly tilted orthographic ray direction {@code (dx, dy, dz)} looking from
     * corner {@code 0=SE, 1=SW, 2=NW, 3=NE} inward toward the structure center.
     *
     * <p>Uses a subtle yaw asymmetry (~6 degrees off 45) and slightly lower pitch so vertical
     * facades separate cleanly from roofs and staircase edges avoid Escher alignment.</p>
     */
    public static double[] tiltedRayForCorner(int corner) {
        switch (corner & 3) {
            case 1:  return new double[]{ 0.88, -0.80, -1.08}; // SW
            case 2:  return new double[]{ 1.08, -0.80,  0.88}; // NW
            case 3:  return new double[]{-0.88, -0.80,  1.08}; // NE
            default: return new double[]{-1.08, -0.80, -0.88}; // SE
        }
    }

    /** Renders with classic SE {@code (-1, -1, -1)} view, no AO, and AA only on non-full cells. */
    public static int[] render(
        int[] grid,
        int gw,
        int gh,
        int gl,
        List<BlockGeometry> palette,
        Shader shader,
        int size
    ) {
        return render(grid, gw, gh, gl, palette, shader, size, RenderOptions.classic());
    }

    /**
     * Renders an isometric/tilted thumbnail into a {@code size * size} ABGR array.
     *
     * @param grid    row-major {@code (y * gl + z) * gw + x} palette indices (0 = empty)
     * @param gw      grid width (X)
     * @param gh      grid height (Y)
     * @param gl      grid length (Z)
     * @param palette palette geometry list where index 0 is ignored
     * @param shader  color/texture sampler
     * @param size    output square image dimension in pixels
     * @param options AA, AO, and camera ray direction options
     * @return {@code size * size} ABGR pixel array
     */
    public static int[] render(
        int[] grid,
        int gw,
        int gh,
        int gl,
        List<BlockGeometry> palette,
        Shader shader,
        int size,
        RenderOptions options
    ) {
        int[] out = new int[Math.max(0, size) * Math.max(0, size)];
        if (grid == null || gw <= 0 || gh <= 0 || gl <= 0 || size <= 0 || palette == null || shader == null) {
            return out;
        }
        RenderOptions opts = options != null ? options : RenderOptions.classic();
        CameraBasis cam = new CameraBasis(gw, gh, gl, opts.dx, opts.dy, opts.dz, size);

        boolean[] touchedNonFull = new boolean[size * size];
        RayScratch scratch = new RayScratch();

        // Pass 1: single center ray per pixel
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                int idx = py * size + px;
                out[idx] = traceSample(grid, gw, gh, gl, palette, shader, cam, opts.ambientOcclusion, size, px + 0.5, py + 0.5, scratch);
                touchedNonFull[idx] = scratch.touchedNonFull;
            }
        }

        // Pass 2: mark pixels needing 2x2 adaptive supersampling
        boolean[] needAa = new boolean[size * size];
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                int idx = py * size + px;
                if (touchedNonFull[idx] || hasNeighborNonFullOrEdge(out, touchedNonFull, px, py, size, opts.smoothSilhouette)) {
                    needAa[idx] = true;
                }
            }
        }

        // Refine marked pixels with 2x2 premultiplied-alpha supersampling
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                int idx = py * size + px;
                if (!needAa[idx]) continue;
                int c00 = traceSample(grid, gw, gh, gl, palette, shader, cam, opts.ambientOcclusion, size, px + 0.25, py + 0.25, scratch);
                int c10 = traceSample(grid, gw, gh, gl, palette, shader, cam, opts.ambientOcclusion, size, px + 0.75, py + 0.25, scratch);
                int c01 = traceSample(grid, gw, gh, gl, palette, shader, cam, opts.ambientOcclusion, size, px + 0.25, py + 0.75, scratch);
                int c11 = traceSample(grid, gw, gh, gl, palette, shader, cam, opts.ambientOcclusion, size, px + 0.75, py + 0.75, scratch);
                out[idx] = averagePremultiplied4(c00, c10, c01, c11);
            }
        }

        return out;
    }

    private static boolean hasNeighborNonFullOrEdge(
        int[] out,
        boolean[] touchedNonFull,
        int px,
        int py,
        int size,
        boolean smoothSilhouette
    ) {
        int centerAlpha = out[py * size + px] >>> 24;
        for (int dy = -1; dy <= 1; dy++) {
            int ny = py + dy;
            if (ny < 0 || ny >= size) continue;
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dy == 0) continue;
                int nx = px + dx;
                if (nx < 0 || nx >= size) continue;
                int nIdx = ny * size + nx;
                if (touchedNonFull[nIdx]) return true;
                if (smoothSilhouette && (dx == 0 || dy == 0)) {
                    int nAlpha = out[nIdx] >>> 24;
                    if ((centerAlpha == 0) != (nAlpha == 0)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static long probeFirstCell(int[] grid, int gw, int gh, int gl, CameraBasis cam, double ox, double oy, double oz) {
        double tMinX = cam.dx < 0.0 ? (ox - gw) * cam.invAbsDx : -ox * cam.invAbsDx;
        double tMaxX = cam.dx < 0.0 ? ox * cam.invAbsDx : (gw - ox) * cam.invAbsDx;
        double tMinY = cam.dy < 0.0 ? (oy - gh) * cam.invAbsDy : -oy * cam.invAbsDy;
        double tMaxY = cam.dy < 0.0 ? oy * cam.invAbsDy : (gh - oy) * cam.invAbsDy;
        double tMinZ = cam.dz < 0.0 ? (oz - gl) * cam.invAbsDz : -oz * cam.invAbsDz;
        double tMaxZ = cam.dz < 0.0 ? oz * cam.invAbsDz : (gl - oz) * cam.invAbsDz;

        double t = Math.max(tMinX, Math.max(tMinY, tMinZ));
        double tExit = Math.min(tMaxX, Math.min(tMaxY, tMaxZ));
        if (t >= tExit) return -1L;

        int x = clamp((int) Math.floor(ox + t * cam.dx + cam.stepX * 1e-7), gw);
        int y = clamp((int) Math.floor(oy + t * cam.dy + cam.stepY * 1e-7), gh);
        int z = clamp((int) Math.floor(oz + t * cam.dz + cam.stepZ * 1e-7), gl);

        double nextX = ((x + (cam.stepX > 0 ? 1 : 0)) - ox) / cam.dx;
        double nextY = ((y + (cam.stepY > 0 ? 1 : 0)) - oy) / cam.dy;
        double nextZ = ((z + (cam.stepZ > 0 ? 1 : 0)) - oz) / cam.dz;

        while (true) {
            int palIdx = grid[(y * gl + z) * gw + x];
            if (palIdx > 0) {
                int depthBits = Float.floatToRawIntBits((float) t);
                return (((long) depthBits) << 32) | (palIdx & 0xFFFFFFFFL);
            }
            if (nextY <= nextX && nextY <= nextZ) {
                y += cam.stepY;
                if (y < 0 || y >= gh) break;
                t = nextY;
                nextY += cam.invAbsDy;
            } else if (nextX <= nextZ) {
                x += cam.stepX;
                if (x < 0 || x >= gw) break;
                t = nextX;
                nextX += cam.invAbsDx;
            } else {
                z += cam.stepZ;
                if (z < 0 || z >= gl) break;
                t = nextZ;
                nextZ += cam.invAbsDz;
            }
        }
        return -1L;
    }

    private static int traceSample(
        int[] grid,
        int gw,
        int gh,
        int gl,
        List<BlockGeometry> palette,
        Shader shader,
        CameraBasis cam,
        boolean applyAo,
        int size,
        double fpx,
        double fpy,
        RayScratch scratch
    ) {
        scratch.reset();
        double a = (fpx - size / 2.0) * cam.scale;
        double b = (size / 2.0 - fpy) * cam.scale;
        double ox = cam.cx + a * cam.rx + b * cam.ux - cam.reach * cam.dx;
        double oy = cam.cy + b * cam.uy - cam.reach * cam.dy;
        double oz = cam.cz + a * cam.rz + b * cam.uz - cam.reach * cam.dz;
        return march(grid, gw, gh, gl, palette, shader, cam, applyAo, ox, oy, oz, scratch);
    }

    private static int march(
        int[] grid,
        int gw,
        int gh,
        int gl,
        List<BlockGeometry> palette,
        Shader shader,
        CameraBasis cam,
        boolean applyAo,
        double ox,
        double oy,
        double oz,
        RayScratch scratch
    ) {
        double tMinX = cam.dx < 0.0 ? (ox - gw) * cam.invAbsDx : -ox * cam.invAbsDx;
        double tMaxX = cam.dx < 0.0 ? ox * cam.invAbsDx : (gw - ox) * cam.invAbsDx;
        double tMinY = cam.dy < 0.0 ? (oy - gh) * cam.invAbsDy : -oy * cam.invAbsDy;
        double tMaxY = cam.dy < 0.0 ? oy * cam.invAbsDy : (gh - oy) * cam.invAbsDy;
        double tMinZ = cam.dz < 0.0 ? (oz - gl) * cam.invAbsDz : -oz * cam.invAbsDz;
        double tMaxZ = cam.dz < 0.0 ? oz * cam.invAbsDz : (gl - oz) * cam.invAbsDz;

        double t = Math.max(tMinX, Math.max(tMinY, tMinZ));
        double tExit = Math.min(tMaxX, Math.min(tMaxY, tMaxZ));
        if (t >= tExit) return 0;

        int entryX = cam.stepX < 0 ? FACE_EAST : FACE_WEST;
        int entryY = cam.stepY < 0 ? FACE_TOP : FACE_BOTTOM;
        int entryZ = cam.stepZ < 0 ? FACE_SOUTH : FACE_NORTH;

        int face = t == tMinY ? entryY : t == tMinX ? entryX : entryZ;
        int x = clamp((int) Math.floor(ox + t * cam.dx + cam.stepX * 1e-7), gw);
        int y = clamp((int) Math.floor(oy + t * cam.dy + cam.stepY * 1e-7), gh);
        int z = clamp((int) Math.floor(oz + t * cam.dz + cam.stepZ * 1e-7), gl);

        double nextX = ((x + (cam.stepX > 0 ? 1 : 0)) - ox) / cam.dx;
        double nextY = ((y + (cam.stepY > 0 ? 1 : 0)) - oy) / cam.dy;
        double nextZ = ((z + (cam.stepZ > 0 ? 1 : 0)) - oz) / cam.dz;

        while (true) {
            double tCellExit = Math.min(nextX, Math.min(nextY, nextZ));
            int palIdx = grid[(y * gl + z) * gw + x];
            if (palIdx > 0 && palIdx < palette.size()) {
                BlockGeometry geom = palette.get(palIdx);
                if (geom != null) {
                    if (geom.fullOpaqueCube) {
                        double fx = clamp01(ox + t * cam.dx - x);
                        double fy = clamp01(oy + t * cam.dy - y);
                        double fz = clamp01(oz + t * cam.dz - z);
                        int abgr = shader.sampleBoxFace(palIdx, face, faceU(face, fx, fz), faceV(face, fy, fz));
                        int alpha = (abgr >>> 24) & 0xFF;
                        if (applyAo && alpha >= ALPHA_OPAQUE) {
                            double ao = sampleFaceAo(grid, gw, gh, gl, palette, x, y, z, face, fx, fy, fz, false);
                            abgr = scaleRgb(abgr, ao);
                        }
                        if (alpha >= ALPHA_OPAQUE && scratch.aAcc == 0.0) {
                            return abgr;
                        }
                        scratch.touchedNonFull = true;
                        if (scratch.accumulate(abgr)) {
                            return finishAccum(scratch.rAcc, scratch.gAcc, scratch.bAcc, scratch.aAcc);
                        }
                    } else {
                        scratch.touchedNonFull = true;
                        double rx = ox - x, ry = oy - y, rz = oz - z;
                        if (geom.tris != null && geom.tris.length > 0) {
                            if (evalTris(geom.tris, palIdx, shader, grid, gw, gh, gl, palette, applyAo, cam, x, y, z, rx, ry, rz, t, tCellExit, scratch)) {
                                return finishAccum(scratch.rAcc, scratch.gAcc, scratch.bAcc, scratch.aAcc);
                            }
                        } else if (geom.boxes != null && geom.boxes.length >= 6) {
                            int hitColor = evalBoxes(geom, palIdx, face, shader, grid, gw, gh, gl, palette, applyAo, cam, x, y, z, rx, ry, rz, t, tCellExit);
                            if (hitColor != 0) {
                                int alpha = (hitColor >>> 24) & 0xFF;
                                if (alpha >= ALPHA_OPAQUE && scratch.aAcc == 0.0) {
                                    return hitColor;
                                }
                                if (scratch.accumulate(hitColor)) {
                                    return finishAccum(scratch.rAcc, scratch.gAcc, scratch.bAcc, scratch.aAcc);
                                }
                            }
                        }
                    }
                }
            }

            if (nextY <= nextX && nextY <= nextZ) {
                y += cam.stepY;
                if (y < 0 || y >= gh) break;
                t = nextY;
                nextY += cam.invAbsDy;
                face = entryY;
            } else if (nextX <= nextZ) {
                x += cam.stepX;
                if (x < 0 || x >= gw) break;
                t = nextX;
                nextX += cam.invAbsDx;
                face = entryX;
            } else {
                z += cam.stepZ;
                if (z < 0 || z >= gl) break;
                t = nextZ;
                nextZ += cam.invAbsDz;
                face = entryZ;
            }
        }
        return finishAccum(scratch.rAcc, scratch.gAcc, scratch.bAcc, scratch.aAcc);
    }

    private static int evalBoxes(
        BlockGeometry geom,
        int palIdx,
        int cellEntryFace,
        Shader shader,
        int[] grid, int gw, int gh, int gl,
        List<BlockGeometry> palette,
        boolean applyAo,
        CameraBasis cam,
        int cx, int cy, int cz,
        double rx, double ry, double rz,
        double tCellEnter, double tCellExit
    ) {
        double[] boxes = geom.boxes;
        double bestT = Double.POSITIVE_INFINITY;
        int bestFace = cellEntryFace;
        int xFace = cam.stepX < 0 ? FACE_EAST : FACE_WEST;
        int yFace = cam.stepY < 0 ? FACE_TOP : FACE_BOTTOM;
        int zFace = cam.stepZ < 0 ? FACE_SOUTH : FACE_NORTH;

        for (int i = 0; i + 5 < boxes.length; i += 6) {
            double tx0 = ((cam.dx < 0.0 ? boxes[i + 3] : boxes[i]) - rx) / cam.dx;
            double tx1 = ((cam.dx < 0.0 ? boxes[i] : boxes[i + 3]) - rx) / cam.dx;
            double ty0 = ((cam.dy < 0.0 ? boxes[i + 4] : boxes[i + 1]) - ry) / cam.dy;
            double ty1 = ((cam.dy < 0.0 ? boxes[i + 1] : boxes[i + 4]) - ry) / cam.dy;
            double tz0 = ((cam.dz < 0.0 ? boxes[i + 5] : boxes[i + 2]) - rz) / cam.dz;
            double tz1 = ((cam.dz < 0.0 ? boxes[i + 2] : boxes[i + 5]) - rz) / cam.dz;

            double bEnter = Math.max(tx0, Math.max(ty0, tz0));
            double bExit = Math.min(tx1, Math.min(ty1, tz1));
            if (bEnter > bExit || bExit < tCellEnter - EPS || bEnter > tCellExit + EPS) {
                continue;
            }
            double tHit = Math.max(bEnter, tCellEnter);
            if (tHit < bestT) {
                bestT = tHit;
                if (bEnter >= tCellEnter - 1e-9) {
                    if (ty0 >= tx0 && ty0 >= tz0) bestFace = yFace;
                    else if (tx0 >= tz0) bestFace = xFace;
                    else bestFace = zFace;
                } else {
                    bestFace = cellEntryFace;
                }
            }
        }
        if (!Double.isFinite(bestT)) {
            return 0;
        }
        double fx = clamp01(rx + bestT * cam.dx);
        double fy = clamp01(ry + bestT * cam.dy);
        double fz = clamp01(rz + bestT * cam.dz);
        if (geom.translucent && isSameNeighborBoundary(grid, gw, gh, gl, cx, cy, cz, palIdx, bestFace, fx, fy, fz)) {
            return 0;
        }
        int abgr = shader.sampleBoxFace(palIdx, bestFace, faceU(bestFace, fx, fz), faceV(bestFace, fy, fz));
        if (applyAo && ((abgr >>> 24) & 0xFF) >= ALPHA_OPAQUE) {
            boolean recessed = isRecessedOnFace(bestFace, fx, fy, fz);
            double ao = sampleFaceAo(grid, gw, gh, gl, palette, cx, cy, cz, bestFace, fx, fy, fz, recessed);
            abgr = scaleRgb(abgr, ao);
        }
        return abgr;
    }

    private static boolean evalTris(
        Tri[] tris,
        int palIdx,
        Shader shader,
        int[] grid, int gw, int gh, int gl,
        List<BlockGeometry> palette,
        boolean applyAo,
        CameraBasis cam,
        int cx, int cy, int cz,
        double rx, double ry, double rz,
        double tCellEnter, double tCellExit,
        RayScratch scratch
    ) {
        int hitCount = 0;
        double minT = tCellEnter - 1e-4;
        double maxT = tCellExit + 1e-4;
        for (Tri tri : tris) {
            double tx = rx - tri.ax;
            double ty = ry - tri.ay;
            double tz = rz - tri.az;
            double b1 = (tx * tri.px + ty * tri.py + tz * tri.pz) * tri.invDet;
            if (b1 < -1e-4 || b1 > 1.0 + 1e-4) continue;
            // Q = T x e1
            double qx = ty * tri.e1z - tz * tri.e1y;
            double qy = tz * tri.e1x - tx * tri.e1z;
            double qz = tx * tri.e1y - ty * tri.e1x;
            double b2 = (cam.dx * qx + cam.dy * qy + cam.dz * qz) * tri.invDet;
            if (b2 < -1e-4 || b1 + b2 > 1.0 + 1e-4) continue;
            double tHit = (tri.e2x * qx + tri.e2y * qy + tri.e2z * qz) * tri.invDet;
            if (tHit < minT || tHit > maxT) continue;

            if (hitCount < MAX_CELL_HITS) {
                double u = tri.tu0 + b1 * tri.dTu1 + b2 * tri.dTu2;
                double v = tri.tv0 + b1 * tri.dTv1 + b2 * tri.dTv2;
                double hx = clamp01(rx + tHit * cam.dx);
                double hy = clamp01(ry + tHit * cam.dy);
                double hz = clamp01(rz + tHit * cam.dz);
                // Insert sorted by ascending tHit, breaking ties by descending quadOrder (overlays on top)
                int pos = hitCount;
                while (pos > 0) {
                    double dt = tHit - scratch.hitT[pos - 1];
                    if (dt > 1e-5 || (Math.abs(dt) <= 1e-5 && tri.quadOrder <= scratch.hitOrder[pos - 1])) {
                        break;
                    }
                    scratch.hitT[pos] = scratch.hitT[pos - 1];
                    scratch.hitOrder[pos] = scratch.hitOrder[pos - 1];
                    scratch.hitTri[pos] = scratch.hitTri[pos - 1];
                    scratch.hitU[pos] = scratch.hitU[pos - 1];
                    scratch.hitV[pos] = scratch.hitV[pos - 1];
                    scratch.hitX[pos] = scratch.hitX[pos - 1];
                    scratch.hitY[pos] = scratch.hitY[pos - 1];
                    scratch.hitZ[pos] = scratch.hitZ[pos - 1];
                    pos--;
                }
                scratch.hitT[pos] = tHit;
                scratch.hitOrder[pos] = tri.quadOrder;
                scratch.hitTri[pos] = tri;
                scratch.hitU[pos] = u;
                scratch.hitV[pos] = v;
                scratch.hitX[pos] = hx;
                scratch.hitY[pos] = hy;
                scratch.hitZ[pos] = hz;
                hitCount++;
            }
        }

        for (int i = 0; i < hitCount; i++) {
            Tri tri = scratch.hitTri[i];
            int abgr = shader.sampleTri(palIdx, tri, scratch.hitU[i], scratch.hitV[i]);
            int alpha = (abgr >>> 24) & 0xFF;
            if (alpha < ALPHA_CUTOFF) {
                continue;
            }
            int domFace = dominantFace(tri.nx, tri.ny, tri.nz);
            double hx = scratch.hitX[i], hy = scratch.hitY[i], hz = scratch.hitZ[i];
            if (alpha < ALPHA_OPAQUE && isSameNeighborBoundary(grid, gw, gh, gl, cx, cy, cz, palIdx, domFace, hx, hy, hz)) {
                continue;
            }
            if (applyAo && alpha >= ALPHA_OPAQUE) {
                boolean recessed = isRecessedOnFace(domFace, hx, hy, hz);
                double ao = sampleFaceAo(grid, gw, gh, gl, palette, cx, cy, cz, domFace, hx, hy, hz, recessed);
                abgr = scaleRgb(abgr, ao);
            }
            if (scratch.accumulate(abgr)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSameNeighborBoundary(
        int[] grid, int gw, int gh, int gl,
        int cx, int cy, int cz,
        int palIdx, int face,
        double fx, double fy, double fz
    ) {
        int nx = cx, ny = cy, nz = cz;
        switch (face) {
            case FACE_EAST:
                if (fx < 0.995) return false;
                nx++;
                break;
            case FACE_WEST:
                if (fx > 0.005) return false;
                nx--;
                break;
            case FACE_TOP:
                if (fy < 0.995) return false;
                ny++;
                break;
            case FACE_BOTTOM:
                if (fy > 0.005) return false;
                ny--;
                break;
            case FACE_SOUTH:
                if (fz < 0.995) return false;
                nz++;
                break;
            case FACE_NORTH:
                if (fz > 0.005) return false;
                nz--;
                break;
            default:
                return false;
        }
        if (nx < 0 || ny < 0 || nz < 0 || nx >= gw || ny >= gh || nz >= gl) {
            return false;
        }
        return grid[(ny * gl + nz) * gw + nx] == palIdx;
    }

    private static int dominantFace(float nx, float ny, float nz) {
        float ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
        if (ay >= ax && ay >= az) {
            return ny >= 0.0f ? FACE_TOP : FACE_BOTTOM;
        }
        if (ax >= az) {
            return nx >= 0.0f ? FACE_EAST : FACE_WEST;
        }
        return nz >= 0.0f ? FACE_SOUTH : FACE_NORTH;
    }

    private static boolean isRecessedOnFace(int face, double fx, double fy, double fz) {
        switch (face) {
            case FACE_EAST: return fx < 0.78;
            case FACE_WEST: return fx > 0.22;
            case FACE_TOP: return fy < 0.78;
            case FACE_BOTTOM: return fy > 0.22;
            case FACE_SOUTH: return fz < 0.78;
            case FACE_NORTH: return fz > 0.22;
            default: return false;
        }
    }

    /**
     * Smooth bilinear voxel ambient occlusion against neighboring {@code fullOpaqueCube} cells.
     * When {@code samePlane} is true (recessed stairs/slabs), checks neighbors in the same cell
     * layer rather than one cell outward along the face normal.
     */
    private static double sampleFaceAo(
        int[] grid, int gw, int gh, int gl, List<BlockGeometry> palette,
        int x, int y, int z,
        int face, double fx, double fy, double fz,
        boolean samePlane
    ) {
        int ox = x, oy = y, oz = z;
        double u, v;
        // TANGENT axes (ux,uy,uz) and (vx,vy,vz)
        int ux = 0, uy = 0, uz = 0;
        int vx = 0, vy = 0, vz = 0;
        switch (face) {
            case FACE_TOP:
                if (!samePlane) oy++;
                u = fx; v = fz; ux = 1; vz = 1;
                break;
            case FACE_BOTTOM:
                if (!samePlane) oy--;
                u = fx; v = fz; ux = 1; vz = 1;
                break;
            case FACE_EAST:
                if (!samePlane) ox++;
                u = fy; v = fz; uy = 1; vz = 1;
                break;
            case FACE_WEST:
                if (!samePlane) ox--;
                u = fy; v = fz; uy = 1; vz = 1;
                break;
            case FACE_SOUTH:
                if (!samePlane) oz++;
                u = fx; v = fy; ux = 1; vy = 1;
                break;
            case FACE_NORTH:
            default:
                if (!samePlane) oz--;
                u = fx; v = fy; ux = 1; vy = 1;
                break;
        }

        double a00 = cornerAo(grid, gw, gh, gl, palette, ox, oy, oz, -ux, -uy, -uz, -vx, -vy, -vz);
        double a10 = cornerAo(grid, gw, gh, gl, palette, ox, oy, oz, ux, uy, uz, -vx, -vy, -vz);
        double a01 = cornerAo(grid, gw, gh, gl, palette, ox, oy, oz, -ux, -uy, -uz, vx, vy, vz);
        double a11 = cornerAo(grid, gw, gh, gl, palette, ox, oy, oz, ux, uy, uz, vx, vy, vz);

        double bot = a00 + (a10 - a00) * u;
        double top = a01 + (a11 - a01) * u;
        return bot + (top - bot) * v;
    }

    private static double cornerAo(
        int[] grid, int gw, int gh, int gl, List<BlockGeometry> palette,
        int ox, int oy, int oz,
        int sx1, int sy1, int sz1,
        int sx2, int sy2, int sz2
    ) {
        boolean s1 = isFullOccluder(grid, gw, gh, gl, palette, ox + sx1, oy + sy1, oz + sz1);
        boolean s2 = isFullOccluder(grid, gw, gh, gl, palette, ox + sx2, oy + sy2, oz + sz2);
        int occ;
        if (s1 && s2) {
            occ = 3;
        } else {
            boolean c = isFullOccluder(grid, gw, gh, gl, palette, ox + sx1 + sx2, oy + sy1 + sy2, oz + sz1 + sz2);
            occ = (s1 ? 1 : 0) + (s2 ? 1 : 0) + (c ? 1 : 0);
        }
        return 1.0 - occ * 0.13;
    }

    private static boolean isFullOccluder(
        int[] grid, int gw, int gh, int gl, List<BlockGeometry> palette,
        int x, int y, int z
    ) {
        if (x < 0 || x >= gw || y < 0 || y >= gh || z < 0 || z >= gl) {
            return false;
        }
        int palIdx = grid[(y * gl + z) * gw + x];
        if (palIdx <= 0 || palIdx >= palette.size()) {
            return false;
        }
        BlockGeometry geom = palette.get(palIdx);
        return geom != null && geom.fullOpaqueCube;
    }

    private static int scaleRgb(int abgr, double factor) {
        if (factor >= 0.999) return abgr;
        int a = abgr & 0xFF000000;
        int r = Math.min(255, (int) ((abgr & 0xFF) * factor));
        int g = Math.min(255, (int) (((abgr >> 8) & 0xFF) * factor));
        int b = Math.min(255, (int) (((abgr >> 16) & 0xFF) * factor));
        return a | (b << 16) | (g << 8) | r;
    }

    private static double faceU(int face, double fx, double fz) {
        switch (face) {
            case FACE_EAST: return 1.0 - fz;
            case FACE_WEST: return fz;
            case FACE_NORTH: return 1.0 - fx;
            default: return fx; // TOP, BOTTOM, SOUTH
        }
    }

    private static double faceV(int face, double fy, double fz) {
        switch (face) {
            case FACE_TOP: return fz;
            case FACE_BOTTOM: return 1.0 - fz;
            default: return 1.0 - fy; // EAST, WEST, SOUTH, NORTH
        }
    }

    private static int finishAccum(double rAcc, double gAcc, double bAcc, double aAcc) {
        if (aAcc <= 0.002) return 0;
        int outA = Math.min(255, (int) Math.round(aAcc * 255.0));
        int outR = Math.min(255, (int) Math.round(rAcc / aAcc));
        int outG = Math.min(255, (int) Math.round(gAcc / aAcc));
        int outB = Math.min(255, (int) Math.round(bAcc / aAcc));
        return (outA << 24) | (outB << 16) | (outG << 8) | outR;
    }

    public static int averagePremultiplied4(int c0, int c1, int c2, int c3) {
        int a0 = (c0 >>> 24) & 0xFF;
        int a1 = (c1 >>> 24) & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF;
        int a3 = (c3 >>> 24) & 0xFF;
        int aSum = a0 + a1 + a2 + a3;
        if (aSum == 0) return 0;
        int rSum = (c0 & 0xFF) * a0 + (c1 & 0xFF) * a1 + (c2 & 0xFF) * a2 + (c3 & 0xFF) * a3;
        int gSum = ((c0 >> 8) & 0xFF) * a0 + ((c1 >> 8) & 0xFF) * a1 + ((c2 >> 8) & 0xFF) * a2 + ((c3 >> 8) & 0xFF) * a3;
        int bSum = ((c0 >> 16) & 0xFF) * a0 + ((c1 >> 16) & 0xFF) * a1 + ((c2 >> 16) & 0xFF) * a2 + ((c3 >> 16) & 0xFF) * a3;
        int outA = (aSum + 2) >> 2;
        int half = aSum >> 1;
        int outR = Math.min(255, (rSum + half) / aSum);
        int outG = Math.min(255, (gSum + half) / aSum);
        int outB = Math.min(255, (bSum + half) / aSum);
        return (outA << 24) | (outB << 16) | (outG << 8) | outR;
    }

    /** Packs a flat array of axis-aligned boxes from an array of {@code [minX,minY,minZ,maxX,maxY,maxZ]} tuples. */
    public static BlockGeometry geometryFromBoxes(List<double[]> boxList, boolean translucent) {
        if (boxList == null || boxList.isEmpty()) {
            return null;
        }
        if (boxList.size() == 1 && !translucent) {
            double[] b = boxList.get(0);
            if (b[0] <= 1e-6 && b[1] <= 1e-6 && b[2] <= 1e-6
                && b[3] >= 1.0 - 1e-6 && b[4] >= 1.0 - 1e-6 && b[5] >= 1.0 - 1e-6) {
                return BlockGeometry.fullCube();
            }
        }
        double[] flat = new double[boxList.size() * 6];
        for (int i = 0; i < boxList.size(); i++) {
            System.arraycopy(boxList.get(i), 0, flat, i * 6, 6);
        }
        return BlockGeometry.ofBoxes(flat, translucent);
    }

    private static double[] normalizeRay(double rawDx, double rawDy, double rawDz) {
        double len = Math.sqrt(rawDx * rawDx + rawDy * rawDy + rawDz * rawDz);
        if (len < 1e-6) {
            double inv = -1.0 / Math.sqrt(3.0);
            return new double[]{inv, inv, inv};
        }
        double fx = rawDx / len, fy = rawDy / len, fz = rawDz / len;
        // Avoid zero components so DDA stepping stays strict on all 3 axes
        if (Math.abs(fx) < 1e-4) fx = fx < 0 ? -1e-4 : 1e-4;
        if (Math.abs(fy) < 1e-4) fy = fy < 0 ? -1e-4 : 1e-4;
        if (Math.abs(fz) < 1e-4) fz = fz < 0 ? -1e-4 : 1e-4;
        double norm = Math.sqrt(fx * fx + fy * fy + fz * fz);
        return new double[]{fx / norm, fy / norm, fz / norm};
    }

    private static double clamp01(double v) {
        return v < 0.0 ? 0.0 : v > 1.0 ? 1.0 : v;
    }

    private static int clamp(int v, int n) {
        return v < 0 ? 0 : v >= n ? n - 1 : v;
    }
}
