package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.minecraft.client.MinecraftClient;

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

        long window = client.getWindow().getHandle();
        org.lwjgl.glfw.GLFW.glfwSetInputMode(window, org.lwjgl.glfw.GLFW.GLFW_CURSOR,
                                            org.lwjgl.glfw.GLFW.GLFW_CURSOR_DISABLED);
        stateManager.isMouseLocked = true;
    }

    /**
     * 마우스 커서 고정 해제
     */
    public static void unlockMouse(MinecraftClient client, GuiStateManager stateManager) {
        if (client == null || client.getWindow() == null || !stateManager.isMouseLocked) {
            return;
        }

        long window = client.getWindow().getHandle();
        org.lwjgl.glfw.GLFW.glfwSetInputMode(window, org.lwjgl.glfw.GLFW.GLFW_CURSOR,
                                            org.lwjgl.glfw.GLFW.GLFW_CURSOR_NORMAL);
        stateManager.isMouseLocked = false;
    }
}

