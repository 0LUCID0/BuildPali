package dev.buildpali.gui.fabric;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorRadialScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ToolPresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.BlockEyedropper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AsyncUIDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraChunkSync;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.PrecisionZoom;

/**
 * Fabric 이벤트 핸들러 — 키 바인딩 및 틱 이벤트.
 *
 * <h3>키 바인딩 (모든 BuildPali 키의 단일 진입점)</h3>
 * <ul>
 *   <li>B — 메인 GUI 토글 ({@link GuiManager#toggleGui})</li>
 *   <li>R — 에디터 라디얼 메뉴</li>
 *   <li>X — 미러 X 토글</li>
 *   <li>Y — 미러 Y 토글</li>
 *   <li>Z — 미러 Z 토글</li>
 *   <li>E — 블록 스포이드 (게임 화면에서)</li>
 *   <li>G — Face Grab 토글 (Selection AXIOM 기능)</li>
 *   <li>Shift+G — Object Grab 토글 (축 이동)</li>
 *   <li>V — Sculpt 모드 토글</li>
 *   <li>Ctrl+A — 현재 선택을 Multi-Selection에 추가</li>
 *   <li>Alt+1..5 — 도구 프리셋 실행</li>
 * </ul>
 *
 * <p>과거 {@code BuildPaliGuiClientMod} 에서 B/G 키를 서로 다른 액션에 이중
 * 바인딩하던 문제는 해결됨. 자세한 배경:
 * {@code docs/guides/gui-development/AXIOM_UNIFICATION_PLAN.md}</p>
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
    /** G — Face Grab, Shift+G — Object Grab */
    private static KeyBinding grabBinding;
    /** Ctrl+A — 현재 선택을 Multi-Selection에 추가 */
    private static KeyBinding addSelectionBinding;
    /** V — Sculpt 모드 토글 (과거 BuildPaliGuiClientMod 의 B 바인딩을 대체) */
    private static KeyBinding sculptBinding;
    /** F4 — 에디터 카메라 (Freecam / 6DOF Flight) 토글 */
    private static KeyBinding editorCameraBinding;

    /** Numpad 4 / 6 / 8 / 2 / + / -: the selection's west, east, north, south, up and down faces. */
    private static final int[] SEL_RESIZE_KEYS = {GLFW.GLFW_KEY_KP_4, GLFW.GLFW_KEY_KP_6, GLFW.GLFW_KEY_KP_8,
        GLFW.GLFW_KEY_KP_2, GLFW.GLFW_KEY_KP_ADD, GLFW.GLFW_KEY_KP_SUBTRACT};
    private static final String[] SEL_RESIZE_DIRS = {"west", "east", "north", "south", "up", "down"};
    /** Ticks each resize key has been held (0 = up). */
    private static final int[] selResizeHeld = new int[SEL_RESIZE_KEYS.length];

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

        // Sculpt 모드 토글 (V)
        sculptBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.sculpt_mode",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                "key.categories.misc"
        ));

        // 에디터 카메라 토글 (F4)
        editorCameraBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.editor_camera",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_F4,
                "key.categories.misc"
        ));

        // 틱 이벤트 등록
        ClientTickEvents.END_CLIENT_TICK.register(client -> handleClientTick(client));
    }

    private static void handleClientTick(MinecraftClient client) {
        // 비동기 UI 작업 큐 안전 처리 (Thread Safety)
        AsyncUIDispatcher.drainQueue();

        // 에디터 카메라 물리 틱
        EditorCameraManager.tick();
        // the chunks the server sends follow the camera while it is away from the player
        CameraChunkSync.tick(client);
        // precision zoom: held, the view narrows toward the cursor
        PrecisionZoom.tick(client);

        if (editorCameraBinding.wasPressed()) {
            EditorCameraManager.toggle(client);
        }

        // 기존: GUI 토글
        if (openGuiBinding.wasPressed()) {
            GuiManager.getInstance().toggleGui();
        }

        // 게임 화면(GUI 닫힌 상태)에서만 작동하는 키들
        if (client.currentScreen == null) {
            // 에디터 카메라 활성화 상태 시 비행 이동 제어
            if (EditorCameraManager.isActive()) {
                long window = client.getWindow().getHandle();
                boolean fwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_W);
                boolean bwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_S);
                boolean left = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_A);
                boolean right = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_D);
                boolean up = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_SPACE);
                boolean down = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT);
                boolean boost = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_CONTROL);

                if (fwd || bwd || left || right || up || down) {
                    EditorCameraManager.moveFlight(fwd, bwd, left, right, up, down, boost, 0.05f);
                }

                if (InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_T)) {
                    EditorCameraManager.teleportPlayerToCamera(client);
                }
                if (InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_BACKSPACE)) {
                    EditorCameraManager.returnCameraToPlayer(client);
                }

                if (client.player != null) {
                    client.player.setVelocity(0, 0, 0);
                }
            }

            // SelectionGrabHandler 매 틱 업데이트
            SelectionGrabHandler.tick();

            boolean ctrl  = InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_CONTROL)
                         || InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_CONTROL);
            boolean alt   = InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_ALT)
                         || InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_ALT);

            boolean shift = InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_SHIFT)
                         || InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_SHIFT);

            // G = Face Grab, Shift+G = Object Grab
            if (grabBinding.wasPressed()) {
                if (SelectionGrabHandler.isGrabbing()) {
                    SelectionGrabHandler.endGrab();
                } else {
                    double cx = client.getWindow().getWidth() / 2.0;
                    double cy = client.getWindow().getHeight() / 2.0;
                    if (shift) {
                        if (!SelectionGrabHandler.startObjectGrab(cx, cy)) {
                            EditorState.get().showToast(Text.translatable("gui.toast.grab.object_hint").getString(), true);
                        }
                    } else {
                        SelectionGrabHandler.startGrab(cx, cy);
                    }
                }
            }

            // Ctrl+A = 현재 선택을 Multi-Selection에 추가
            if (addSelectionBinding.wasPressed() && ctrl) {
                EditorState f = EditorState.get();
                if (f.hasSelection && f.selectionPos1 != null && f.selectionPos2 != null) {
                    f.addExtraSelection(f.selectionPos1, f.selectionPos2);
                    f.showToast(GuiText.tr("gui.toast.sel.added", f.getExtraSelectionCount() + 1).getString(), false);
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

        // 선택 영역 키보드 확장/축소: Ctrl+숫자패드 = 한 칸 확장, Shift+숫자패드 = 한 칸 축소. 누른 순간 한 번,
        // 계속 누르면 반 초 뒤부터 0.15초마다. (축소는 "sel expand -1" 이라 명령이 거부됐고, 누르는 동안
        // 매 틱 = 초당 20번 보냈다.)
        long window = client.getWindow().getHandle();
        for (int i = 0; i < SEL_RESIZE_KEYS.length; i++) {
            if (!(ctrl || shift) || !InputUtil.isKeyPressed(window, SEL_RESIZE_KEYS[i])) {
                selResizeHeld[i] = 0;
                continue;
            }
            int held = selResizeHeld[i]++;
            if (held == 0 || (held >= 10 && (held - 10) % 3 == 0)) {
                SelectionCommandHelper.sendSelResizeCommand(ctrl, SEL_RESIZE_DIRS[i]);
            }
        }

        // 미러 모드 (Alt 누른 상태) — alt already declared above, reuse it
            if (alt) {
                if (mirrorXBinding.wasPressed()) MirrorModeManager.toggleX();
                if (mirrorYBinding.wasPressed()) MirrorModeManager.toggleY();
                if (mirrorZBinding.wasPressed()) MirrorModeManager.toggleZ();
            }

            // V = Sculpt 모드 토글 / Shift+V = 브러시 모드 순환
            if (sculptBinding.wasPressed()) {
                if (shift && SculptModeHandler.isActive()) {
                    SculptModeHandler.cycleBrushMode();
                } else {
                    SculptModeHandler.toggle();
                }
            }
        }
    }
}
