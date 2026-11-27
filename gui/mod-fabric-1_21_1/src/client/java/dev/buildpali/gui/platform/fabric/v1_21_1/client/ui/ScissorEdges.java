package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

/**
 * A GUI clip rectangle in window pixels, its edges rounded the way a filled rectangle's are drawn (a pixel is inside
 * when its centre is). owo truncated the position and the size apart: at 1.25x the right activity bar (x 951, width 26
 * = pixels 1188.75 to 1221.25) clipped to 1188 + 32 and lost the window's last pixel column, where the world showed
 * through; the row under the header lost a pixel the same way. At a whole scale nothing changes.
 */
public final class ScissorEdges {

    private ScissorEdges() {}

    private static int edge(double px) {
        return (int) Math.floor(px + 0.5);
    }

    /** {x, y, width, height} for glScissor (y from the bottom), inside the {@code fbW} x {@code fbH} window. */
    public static int[] toWindow(int x, int y, int width, int height, double scale, int fbW, int fbH) {
        int left = Math.max(0, edge(x * scale));
        int right = Math.min(fbW, edge((x + width) * scale));
        int top = Math.max(0, edge(y * scale));
        int bottom = Math.min(fbH, edge((y + height) * scale));
        return new int[] { left, fbH - bottom, Math.max(0, right - left), Math.max(0, bottom - top) };
    }
}
