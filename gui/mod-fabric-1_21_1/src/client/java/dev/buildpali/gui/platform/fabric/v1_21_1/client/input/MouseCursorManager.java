package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/**
 * 마우스 커서 관리
 * 책임: 마우스 커서 잠금/해제
 */
public class MouseCursorManager {

    /**
     * 마우스 커서를 화면 중앙에 고정
     */
    public static void lockMouse(MinecraftClient client, GuiStateManager stateManager) {
        if (client == null || client.getWindow() == null || stateManager.isMouseLocked) {
            return;
        }

        setCursorMode(client, GLFW.GLFW_CURSOR_DISABLED);
        stateManager.isMouseLocked = true;
    }

    /**
     * 마우스 커서 고정 해제
     */
    public static void unlockMouse(MinecraftClient client, GuiStateManager stateManager) {
        if (client == null || client.getWindow() == null || !stateManager.isMouseLocked) {
            return;
        }

        setCursorMode(client, GLFW.GLFW_CURSOR_NORMAL);
        stateManager.isMouseLocked = false;
    }

    private static void setCursorMode(MinecraftClient client, int mode) {
        if (!InputGate.blocksCursorChanges()) {
            GLFW.glfwSetInputMode(client.getWindow().getHandle(), GLFW.GLFW_CURSOR, mode);
        }
    }
}

