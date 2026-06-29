package dev.buildpali.gui.fabric;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.BlockEyedropper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorRadialScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.MirrorModeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ToolPresetManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import dev.buildpali.gui.GuiManager;

/**
 * Fabric 이벤트 핸들러 — 키 바인딩 및 틱 이벤트.
 *
 * <h3>추가 키 바인딩</h3>
 * <ul>
 *   <li>R — 에디터 라디얼 메뉴</li>
 *   <li>X — 미러 X 토글</li>
 *   <li>Y — 미러 Y 토글</li>
 *   <li>Z — 미러 Z 토글</li>
 *   <li>E — 블록 스포이드 (게임 화면에서)</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public class GuiEventHandler {

    // ── 기존 키 ──────────────────────────────────────────
    private static KeyBinding openGuiBinding;

    // ── 키 ───────────────────────────────────────
    private static KeyBinding radialMenuBinding;
    private static KeyBinding mirrorXBinding;
    private static KeyBinding mirrorYBinding;
    private static KeyBinding mirrorZBinding;
    private static KeyBinding eyedropperBinding;
    /** G — Face 핸들 Grab 토글 */
    private static KeyBinding grabBinding;
    /** Ctrl+A — 현재 선택을 Multi-Selection에 추가 */
    private static KeyBinding addSelectionBinding;

    public static void initialize() {
        // 메인 GUI 열기 (B)
        openGuiBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.open_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_B,
                "key.categories.misc"
        ));

        // 라디얼 메뉴 (R)
        radialMenuBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.radial_menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "key.categories.misc"
        ));

        // 미러 X (Alt+X)
        mirrorXBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.mirror_x",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_X,
                "key.categories.misc"
        ));

        // 미러 Y (Alt+Y)
        mirrorYBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.mirror_y",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_Y,
                "key.categories.misc"
        ));

        // 미러 Z (Alt+Z)
        mirrorZBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.mirror_z",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_Z,
                "key.categories.misc"
        ));

        // 스포이드 (E)
        eyedropperBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.eyedropper",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_E,
                "key.categories.misc"
        ));

        // Face Grab (G)
        grabBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.grab",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                "key.categories.misc"
        ));

        // Multi-Selection 추가 (Ctrl+A)
        addSelectionBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.add_selection",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_A,
                "key.categories.misc"
        ));

        // 틱 이벤트 등록
        ClientTickEvents.END_CLIENT_TICK.register(client -> handleClientTick(client));
    }

    private static void handleClientTick(MinecraftClient client) {
        // 기존: GUI 토글
        if (openGuiBinding.wasPressed()) {
            GuiManager.getInstance().toggleGui();
        }

        // 게임 화면(GUI 닫힌 상태)에서만 작동하는 키들
        if (client.currentScreen == null) {

            // SelectionGrabHandler 매 틱 업데이트
            SelectionGrabHandler.tick();

            boolean ctrl  = InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_CONTROL)
                         || InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_CONTROL);
            boolean alt   = InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_ALT)
                         || InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_ALT);

            // G = Face Grab 토글
            if (grabBinding.wasPressed()) {
                if (SelectionGrabHandler.isGrabbing()) {
                    SelectionGrabHandler.endGrab();
                } else {
                    double cx = client.getWindow().getWidth() / 2.0;
                    double cy = client.getWindow().getHeight() / 2.0;
                    SelectionGrabHandler.startGrab(cx, cy);
                }
            }

            // Ctrl+A = 현재 선택을 Multi-Selection에 추가
            if (addSelectionBinding.wasPressed() && ctrl) {
                EditorState f = EditorState.get();
                if (f.hasSelection && f.selectionPos1 != null && f.selectionPos2 != null) {
                    f.addExtraSelection(f.selectionPos1, f.selectionPos2);
                    f.showToast("§a+§f 선택 §b" + (f.getExtraSelectionCount() + 1) + "§f 추가됨", false);
                }
            }

            // 숫자 1~5 = 도구 프리셋 빠른 실행
            int[] presetKeys = {
                GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_2, GLFW.GLFW_KEY_3,
                GLFW.GLFW_KEY_4, GLFW.GLFW_KEY_5
            };
            // Alt+숫자 = 프리셋 실행 (기본 숫자키는 핫바와 충돌)
            if (alt) {
                for (int i = 0; i < presetKeys.length; i++) {
                    if (InputUtil.isKeyPressed(client.getWindow().getHandle(), presetKeys[i])) {
                        ToolPresetManager.activatePreset(String.valueOf(i + 1));
                        break;
                    }
                }
            }

            // 라디얼 메뉴 열기
            if (radialMenuBinding.wasPressed()) {
                EditorState.get().radialOpen = true;
                client.setScreen(new EditorRadialScreen(null));
            }

        // 스포이드 토글/실행
        if (eyedropperBinding.wasPressed()) {
            EditorState f = EditorState.get();
            if (f.eyedropperActive) {
                BlockEyedropper.eyedrop(f.eyedropTargetSlot);
            } else {
                BlockEyedropper.toggleMode();
            }
        }

        // 선택 영역 키보드 확장/축소
        // Ctrl+방향키 = 확장, Shift+방향키 = 축소
        boolean shift = InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_SHIFT)
                     || InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_SHIFT);

        if (ctrl || shift) {
            int amount = ctrl ? 1 : -1; // ctrl=확장, shift=축소
            // Numpad 방향키로 선택 영역 조절
            if (InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_KP_4))
                dev.buildpali.gui.integration.CommandBuilder.sendCommand("sel expand " + amount + " west");
            if (InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_KP_6))
                dev.buildpali.gui.integration.CommandBuilder.sendCommand("sel expand " + amount + " east");
            if (InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_KP_8))
                dev.buildpali.gui.integration.CommandBuilder.sendCommand("sel expand " + amount + " north");
            if (InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_KP_2))
                dev.buildpali.gui.integration.CommandBuilder.sendCommand("sel expand " + amount + " south");
            if (InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_KP_ADD))
                dev.buildpali.gui.integration.CommandBuilder.sendCommand("sel expand " + amount + " up");
            if (InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_KP_SUBTRACT))
                dev.buildpali.gui.integration.CommandBuilder.sendCommand("sel expand " + amount + " down");
        }

        // 미러 모드 (Alt 누른 상태) — alt already declared above, reuse it
            if (alt) {
                if (mirrorXBinding.wasPressed()) MirrorModeManager.toggleX();
                if (mirrorYBinding.wasPressed()) MirrorModeManager.toggleY();
                if (mirrorZBinding.wasPressed()) MirrorModeManager.toggleZ();
            }
        }
    }
}
