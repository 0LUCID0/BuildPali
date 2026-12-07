package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;
import dev.buildpali.core.logic.edit.NoiseFunctions;

import java.util.Locale;


/**
 * A mask that passes blocks based on a Perlin-noise value at their position.
 *
 * <p>Equivalent to WorldEdit/FAWE's {@code #noise[scale][threshold]} mask.
 * A block passes if {@code noise(x*scale, y*scale, z*scale)} is between {@code threshold} and {@code max}.</p>
 *
 * <p>The noise function uses a fast, pure-Java Perlin implementation that
 * requires no external dependencies.</p>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class NoiseMask implements Mask {

    /** Which procedural noise function {@link NoiseMask} evaluates. */
    public enum Kind { PERLIN, RIDGED, VORONOI }

    private final Kind kind;
    private final double scale;
    private final double threshold;
    private final double max;
    private final long seed;

    // -------------------------------------------------------------------------
    // Simple permutation-table Perlin noise (Ken Perlin 2002 improved version)
    // -------------------------------------------------------------------------
    private static final int[] PERM;
    static {
        PERM = new int[512];
        int[] p = {
            151,160,137, 91, 90, 15,131, 13,201, 95, 96, 53,194,233,  7,225,
            140, 36,103, 30, 69,142,  8, 99, 37,240, 21, 10, 23,190,  6,148,
            247,120,234, 75,  0, 26,197, 62, 94,252,219,203,117, 35, 11, 32,
             57,177, 33, 88,237,149, 56, 87,174, 20,125,136,171,168, 68,175,
             74,165, 71,134,139, 48, 27,166, 77,146,158,231, 83,111,229,122,
             60,211,133,230,220,105, 92, 41, 55, 46,245, 40,244,102,143, 54,
             65, 25, 63,161,  1,216, 80, 73,209, 76,132,187,208, 89, 18,169,
            200,196,135,130,116,188,159, 86,164,100,109,198,173,186,  3, 64,
             52,217,226,250,124,123,  5,202, 38,147,118,126,255, 82, 85,212,
            207,206, 59,227, 47, 16, 58, 17,182,189, 28, 42,223,183,170,213,
            119,248,152,  2, 44,154,163, 70,221,153,101,155,167, 43,172,  9,
            129, 22, 39,253, 19, 98,108,110, 79,113,224,232,178,185,112,104,
            218,246, 97,228,251, 34,242,193,238,210,144, 12,191,179,162,241,
             81, 51,145,235,249, 14,239,107, 49,192,214, 31,181,199,106,157,
            184, 84,204,176,115,121, 50, 45,127,  4,150,254,138,236,205, 93,
            222,114, 67, 29, 24, 72,243,141,128,195, 78, 66,215, 61,156,180
        };
        for (int i = 0; i < 256; i++) PERM[i] = PERM[i + 256] = p[i];
    }

    /**
     * Creates a noise mask.
     *
     * @param scale     spatial frequency (higher = more frequent transitions)
     * @param threshold noise value [0.0, 1.0] that a block must reach to pass
     * @param seed      seed for shuffling the permutation table
     */
    public NoiseMask(double scale, double threshold, long seed) {
        this(scale, threshold, 1.0, seed);
    }

    /**
     * Creates a noise mask passing noise values from {@code min} to {@code max} (both in [0.0, 1.0]).
     *
     * @param scale spatial frequency (higher = more frequent transitions)
     * @param min   lowest noise value that passes
     * @param max   highest noise value that passes
     * @param seed  seed for shuffling the permutation table
     */
    public NoiseMask(double scale, double min, double max, long seed) {
        this(Kind.PERLIN, scale, min, max, seed);
    }

    /**
     * Creates a noise mask using {@code kind} and passing noise values in {@code [min, max]} (0.0–1.0).
     */
    public NoiseMask(Kind kind, double scale, double min, double max, long seed) {
        this.kind      = kind != null ? kind : Kind.PERLIN;
        this.scale     = scale;
        this.threshold = MathUtil.clamp(min, 0.0, 1.0);
        this.max       = MathUtil.clamp(max, 0.0, 1.0);
        this.seed      = seed;
    }

    /** Creates a noise mask with default seed 0. */
    public NoiseMask(double scale, double threshold) {
        this(scale, threshold, 0L);
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        double x = pos.getX() * scale + seed * 0.01;
        double y = pos.getY() * scale;
        double z = pos.getZ() * scale + seed * 0.01;
        double normalized;
        switch (kind) {
            case RIDGED: normalized = NoiseFunctions.ridged01(x, y, z); break;
            case VORONOI: normalized = NoiseFunctions.voronoi01(x, y, z); break;
            default: normalized = (perlin(x, y, z) + 1.0) * 0.5; break;
        }
        return normalized >= threshold && normalized <= max;
    }

    // -------------------------------------------------------------------------
    // Perlin implementation
    // -------------------------------------------------------------------------

    private static double perlin(double x, double y, double z) {
        int flX = (int) Math.floor(x);
        int flY = (int) Math.floor(y);
        int flZ = (int) Math.floor(z);
        int xi = flX & 255;
        int yi = flY & 255;
        int zi = flZ & 255;
        double xf = x - flX;
        double yf = y - flY;
        double zf = z - flZ;
        double u = fade(xf), v = fade(yf), w = fade(zf);
        int a  = PERM[xi]     + yi, aa = PERM[a] + zi, ab = PERM[a + 1] + zi;
        int b  = PERM[xi + 1] + yi, ba = PERM[b] + zi, bb = PERM[b + 1] + zi;
        return lerp(w,
            lerp(v,
                lerp(u, grad(PERM[aa],   xf,   yf,   zf),
                        grad(PERM[ba],   xf-1, yf,   zf)),
                lerp(u, grad(PERM[ab],   xf,   yf-1, zf),
                        grad(PERM[bb],   xf-1, yf-1, zf))),
            lerp(v,
                lerp(u, grad(PERM[aa+1], xf,   yf,   zf-1),
                        grad(PERM[ba+1], xf-1, yf,   zf-1)),
                lerp(u, grad(PERM[ab+1], xf,   yf-1, zf-1),
                        grad(PERM[bb+1], xf-1, yf-1, zf-1))));
    }

    private static double fade(double t) { return t*t*t*(t*(t*6-15)+10); }
    private static double lerp(double t, double a, double b) { return a + t*(b-a); }
    private static double grad(int hash, double x, double y, double z) {
        int h = hash & 15;
        double u = h < 8 ? x : y;
        double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    @Override
    public String toString() {
        return "noise(" + kind.name().toLowerCase(Locale.ROOT)
            + "," + MaskFunctions.formatNum(threshold) + ".." + MaskFunctions.formatNum(max)
            + ",size=" + MaskFunctions.formatNum(scale > 0 ? 1.0 / scale : 0) + ")";
    }
}

