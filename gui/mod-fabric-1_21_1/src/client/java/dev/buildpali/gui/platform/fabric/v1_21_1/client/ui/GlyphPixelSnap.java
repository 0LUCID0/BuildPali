package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.client.MinecraftClient;

/**
 * Puts each glyph's top-left corner on a whole screen pixel while the editor runs at a fractional GUI scale.
 *
 * <p>Glyph textures are sampled without filtering, and {@link UserFontManager} rasterizes them at the GUI scale,
 * so one texel covers exactly one screen pixel. A glyph whose corner lands half a pixel off (for example logical
 * {@code x = 10} at {@code 1.25x} is screen {@code 12.5}) samples on texel edges: the whole glyph slips one texel
 * and its right column is cut ({@code o} reads as {@code c}). Whether a text line breaks depends only on where it
 * starts, so some lines break and others do not. Integer scales are left alone.</p>
 */
public final class GlyphPixelSnap {

    /** Lifts exact halves the same way for every glyph of a line, despite float error in the pen position. */
    private static final double TIE_BIAS = 1e-3;

    private GlyphPixelSnap() {}

    /** The fractional GUI scale glyphs should snap to now, or {@code 0} when nothing should change. */
    public static double activeScale() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || !(mc.currentScreen instanceof BuildPaliOwoMainScreen)) return 0.0;
        double scale = mc.getWindow().getScaleFactor();
        return isFractional(scale) ? scale : 0.0;
    }

    static boolean isFractional(double scale) {
        return scale > 0.0 && Math.abs(scale - Math.rint(scale)) > 1e-6;
    }

    /**
     * The pen coordinate on one axis that puts the glyph edge ({@code pen + edge}) on a whole screen pixel.
     *
     * @param axisScale the matrix scale on this axis ({@code m00} or {@code m11}); mirrored or zero scales are left alone
     * @param translate the matrix translation on this axis ({@code m30} or {@code m31})
     */
    public static float snap(float pen, float edge, float axisScale, float translate, double guiScale) {
        if (!(axisScale > 1e-6f) || !(guiScale > 0.0)) return pen;
        double screen = ((double) axisScale * ((double) pen + edge) + translate) * guiScale;
        double snapped = Math.floor(screen + 0.5 + TIE_BIAS);
        return (float) (pen + (snapped - screen) / ((double) axisScale * guiScale));
    }
}
