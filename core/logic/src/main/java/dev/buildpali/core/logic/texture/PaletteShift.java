package dev.buildpali.core.logic.texture;

import dev.buildpali.core.logic.edit.Oklab;

import java.util.List;

/**
 * The palette replace's suggestion: when one block of a build becomes another (the anchor, stone to deepslate), each
 * other block moves the same way, and the nearest candidate to that is suggested.
 * <ul>
 *   <li>Lightness moves by the anchor's lightness change.</li>
 *   <li>Colour: when both the anchor and the block have a colour (chroma at least {@link #CHROMA_FOR_HUE}), the
 *       block's hue turns as far as the anchor's did and its chroma scales by the anchor's chroma ratio — so a muted
 *       red terracotta follows red concrete to blue as a muted blue, not as a bright one. Otherwise (greys) the
 *       anchor's a, b change is added.</li>
 *   <li>Roughness moves by the anchor's roughness change.</li>
 *   <li>The block's own surface is kept: a candidate whose surface differs from the block's
 *       ({@link TextureSimilarity.Mode#TEXTURE}) costs {@link #SURFACE_WEIGHT} of that difference — terracotta stays
 *       terracotta, wool stays wool, when their colours allow — less as the anchor itself changes surface
 *       ({@link #SURFACE_CHANGE}).</li>
 *   <li>The block itself (or one drawn the same) is never the suggestion: keeping it is leaving its row empty.</li>
 * </ul>
 * Nearness is the block-picking colour distance ({@link Oklab#pickDistanceSq}) plus those terms, in colour units.
 */
public final class PaletteShift {

    /** Colour units (Oklab ×100) one unit of roughness counts as. */
    public static final double ROUGHNESS_WEIGHT = 3;
    /** Chroma (Oklab ×100) from which a colour's hue is turned rather than its a, b shifted. */
    public static final double CHROMA_FOR_HUE = 4;
    /**
     * Share of the surface difference between the block and a candidate counted against it. Chosen on the 16
     * colours (X concrete becoming Y concrete, out of 240 pairs): 0 offered Y wool for X wool 174 times and Y
     * terracotta 47, 0.5 223 / 66, 1.0 234 / 89, 1.5 229 / 114, 2.0 214 / 125 (color.family_scores).
     */
    public static final double SURFACE_WEIGHT = 1.5;
    /**
     * The anchor's own surface change (in {@link TextureSimilarity} units) at which the block's surface is no longer
     * kept: concrete to concrete keeps it fully, smooth stone to a rough block hardly at all.
     */
    public static final double SURFACE_CHANGE = 20;

    private PaletteShift() {}

    /**
     * The index of the candidate that best stands for {@code source} moved as {@code anchor} moved to
     * {@code target}, or -1 when there is none. Null candidates are skipped.
     */
    public static int pick(FaceFeatures source, FaceFeatures anchor, FaceFeatures target, List<FaceFeatures> candidates) {
        return pick(source, anchor, target, candidates, SURFACE_WEIGHT);
    }

    /** As {@link #pick(FaceFeatures, FaceFeatures, FaceFeatures, List)} with the surface weighed {@code surfaceWeight}. */
    public static int pick(FaceFeatures source, FaceFeatures anchor, FaceFeatures target, List<FaceFeatures> candidates,
                           double surfaceWeight) {
        double[] want = want(source, anchor, target);
        double wantRough = Math.max(0, source.dInternal + target.dInternal - anchor.dInternal);
        // keep the block's surface as far as the anchor kept its own: an anchor that changes surface lets the others
        double keep = surfaceWeight * Math.max(0, 1 - TextureSimilarity.distance(anchor, target, TextureSimilarity.Mode.TEXTURE) / SURFACE_CHANGE);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < candidates.size(); i++) {
            FaceFeatures c = candidates.get(i);
            if (c == null || c.rgb < 0 || c == source) continue;   // a suggestion is something else (keeping is an empty row)
            double rough = (c.dInternal - wantRough) * ROUGHNESS_WEIGHT;
            double surface = keep * TextureSimilarity.distance(source, c, TextureSimilarity.Mode.TEXTURE);
            double d = Oklab.pickDistanceSq(want, new double[]{c.l, c.a, c.b}) + rough * rough + surface * surface;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** The colour {@code source} moves to (Oklab ×100). */
    static double[] want(FaceFeatures source, FaceFeatures anchor, FaceFeatures target) {
        double l = source.l + target.l - anchor.l;
        double ca = Math.hypot(anchor.a, anchor.b), ct = Math.hypot(target.a, target.b), cs = Math.hypot(source.a, source.b);
        if (ca < CHROMA_FOR_HUE || ct < CHROMA_FOR_HUE || cs < CHROMA_FOR_HUE) {
            return new double[]{l, source.a + target.a - anchor.a, source.b + target.b - anchor.b};
        }
        double turn = Math.atan2(target.b, target.a) - Math.atan2(anchor.b, anchor.a);
        double hue = Math.atan2(source.b, source.a) + turn;
        double chroma = cs * Math.max(0.25, Math.min(4, ct / ca));
        return new double[]{l, chroma * Math.cos(hue), chroma * Math.sin(hue)};
    }
}
