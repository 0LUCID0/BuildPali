package dev.buildpali.gui.common.math;

/**
 * Shared FOV communication helper between the editor GUI and the world renderer.
 */
public class CameraOffsetHelper {

    private static float fovMultiplier = 1.0f;
    /** The vertical FOV the last world frame was drawn with (0 = none yet); see {@link #worldFov}. */
    private static double lastWorldFov = 0;

    public static void setFovMultiplier(float multiplier) {
        fovMultiplier = multiplier;
    }

    public static float getFovMultiplier() {
        return fovMultiplier;
    }

    /**
     * The vertical FOV the world was last rendered with: the FOV setting after the dynamic FOV (flying,
     * sprinting) and this zoom multiplier. A cursor ray must use this one: the setting alone put the ghost
     * preview between the cursor and the screen centre whenever the two differed.
     */
    public static double worldFov(double fallback) {
        return lastWorldFov > 0 ? lastWorldFov : fallback;
    }

    public static void recordWorldFov(double fov) {
        lastWorldFov = fov;
    }

    /** The world's field of view before the zoom (the setting after the dynamic FOV), from the last frame. */
    private static double lastBaseFov = 0;

    public static void recordBaseFov(double fov) {
        lastBaseFov = fov;
    }

    public static double baseFov() {
        return lastBaseFov > 0 ? lastBaseFov : 70.0;
    }

    public static void reset() {
        fovMultiplier = 1.0f;
    }
}
