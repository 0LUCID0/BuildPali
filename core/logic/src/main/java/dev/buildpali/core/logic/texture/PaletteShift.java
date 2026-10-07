package dev.buildpali.core.logic.texture;

import dev.buildpali.core.logic.edit.Oklab;

import java.util.List;

/**
 * The palette replace's suggestion: when one block of a build becomes another (the anchor, stone to deepslate), each
 * other block moves the same way — its colour by the anchor's colour change (in Oklab) and its roughness by the
 * anchor's roughness change — and the nearest candidate to that is suggested. Nearness is the block-picking colour
 * distance ({@link Oklab#pickDistanceSq}) plus the roughness difference weighted by {@link #ROUGHNESS_WEIGHT}.
 */
public final class PaletteShift {

    /** Colour units (Oklab ×100) one unit of roughness counts as. */
    public static final double ROUGHNESS_WEIGHT = 3;

    private PaletteShift() {}

    /**
     * The index of the candidate that best stands for {@code source} moved as {@code anchor} moved to
     * {@code target}, or -1 when there is none. Null candidates are skipped.
     */
    public static int pick(FaceFeatures source, FaceFeatures anchor, FaceFeatures target, List<FaceFeatures> candidates) {
        double[] want = {source.l + target.l - anchor.l, source.a + target.a - anchor.a, source.b + target.b - anchor.b};
        double wantRough = Math.max(0, source.dInternal + target.dInternal - anchor.dInternal);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < candidates.size(); i++) {
            FaceFeatures c = candidates.get(i);
            if (c == null || c.rgb < 0) continue;
            double rough = (c.dInternal - wantRough) * ROUGHNESS_WEIGHT;
            double d = Oklab.pickDistanceSq(want, new double[]{c.l, c.a, c.b}) + rough * rough;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }
}
