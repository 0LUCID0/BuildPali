package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.text.Text;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    /** 키 스코프: 전역키와 특정 창키를 명확히 분리한다(서로 다른 스코프끼리는 충돌하지 않음). */
    public enum KeyScope {
        GLOBAL("gui.key.scope.global"),
        EDITOR("gui.key.scope.editor");

        public final String translationKey;
        KeyScope(String translationKey) { this.translationKey = translationKey; }
        public String getDisplay() { return Text.translatable(translationKey).getString(); }
        public Text getDisplayText() { return Text.translatable(translationKey); }
    }

    public static class KeyEntry {
        public final String id;
        public final String translationKey;
        public final KeyScope scope;
        public boolean useCtrl;
        public boolean useShift;
        public boolean useAlt;
        public int keyCode;

        public KeyEntry(String id, String translationKey, KeyScope scope, boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            this.id = id;
            this.translationKey = translationKey;
            this.scope = scope;
            this.useCtrl = useCtrl;
            this.useShift = useShift;
            this.useAlt = useAlt;
            this.keyCode = keyCode;
        }

        public String getName() {
            return Text.translatable(translationKey).getString();
        }

        public Text getNameText() {
            return Text.translatable(translationKey);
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

        /** HUD/헤더 등 좁은 영역용 공백 없는 단축키 표기 (예: Ctrl+P, 미할당 시 "-"). */
        public String getCompactDisplay() {
            if (keyCode == GLFW.GLFW_KEY_UNKNOWN) return "-";
            StringBuilder sb = new StringBuilder();
            if (useCtrl) sb.append("Ctrl+");
            if (useAlt) sb.append("Alt+");
            if (useShift) sb.append("Shift+");
            String keyName = InputUtil.fromKeyCode(keyCode, 0).getLocalizedText().getString();
            sb.append(keyName.toUpperCase());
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
    private final Set<String> pressedKeys = new HashSet<>();

    private BuildPaliKeybindingManager() {
        // Global (In-game & Main Screen):
        register("command_palette", "gui.key.command_palette", KeyScope.GLOBAL, true, false, false, GLFW.GLFW_KEY_P);
        register("add_selection", "gui.key.add_selection", KeyScope.GLOBAL, true, false, false, GLFW.GLFW_KEY_A);
        register("tool_preset_1", "gui.key.tool_preset_1", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_1);
        register("tool_preset_2", "gui.key.tool_preset_2", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_2);
        register("tool_preset_3", "gui.key.tool_preset_3", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_3);
        register("tool_preset_4", "gui.key.tool_preset_4", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_4);
        register("tool_preset_5", "gui.key.tool_preset_5", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_5);
        register("camera_teleport", "gui.key.camera_teleport", KeyScope.GLOBAL, false, true, false, GLFW.GLFW_KEY_T);
        register("camera_return", "gui.key.camera_return", KeyScope.GLOBAL, false, false, false, GLFW.GLFW_KEY_BACKSPACE);
        register("cheat_sheet", "gui.key.cheat_sheet", KeyScope.GLOBAL, false, false, false, GLFW.GLFW_KEY_F1);

        // Editor (Main Screen):
        register("undo", "gui.key.undo", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_Z);
        register("redo", "gui.key.redo", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_Y);
        register("redo_alt", "gui.key.redo_alt", KeyScope.EDITOR, true, true, false, GLFW.GLFW_KEY_Z);
        register("rotate", "gui.key.rotate", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_R);
        register("rotate_rev", "gui.key.rotate_rev", KeyScope.EDITOR, false, true, false, GLFW.GLFW_KEY_R);
        register("flip", "gui.key.flip", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_F);
        register("pivot_focus", "gui.key.pivot_focus", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_PERIOD);
        register("deselect", "gui.key.deselect", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_D);
        register("copy", "gui.key.copy", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_C);
        register("cut", "gui.key.cut", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_X);
        register("paste", "gui.key.paste", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_V);
        register("precision_zoom", "gui.key.precision_zoom", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_C);
        register("gizmo_grab", "gui.key.gizmo_grab", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_G);
        register("gizmo_extrude", "gui.key.gizmo_extrude", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_E);
        register("gizmo_axis_x", "gui.key.gizmo_axis_x", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_X);
        register("gizmo_axis_y", "gui.key.gizmo_axis_y", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_Y);
        register("gizmo_axis_z", "gui.key.gizmo_axis_z", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_Z);
        register("grid_snap", "gui.key.grid_snap", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_G);
        register("focus_next_zone", "gui.key.focus_next_zone", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_F6);
        register("focus_prev_zone", "gui.key.focus_prev_zone", KeyScope.EDITOR, false, true, false, GLFW.GLFW_KEY_F6);
        register("focus_zone_0", "gui.key.focus_zone_0", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_0);
        register("focus_zone_1", "gui.key.focus_zone_1", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_1);
        register("focus_zone_2", "gui.key.focus_zone_2", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_2);
        register("focus_zone_3", "gui.key.focus_zone_3", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_3);
    }

    private void register(String id, String translationKey, KeyScope scope, boolean ctrl, boolean shift, boolean alt, int keyCode) {
        keybindings.put(id, new KeyEntry(id, translationKey, scope, ctrl, shift, alt, keyCode));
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

    /** 지정한 ID의 현재 바인딩 표기 (예: "Ctrl + Z", 미할당 시 "-"). */
    public String getDisplay(String id) {
        KeyEntry entry = keybindings.get(id);
        if (entry == null || entry.keyCode == GLFW.GLFW_KEY_UNKNOWN) return "-";
        return entry.getKeyDisplay();
    }

    /** 지정한 ID의 공백 없는 현재 바인딩 표기 (예: "Ctrl+Z", 미할당 시 "-"). */
    public String getCompactDisplay(String id) {
        KeyEntry entry = keybindings.get(id);
        return entry != null ? entry.getCompactDisplay() : "-";
    }

    /**
     * 연속 프리셋 범위 표기 (예: tool_preset_1..5 가 Alt+1..Alt+5 이면 "Alt+1~5",
     * 사용자가 개별 변경했으면 "첫키~끝키").
     */
    public String getPresetRangeDisplay(String firstId, String lastId) {
        KeyEntry first = keybindings.get(firstId);
        KeyEntry last = keybindings.get(lastId);
        if (first == null || last == null) return "-";
        if (first.keyCode == GLFW.GLFW_KEY_UNKNOWN && last.keyCode == GLFW.GLFW_KEY_UNKNOWN) return "-";
        boolean sameMods = first.useCtrl == last.useCtrl
                && first.useShift == last.useShift
                && first.useAlt == last.useAlt;
        if (sameMods && first.keyCode != GLFW.GLFW_KEY_UNKNOWN && last.keyCode != GLFW.GLFW_KEY_UNKNOWN) {
            String lastKey = InputUtil.fromKeyCode(last.keyCode, 0).getLocalizedText().getString().toUpperCase();
            return first.getCompactDisplay() + "~" + lastKey;
        }
        return first.getCompactDisplay() + "~" + last.getCompactDisplay();
    }

    public boolean matches(String id, int keyCode, int modifiers) {
        KeyEntry entry = keybindings.get(id);
        if (entry == null || entry.keyCode == GLFW.GLFW_KEY_UNKNOWN) return false;
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        return entry.keyCode == keyCode
                && entry.useCtrl == ctrl
                && entry.useShift == shift
                && entry.useAlt == alt;
    }

    public boolean isDown(String id, long windowHandle) {
        KeyEntry entry = keybindings.get(id);
        if (entry == null || entry.keyCode == GLFW.GLFW_KEY_UNKNOWN) return false;
        boolean ctrl = InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_RIGHT_CONTROL);
        boolean shift = InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_RIGHT_SHIFT);
        boolean alt = InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_LEFT_ALT)
                || InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_RIGHT_ALT);
        return InputUtil.isKeyPressed(windowHandle, entry.keyCode)
                && entry.useCtrl == ctrl
                && entry.useShift == shift
                && entry.useAlt == alt;
    }

    public boolean wasPressed(String id, long windowHandle) {
        boolean down = isDown(id, windowHandle);
        if (down) {
            return pressedKeys.add(id);
        }
        pressedKeys.remove(id);
        return false;
    }

    public void resetPressedStates() {
        pressedKeys.clear();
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
                    list.add(a.getName() + " ↔ " + b.getName() + " (" + a.getKeyDisplay() + ")");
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
