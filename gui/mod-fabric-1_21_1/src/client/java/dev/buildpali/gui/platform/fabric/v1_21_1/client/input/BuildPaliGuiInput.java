package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;

@Environment(EnvType.CLIENT)
public class BuildPaliGuiInput extends Input {
    private final MinecraftClient client;

    public BuildPaliGuiInput(MinecraftClient client) {
        this.client = client;
    }

    @Override
    public void tick(boolean slowDown, float slowDownFactor) {
        this.pressingForward = false;
        this.pressingBack = false;
        this.pressingLeft = false;
        this.pressingRight = false;
        this.jumping = false;
        this.sneaking = false;
        this.movementForward = 0.0f;
        this.movementSideways = 0.0f;

        if (client == null || client.getWindow() == null || client.player == null) {
            return;
        }

        // Check if main screen is active
        if (!(client.currentScreen instanceof BuildPaliOwoMainScreen)) {
            return;
        }

        BuildPaliOwoMainScreen screen =
            (BuildPaliOwoMainScreen) client.currentScreen;

        EditorState state =
                EditorState.get();

        // Only process WASD flying if activeCameraMode is SCROLL_SPEED
        if (state.activeCameraMode != EditorState.CameraControlMode.SCROLL_SPEED) {
            return;
        }

        long window = client.getWindow().getHandle();
        boolean isRightClickHeld = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        GuiStateManager stateManager = screen.getGuiStateManager();

        boolean isFocused = stateManager != null && stateManager.isViewportFocused;

        if (!isRightClickHeld && !isFocused) {
            // Restore original flying status on right click or focus release
            if (stateManager != null && stateManager.isNoClip) {
                boolean canFly = client.player.isCreative()
                    || client.player.isSpectator()
                    || client.player.getAbilities().allowFlying;

                if (canFly) {
                    client.player.getAbilities().flying = stateManager.wasFlyingBeforeNoClip;
                } else {
                    client.player.getAbilities().flying = false;
                }
                client.player.getAbilities().setFlySpeed(0.05f); // Restore default fly speed
                stateManager.isNoClip = false;
            }
            return;
        }

        // Activate NoClip
        if (stateManager != null && !stateManager.isNoClip) {
            stateManager.wasFlyingBeforeNoClip = client.player.getAbilities().flying;
            client.player.getAbilities().flying = true;
            stateManager.isNoClip = true;
        }

        // If locked/focused, handle raw mouse rotation
        if (isFocused) {
            double currentX = client.mouse.getX();
            double currentY = client.mouse.getY();
            double deltaX = currentX - stateManager.lastRawMouseX;
            double deltaY = currentY - stateManager.lastRawMouseY;
            stateManager.lastRawMouseX = currentX;
            stateManager.lastRawMouseY = currentY;

            if (deltaX != 0 || deltaY != 0) {
                GuiInputDispatcher inputDispatcher = screen.getInputDispatcher();
                if (inputDispatcher != null) {
                    CameraController cameraController = inputDispatcher.getCameraController();
                    if (cameraController != null) {
                        cameraController.handleRotation(client, deltaX, deltaY);
                    }
                }
            }
        }

        // Poll GLFW keys
        this.pressingForward = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_W);
        this.pressingBack = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_S);
        this.pressingLeft = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_A);
        this.pressingRight = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_D);
        this.jumping = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_SPACE);
        this.sneaking = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT);

        if (this.pressingForward) this.movementForward += 1.0f;
        if (this.pressingBack) this.movementForward -= 1.0f;
        if (this.pressingLeft) this.movementSideways += 1.0f;
        if (this.pressingRight) this.movementSideways -= 1.0f;

        // Apply dynamic fly speed factor based on editor configuration
        float targetFlySpeed = (float) (0.05f * state.flightSpeed);
        if (client.player.getAbilities().getFlySpeed() != targetFlySpeed) {
            client.player.getAbilities().setFlySpeed(targetFlySpeed);
        }

        if (slowDown) {
            this.movementSideways *= slowDownFactor;
            this.movementForward *= slowDownFactor;
        }
    }
}
