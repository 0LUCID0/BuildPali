package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

/**
 * GUI와 GameRenderer 간의 FOV 통신을 위한 헬퍼 클래스
 */
public class CameraOffsetHelper {
    
    private static float fovMultiplier = 1.0f; // FOV 배율 (줌)

    public static void setFovMultiplier(float multiplier) {
        fovMultiplier = multiplier;
    }

    public static float getFovMultiplier() {
        return fovMultiplier;
    }

    public static void reset() {
        fovMultiplier = 1.0f;
    }
}

