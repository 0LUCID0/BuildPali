package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Keymap Preset Manager for BuildPali / Blender / WorldEdit & Axiom / VS Code and a custom user slot.
 */
public final class KeymapPresetManager {

    public enum Preset {
        BUILDPALI("gui.keymap.preset.buildpali.title", "gui.keymap.preset.buildpali.desc"),
        BLENDER("gui.keymap.preset.blender.title", "gui.keymap.preset.blender.desc"),
        WORLDEDIT_AXIOM("gui.keymap.preset.worldedit_axiom.title", "gui.keymap.preset.worldedit_axiom.desc"),
        VS_CODE("gui.keymap.preset.vs_code.title", "gui.keymap.preset.vs_code.desc");

        public final String titleKey;
        public final String descKey;

        Preset(String titleKey, String descKey) {
            this.titleKey = titleKey;
            this.descKey = descKey;
        }

        public Text getTitleText() {
            return Text.translatable(titleKey);
        }

        public Text getDescText() {
            return Text.translatable(descKey);
        }
    }

    private static Preset lastAppliedPreset;
    private static Map<String, BuildPaliKeybindingManager.KeySnapshot> userSlot;

    /** Single source of truth for per-preset overrides relative to {@link BuildPaliKeybindingManager} defaults. */
    public static Map<String, BuildPaliKeybindingManager.KeySnapshot> getPresetOverrides(Preset preset) {
        Map<String, BuildPaliKeybindingManager.KeySnapshot> overrides = new LinkedHashMap<>();
        if (preset == null) return overrides;

        var ctrlY = new BuildPaliKeybindingManager.KeyChord(true, false, false, GLFW.GLFW_KEY_Y);
        switch (preset) {
            case BLENDER -> {
                overrides.put("command_palette", new BuildPaliKeybindingManager.KeySnapshot(true, false, false, GLFW.GLFW_KEY_K));
                overrides.put("redo", new BuildPaliKeybindingManager.KeySnapshot(true, true, false, GLFW.GLFW_KEY_Z, ctrlY));
                // Blender mirrors with Ctrl+M (M moves to a collection there)
                overrides.put("flip", new BuildPaliKeybindingManager.KeySnapshot(true, false, false, GLFW.GLFW_KEY_M));
                overrides.put("deselect", new BuildPaliKeybindingManager.KeySnapshot(false, false, true, GLFW.GLFW_KEY_A));
            }
            case WORLDEDIT_AXIOM -> {
                overrides.put("rotate", new BuildPaliKeybindingManager.KeySnapshot(true, false, false, GLFW.GLFW_KEY_R));
                overrides.put("rotate_rev", new BuildPaliKeybindingManager.KeySnapshot(true, true, false, GLFW.GLFW_KEY_R));
                overrides.put("flip", new BuildPaliKeybindingManager.KeySnapshot(true, false, false, GLFW.GLFW_KEY_F));
            }
            case VS_CODE -> {
                overrides.put("command_palette", new BuildPaliKeybindingManager.KeySnapshot(true, true, false, GLFW.GLFW_KEY_P));
                overrides.put("redo", new BuildPaliKeybindingManager.KeySnapshot(true, true, false, GLFW.GLFW_KEY_Z, ctrlY));
            }
            case BUILDPALI -> {
                // Uses BuildPaliKeybindingManager defaults with no overrides.
            }
        }
        return overrides;
    }

    public static void applyPreset(Preset preset) {
        if (preset == null) return;
        lastAppliedPreset = preset;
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
        if (lastAppliedPreset != null && matchesPreset(lastAppliedPreset)) {
            return lastAppliedPreset;
        }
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
        lastAppliedPreset = null;
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    public static boolean applyUserSlot() {
        if (!hasUserSlot()) return false;
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();
        km.restoreSnapshot(userSlot);
        lastAppliedPreset = null;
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
