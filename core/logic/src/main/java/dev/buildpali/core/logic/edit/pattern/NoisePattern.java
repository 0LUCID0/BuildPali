package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;


import java.util.Collections;
import java.util.List;

/**
 * A pattern that selects between multiple inner patterns based on a
 * Perlin-noise value at each block's position.
 *
 * <p>The noise value (normalized to [0, 1]) is used to index into the list
 * of patterns: each pattern covers an equal slice of the [0, 1] range.</p>
 *
 * <h3>Syntax (PatternParser)</h3>
 * <pre>
 * #perlin[scale](stone,dirt,grass_block)
 * #perlin[0.05](oak_log,spruce_log,birch_log)
 * </pre>
 *
 * <p>With scale=0.05 and 3 patterns, the noise gently transitions between
 * stone, dirt, and grass across the landscape.</p>
 *
 * @author BuildPali
 * @since 0.6.0
 */
public class NoisePattern implements Pattern {

    private final double scale;
    private final List<Pattern> patterns;
    private final Pattern[] patternArray;

    // ── Perlin permutation table (same as NoiseMask) ────────────────────────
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
        for (int i = 0; i < 256; i++) PERM[i] = PERM[i+256] = p[i];
    }

    /**
     * @param scale    spatial frequency (smaller = larger blobs, default 0.05)
     * @param patterns list of patterns to cycle through (≥ 2)
     */
    public NoisePattern(double scale, List<Pattern> patterns) {
        if (patterns == null || patterns.isEmpty())
            throw new IllegalArgumentException("NoisePattern requires at least one pattern");
        this.scale        = scale;
        this.patterns     = Collections.unmodifiableList(patterns);
        this.patternArray = patterns.toArray(new Pattern[0]);
    }

    @Override
    public String getId() { return "noise"; }

    @Override
    public boolean readsCurrentBlock() {
        for (Pattern p : patternArray) if (p.readsCurrentBlock()) return true;
        return false;
    }

    @Override
    public int readDistance() {
        int d = 0;
        for (Pattern p : patternArray) d = ReadDistance.max(d, ReadDistance.of(p));
        return d;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        double n = perlin(pos.getX() * scale, pos.getY() * scale, pos.getZ() * scale);
        double normalized = (n + 1.0) * 0.5;                       // [-1,1] → [0,1]
        int idx = (int)(normalized * patternArray.length);
        idx = MathUtil.clamp(idx, 0, patternArray.length - 1);
        return patternArray[idx].apply(ctx, pos, currentBlock);
    }

    @Override
    public String toString() {
        return "#perlin[" + scale + "]";
    }

    // ── Perlin ──────────────────────────────────────────────────────────────

    private static double perlin(double x, double y, double z) {
        int flX = (int) Math.floor(x);
        int flY = (int) Math.floor(y);
        int flZ = (int) Math.floor(z);
        int xi = flX & 255, yi = flY & 255, zi = flZ & 255;
        double xf = x - flX, yf = y - flY, zf = z - flZ;
        double u = fade(xf), v = fade(yf), w = fade(zf);
        int a = PERM[xi]+yi, aa = PERM[a]+zi, ab = PERM[a+1]+zi;
        int b = PERM[xi+1]+yi, ba = PERM[b]+zi, bb = PERM[b+1]+zi;
        return lerp(w, lerp(v, lerp(u, grad(PERM[aa], xf, yf, zf),
                                       grad(PERM[ba], xf-1, yf, zf)),
                               lerp(u, grad(PERM[ab], xf, yf-1, zf),
                                       grad(PERM[bb], xf-1, yf-1, zf))),
                       lerp(v, lerp(u, grad(PERM[aa+1], xf, yf, zf-1),
                                       grad(PERM[ba+1], xf-1, yf, zf-1)),
                               lerp(u, grad(PERM[ab+1], xf, yf-1, zf-1),
                                       grad(PERM[bb+1], xf-1, yf-1, zf-1))));
    }
    private static double fade(double t) { return t*t*t*(t*(t*6-15)+10); }
    private static double lerp(double t, double a, double b) { return a+t*(b-a); }
    private static double grad(int h, double x, double y, double z) {
        int hh = h & 15;
        double u = hh < 8 ? x : y, vv = hh < 4 ? y : (hh==12||hh==14 ? x : z);
        return ((hh&1)==0 ? u : -u) + ((hh&2)==0 ? vv : -vv);
    }
}

