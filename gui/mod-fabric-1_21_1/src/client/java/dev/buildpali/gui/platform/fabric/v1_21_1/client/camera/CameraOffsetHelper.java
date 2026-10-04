package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

/**
 * GUI와 GameRenderer 간의 FOV 통신을 위한 헬퍼 클래스
 */
public class CameraOffsetHelper {
    
    private static float fovMultiplier = 1.0f; // FOV 배율 (줌)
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

