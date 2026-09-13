package dev.buildpali.core.logic.edit;

/**
 * The noises FastAsyncWorldEdit's noise patterns pick blocks by ({@code #simplex}, {@code #perlin},
 * {@code #rmf}, {@code #voronoi}), each 0..1 at a point, the same every time for the same point.
 */
public final class NoiseFunctions {

    private static final int OCTAVES = 6;

    private NoiseFunctions() {}

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    private static double grad(int hash, double x, double y, double z) {
        int h = hash & 15;
        double u = h < 8 ? x : y;
        double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    /** Ken Perlin's improved noise, about -1..1. */
    public static double perlin(double x, double y, double z) {
        int xi = floor(x) & 255, yi = floor(y) & 255, zi = floor(z) & 255;
        double xf = x - floor(x), yf = y - floor(y), zf = z - floor(z);
        double u = fade(xf), v = fade(yf), w = fade(zf);
        int a = SimplexNoise.perm(xi) + yi, aa = SimplexNoise.perm(a) + zi, ab = SimplexNoise.perm(a + 1) + zi;
        int b = SimplexNoise.perm(xi + 1) + yi, ba = SimplexNoise.perm(b) + zi, bb = SimplexNoise.perm(b + 1) + zi;
        return lerp(w,
            lerp(v, lerp(u, grad(SimplexNoise.perm(aa), xf, yf, zf), grad(SimplexNoise.perm(ba), xf - 1, yf, zf)),
                lerp(u, grad(SimplexNoise.perm(ab), xf, yf - 1, zf), grad(SimplexNoise.perm(bb), xf - 1, yf - 1, zf))),
            lerp(v, lerp(u, grad(SimplexNoise.perm(aa + 1), xf, yf, zf - 1), grad(SimplexNoise.perm(ba + 1), xf - 1, yf, zf - 1)),
                lerp(u, grad(SimplexNoise.perm(ab + 1), xf, yf - 1, zf - 1), grad(SimplexNoise.perm(bb + 1), xf - 1, yf - 1, zf - 1))));
    }

    private static double to01(double v) {
        double r = (v + 1) * 0.5;
        return r < 0 ? 0 : r > 1 ? 1 : r;
    }

    public static double simplex01(double x, double y, double z) {
        return to01(SimplexNoise.noise(x, y, z));
    }

    /** Perlin noise summed over six octaves (each twice as fine and half as strong), as WorldEdit's. */
    public static double perlin01(double x, double y, double z) {
        double sum = 0, amp = 1, norm = 0, f = 1;
        for (int i = 0; i < OCTAVES; i++) {
            sum += perlin(x * f, y * f, z * f) * amp;
            norm += amp;
            amp *= 0.5;
            f *= 2;
        }
        return to01(sum / norm * 1.4);   // the sum rarely nears its bound: spread it over 0..1
    }

    /** Ridged multifractal (libnoise's): sharp ridges where the noise crosses zero. */
    public static double ridged01(double x, double y, double z) {
        double value = 0, weight = 1, f = 1;
        for (int i = 0; i < OCTAVES; i++) {
            double signal = 1 - Math.abs(perlin(x * f, y * f, z * f));
            signal *= signal * weight;
            weight = Math.max(0, Math.min(1, signal * 2));
            value += signal * Math.pow(2, -i);
            f *= 2;
        }
        return to01(value * 1.25 - 1);
    }

    private static double hash01(int x, int y, int z, int seed) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ seed * 0x27D4EB2F165667C5L;
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Voronoi cells: one value per cell, from the nearest of the jittered points around. */
    public static double voronoi01(double x, double y, double z) {
        int xi = floor(x), yi = floor(y), zi = floor(z);
        double best = Double.MAX_VALUE;
        int cx = xi, cy = yi, cz = zi;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int ix = xi + dx, iy = yi + dy, iz = zi + dz;
                    double px = ix + hash01(ix, iy, iz, 1) - x;
                    double py = iy + hash01(ix, iy, iz, 2) - y;
                    double pz = iz + hash01(ix, iy, iz, 3) - z;
                    double d = px * px + py * py + pz * pz;
                    if (d < best) {
                        best = d;
                        cx = ix;
                        cy = iy;
                        cz = iz;
                    }
                }
            }
        }
        return hash01(cx, cy, cz, 4);
    }
}
