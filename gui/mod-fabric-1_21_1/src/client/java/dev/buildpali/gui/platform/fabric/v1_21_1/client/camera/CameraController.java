package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 카메라 제어 - 줌, 회전, 이동 기능
 */
@Environment(EnvType.CLIENT)
public class CameraController {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-camera");
    private static final float MIN_ZOOM = 0.1f;
    private static final float MAX_ZOOM = 5.0f;
    private static final float ROTATION_SENSITIVITY = 0.15f;
    private static final float MOVEMENT_SENSITIVITY = 0.01f;
    private static final float PAN_SENSITIVITY = 0.01f;
    private static final float DOLLY_SENSITIVITY = 0.05f;

    private final GuiStateManager stateManager;

    public CameraController(GuiStateManager stateManager) {
        this.stateManager = stateManager;
    }

    /**
     * 스크롤 휠 줌 처리
     */
    public void handleZoom(double scrollDelta) {
        float oldZoom = stateManager.zoom;
        stateManager.zoom += (float)scrollDelta * 0.1f;
        stateManager.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, stateManager.zoom));

        if (oldZoom != stateManager.zoom) {
            LOGGER.debug("Zoom changed: {} -> {}", oldZoom, stateManager.zoom);
        }
    }

    /**
     * 좌클릭 드래그 - 카메라 회전
     */
    public void handleRotation(MinecraftClient client, double mouseX, double mouseY) {
        if (client == null || client.player == null) {
            return;
        }

        float deltaX = (float)(mouseX - stateManager.lastMouseX);
        float deltaY = (float)(mouseY - stateManager.lastMouseY);

        // Yaw (좌우 회전) 업데이트
        float newYaw = client.player.getYaw() + deltaX * ROTATION_SENSITIVITY;
        client.player.setYaw(newYaw);

        // Pitch (상하 회전) 업데이트 (±90도 범위 제한)
        float newPitch = client.player.getPitch() + deltaY * ROTATION_SENSITIVITY;
        newPitch = Math.max(-90.0f, Math.min(90.0f, newPitch));
        client.player.setPitch(newPitch);

        LOGGER.debug("Camera rotation - Yaw: {}, Pitch: {}", newYaw, newPitch);
    }

    /**
     * 우클릭 드래그 - 플레이어 위치 이동 (NoClip 모드)
     */
    public void handleMovement(MinecraftClient client, double mouseX, double mouseY) {
        if (client == null || client.player == null) {
            return;
        }

        // NoClip 모드 활성화
        if (!stateManager.isNoClip) {
            client.player.getAbilities().flying = true;
            stateManager.isNoClip = true;
        }

        float deltaX = (float)(mouseX - stateManager.lastMouseX);
        float deltaY = (float)(mouseY - stateManager.lastMouseY);

        // 플레이어의 현재 시선 방향 벡터 구하기
        float yaw = client.player.getYaw();

        // Yaw를 라디안으로 변환
        double yawRadians = Math.toRadians(yaw);

        // 좌우 이동 (마우스 X 이동)
        double moveX = -Math.sin(yawRadians - Math.PI / 2) * deltaX * MOVEMENT_SENSITIVITY;
        double moveZ = Math.cos(yawRadians - Math.PI / 2) * deltaX * MOVEMENT_SENSITIVITY;

        // 상하 이동 (마우스 Y 이동)
        double moveY = -deltaY * MOVEMENT_SENSITIVITY;

        // 플레이어 위치 업데이트
        double newX = client.player.getX() + moveX;
        double newY = client.player.getY() + moveY;
        double newZ = client.player.getZ() + moveZ;

        client.player.setPosition(newX, newY, newZ);
        client.player.setVelocity(0, 0, 0);

        if (client.player.networkHandler != null) {
            client.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround(
                newX, newY, newZ, client.player.isOnGround()
            ));
        }

        LOGGER.debug("Player moved to - X: {}, Y: {}, Z: {}", newX, newY, newZ);
    }

    /**
     * Alt+MMB 드래그 - 화면 기준 팬 이동
     */
    public void handlePan(MinecraftClient client, double deltaX, double deltaY) {
        if (client == null || client.player == null) {
            return;
        }

        enableNoClip(client);

        float yaw = client.player.getYaw();
        double yawRadians = Math.toRadians(yaw);

        double rightX = -Math.sin(yawRadians - Math.PI / 2);
        double rightZ = Math.cos(yawRadians - Math.PI / 2);

        double moveX = rightX * -deltaX * PAN_SENSITIVITY;
        double moveZ = rightZ * -deltaX * PAN_SENSITIVITY;
        double moveY = deltaY * -PAN_SENSITIVITY;

        applyPlayerDelta(client, moveX, moveY, moveZ);
    }

    /**
     * Alt+RMB 드래그 - 전후 dolly 이동
     */
    public void handleDolly(MinecraftClient client, double delta) {
        if (client == null || client.player == null) {
            return;
        }

        if (delta == 0.0d) {
            return;
        }

        enableNoClip(client);

        float yaw = client.player.getYaw();
        float pitch = client.player.getPitch();
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);

        double forwardX = -Math.sin(yawRadians) * Math.cos(pitchRadians);
        double forwardY = -Math.sin(pitchRadians);
        double forwardZ = Math.cos(yawRadians) * Math.cos(pitchRadians);

        double moveX = forwardX * delta * DOLLY_SENSITIVITY;
        double moveY = forwardY * delta * DOLLY_SENSITIVITY;
        double moveZ = forwardZ * delta * DOLLY_SENSITIVITY;

        applyPlayerDelta(client, moveX, moveY, moveZ);
    }

    /**
     * NoClip 모드 비활성화
     */
    public void disableNoClip(MinecraftClient client) {
        if (client != null && client.player != null && stateManager.isNoClip) {
            if (!client.player.isCreative()) {
                client.player.getAbilities().flying = false;
            }
            stateManager.isNoClip = false;
        }
    }

    private void enableNoClip(MinecraftClient client) {
        if (!stateManager.isNoClip) {
            client.player.getAbilities().flying = true;
            stateManager.isNoClip = true;
        }
    }

    private void applyPlayerDelta(MinecraftClient client, double dx, double dy, double dz) {
        double newX = client.player.getX() + dx;
        double newY = client.player.getY() + dy;
        double newZ = client.player.getZ() + dz;

        client.player.setPosition(newX, newY, newZ);
        client.player.setVelocity(0, 0, 0);

        if (client.player.networkHandler != null) {
            client.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround(
                newX, newY, newZ, client.player.isOnGround()
            ));
        }
    }
}
