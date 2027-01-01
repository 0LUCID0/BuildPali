package dev.buildpali.core.logic.util;

import dev.buildpali.core.logic.util.ThumbnailRaytracer.BlockGeometry;

import java.util.List;

import static dev.buildpali.core.logic.util.ThumbnailRaytracer.FACE_BOTTOM;
import static dev.buildpali.core.logic.util.ThumbnailRaytracer.FACE_EAST;
import static dev.buildpali.core.logic.util.ThumbnailRaytracer.FACE_NORTH;
import static dev.buildpali.core.logic.util.ThumbnailRaytracer.FACE_SOUTH;
import static dev.buildpali.core.logic.util.ThumbnailRaytracer.FACE_TOP;
import static dev.buildpali.core.logic.util.ThumbnailRaytracer.FACE_WEST;

/**
 * Computes voxel ambient occlusion, face UVs, translucent boundary culling, and premultiplied ABGR blending for thumbnails.
 */
final class ThumbnailShading {

    private ThumbnailShading() {}

    static boolean isSameNeighborBoundary(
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

    static int dominantFace(float nx, float ny, float nz) {
        float ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
        if (ay >= ax && ay >= az) {
            return ny >= 0.0f ? FACE_TOP : FACE_BOTTOM;
        }
        if (ax >= az) {
            return nx >= 0.0f ? FACE_EAST : FACE_WEST;
        }
        return nz >= 0.0f ? FACE_SOUTH : FACE_NORTH;
    }

    static boolean isRecessedOnFace(int face, double fx, double fy, double fz) {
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
    static double sampleFaceAo(
        int[] grid, int gw, int gh, int gl, List<BlockGeometry> palette,
        int x, int y, int z,
        int face, double fx, double fy, double fz,
        boolean samePlane
    ) {
        int ox = x, oy = y, oz = z;
        double u, v;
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

    static int scaleRgb(int abgr, double factor) {
        if (factor >= 0.999) return abgr;
        int a = abgr & 0xFF000000;
        int r = Math.min(255, (int) ((abgr & 0xFF) * factor));
        int g = Math.min(255, (int) (((abgr >> 8) & 0xFF) * factor));
        int b = Math.min(255, (int) (((abgr >> 16) & 0xFF) * factor));
        return a | (b << 16) | (g << 8) | r;
    }

    static double faceU(int face, double fx, double fz) {
        switch (face) {
            case FACE_EAST: return 1.0 - fz;
            case FACE_WEST: return fz;
            case FACE_NORTH: return 1.0 - fx;
            default: return fx; // TOP, BOTTOM, SOUTH
        }
    }

    static double faceV(int face, double fy, double fz) {
        switch (face) {
            case FACE_TOP: return fz;
            case FACE_BOTTOM: return 1.0 - fz;
            default: return 1.0 - fy; // EAST, WEST, SOUTH, NORTH
        }
    }

    static int finishAccum(double rAcc, double gAcc, double bAcc, double aAcc) {
        if (aAcc <= 0.002) return 0;
        int outA = Math.min(255, (int) Math.round(aAcc * 255.0));
        int outR = Math.min(255, (int) Math.round(rAcc / aAcc));
        int outG = Math.min(255, (int) Math.round(gAcc / aAcc));
        int outB = Math.min(255, (int) Math.round(bAcc / aAcc));
        return (outA << 24) | (outB << 16) | (outG << 8) | outR;
    }

    static int averagePremultiplied4(int c0, int c1, int c2, int c3) {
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

    static BlockGeometry geometryFromBoxes(List<double[]> boxList, boolean translucent) {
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

    static double[] normalizeRay(double rawDx, double rawDy, double rawDz) {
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

    static double clamp01(double v) {
        return v < 0.0 ? 0.0 : v > 1.0 ? 1.0 : v;
    }

    static int clamp(int v, int n) {
        return v < 0 ? 0 : v >= n ? n - 1 : v;
    }
}
