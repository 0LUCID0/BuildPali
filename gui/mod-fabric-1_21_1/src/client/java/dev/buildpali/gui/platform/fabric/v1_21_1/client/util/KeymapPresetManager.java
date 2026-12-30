package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The control schemes, each with its keys and its mouse buttons, and the user's own saved key set.
 */
public final class KeymapPresetManager {

    public enum Preset {
        STANDARD(ViewportBindings.STANDARD),
        BLENDER(ViewportBindings.BLENDER);

        /** The scheme's name in the settings file and in {@link ViewportBindings}. */
        public final String id;
        public final String titleKey;
        public final String descKey;

        Preset(String id) {
            this.id = id;
            this.titleKey = "gui.controls." + id;
            this.descKey = titleKey + ".tip";
        }

        /** The scheme of a saved name, the standard one for any other. */
        public static Preset of(String id) {
            return BLENDER.id.equals(id) ? BLENDER : STANDARD;
        }

        public Text getTitleText() {
            return Text.translatable(titleKey);
        }

        public Text getDescText() {
            return Text.translatable(descKey);
        }
    }

    private static Map<String, BuildPaliKeybindingManager.KeySnapshot> userSlot;

    /** Single source of truth for per-preset overrides relative to {@link BuildPaliKeybindingManager} defaults. */
    public static Map<String, BuildPaliKeybindingManager.KeySnapshot> getPresetOverrides(Preset preset) {
        Map<String, BuildPaliKeybindingManager.KeySnapshot> overrides = new LinkedHashMap<>();
        if (preset == null) return overrides;

        if (preset == Preset.BLENDER) {
            overrides.put("command_palette", new BuildPaliKeybindingManager.KeySnapshot(true, false, false, GLFW.GLFW_KEY_K));
            overrides.put("redo", new BuildPaliKeybindingManager.KeySnapshot(true, true, false, GLFW.GLFW_KEY_Z,
                new BuildPaliKeybindingManager.KeyChord(true, false, false, GLFW.GLFW_KEY_Y)));
            overrides.put("rotate", new BuildPaliKeybindingManager.KeySnapshot(false, false, false, GLFW.GLFW_KEY_R));
            overrides.put("rotate_rev", new BuildPaliKeybindingManager.KeySnapshot(false, true, false, GLFW.GLFW_KEY_R));
            // Blender mirrors with Ctrl+M (M moves to a collection there)
            overrides.put("flip", new BuildPaliKeybindingManager.KeySnapshot(true, false, false, GLFW.GLFW_KEY_M));
        }
        return overrides;
    }

    /** Takes a scheme's keys and mouse buttons together, in place of every key and button changed one by one. */
    public static void applyControls(EditorSettingsState st, Preset preset) {
        st.controlScheme = preset.id;
        st.viewportBindings = null;
        applyPreset(preset);
    }

    /** Whether a key or a button differs from the chosen scheme. */
    public static boolean controlsModified(EditorSettingsState st) {
        return st.viewportBindings != null || !matchesPreset(Preset.of(st.controlScheme));
    }

    /** Takes only a scheme's keys. */
    public static void applyPreset(Preset preset) {
        if (preset == null) return;
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();
        for (Map.Entry<String, BuildPaliKeybindingManager.KeySnapshot> e : getPresetOverrides(preset).entrySet()) {
            BuildPaliKeybindingManager.KeySnapshot s = e.getValue();
            km.rebindBoth(e.getKey(), s.useCtrl, s.useShift, s.useAlt, s.keyCode, s.secondary);
        }
    }

    /** Returns true if all registered keybindings currently match {@code preset}. */
    public static boolean matchesPreset(Preset preset) {
        if (preset == null) return false;
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        Map<String, BuildPaliKeybindingManager.KeySnapshot> overrides = getPresetOverrides(preset);
        for (BuildPaliKeybindingManager.KeyEntry entry : km.getKeybindings().values()) {
            BuildPaliKeybindingManager.KeySnapshot expected =
                    overrides.getOrDefault(entry.id, BuildPaliKeybindingManager.getDefaultBinding(entry.id));
            if (expected == null || !expected.matches(entry)) {
                return false;
            }
        }
        return true;
    }

    /** Detects the currently active preset, or null if keybindings differ from all presets. */
    public static Preset detectActivePreset() {
        for (Preset preset : Preset.values()) {
            if (matchesPreset(preset)) {
                return preset;
            }
        }
        return null;
    }

    public static boolean hasUserSlot() {
        return userSlot != null && !userSlot.isEmpty();
    }

    public static Map<String, BuildPaliKeybindingManager.KeySnapshot> getUserSlotSnapshot() {
        if (!hasUserSlot()) return new LinkedHashMap<>();
        return new LinkedHashMap<>(userSlot);
    }

    public static void loadUserSlot(Map<String, BuildPaliKeybindingManager.KeySnapshot> slot) {
        if (slot == null || slot.isEmpty()) {
            userSlot = null;
        } else {
            userSlot = new LinkedHashMap<>(slot);
        }
    }

    public static void saveCurrentToUserSlot() {
        userSlot = BuildPaliKeybindingManager.get().takeSnapshot();
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    public static boolean applyUserSlot() {
        if (!hasUserSlot()) return false;
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();
        km.restoreSnapshot(userSlot);
        return true;
    }

    public static void clearUserSlot() {
        userSlot = null;
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    public static boolean matchesUserSlot() {
        if (!hasUserSlot()) return false;
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        for (BuildPaliKeybindingManager.KeyEntry entry : km.getKeybindings().values()) {
            BuildPaliKeybindingManager.KeySnapshot expected = userSlot.get(entry.id);
            if (expected == null) {
                expected = BuildPaliKeybindingManager.getDefaultBinding(entry.id);
            }
            if (expected == null || !expected.matches(entry)) {
                return false;
            }
        }
        return true;
    }
}
