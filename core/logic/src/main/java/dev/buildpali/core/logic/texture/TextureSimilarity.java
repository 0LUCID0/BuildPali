package dev.buildpali.core.logic.texture;

import java.util.ArrayList;
import java.util.List;

/**
 * How alike two block faces look, for suggesting blocks. Two ways:
 * <ul>
 *   <li>{@link Mode#LOOK}: colour and surface together (blocks to use in place of this one);</li>
 *   <li>{@link Mode#TEXTURE}: the surface alone, colour left out (the same kind of surface in other colours: bricks
 *       for bricks, planks for planks).</li>
 * </ul>
 * The surface is compared by its measures (roughness, contrast, repeat, border, open share) and by a pattern signature:
 * the lightness autocorrelation along each axis at shifts 1..8, each line's mean taken off and divided by the value at
 * shift 0, so it doesn't depend on colour or on how strong the contrast is — a brick wall's mortar lines show as peaks
 * at the course height, planks' as peaks at the board width. Everything is in colour-distance units (Oklab ×100).
 */
public final class TextureSimilarity {

    public enum Mode { LOOK, TEXTURE }

    /** Weights: colour units per unit of each measure. */
    static final double W_ROUGH = 3, W_CONTRAST = 1.5, W_PERIOD = 12, W_OPEN = 20, W_BORDER = 8, W_SIGNATURE = 10;
    /** Colour units per unit of lightness skew (dark mortar lines against light spots); set by color.family_scores' sweep (bricks 0.46 to 0.49, all 0.869 to 0.879; past 4 copper and logs lose). */
    public static final double W_SKEW = 3;

    private TextureSimilarity() {}

    /** The distance between two faces (0 = alike). */
    public static double distance(FaceFeatures a, FaceFeatures b, Mode mode) {
        return distance(a, signature(a), b, signature(b), mode, W_SKEW);
    }

    /** {@link #distance(FaceFeatures, FaceFeatures, Mode)} with another weight for the skew: for the harness's sweep. */
    public static double distance(FaceFeatures a, double[] sa, FaceFeatures b, double[] sb, Mode mode, double wSkew) {
        double d2 = 0;
        if (mode == Mode.LOOK) {
            double dl = a.l - b.l, da = a.a - b.a, db = a.b - b.b;
            d2 += dl * dl + da * da + db * db;
        }
        d2 += sq(W_ROUGH * (a.dInternal - b.dInternal));
        d2 += sq(W_CONTRAST * (a.dGlobal - b.dGlobal));
        d2 += sq(W_PERIOD * (a.pPeriod - b.pPeriod));
        d2 += sq(W_OPEN * (a.aOpen - b.aOpen));
        d2 += sq(wSkew * (a.lSkew - b.lSkew));
        if (borderClass(a) != borderClass(b)) d2 += sq(W_BORDER);
        double s = 0;
        for (int i = 0; i < sa.length; i++) s += sq(sa[i] - sb[i]);
        d2 += sq(W_SIGNATURE) * s;
        return Math.sqrt(d2);
    }

    private static double sq(double v) {
        return v * v;
    }

    /** 0 no border, 1 a thin one (1-2 cells), 2 a frame. */
    private static int borderClass(FaceFeatures f) {
        return f.bevel == 0 ? 0 : f.bevel <= 2 ? 1 : 2;
    }

    /**
     * The pattern signature: autocorrelation of lightness along x then y at shifts 1..8 (16 values in -1..1), each
     * line's mean taken off first; zeros for a flat face.
     */
    public static double[] signature(FaceFeatures f) {
        double[] kept = f.signature;
        if (kept != null) return kept;
        double[] out = computeSignature(f);
        f.signature = out;
        return out;
    }

    private static double[] computeSignature(FaceFeatures f) {
        final int n = TextureFeatures.GRID;
        double[] out = new double[16];
        for (int axis = 0; axis < 2; axis++) {
            double[] c = new double[n * n];
            for (int line = 0; line < n; line++) {
                double mean = 0;
                int k = 0;
                for (int t = 0; t < n; t++) {
                    float[] cell = axis == 0 ? f.cell(t, line) : f.cell(line, t);
                    if (cell != null) { mean += cell[0]; k++; }
                }
                if (k == 0) continue;
                mean /= k;
                for (int t = 0; t < n; t++) {
                    float[] cell = axis == 0 ? f.cell(t, line) : f.cell(line, t);
                    c[axis == 0 ? line * n + t : t * n + line] = cell == null ? 0 : cell[0] - mean;
                }
            }
            double r0 = 0;
            for (double v : c) r0 += v * v;
            if (r0 < 1e-6) continue;
            for (int s = 1; s <= 8; s++) {
                double r = 0;
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        int j = axis == 0 ? y * n + (x + s) % n : ((y + s) % n) * n + x;
                        r += c[y * n + x] * c[j];
                    }
                }
                out[axis * 8 + s - 1] = r / r0;
            }
        }
        return out;
    }

    /**
     * The indexes of the {@code count} candidates nearest {@code target}, nearest first; null candidates and
     * {@code skip} (the target's own index, or -1) are left out.
     */
    public static List<Integer> nearest(FaceFeatures target, List<FaceFeatures> candidates, int count, Mode mode, int skip) {
        double[] st = signature(target);
        List<double[]> scored = new ArrayList<double[]>();
        for (int i = 0; i < candidates.size(); i++) {
            FaceFeatures c = candidates.get(i);
            if (i == skip || c == null || c.rgb < 0) continue;
            scored.add(new double[]{distance(target, st, c, signature(c), mode, W_SKEW), i});
        }
        scored.sort((x, y) -> Double.compare(x[0], y[0]));
        List<Integer> out = new ArrayList<Integer>();
        for (int i = 0; i < scored.size() && out.size() < count; i++) out.add((int) scored.get(i)[1]);
        return out;
    }
}
