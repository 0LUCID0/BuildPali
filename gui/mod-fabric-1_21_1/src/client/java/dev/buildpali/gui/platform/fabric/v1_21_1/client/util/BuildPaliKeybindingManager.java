package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Editor shortcuts, each with a primary and a secondary key (Ctrl/Shift/Alt chords) and a scope that limits conflict
 * checks.
 * <p>Each key has a scope (global or one window); conflicts are only detected inside the same scope.
 * <p>Parts: KeyChord and the default specs · lookup, display text and press state · conflict and modified checks ·
 * rebinding, unbinding, presets and snapshots
 */
public final class BuildPaliKeybindingManager {

    private static final BuildPaliKeybindingManager INSTANCE = new BuildPaliKeybindingManager();

    public static BuildPaliKeybindingManager get() {
        return INSTANCE;
    }

    /** Immutable modifier + GLFW key chord representing one binding slot. */
    public record KeyChord(boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {

        public boolean isBound() {
            return keyCode != GLFW.GLFW_KEY_UNKNOWN;
        }

        public boolean matches(boolean ctrl, boolean shift, boolean alt, int code) {
            return isBound() && keyCode == code && useCtrl == ctrl && useShift == shift && useAlt == alt;
        }

        public boolean sameCombo(KeyChord other) {
            return other != null && isBound() && other.isBound()
                    && useCtrl == other.useCtrl
                    && useShift == other.useShift
                    && useAlt == other.useAlt
                    && keyCode == other.keyCode;
        }

        public String getDisplay() {
            StringBuilder sb = new StringBuilder();
            if (useCtrl) sb.append("Ctrl + ");
            if (useAlt) sb.append("Alt + ");
            if (useShift) sb.append("Shift + ");
            if (!isBound()) {
                sb.append("NONE");
            } else {
                sb.append(InputUtil.fromKeyCode(keyCode, 0).getLocalizedText().getString().toUpperCase());
            }
            return sb.toString();
        }

        public String getCompactDisplay() {
            if (!isBound()) return "-";
            StringBuilder sb = new StringBuilder();
            if (useCtrl) sb.append("Ctrl+");
            if (useAlt) sb.append("Alt+");
            if (useShift) sb.append("Shift+");
            sb.append(InputUtil.fromKeyCode(keyCode, 0).getLocalizedText().getString().toUpperCase());
            return sb.toString();
        }

        public static KeyChord normalize(KeyChord chord) {
            return chord != null && chord.isBound() ? chord : null;
        }

        public static String formatPairDisplay(KeyChord primary, KeyChord secondary) {
            KeyChord p = normalize(primary);
            KeyChord s = normalize(secondary);
            if (p != null && s != null) return p.getDisplay() + " / " + s.getDisplay();
            if (p != null) return p.getDisplay();
            if (s != null) return s.getDisplay();
            return "NONE";
        }
    }

    /** Single source of truth for each built-in keybinding registration and default slots. */
    private record DefaultSpec(String id, String translationKey, KeyScope scope, KeySnapshot defaults) {
        private static DefaultSpec of(String id, String translationKey, KeyScope scope, boolean ctrl, boolean shift, boolean alt, int keyCode) {
            return new DefaultSpec(id, translationKey, scope, new KeySnapshot(ctrl, shift, alt, keyCode));
        }

        private static DefaultSpec of(String id, String translationKey, KeyScope scope, boolean ctrl, boolean shift, boolean alt, int keyCode, KeyChord secondary) {
            return new DefaultSpec(id, translationKey, scope, new KeySnapshot(ctrl, shift, alt, keyCode, secondary));
        }
    }

    /** Returns the canonical built-in definitions used for both initial registration and default lookup. */
    private static List<DefaultSpec> buildDefaultSpecs() {
        return List.of(
            // Global (In-game & Main Screen)
            DefaultSpec.of("command_palette", "gui.key.command_palette", KeyScope.GLOBAL, true, false, false, GLFW.GLFW_KEY_P,
                    new KeyChord(true, true, false, GLFW.GLFW_KEY_P)),
            // Alt+S: Ctrl/Shift are flying keys (boost, down) held with WASD, so no shortcut pairs them with W/A/S/D
            DefaultSpec.of("add_selection", "gui.key.add_selection", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_S),
            DefaultSpec.of("tool_preset_1", "gui.key.tool_preset_1", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_1),
            DefaultSpec.of("tool_preset_2", "gui.key.tool_preset_2", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_2),
            DefaultSpec.of("tool_preset_3", "gui.key.tool_preset_3", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_3),
            DefaultSpec.of("tool_preset_4", "gui.key.tool_preset_4", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_4),
            DefaultSpec.of("tool_preset_5", "gui.key.tool_preset_5", KeyScope.GLOBAL, false, false, true, GLFW.GLFW_KEY_5),
            DefaultSpec.of("camera_teleport", "gui.key.camera_teleport", KeyScope.GLOBAL, false, true, false, GLFW.GLFW_KEY_T),
            DefaultSpec.of("camera_return", "gui.key.camera_return", KeyScope.GLOBAL, false, false, false, GLFW.GLFW_KEY_BACKSPACE),
            DefaultSpec.of("cheat_sheet", "gui.key.cheat_sheet", KeyScope.GLOBAL, false, false, false, GLFW.GLFW_KEY_F1),

            // Editor (Main Screen)
            DefaultSpec.of("undo", "gui.key.undo", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_Z),
            DefaultSpec.of("redo", "gui.key.redo", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_Y,
                    new KeyChord(true, true, false, GLFW.GLFW_KEY_Z)),
            DefaultSpec.of("rotate", "gui.key.rotate", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_R,
                    new KeyChord(false, false, false, GLFW.GLFW_KEY_R)),
            DefaultSpec.of("rotate_rev", "gui.key.rotate_rev", KeyScope.EDITOR, true, true, false, GLFW.GLFW_KEY_R,
                    new KeyChord(false, true, false, GLFW.GLFW_KEY_R)),
            // flip Ctrl+F (as Axiom); F frames the selection, as in most 3D editors, with . kept as its second key
            DefaultSpec.of("flip", "gui.key.flip", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_F),
            DefaultSpec.of("pivot_focus", "gui.key.pivot_focus", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_F,
                    new KeyChord(false, false, false, GLFW.GLFW_KEY_PERIOD)),
            // Alt+A (Blender's): Ctrl+D fired when boost (Ctrl) was held before strafing right (D)
            DefaultSpec.of("deselect", "gui.key.deselect", KeyScope.EDITOR, false, false, true, GLFW.GLFW_KEY_A),
            DefaultSpec.of("copy", "gui.key.copy", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_C),
            DefaultSpec.of("cut", "gui.key.cut", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_X),
            DefaultSpec.of("paste", "gui.key.paste", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_V),
            DefaultSpec.of("precision_zoom", "gui.key.precision_zoom", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_C),
            DefaultSpec.of("gizmo_grab", "gui.key.gizmo_grab", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_G),
            DefaultSpec.of("gizmo_extrude", "gui.key.gizmo_extrude", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_E),
            DefaultSpec.of("gizmo_axis_x", "gui.key.gizmo_axis_x", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_X),
            DefaultSpec.of("gizmo_axis_y", "gui.key.gizmo_axis_y", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_Y),
            DefaultSpec.of("gizmo_axis_z", "gui.key.gizmo_axis_z", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_Z),
            DefaultSpec.of("grid_snap", "gui.key.grid_snap", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_G),
            DefaultSpec.of("focus_next_zone", "gui.key.focus_next_zone", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_F6),
            DefaultSpec.of("focus_prev_zone", "gui.key.focus_prev_zone", KeyScope.EDITOR, false, true, false, GLFW.GLFW_KEY_F6),
            DefaultSpec.of("focus_zone_0", "gui.key.focus_zone_0", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_0),
            DefaultSpec.of("focus_zone_1", "gui.key.focus_zone_1", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_1),
            DefaultSpec.of("focus_zone_2", "gui.key.focus_zone_2", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_2),
            DefaultSpec.of("focus_zone_3", "gui.key.focus_zone_3", KeyScope.EDITOR, true, false, false, GLFW.GLFW_KEY_3),
            // Individual tool quick-switch slots (unbound by default; freely bindable to any Ctrl/Shift/Alt+key chord)
            DefaultSpec.of("tool_select_box", "gui.key.tool_select_box", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_select_magic", "gui.key.tool_select_magic", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_select_freehand", "gui.key.tool_select_freehand", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_select_lasso", "gui.key.tool_select_lasso", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_select_ruler", "gui.key.tool_select_ruler", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_shape", "gui.key.tool_shape", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_line", "gui.key.tool_line", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_brush_sculpt", "gui.key.tool_brush_sculpt", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_brush_terrain", "gui.key.tool_brush_terrain", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_brush_paint", "gui.key.tool_brush_paint", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_brush_scatter", "gui.key.tool_brush_scatter", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN),
            DefaultSpec.of("tool_biome", "gui.key.tool_biome", KeyScope.EDITOR, false, false, false, GLFW.GLFW_KEY_UNKNOWN)
        );
    }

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
        public KeyChord secondary;

        public KeyEntry(String id, String translationKey, KeyScope scope, boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            this(id, translationKey, scope, useCtrl, useShift, useAlt, keyCode, null);
        }

        public KeyEntry(String id, String translationKey, KeyScope scope, boolean useCtrl, boolean useShift, boolean useAlt, int keyCode, KeyChord secondary) {
            this.id = id;
            this.translationKey = translationKey;
            this.scope = scope;
            this.useCtrl = useCtrl;
            this.useShift = useShift;
            this.useAlt = useAlt;
            this.keyCode = keyCode;
            this.secondary = KeyChord.normalize(secondary);
        }

        public String getName() {
            return Text.translatable(translationKey).getString();
        }

        public Text getNameText() {
            return Text.translatable(translationKey);
        }

        public KeyChord primaryChord() {
            return keyCode != GLFW.GLFW_KEY_UNKNOWN ? new KeyChord(useCtrl, useShift, useAlt, keyCode) : null;
        }

        public KeyChord secondaryChord() {
            return KeyChord.normalize(secondary);
        }

        public KeyChord chordForSlot(int slot) {
            return slot == 1 ? secondaryChord() : primaryChord();
        }

        public boolean hasPrimary() {
            return keyCode != GLFW.GLFW_KEY_UNKNOWN;
        }

        public boolean hasSecondary() {
            return secondary != null && secondary.isBound();
        }

        public boolean matchesCombo(boolean ctrl, boolean shift, boolean alt, int code) {
            KeyChord p = primaryChord();
            KeyChord s = secondaryChord();
            return (p != null && p.matches(ctrl, shift, alt, code))
                    || (s != null && s.matches(ctrl, shift, alt, code));
        }

        public String getPrimaryDisplay() {
            KeyChord p = primaryChord();
            return p != null ? p.getDisplay() : "NONE";
        }

        public String getSecondaryDisplay() {
            KeyChord s = secondaryChord();
            return s != null ? s.getDisplay() : "NONE";
        }

        public String getKeyDisplay() {
            return KeyChord.formatPairDisplay(primaryChord(), secondaryChord());
        }

        /** HUD/헤더 등 좁은 영역용 공백 없는 단축키 표기 (주 키 우선, 미할당 시 보조 키 또는 "-"). */
        public String getCompactDisplay() {
            KeyChord p = primaryChord();
            if (p != null) return p.getCompactDisplay();
            KeyChord s = secondaryChord();
            return s != null ? s.getCompactDisplay() : "-";
        }

        /** 어느 한 슬롯이라도 동일한 조합이면 true. */
        public boolean sameCombo(KeyEntry other) {
            return matchingChord(other) != null;
        }

        /** Returns the first overlapping bound chord between {@code this} and {@code other}, or null. */
        public KeyChord matchingChord(KeyEntry other) {
            if (other == null) return null;
            KeyChord p1 = primaryChord(), s1 = secondaryChord();
            KeyChord p2 = other.primaryChord(), s2 = other.secondaryChord();
            if (p1 != null && (p1.sameCombo(p2) || p1.sameCombo(s2))) return p1;
            if (s1 != null && (s1.sameCombo(p2) || s1.sameCombo(s2))) return s1;
            return null;
        }
    }

    private final Map<String, KeyEntry> keybindings = new LinkedHashMap<>();
    private final Set<String> pressedKeys = new HashSet<>();

    private BuildPaliKeybindingManager() {
        for (DefaultSpec spec : buildDefaultSpecs()) {
            KeySnapshot d = spec.defaults();
            keybindings.put(spec.id(), new KeyEntry(
                    spec.id(), spec.translationKey(), spec.scope(),
                    d.useCtrl, d.useShift, d.useAlt, d.keyCode, d.secondary));
        }
    }

    private void migrateLegacyRedoAlt() {
        KeyEntry legacy = keybindings.remove("redo_alt");
        if (legacy == null) return;
        KeyEntry redo = keybindings.get("redo");
        if (redo != null && !redo.hasSecondary()) {
            KeyChord chord = legacy.primaryChord();
            if (chord != null && !chord.sameCombo(redo.primaryChord())) {
                redo.secondary = chord;
            }
        }
    }

    public Map<String, KeyEntry> getKeybindings() {
        migrateLegacyRedoAlt();
        return keybindings;
    }

    /** 지정한 스코프에 속한 키 목록을 등록 순서대로 반환한다. */
    public List<KeyEntry> getEntriesByScope(KeyScope scope) {
        migrateLegacyRedoAlt();
        List<KeyEntry> list = new ArrayList<>();
        for (KeyEntry e : keybindings.values()) {
            if (e.scope == scope) list.add(e);
        }
        return list;
    }

    /** Commands a shortcut runs, by the start of the command as the tooltips write it. */
    private static final Map<String, String> KEY_BY_COMMAND = Map.of(
        "/bp history undo", "undo",
        "/bp history redo", "redo",
        "/bp clipboard copy", "copy",
        "/bp clipboard cut", "cut",
        "/bp clipboard paste", "paste",
        "/bp clipboard rotate 90", "rotate",
        "/bp clipboard flip", "flip",
        "/bp selection clear", "deselect");

    /** The key of a binding for a tooltip, or "" when it has none. */
    public String hint(String id) {
        KeyEntry binding = id == null ? null : getEntry(id);
        if (binding == null) return "";
        if (binding.primaryChord() != null) return binding.getPrimaryDisplay();
        return binding.secondaryChord() != null ? binding.getSecondaryDisplay() : "";
    }

    /** The key that runs {@code command}, or "" when none does. */
    public String hintForCommand(String command) {
        if (command == null) return "";
        for (Map.Entry<String, String> e : KEY_BY_COMMAND.entrySet()) {
            if (command.equals(e.getKey()) || command.startsWith(e.getKey() + " ")) return hint(e.getValue());
        }
        return "";
    }

    public KeyEntry getEntry(String id) {
        migrateLegacyRedoAlt();
        return keybindings.get(id);
    }

    /** 지정한 ID의 현재 바인딩 표기 (예: "Ctrl + Y / Ctrl + Shift + Z", 미할당 시 "-"). */
    public String getDisplay(String id) {
        KeyEntry entry = getEntry(id);
        if (entry == null || (!entry.hasPrimary() && !entry.hasSecondary())) return "-";
        return entry.getKeyDisplay();
    }

    /** 지정한 ID의 공백 없는 현재 바인딩 표기 (예: "Ctrl+Z", 미할당 시 "-"). */
    public String getCompactDisplay(String id) {
        KeyEntry entry = getEntry(id);
        return entry != null ? entry.getCompactDisplay() : "-";
    }

    /**
     * 연속 프리셋 범위 표기 (예: tool_preset_1..5 가 Alt+1..Alt+5 이면 "Alt+1~5",
     * 사용자가 개별 변경했으면 "첫키~끝키").
     */
    public String getPresetRangeDisplay(String firstId, String lastId) {
        KeyEntry first = getEntry(firstId);
        KeyEntry last = getEntry(lastId);
        if (first == null || last == null) return "-";
        if (!first.hasPrimary() && !last.hasPrimary()) return "-";
        boolean sameMods = first.useCtrl == last.useCtrl
                && first.useShift == last.useShift
                && first.useAlt == last.useAlt;
        if (sameMods && first.hasPrimary() && last.hasPrimary()) {
            String lastKey = InputUtil.fromKeyCode(last.keyCode, 0).getLocalizedText().getString().toUpperCase();
            return first.getCompactDisplay() + "~" + lastKey;
        }
        return first.getCompactDisplay() + "~" + last.getCompactDisplay();
    }

    public boolean matches(String id, int keyCode, int modifiers) {
        KeyEntry entry = getEntry(id);
        if (entry == null) return false;
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        return entry.matchesCombo(ctrl, shift, alt, keyCode);
    }

    public boolean isDown(String id, long windowHandle) {
        KeyEntry entry = getEntry(id);
        if (entry == null) return false;
        boolean ctrl = InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_RIGHT_CONTROL);
        boolean shift = InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_RIGHT_SHIFT);
        boolean alt = InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_LEFT_ALT)
                || InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_RIGHT_ALT);
        return isChordDown(entry.primaryChord(), windowHandle, ctrl, shift, alt)
                || isChordDown(entry.secondaryChord(), windowHandle, ctrl, shift, alt);
    }

    private static boolean isChordDown(KeyChord chord, long windowHandle, boolean ctrl, boolean shift, boolean alt) {
        return chord != null && chord.isBound()
                && chord.useCtrl == ctrl && chord.useShift == shift && chord.useAlt == alt
                && InputUtil.isKeyPressed(windowHandle, chord.keyCode);
    }

    public boolean wasPressed(String id, long windowHandle) {
        boolean down = isDown(id, windowHandle);
        if (down) return pressedKeys.add(id);
        pressedKeys.remove(id);
        return false;
    }

    public void resetPressedStates() {
        pressedKeys.clear();
    }

    /** 같은 스코프 안에서 지정한 슬롯(0=주 키, 1=보조 키)이 다른 키와 충돌하는지. */
    public boolean hasConflictForSlot(KeyEntry entry, int slot) {
        return !getConflictingEntriesForSlot(entry, slot).isEmpty();
    }

    /** 같은 스코프 안에서 지정한 슬롯(0=주 키, 1=보조 키)과 겹치는 다른 키 목록. */
    public List<KeyEntry> getConflictingEntriesForSlot(KeyEntry entry, int slot) {
        migrateLegacyRedoAlt();
        if (entry == null) return List.of();
        KeyChord chord = entry.chordForSlot(slot);
        if (chord == null || !chord.isBound()) return List.of();
        List<KeyEntry> conflicts = new ArrayList<>();
        for (KeyEntry other : keybindings.values()) {
            if (other == entry || other.scope != entry.scope) continue;
            if (chord.sameCombo(other.primaryChord()) || chord.sameCombo(other.secondaryChord())) {
                conflicts.add(other);
            }
        }
        return conflicts;
    }

    /** 같은 스코프 안에서 어느 슬롯이라도 동일한 조합을 쓰는 다른 키가 있으면 true(충돌). */
    public boolean hasConflict(KeyEntry entry) {
        return hasConflictForSlot(entry, 0) || hasConflictForSlot(entry, 1);
    }

    /** Returns same-scope entries sharing any bound chord with {@code entry}. */
    public List<KeyEntry> getConflictingEntries(KeyEntry entry) {
        if (entry == null) return List.of();
        Set<KeyEntry> merged = new LinkedHashSet<>(getConflictingEntriesForSlot(entry, 0));
        merged.addAll(getConflictingEntriesForSlot(entry, 1));
        return List.copyOf(merged);
    }

    /** Returns the built-in default key combo (both slots) for {@code id}, or null if unknown. */
    public static KeySnapshot getDefaultBinding(String id) {
        if (id == null) return null;
        for (DefaultSpec spec : buildDefaultSpecs()) {
            if (spec.id().equals(id)) {
                return spec.defaults();
            }
        }
        return null;
    }

    /** Returns true if {@code entry} differs from its built-in default (primary or secondary). */
    public boolean isModified(KeyEntry entry) {
        if (entry == null) return false;
        KeySnapshot def = getDefaultBinding(entry.id);
        return def != null && !def.matches(entry);
    }

    /** Counts how many keybindings currently differ from their built-in defaults. */
    public long countModified() {
        migrateLegacyRedoAlt();
        long count = 0;
        for (KeyEntry entry : keybindings.values()) {
            if (isModified(entry)) count++;
        }
        return count;
    }

    /** Restores a single entry (both primary and secondary) to its built-in default if modified. */
    public boolean resetEntry(String id) {
        migrateLegacyRedoAlt();
        KeyEntry entry = keybindings.get(id);
        KeySnapshot def = getDefaultBinding(id);
        if (entry == null || def == null || def.matches(entry)) return false;
        entry.useCtrl = def.useCtrl;
        entry.useShift = def.useShift;
        entry.useAlt = def.useAlt;
        entry.keyCode = def.keyCode;
        entry.secondary = def.secondary;
        return true;
    }

    /** Clears one slot (0=primary, 1=secondary) without changing the other slot. */
    public void unbindSlot(String id, int slot) {
        rebindSlot(id, slot, false, false, false, GLFW.GLFW_KEY_UNKNOWN);
    }

    /** Clears both primary and secondary assignments for {@code id}. */
    public void unbind(String id) {
        rebindBoth(id, false, false, false, GLFW.GLFW_KEY_UNKNOWN, null);
    }

    public static class KeySnapshot {
        public final boolean useCtrl;
        public final boolean useShift;
        public final boolean useAlt;
        public final int keyCode;
        public final KeyChord secondary;

        public KeySnapshot(boolean useCtrl, boolean useShift, boolean useAlt, int keyCode) {
            this(useCtrl, useShift, useAlt, keyCode, null);
        }

        public KeySnapshot(boolean useCtrl, boolean useShift, boolean useAlt, int keyCode, KeyChord secondary) {
            this.useCtrl = useCtrl;
            this.useShift = useShift;
            this.useAlt = useAlt;
            this.keyCode = keyCode;
            this.secondary = KeyChord.normalize(secondary);
        }

        public KeyChord primaryChord() {
            return keyCode != GLFW.GLFW_KEY_UNKNOWN ? new KeyChord(useCtrl, useShift, useAlt, keyCode) : null;
        }

        public boolean hasAnyBinding() {
            return keyCode != GLFW.GLFW_KEY_UNKNOWN || (secondary != null && secondary.isBound());
        }

        public String getDisplay() {
            return KeyChord.formatPairDisplay(primaryChord(), secondary);
        }

        public boolean matches(KeyEntry entry) {
            if (entry == null) return false;
            return this.useCtrl == entry.useCtrl
                    && this.useShift == entry.useShift
                    && this.useAlt == entry.useAlt
                    && this.keyCode == entry.keyCode
                    && Objects.equals(this.secondary, entry.secondaryChord());
        }
    }

    public Map<String, KeySnapshot> takeSnapshot() {
        migrateLegacyRedoAlt();
        Map<String, KeySnapshot> map = new LinkedHashMap<>();
        for (Map.Entry<String, KeyEntry> e : keybindings.entrySet()) {
            KeyEntry k = e.getValue();
            map.put(e.getKey(), new KeySnapshot(k.useCtrl, k.useShift, k.useAlt, k.keyCode, k.secondaryChord()));
        }
        return map;
    }

    public void restoreSnapshot(Map<String, KeySnapshot> snapshot) {
        migrateLegacyRedoAlt();
        if (snapshot == null) return;
        for (Map.Entry<String, KeySnapshot> e : snapshot.entrySet()) {
            KeyEntry entry = keybindings.get(e.getKey());
            if (entry != null) {
                KeySnapshot s = e.getValue();
                entry.useCtrl = s.useCtrl;
                entry.useShift = s.useShift;
                entry.useAlt = s.useAlt;
                entry.keyCode = s.keyCode;
                entry.secondary = KeyChord.normalize(s.secondary);
            }
        }
    }

    public boolean isDirty(Map<String, KeySnapshot> snapshot) {
        migrateLegacyRedoAlt();
        if (snapshot == null) return false;
        if (snapshot.size() != keybindings.size()) return true;
        for (Map.Entry<String, KeySnapshot> e : snapshot.entrySet()) {
            KeyEntry entry = keybindings.get(e.getKey());
            if (entry == null || !e.getValue().matches(entry)) return true;
        }
        return false;
    }

    public boolean hasAnyConflict() {
        migrateLegacyRedoAlt();
        for (KeyEntry entry : keybindings.values()) {
            if (hasConflict(entry)) return true;
        }
        return false;
    }

    public List<String> getConflictDescriptions() {
        migrateLegacyRedoAlt();
        List<String> list = new ArrayList<>();
        List<KeyEntry> entries = new ArrayList<>(keybindings.values());
        for (int i = 0; i < entries.size(); i++) {
            KeyEntry a = entries.get(i);
            for (int j = i + 1; j < entries.size(); j++) {
                KeyEntry b = entries.get(j);
                if (a.scope != b.scope) continue;
                KeyChord overlap = a.matchingChord(b);
                if (overlap != null) {
                    list.add(a.getName() + " ↔ " + b.getName() + " (" + overlap.getDisplay() + ")");
                }
            }
        }
        return list;
    }

    /** Rebinds slot 0 (primary) or slot 1 (secondary), avoiding duplicate binding on the same entry. */
    public void rebindSlot(String id, int slot, boolean ctrl, boolean shift, boolean alt, int newKeyCode) {
        migrateLegacyRedoAlt();
        KeyEntry entry = keybindings.get(id);
        if (entry == null) return;
        if (slot == 1) {
            KeyChord next = newKeyCode == GLFW.GLFW_KEY_UNKNOWN ? null : new KeyChord(ctrl, shift, alt, newKeyCode);
            if (next != null && next.sameCombo(entry.primaryChord())) return;
            entry.secondary = next;
        } else {
            entry.useCtrl = ctrl;
            entry.useShift = shift;
            entry.useAlt = alt;
            entry.keyCode = newKeyCode;
            KeyChord primary = entry.primaryChord();
            if (primary != null && primary.sameCombo(entry.secondaryChord())) {
                entry.secondary = null;
            }
        }
    }

    public void rebind(String id, boolean ctrl, boolean shift, boolean alt, int newKeyCode) {
        rebindSlot(id, 0, ctrl, shift, alt, newKeyCode);
    }

    public void rebindSecondary(String id, boolean ctrl, boolean shift, boolean alt, int newKeyCode) {
        rebindSlot(id, 1, ctrl, shift, alt, newKeyCode);
    }

    public void rebindBoth(String id, boolean ctrl, boolean shift, boolean alt, int newKeyCode, KeyChord secondary) {
        migrateLegacyRedoAlt();
        KeyEntry entry = keybindings.get(id);
        if (entry == null) return;
        entry.useCtrl = ctrl;
        entry.useShift = shift;
        entry.useAlt = alt;
        entry.keyCode = newKeyCode;
        KeyChord sec = KeyChord.normalize(secondary);
        if (sec != null && sec.sameCombo(entry.primaryChord())) sec = null;
        entry.secondary = sec;
    }

    public void resetAllDefaults() {
        migrateLegacyRedoAlt();
        for (String id : keybindings.keySet()) {
            resetEntry(id);
        }
    }
}
