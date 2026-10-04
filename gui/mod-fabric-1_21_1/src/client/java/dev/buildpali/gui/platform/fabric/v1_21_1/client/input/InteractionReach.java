package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper;
import net.minecraft.client.MinecraftClient;

/**
 * How far the viewport reaches: what can be seen and is still big enough on screen to point at. The shorter of the
 * render distance (nothing further is drawn) and the distance at which a block is {@link #MIN_BLOCK_PX} pixels high,
 * from the field of view the world is drawn with - zoom included, so zooming in reaches further - but at least
 * {@link #FLOOR} blocks (within the render distance). The cursor ray, the
 * brush strokes and the gizmo use it.
 */
public final class InteractionReach {

    /** A block smaller than this on screen is past pointing at. */
    public static final double MIN_BLOCK_PX = 1.5;
    /** Never less than this, however small the window (a small window measured the 1.5 px distance short). */
    private static final double FLOOR = 160.0;

    private InteractionReach() {}

    /** The vertical field of view the last world frame was drawn with (degrees). */
    public static double fov() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return CameraOffsetHelper.worldFov(mc.options.getFov().getValue());
    }

    /** The render distance in blocks (half a chunk past the last drawn chunk's middle). */
    public static double renderBlocks() {
        return MinecraftClient.getInstance().options.getClampedViewDistance() * 16.0 + 8.0;
    }

    /** The distance at which a block is {@link #MIN_BLOCK_PX} high on this window at this field of view. */
    public static double pixelReach() {
        int h = Math.max(1, MinecraftClient.getInstance().getWindow().getFramebufferHeight());
        return h / (2.0 * Math.tan(Math.toRadians(fov() / 2.0)) * MIN_BLOCK_PX);
    }

    /** How far the viewport reaches now. */
    public static double reach() {
        return Math.min(renderBlocks(), Math.max(FLOOR, pixelReach()));
    }

    /**
     * How much the gizmo's handles are scaled at {@code distance} (blocks from the camera), so they stay the same
     * size on screen: 1 at 16 blocks with a 70 degree view (an arrow an eighth of the screen high), never under 0.35.
     */
    public static double gizmoScale(double distance) {
        return Math.max(0.35, distance * Math.tan(Math.toRadians(fov() / 2.0)) / 11.2);
    }
}
