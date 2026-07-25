package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ⌨️ BuildPali 실시간 전역 단축키 바인딩 및 커스텀 리바인딩 매니저
 */
public final class BuildPaliKeybindingManager {

    private static final BuildPaliKeybindingManager INSTANCE = new BuildPaliKeybindingManager();

    public static BuildPaliKeybindingManager get() {
        return INSTANCE;
    }

    public static class KeyEntry {
        public final String id;
        public final String name;
        public int keyCode;
        public final String defaultName;

        public KeyEntry(String id, String name, int keyCode, String defaultName) {
            this.id = id;
            this.name = name;
            this.keyCode = keyCode;
            this.defaultName = defaultName;
        }

        public String getKeyDisplay() {
            if (keyCode == GLFW.GLFW_KEY_UNKNOWN) return "NONE";
            String keyName = InputUtil.fromKeyCode(keyCode, 0).getLocalizedText().getString();
            return keyName.toUpperCase();
        }
    }

    private final Map<String, KeyEntry> keybindings = new LinkedHashMap<>();

    private BuildPaliKeybindingManager() {
        // 기본 마인크래프트 3D 에디터 전역 단축키 등록
        register("toggle_gui", "에디터 메인 GUI 토글", GLFW.GLFW_KEY_B, "B");
        register("command_palette", "VS Code 명령어 통합 검색", GLFW.GLFW_KEY_P, "P");
        register("undo", "실행 취소 (Undo)", GLFW.GLFW_KEY_Z, "Z");
        register("redo", "다시 실행 (Redo)", GLFW.GLFW_KEY_Y, "Y");
        register("rotate", "3D 구조물 90도 회전", GLFW.GLFW_KEY_R, "R");
        register("flip", "3D 구조물 좌우 대칭/반전", GLFW.GLFW_KEY_F, "F");
        register("pivot_focus", "선택 영역 정중앙 피봇 이동", GLFW.GLFW_KEY_G, "G");
        register("deselect", "선택 영역 지정 해제", GLFW.GLFW_KEY_D, "D");
        register("noclip", "Noclip 벽통과 자유 비행 토글", GLFW.GLFW_KEY_N, "N");
    }

    private void register(String id, String name, int defaultKey, String display) {
        keybindings.put(id, new KeyEntry(id, name, defaultKey, display));
    }

    public Map<String, KeyEntry> getKeybindings() {
        return keybindings;
    }

    public KeyEntry getEntry(String id) {
        return keybindings.get(id);
    }

    public void rebind(String id, int newKeyCode) {
        KeyEntry entry = keybindings.get(id);
        if (entry != null) {
            entry.keyCode = newKeyCode;
        }
    }

    public void resetAllDefaults() {
        keybindings.get("toggle_gui").keyCode = GLFW.GLFW_KEY_B;
        keybindings.get("command_palette").keyCode = GLFW.GLFW_KEY_P;
        keybindings.get("undo").keyCode = GLFW.GLFW_KEY_Z;
        keybindings.get("redo").keyCode = GLFW.GLFW_KEY_Y;
        keybindings.get("rotate").keyCode = GLFW.GLFW_KEY_R;
        keybindings.get("flip").keyCode = GLFW.GLFW_KEY_F;
        keybindings.get("pivot_focus").keyCode = GLFW.GLFW_KEY_G;
        keybindings.get("deselect").keyCode = GLFW.GLFW_KEY_D;
        keybindings.get("noclip").keyCode = GLFW.GLFW_KEY_N;
    }
}
