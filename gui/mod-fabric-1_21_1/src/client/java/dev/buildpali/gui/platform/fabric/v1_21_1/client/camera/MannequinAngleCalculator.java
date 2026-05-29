package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

/**
 * 마네킹 각도 계산 유틸리티
 * 책임: 마네킹의 yaw/pitch 각도 계산
 */
public class MannequinAngleCalculator {

    /**
     * 마네킹이 마우스 포인터를 바라보도록 yaw 각도 계산
     *
     * @param mannequinX 마네킹 X 좌표
     * @param mannequinY 마네킹 Y 좌표
     * @param mouseX 마우스 X 좌표
     * @param mouseY 마우스 Y 좌표
     * @return yaw 각도 (-180 ~ 180)
     */
    public static float calculateYaw(int mannequinX, int mannequinY, float mouseX, float mouseY) {
        // 마네킹 위치에서 마우스 포인터로의 벡터 계산
        float deltaX = mouseX - mannequinX;
        float deltaY = mouseY - mannequinY;

        // atan2를 사용하여 각도 계산 (라디안)
        // 회전 방향을 반대로 하기 위해 음수로 변환
        float angleRad = (float) Math.atan2(-deltaX, deltaY);

        // 라디안을 도(degree)로 변환
        float angleDeg = (float) Math.toDegrees(angleRad);

        // 마인크래프트의 yaw 각도 범위 (-180 ~ 180)로 정규화
        while (angleDeg > 180) {
            angleDeg -= 360;
        }
        while (angleDeg < -180) {
            angleDeg += 360;
        }

        return angleDeg;
    }

    /**
     * 마네킹이 마우스 포인터를 바라보도록 pitch(위아래) 각도 계산
     *
     * @param mannequinY 마네킹 Y 좌표
     * @param mouseY 마우스 Y 좌표
     * @return pitch 각도 (-60 ~ 60)
     */
    public static float calculatePitch(int mannequinY, float mouseY) {
        // 마네킹 위치에서 마우스까지의 수직 거리 계산
        float deltaY = mouseY - mannequinY;

        // 패널의 높이를 고려하여 정규화 (약 400픽셀 가정)
        // -1 ~ 1 범위로 정규화
        float normalizedY = deltaY / 150.0f;
        normalizedY = Math.max(-1.0f, Math.min(1.0f, normalizedY));

        // pitch 범위: -90 (위) ~ 90 (아래)
        // 하지만 자연스럽게 하기 위해 -60 ~ 60 범위로 제한
        return normalizedY * 60.0f;
    }
}

