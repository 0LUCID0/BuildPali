package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

/**
 * Sizes and places the 16 x 16 pixel icons for the screen's resolution: each pixel of the picture covers a whole number of
 * screen pixels, so its lines are equally thick at 1.3x, 2x or 2.65x.
 */
public final class IconSize {

    public static final int PIXELS = 16;
    /** How much of its box an icon may fill, so it does not touch the border. */
    private static final double FILL = 0.92;

    private IconSize() {}

    /** The side, in editor units, of an icon in a box {@code box} units high at {@code scale} screen pixels a unit. */
    public static float fit(float box, double scale) {
        double room = box * scale * FILL;
        double whole = Math.floor(room / PIXELS + 1e-6) * PIXELS;
        return (float) ((whole > 0 ? whole : room) / scale);   // a box below 16 pixels cannot hold it whole
    }

    /** Where, in editor units, an icon {@code side} long starts so that it is centred on whole screen pixels. */
    public static float centred(float start, float room, float side, double scale) {
        return (float) (Math.round((start + (room - side) * 0.5) * scale) / scale);
    }
}
