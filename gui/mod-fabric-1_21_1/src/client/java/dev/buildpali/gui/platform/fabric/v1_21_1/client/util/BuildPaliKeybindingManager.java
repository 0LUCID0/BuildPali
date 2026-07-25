package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ⌨️ BuildPali 실시간 전역 단축키 매니저 (Ctrl / Shift / Alt 조합키 지원)
 */
public final class BuildPaliKeybindingManager {

    private static final BuildPaliKeybindingManager INSTANCE = new BuildPaliKeybindingManager();

    public static BuildPaliKeybindingManager get() {
        return INSTANCE;
    }

    public static class KeyEntry {
        public final String id;
        public final String name;
        public boolean useCtrl;
        public boolean useShift;
        public boolean useAlt;
        public int keyCode;

        public KeyEntry(String id, String name, boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            this.id = id;
            this.name = name;
            this.useCtrl = useCtrl;
            this.useShift = useShift;
            this.useAlt = useAlt;
            this.keyCode = keyCode;
        }

        public String getKeyDisplay() {
            StringBuilder sb = new StringBuilder();
            if (useCtrl) sb.append("Ctrl + ");
            if (useAlt) sb.append("Alt + ");
            if (useShift) sb.append("Shift + ");

            if (keyCode == GLFW.GLFW_KEY_UNKNOWN) {
                sb.append("NONE");
            } else {
                String keyName = InputUtil.fromKeyCode(keyCode, 0).getLocalizedText().getString();
                sb.append(keyName.toUpperCase());
            }
            return sb.toString();
        }
    }

    private final Map<String, KeyEntry> keybindings = new LinkedHashMap<>();

    private BuildPaliKeybindingManager() {
        // Ctrl, Shift, Alt 조합 단축키 등록
        register("command_palette", "VS Code 명령어 통합 검색", true, false, false, GLFW.GLFW_KEY_P); // Ctrl + P
        register("undo", "실행 취소 (Undo)", true, false, false, GLFW.GLFW_KEY_Z);                    // Ctrl + Z
        register("redo", "다시 실행 (Redo)", true, false, false, GLFW.GLFW_KEY_Y);                    // Ctrl + Y
        register("redo_alt", "다시 실행 보조 (Redo Alt)", true, true, false, GLFW.GLFW_KEY_Z);       // Ctrl + Shift + Z
        register("toggle_gui", "에디터 메인 GUI 토글", false, false, false, GLFW.GLFW_KEY_B);          // B
        register("rotate", "3D 구조물 90도 회전", false, false, false, GLFW.GLFW_KEY_R);               // R
        register("rotate_rev", "3D 구조물 역회전", false, true, false, GLFW.GLFW_KEY_R);              // Shift + R
        register("flip", "3D 구조물 좌우 대칭", false, false, false, GLFW.GLFW_KEY_F);                // F
        register("pivot_focus", "선택 영역 피봇 이동", false, false, false, GLFW.GLFW_KEY_G);           // G
        register("deselect", "선택 영역 해제", true, false, false, GLFW.GLFW_KEY_D);                   // Ctrl + D
        register("noclip", "Noclip 자유 비행 토글", false, false, false, GLFW.GLFW_KEY_N);           // N
    }

    private void register(String id, String name, boolean ctrl, boolean shift, boolean alt, int keyCode) {
        keybindings.put(id, new KeyEntry(id, name, ctrl, shift, alt, keyCode));
    }

    public Map<String, KeyEntry> getKeybindings() {
        return keybindings;
    }

    public KeyEntry getEntry(String id) {
        return keybindings.get(id);
    }

    public void rebind(String id, boolean ctrl, boolean shift, boolean alt, int newKeyCode) {
        KeyEntry entry = keybindings.get(id);
        if (entry != null) {
            entry.useCtrl = ctrl;
            entry.useShift = shift;
            entry.useAlt = alt;
            entry.keyCode = newKeyCode;
        }
    }

    public void resetAllDefaults() {
        KeymapPresetManager.applyPreset(KeymapPresetManager.Preset.BUILDPALI);
    }
}
