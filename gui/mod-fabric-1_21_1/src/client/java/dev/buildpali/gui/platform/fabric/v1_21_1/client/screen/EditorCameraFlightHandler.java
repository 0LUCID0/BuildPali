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

    private static long lastFrameNanos;

    /**
     * Seconds since the last frame that flew, by the clock (at most a tenth: a stall does not jump the view). The
     * render's delta is how far the game is into its tick, not the frame's length: flying by it went at the frame rate.
     */
    private static float frameSeconds() {
        long now = System.nanoTime();
        long last = lastFrameNanos;
        lastFrameNanos = now;
        if (last == 0 || now - last > 250_000_000L) return 0.0f;   // the first frame of a flight
        return (float) Math.min(0.1, (now - last) / 1e9);
    }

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
                boolean fwd = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_W);
                boolean bwd = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_S);
                boolean left = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_A);
                boolean right = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_D);
                boolean up = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_SPACE);
                boolean down = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.fliesDown(window);
                boolean boost = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.isDown(window, GLFW.GLFW_KEY_LEFT_CONTROL);

                if (fwd || bwd || left || right || up || down) {
                    float frameDeltaSeconds = frameSeconds();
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
            boolean fwd = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_W);
            boolean bwd = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_S);
            boolean left = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_A);
            boolean right = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_D);
            boolean up = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.flies(window, GLFW.GLFW_KEY_SPACE);
            boolean down = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.fliesDown(window);
            boolean boost = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.isDown(window, GLFW.GLFW_KEY_LEFT_CONTROL);
            var cameraController = inputDispatcher.getCameraController();
            if (cameraController != null) {
                // the frame's seconds by the clock: the render's delta (how far into the tick) went in, and the player
                // flew many times too fast (a Shift+R's moment of Shift dropped them 150 blocks)
                float frameDeltaSeconds = frameSeconds();
                cameraController.handleKeyboardFlight(client, fwd, bwd, left, right, up, down, boost, frameDeltaSeconds);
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
