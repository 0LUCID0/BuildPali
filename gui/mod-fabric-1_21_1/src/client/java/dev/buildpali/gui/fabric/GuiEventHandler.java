package dev.buildpali.gui.fabric;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuilderContextMenuScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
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

    public static final String KEY_CATEGORY = "key.categories.buildpali";

    public static boolean matchesEditorCameraKey(int keyCode, int scanCode) {
        return editorCameraBinding != null && editorCameraBinding.matchesKey(keyCode, scanCode);
    }

    public static boolean matchesBuilderContextKey(int keyCode, int scanCode) {
        return builderContextBinding != null && builderContextBinding.matchesKey(keyCode, scanCode);
    }

    public static boolean isBuilderContextKeyHeld(long windowHandle) {
        if (builderContextBinding == null) return false;
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(builderContextBinding);
        return key.getCategory() == InputUtil.Type.KEYSYM
                && key.getCode() != GLFW.GLFW_KEY_UNKNOWN
                && InputUtil.isKeyPressed(windowHandle, key.getCode());
    }

    private static String keyName(KeyBinding binding, String fallback) {
        if (binding == null) return fallback;
        if (binding.isUnbound()) return "-";
        return binding.getBoundKeyLocalizedText().getString();
    }

    public static boolean matchesOpenKey(int key, int scan) {
        return openGuiBinding != null && !openGuiBinding.isUnbound() && openGuiBinding.matchesKey(key, scan);
    }

    public static boolean isOpenKeyHeld(long window) {
        if (openGuiBinding == null || openGuiBinding.isUnbound()) return false;
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(openGuiBinding);
        return key.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(window, key.getCode());
    }

    public static boolean matchesOpenMouse(int button) {
        return openGuiBinding != null && openGuiBinding.matchesMouse(button);
    }

    public static void useRightShiftToOpen() {
        if (openGuiBinding == null) return;
        openGuiBinding.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_RIGHT_SHIFT));
        KeyBinding.updateKeysByCode();
        MinecraftClient.getInstance().options.write();
    }

    public static String getOpenGuiKeyName() {
        return keyName(openGuiBinding, "B");
    }

    public static String getEditorCameraKeyName() {
        return keyName(editorCameraBinding, "F4");
    }

    public static String getGrabKeyName() {
        return keyName(grabBinding, "G");
    }

    public static String getSculptKeyName() {
        return keyName(sculptBinding, "V");
    }

    public static String getEyedropperKeyName() {
        return keyName(eyedropperBinding, "-");
    }

    public static String getBuilderContextKeyName() {
        return keyName(builderContextBinding, "`");
    }

    // ── 기존 키 ──────────────────────────────────────────
    private static KeyBinding openGuiBinding;

    // ── 키 ───────────────────────────────────────
    private static KeyBinding mirrorXBinding;
    private static KeyBinding mirrorYBinding;
    private static KeyBinding mirrorZBinding;
    private static KeyBinding eyedropperBinding;
    /** G — Face Grab, Shift+G — Object Grab */
    private static KeyBinding grabBinding;
    /** V — Sculpt 모드 토글 (과거 BuildPaliGuiClientMod 의 B 바인딩을 대체) */
    private static KeyBinding sculptBinding;
    /** F4 — 에디터 카메라 (Freecam / 6DOF Flight) 토글 */
    private static KeyBinding editorCameraBinding;
    /** ` (~) — 1인칭 빌더 컨텍스트 메뉴 (홀드) */
    private static KeyBinding builderContextBinding;

    /**
     * The keys the in-game bindings are on now, in the order the settings hint names them: studio, builder context,
     * sculpt, grab, editor camera. Each is the key's display name, or "-" when unbound or not registered yet.
     */
    public static Text[] inGameKeyNames() {
        KeyBinding[] order = {openGuiBinding, builderContextBinding, sculptBinding, grabBinding, editorCameraBinding};
        Text[] names = new Text[order.length];
        for (int i = 0; i < order.length; i++) {
            KeyBinding b = order[i];
            names[i] = b == null || b.isUnbound() ? Text.literal("-") : b.getBoundKeyLocalizedText();
        }
        return names;
    }

    private static boolean builderContextWasDown = false;

    /** Numpad 4 / 6 / 8 / 2 / + / -: the selection's west, east, north, south, up and down faces. */
    private static final int[] SEL_RESIZE_KEYS = {GLFW.GLFW_KEY_KP_4, GLFW.GLFW_KEY_KP_6, GLFW.GLFW_KEY_KP_8,
        GLFW.GLFW_KEY_KP_2, GLFW.GLFW_KEY_KP_ADD, GLFW.GLFW_KEY_KP_SUBTRACT};
    private static final String[] SEL_RESIZE_DIRS = {
        dev.buildpali.core.logic.type.Direction.WEST.word(), dev.buildpali.core.logic.type.Direction.EAST.word(),
        dev.buildpali.core.logic.type.Direction.NORTH.word(), dev.buildpali.core.logic.type.Direction.SOUTH.word(),
        dev.buildpali.core.logic.type.Direction.UP.word(), dev.buildpali.core.logic.type.Direction.DOWN.word()};
    /** Ticks each resize key has been held (0 = up). */
    private static final int[] selResizeHeld = new int[SEL_RESIZE_KEYS.length];

    public static void initialize() {
        // 메인 GUI 열기 (B)
        openGuiBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.open_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_B,
                KEY_CATEGORY
        ));

        // 미러 X/Y/Z (기본 미할당: 빌더 컨텍스트 메뉴에서 토글, 필요 시 조작 설정에서 직접 바인딩)
        mirrorXBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.mirror_x",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                KEY_CATEGORY
        ));

        mirrorYBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.mirror_y",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                KEY_CATEGORY
        ));

        mirrorZBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.mirror_z",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                KEY_CATEGORY
        ));

        // 스포이드 (기본 미할당: 바닐라 E 인벤토리 충돌 방지, 바닐라 휠클릭 Pick Block 유지)
        eyedropperBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.eyedropper",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                KEY_CATEGORY
        ));

        // Face Grab (G)
        grabBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.grab",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                KEY_CATEGORY
        ));

        // Sculpt 모드 토글 (V)
        sculptBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.sculpt_mode",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                KEY_CATEGORY
        ));

        // 에디터 카메라 토글 (F4)
        editorCameraBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.editor_camera",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_F4,
                KEY_CATEGORY
        ));

        // 1인칭 빌더 컨텍스트 메뉴 (` / ~ — Axiom Left Alt 충돌 방지, 조작 설정에서 변경 가능)
        builderContextBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.builder_context",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_GRAVE_ACCENT,
                KEY_CATEGORY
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
        // keep BuildPali speed state synchronized with external PlayerAbilities changes
        FirstPersonToolMode.syncFromPlayerAbilities(client);
        // the entity under the cursor, and one just placed: these exist only while the editor is open
        dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.tick();
        // precision zoom: held, the view narrows toward the cursor
        PrecisionZoom.tick(client);

        if (editorCameraBinding.wasPressed()) {
            EditorCameraManager.toggle(client);
        }

        // 기존: GUI 토글
        if (openGuiBinding.wasPressed() && !GuiManager.getInstance().isGuiOpen()) {
            GuiManager.getInstance().openMainGui();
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

                if (BuildPaliKeybindingManager.get().wasPressed("camera_teleport", window)) {
                    EditorCameraManager.teleportPlayerToCamera(client);
                }
                if (BuildPaliKeybindingManager.get().wasPressed("camera_return", window)) {
                    EditorCameraManager.returnCameraToPlayer(client);
                }

                if (client.player != null) {
                    client.player.setVelocity(0, 0, 0);
                }
            }

            // SelectionGizmo 매 틱 업데이트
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

            boolean contextHeld = isBuilderContextKeyHeld(client.getWindow().getHandle());
            if (contextHeld && !builderContextWasDown) {
                builderContextWasDown = true;
                client.setScreen(new BuilderContextMenuScreen());
                return;
            }
            builderContextWasDown = contextHeld;

            // Multi-Selection 추가 (BuildPaliKeybindingManager SSOT)
            long windowHandle = client.getWindow().getHandle();
            if (BuildPaliKeybindingManager.get().wasPressed("add_selection", windowHandle)) {
                EditorState f = EditorState.get();
                if (f.hasSelection && f.selectionPos1 != null && f.selectionPos2 != null) {
                    f.addExtraSelection(f.selectionPos1, f.selectionPos2);
                    f.showToast(GuiText.tr("gui.toast.sel.added", f.getExtraSelectionCount() + 1).getString(), false);
                }
            }

            // 도구 프리셋 1~5 빠른 실행 (BuildPaliKeybindingManager SSOT)
            for (int i = 1; i <= 5; i++) {
                if (BuildPaliKeybindingManager.get().wasPressed("tool_preset_" + i, windowHandle)) {
                    ToolPresetManager.activatePreset(String.valueOf(i));
                    break;
                }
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
        // 계속 누르면 반 초 뒤부터 0.15초마다. (축소는 "selection expand -1" 이라 명령이 거부됐고, 누르는 동안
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

        // 미러 모드 (조작 설정에서 사용자가 직접 바인딩한 경우 즉시 토글)
        if (mirrorXBinding.wasPressed()) MirrorModeManager.toggleX();
        if (mirrorYBinding.wasPressed()) MirrorModeManager.toggleY();
        if (mirrorZBinding.wasPressed()) MirrorModeManager.toggleZ();

            // V = Sculpt 모드 토글 / Shift+V = 브러시 모드 순환
            if (sculptBinding.wasPressed()) {
                if (shift && SculptModeHandler.isActive()) {
                    SculptModeHandler.cycleBrushMode();
                } else {
                    SculptModeHandler.toggle();
                }
            }
        } else {
            builderContextWasDown = isBuilderContextKeyHeld(client.getWindow().getHandle());
            BuildPaliKeybindingManager.get().resetPressedStates();
        }
    }
}
