package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SculptPreviewRenderer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;

/**
 * Maps Alt+1 ~ Alt+9 to BuildPali tools.
 *
 * | Alt+ | Tool             |
 * |------|------------------|
 * |  1   | Wand             |
 * |  2   | Sculpt           |
 * |  3   | Eyedropper       |
 * |  4   | Click-Replace    |
 * |  5   | Brush Sphere     |
 * |  6   | Brush Smooth     |
 * |  7   | Fast mode        |
 * |  8   | Sculpt Preview   |
 * |  9   | Open GUI         |
 *
 * @author BuildPali
 * @since 0.9.0
 */
public final class ToolHotbarBinding {

    private static final boolean[] WAS_PRESSED = new boolean[9];
    private static final int[] KEYS = {
        GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_2, GLFW.GLFW_KEY_3,
        GLFW.GLFW_KEY_4, GLFW.GLFW_KEY_5, GLFW.GLFW_KEY_6,
        GLFW.GLFW_KEY_7, GLFW.GLFW_KEY_8, GLFW.GLFW_KEY_9
    };

    private ToolHotbarBinding() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ToolHotbarBinding::onTick);
    }

    private static void onTick(MinecraftClient mc) {
        if (mc.player == null || mc.currentScreen != null) return;

        long window = mc.getWindow().getHandle();
        boolean altHeld = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_ALT)
                       || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_ALT);
        if (!altHeld) {
            Arrays.fill(WAS_PRESSED, false);
            return;
        }

        for (int i = 0; i < 9; i++) {
            boolean pressed = InputUtil.isKeyPressed(window, KEYS[i]);
            if (pressed && !WAS_PRESSED[i]) activateTool(mc, i);
            WAS_PRESSED[i] = pressed;
        }
    }

    private static void activateTool(MinecraftClient mc, int slot) {
        EditorState f = EditorState.get();
        switch (slot) {
            case 0 -> {   // Alt+1 — Wand
                CommandBuilder.sendWandCommand();
                f.activeTool = "wand";
                f.showToast("§b선택 지팡이 활성 (Alt+1)", false);
            }
            case 1 -> SculptModeHandler.toggle();          // Alt+2
            case 2 -> {   // Alt+3 — Eyedropper
                f.eyedropperActive = !f.eyedropperActive;
                if (f.eyedropperActive) f.clickReplaceActive = false;
                f.showToast(f.eyedropperActive
                    ? "§e✦ 스포이드 ON (클릭=선택)" : "§7✦ 스포이드 OFF", false);
            }
            case 3 -> {   // Alt+4 — Click-Replace
                f.clickReplaceActive = !f.clickReplaceActive;
                if (f.clickReplaceActive) f.eyedropperActive = false;
                f.showToast(f.clickReplaceActive
                    ? "§c클릭 교체 ON (좌=교체, 우=샘플)" : "§7클릭 교체 OFF", false);
            }
            case 4 -> {   // Alt+5 — Brush Sphere
                String mat = f.brushBlock != null ? f.brushBlock : "stone";
                CommandBuilder.sendBrushCommand("sphere", f.brushRadius, mat);
                f.brushActive = true; f.brushType = "sphere";
                f.showToast("§b구형 브러시 r=" + f.brushRadius, false);
            }
            case 5 -> {   // Alt+6 — Brush Smooth
                CommandBuilder.sendBrushCommand("smooth", f.brushRadius, "stone");
                f.brushActive = true; f.brushType = "smooth";
                f.showToast("§b스무스 브러시 r=" + f.brushRadius, false);
            }
            case 6 -> CommandBuilder.sendFastModeToggle();     // Alt+7
            case 7 -> {   // Alt+8 — Sculpt Preview
                SculptPreviewRenderer.setEnabled(!SculptPreviewRenderer.isEnabled());
                f.showToast(SculptPreviewRenderer.isEnabled()
                    ? "§b미리보기 ON" : "§7⚫ 미리보기 OFF", false);
            }
            case 8 ->     // Alt+9 — Open GUI (BuildPaliOwoMainScreen via GuiManager)
                mc.execute(() -> GuiManager.getInstance().openMainGui());
        }
    }
}

