package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.AiChatView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * 에디터 카메라 비행 및 뷰포트 자유 비행 키보드 제어 핸들러 (EditorCameraFlightHandler)
 */
public final class EditorCameraFlightHandler {

    private EditorCameraFlightHandler() {}

    public static void handleFlight(
            MinecraftClient client,
            BuildPaliOwoMainScreen mainScreen,
            BuildPaliModalCoordinator modalCoordinator,
            GuiInputDispatcher inputDispatcher,
            float delta
    ) {
        if (client == null) return;

        // 에디터 카메라 활성화 시 WASD/Space/Shift 비행 처리
        if (EditorCameraManager.isActive()) {
            long window = client.getWindow().getHandle();
            boolean inputFocused = modalCoordinator.isAnyModalOpen()
                    || AiChatView.isChatInputFocused()
                    || (mainScreen != null && mainScreen.getInputCoordinator().textInputFocused());
            if (!inputFocused) {
                boolean fwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_W);
                boolean bwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_S);
                boolean left = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_A);
                boolean right = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_D);
                boolean up = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_SPACE);
                boolean down = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT);
                boolean boost = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_CONTROL);

                if (fwd || bwd || left || right || up || down) {
                    float frameDeltaSeconds = Math.min(delta, 2.0f) * 0.05f;
                    EditorCameraManager.moveFlight(fwd, bwd, left, right, up, down, boost, frameDeltaSeconds);
                }
            }
        } else if (client.player != null
                && inputDispatcher != null
                && ViewportRaycastManager.isCursorInViewport()
                && !modalCoordinator.isAnyModalOpen()
                && !AiChatView.isChatInputFocused()) {
            // 에디터 자유 비행: 커서가 중앙 뷰포트 위에 있을 때만 WASD/Space/Shift 로 본체(=시점) 이동
            long window = client.getWindow().getHandle();
            boolean fwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_W);
            boolean bwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_S);
            boolean left = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_A);
            boolean right = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_D);
            boolean up = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_SPACE);
            boolean down = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT);
            boolean boost = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_CONTROL);
            var cameraController = inputDispatcher.getCameraController();
            if (cameraController != null) {
                cameraController.handleKeyboardFlight(client, fwd, bwd, left, right, up, down, boost, delta);
            }
        }
    }

    public static void engageEditorCameraMode(MinecraftClient client) {
        if (client == null) return;
        EditorCameraManager.enable(client, true);

        if (client.player != null) {
            client.player.setVelocity(0, 0, 0);
            boolean canFly = client.player.isCreative() || client.player.isSpectator() || client.player.getAbilities().allowFlying;
            if (canFly) {
                client.player.getAbilities().flying = true;
            }
        }
    }
}
