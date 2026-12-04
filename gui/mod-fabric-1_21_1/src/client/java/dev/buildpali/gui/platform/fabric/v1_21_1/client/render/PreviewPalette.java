package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

/**
 * Colours of the in-world editor previews. The selection box and the ghosts (shape, brush and
 * paste previews, their boxes) take the theme settings' two colours, #4A9EFF, the GUI accent, by
 * default; the brush circle and sculpt preview keep the accent. Only the alpha varies by use.
 */
public final class PreviewPalette {

    private PreviewPalette() {}

    /** The selection box colour (theme settings), red / green / blue 0-1. */
    public static float selectionR() { return channel(sel(), 16); }
    public static float selectionG() { return channel(sel(), 8); }
    public static float selectionB() { return channel(sel(), 0); }

    /** The ghost preview colour (theme settings), red / green / blue 0-1. */
    public static float ghostR() { return channel(ghost(), 16); }
    public static float ghostG() { return channel(ghost(), 8); }
    public static float ghostB() { return channel(ghost(), 0); }

    private static int sel() {
        return EditorState.get().selectionBoxColor;
    }

    private static int ghost() {
        return EditorState.get().hologramColor;
    }

    private static float channel(int argb, int shift) {
        return ((argb >> shift) & 0xFF) / 255f;
    }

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
    /** Ghost blocks drawn in their material: the shape, brush and paste ghosts. */
    public static final float A_BLOCK   = 0.35f;
    /** Ghost blocks of a move/clone being dragged (a little more solid: the selection itself, moving). */
    public static final float A_BLOCK_DRAG = 0.45f;
    /**
     * Ghost blocks of the gradient tool's painted selection: more solid still, since its point is to tell the bands'
     * blocks apart over the blocks they repaint.
     */
    public static final float A_BLOCK_GRADIENT = 0.75f;

    /** A block the edit takes away (it becomes air): fixed red semantic color, theme-independent. */
    public static int removalColor() {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Ghost.REMOVE_FILL;
    }

    /** Translucent outer-surface fill color for simplified large ghosts using the theme ghost color. */
    public static int ghostSurfaceFillColor() {
        return (0x38 << 24)
            | (Math.round(ghostR() * 255) << 16)
            | (Math.round(ghostG() * 255) << 8)
            | Math.round(ghostB() * 255);
    }
}
