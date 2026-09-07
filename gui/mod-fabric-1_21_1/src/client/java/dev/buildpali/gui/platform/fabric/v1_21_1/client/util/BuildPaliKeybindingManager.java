package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BuildPali 실시간 전역 단축키 매니저 (Ctrl / Shift / Alt 조합키 지원).
 * 각 키는 스코프(전역 / 특정 창)를 가지며, 충돌 감지는 같은 스코프 안에서만 이뤄진다.
 */
public final class BuildPaliKeybindingManager {

    private static final BuildPaliKeybindingManager INSTANCE = new BuildPaliKeybindingManager();

    public static BuildPaliKeybindingManager get() {
        return INSTANCE;
    }

    /** 키 스코프: 전역키와 특정 창키를 명확히 분리한다(서로 다른 스코프끼리는 충돌하지 않음). */
    public enum KeyScope {
        GLOBAL("전역 (Global)"),
        EDITOR("에디터 창 (Editor)");

        public final String display;
        KeyScope(String display) { this.display = display; }
    }

    public static class KeyEntry {
        public final String id;
        public final String name;
        public final KeyScope scope;
        public boolean useCtrl;
        public boolean useShift;
        public boolean useAlt;
        public int keyCode;

        public KeyEntry(String id, String name, KeyScope scope, boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            this.id = id;
            this.name = name;
            this.scope = scope;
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

        /** 조합(수정자 + 키)이 동일한지. */
        public boolean sameCombo(KeyEntry other) {
            return this.useCtrl == other.useCtrl
                    && this.useShift == other.useShift
                    && this.useAlt == other.useAlt
                    && this.keyCode == other.keyCode;
        }
    }

    private final Map<String, KeyEntry> keybindings = new LinkedHashMap<>();

    private BuildPaliKeybindingManager() {
        // 전역(Global): 창과 무관하게 동작하는 키
        register("toggle_gui", "에디터 메인 GUI 토글", KeyScope.GLOBAL, false, false, false, GLFW.GLFW_KEY_B); // B
        register("command_palette", "VS Code 명령어 통합 검색", KeyScope.GLOBAL, true, false, false, GLFW.GLFW_KEY_P); // Ctrl + P

        // 에디터 창(Editor): 에디터 창 안에서만 동작하는 키
        register("undo", "실행 취소 (Undo)", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_Z);                    // Ctrl + Z
        register("redo", "다시 실행 (Redo)", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_Y);                    // Ctrl + Y
        register("redo_alt", "다시 실행 보조 (Redo Alt)", KeyScope.EDITOR, true, true, false, GLFW.GLFW_KEY_Z);       // Ctrl + Shift + Z
        register("rotate", "3D 구조물 90도 회전", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_R);               // R
        register("rotate_rev", "3D 구조물 역회전", KeyScope.EDITOR, false, true, false, GLFW.GLFW_KEY_R);              // Shift + R
        register("flip", "3D 구조물 좌우 대칭", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_F);                // F
        register("pivot_focus", "선택 영역 피봇 이동", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_G);           // G
        register("deselect", "선택 영역 해제", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_D);                   // Ctrl + D
        register("noclip", "Noclip 자유 비행 토글", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_N);           // N
    }

    private void register(String id, String name, KeyScope scope, boolean ctrl, boolean shift, boolean alt, int keyCode) {
        keybindings.put(id, new KeyEntry(id, name, scope, ctrl, shift, alt, keyCode));
    }

    public Map<String, KeyEntry> getKeybindings() {
        return keybindings;
    }

    /** 지정한 스코프에 속한 키 목록을 등록 순서대로 반환한다. */
    public List<KeyEntry> getEntriesByScope(KeyScope scope) {
        List<KeyEntry> list = new ArrayList<>();
        for (KeyEntry e : keybindings.values()) {
            if (e.scope == scope) list.add(e);
        }
        return list;
    }

    public KeyEntry getEntry(String id) {
        return keybindings.get(id);
    }

    /**
     * 같은 스코프 안에서 동일한 조합을 쓰는 다른 키가 있으면 true(충돌).
     * 서로 다른 스코프(전역 vs 특정 창)끼리는 충돌로 보지 않는다. NONE(미지정) 키는 충돌 대상이 아니다.
     */
    public boolean hasConflict(KeyEntry entry) {
        if (entry == null || entry.keyCode == GLFW.GLFW_KEY_UNKNOWN) return false;
        for (KeyEntry other : keybindings.values()) {
            if (other == entry) continue;
            if (other.scope == entry.scope && other.sameCombo(entry)) return true;
        }
        return false;
    }

    public static class KeySnapshot {
        public final boolean useCtrl;
        public final boolean useShift;
        public final boolean useAlt;
        public final int keyCode;

        public KeySnapshot(boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            this.useCtrl = useCtrl;
            this.useShift = useShift;
            this.useAlt = useAlt;
            this.keyCode = keyCode;
        }

        public boolean matches(KeyEntry entry) {
            if (entry == null) return false;
            return this.useCtrl == entry.useCtrl
                    && this.useShift == entry.useShift
                    && this.useAlt == entry.useAlt
                    && this.keyCode == entry.keyCode;
        }
    }

    public Map<String, KeySnapshot> takeSnapshot() {
        Map<String, KeySnapshot> map = new LinkedHashMap<>();
        for (Map.Entry<String, KeyEntry> e : keybindings.entrySet()) {
            KeyEntry k = e.getValue();
            map.put(e.getKey(), new KeySnapshot(k.useCtrl, k.useShift, k.useAlt, k.keyCode));
        }
        return map;
    }

    public void restoreSnapshot(Map<String, KeySnapshot> snapshot) {
        if (snapshot == null) return;
        for (Map.Entry<String, KeySnapshot> e : snapshot.entrySet()) {
            KeyEntry entry = keybindings.get(e.getKey());
            if (entry != null) {
                KeySnapshot s = e.getValue();
                entry.useCtrl = s.useCtrl;
                entry.useShift = s.useShift;
                entry.useAlt = s.useAlt;
                entry.keyCode = s.keyCode;
            }
        }
    }

    public boolean isDirty(Map<String, KeySnapshot> snapshot) {
        if (snapshot == null) return false;
        if (snapshot.size() != keybindings.size()) return true;
        for (Map.Entry<String, KeySnapshot> e : snapshot.entrySet()) {
            KeyEntry entry = keybindings.get(e.getKey());
            if (entry == null || !e.getValue().matches(entry)) return true;
        }
        return false;
    }

    public boolean hasAnyConflict() {
        for (KeyEntry entry : keybindings.values()) {
            if (hasConflict(entry)) return true;
        }
        return false;
    }

    public List<String> getConflictDescriptions() {
        List<String> list = new ArrayList<>();
        List<KeyEntry> entries = new ArrayList<>(keybindings.values());
        for (int i = 0; i < entries.size(); i++) {
            KeyEntry a = entries.get(i);
            if (a.keyCode == GLFW.GLFW_KEY_UNKNOWN) continue;
            for (int j = i + 1; j < entries.size(); j++) {
                KeyEntry b = entries.get(j);
                if (a.scope == b.scope && a.sameCombo(b)) {
                    list.add(a.name + " ↔ " + b.name + " (" + a.getKeyDisplay() + ")");
                }
            }
        }
        return list;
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
