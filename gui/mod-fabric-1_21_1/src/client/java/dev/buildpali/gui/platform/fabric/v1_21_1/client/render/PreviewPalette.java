package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

/**
 * Single accent color for every in-world editor preview — tool outline, ghost
 * fill, bounding box, selection box, clipboard. Only the alpha varies, so the
 * whole editor speaks one visual language (matches the GUI accent {@code #4A9EFF}).
 */
public final class PreviewPalette {

    private PreviewPalette() {}

    /** GUI accent (#4A9EFF). */
    public static final float R = 0.290f;
    public static final float G = 0.620f;
    public static final float B = 1.000f;

    /** Bright edges: surface wireframe, selection box, live drag box. */
    public static final float A_OUTLINE = 0.95f;
    /** Translucent surface blocks drawn as line boxes. */
    public static final float A_GHOST   = 0.40f;
    /** Faint quad fill for volume ghosts. */
    public static final float A_FILL    = 0.10f;
    /** Bounding box around the affected volume. */
    public static final float A_BBOX    = 0.30f;
    /** Center / target marker. */
    public static final float A_CENTER  = 0.55f;
}
