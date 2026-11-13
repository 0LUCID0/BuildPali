package dev.buildpali.core.logic.texture;
import java.util.Locale;

/**
 * What one block face looks like, measured from its picture (see {@link TextureFeatures}). Colours are
 * Oklab ×100; contrasts are mean Oklab distances, so 2 is about the smallest step the eye sees.
 */
public final class FaceFeatures {

    public static final int FLAG_OPEN = 1;
    public static final int FLAG_PANEL = 2;
    public static final int FLAG_FRAME = 4;
    public static final int FLAG_ANIMATED = 8;

    /** Edges of the face picture, as seen from outside the block. */
    public enum Edge { TOP, RIGHT, BOTTOM, LEFT }

    /** Representative colour: the linear-light mean of every pixel, as 0xRRGGBB. */
    public final int rgb;
    /** The same colour as Oklab ×100. */
    public final float l, a, b;
    /** Mean distance of each 16×16 cell from the representative colour: contrast of the whole surface. */
    public final float dGlobal;
    /**
     * The mean distance of the farthest 5% of the cells from the representative colour: what {@link #dGlobal}'s mean hides
     * when a few cells stand far out (a red mushroom block's white spots).
     */
    public final float dPeak;
    /**
     * The skew of the cells' lightness: below 0 when a few cells are much darker than the rest (mortar between
     * bricks), above when a few are much lighter (spots), near 0 for even noise (wool, stone). 0 for a flat face.
     */
    public final float lSkew;
    /** Mean distance between neighbouring cells (inside the picture): roughness at one vanilla pixel. */
    public final float dLocal;
    /** {@link #dLocal} with a 1 or 2 cell border taken off; equal to it for no border or a frame. */
    public final float dInternal;
    /** Mean distance across the wrapped edges (column 15 to 0, row 15 to 0): the seam between two of these. */
    public final float sSeam;
    /** Strongest repeat of lightness at a shift of 2..8 cells, over the value at shift 0 (0..1). */
    public final float pPeriod;
    /** The shift {@link #pPeriod} was found at, or 0. */
    public final int periodShift;
    /** Border width in cells (0..4); 1-2 is cropped away for {@link #dInternal}, 3+ marks a frame. */
    public final int bevel;
    /** For a frame: the border's colour (Oklab ×100); otherwise null. */
    public final float[] frameBorder;
    /** For a frame: the colour inside the border (Oklab ×100); otherwise null. */
    public final float[] frameInner;
    /** Fine texture at the picture's own resolution (mean neighbour distance); {@link #dLocal} at 16 pixels or less. */
    public final float dFine;
    /** Share of the face that is see-through or not covered (glass, leaves, a slab's side). */
    public final float aOpen;
    /** Mean change between neighbouring animation frames; 0 when not animated. */
    public final float dAnim;
    /** FLAG_* bits. */
    public final int flags;
    /** The 16×16 picture as Oklab ×100, row by row (L, a, b per cell); NaN L for an open cell. */
    private final float[] t16;
    /** {@link TextureSimilarity#signature}'s result, kept once worked out (the face never changes). */
    double[] signature;

    FaceFeatures(int rgb, float[] lab, float dGlobal, float dPeak, float lSkew, float dLocal, float dInternal, float sSeam, float pPeriod,
                 int periodShift, int bevel, float[] frameBorder, float[] frameInner, float dFine, float aOpen,
                 float dAnim, int flags, float[] t16) {
        this.rgb = rgb;
        this.l = lab[0];
        this.a = lab[1];
        this.b = lab[2];
        this.dGlobal = dGlobal;
        this.dPeak = dPeak;
        this.lSkew = lSkew;
        this.dLocal = dLocal;
        this.dInternal = dInternal;
        this.sSeam = sSeam;
        this.pPeriod = pPeriod;
        this.periodShift = periodShift;
        this.bevel = bevel;
        this.frameBorder = frameBorder;
        this.frameInner = frameInner;
        this.dFine = dFine;
        this.aOpen = aOpen;
        this.dAnim = dAnim;
        this.flags = flags;
        this.t16 = t16;
    }

    /**
     * How busy the face looks for picking a flat colour: {@link #dGlobal}, or a third of {@link #dPeak} when that is more
     * (a few far-out spots, a red mushroom block's white ones, show more than their share of the mean).
     */
    public float contrast() {
        return Math.max(dGlobal, dPeak / 3);
    }

    public boolean has(int flag) {
        return (flags & flag) != 0;
    }

    /** Cell (x, y) of the 16×16 picture as {L, a, b}, or null when open. x runs left to right, y top to bottom. */
    public float[] cell(int x, int y) {
        int i = (y * TextureFeatures.GRID + x) * 3;
        if (Float.isNaN(t16[i])) return null;
        return new float[]{t16[i], t16[i + 1], t16[i + 2]};
    }

    /**
     * The band of {@code width} cells along {@code edge}, as {L, a, b} per cell, ordered along the edge
     * (left to right for TOP and BOTTOM, top to bottom for LEFT and RIGHT) and from the edge inwards; open
     * cells are NaN. Two faces side by side compare position by position.
     */
    public float[] edgeBand(Edge edge, int width) {
        final int n = TextureFeatures.GRID;
        float[] out = new float[n * width * 3];
        int k = 0;
        for (int along = 0; along < n; along++) {
            for (int depth = 0; depth < width; depth++) {
                int x, y;
                switch (edge) {
                    case TOP: x = along; y = depth; break;
                    case BOTTOM: x = along; y = n - 1 - depth; break;
                    case LEFT: x = depth; y = along; break;
                    default: x = n - 1 - depth; y = along; break;
                }
                int i = (y * n + x) * 3;
                out[k++] = t16[i];
                out[k++] = t16[i + 1];
                out[k++] = t16[i + 2];
            }
        }
        return out;
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT,
            "#%06X L%.1f a%.1f b%.1f dG%.2f peak%.2f skew%.2f dL%.2f dI%.2f seam%.2f period%.2f@%d bevel%d fine%.2f open%.2f anim%.2f flags%d",
            rgb, l, a, b, dGlobal, dPeak, lSkew, dLocal, dInternal, sSeam, pPeriod, periodShift, bevel, dFine, aOpen, dAnim, flags);
    }
}
