package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BuildPaliKeybindingManagerTest {

    private Map<String, BuildPaliKeybindingManager.KeySnapshot> initialSnapshot;

    @BeforeEach
    void captureSnapshot() {
        initialSnapshot = BuildPaliKeybindingManager.get().takeSnapshot();
    }

    @AfterEach
    void restoreDefaultPreset() {
        BuildPaliKeybindingManager.get().restoreSnapshot(initialSnapshot);
    }

    @Test
    void everyKeymapPresetHasZeroSameScopeConflictsAndAvoidsVanillaF3() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        for (KeymapPresetManager.Preset preset : KeymapPresetManager.Preset.values()) {
            KeymapPresetManager.applyPreset(preset);
            for (BuildPaliKeybindingManager.KeyScope scope : BuildPaliKeybindingManager.KeyScope.values()) {
                Map<String, String> seen = new HashMap<>();
                for (BuildPaliKeybindingManager.KeyEntry e : km.getEntriesByScope(scope)) {
                    if (e.keyCode == GLFW.GLFW_KEY_UNKNOWN) continue;
                    assertFalse(e.keyCode == GLFW.GLFW_KEY_F3 && !e.useCtrl && !e.useShift && !e.useAlt,
                        preset + " binds bare F3 (conflicts with vanilla debug) on " + e.id);
                    String combo = e.useCtrl + ":" + e.useShift + ":" + e.useAlt + ":" + e.keyCode;
                    String prev = seen.put(combo, e.id);
                    assertNull(prev, "Preset " + preset + " (" + scope + ") has duplicate binding "
                        + combo + " between " + prev + " and " + e.id);
                }
            }
        }
    }

    @Test
    void displayStringsReflectReboundAndUnboundKeys() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();

        // Unbound key renders as "-" in both full and compact display
        km.rebind("command_palette", false, false, false, GLFW.GLFW_KEY_UNKNOWN);
        assertEquals("-", km.getDisplay("command_palette"));
        assertEquals("-", km.getCompactDisplay("command_palette"));

        // Rebinding to Ctrl+Shift+K reflects modifiers live
        km.rebind("command_palette", true, true, false, GLFW.GLFW_KEY_K);
        assertTrue(km.getDisplay("command_palette").startsWith("Ctrl + Shift + "));
        assertTrue(km.getCompactDisplay("command_palette").startsWith("Ctrl+Shift+"));

        // Preset range reflects changed modifiers (e.g. Ctrl+1..5 vs mismatched modifiers)
        km.rebind("tool_preset_1", true, false, false, GLFW.GLFW_KEY_1);
        km.rebind("tool_preset_5", true, false, false, GLFW.GLFW_KEY_5);
        String sameModRange = km.getPresetRangeDisplay("tool_preset_1", "tool_preset_5");
        assertTrue(sameModRange.startsWith("Ctrl+") && sameModRange.contains("~"), sameModRange);
        assertFalse(sameModRange.substring(sameModRange.indexOf('~')).contains("Ctrl+"), sameModRange);

        km.rebind("tool_preset_5", false, true, false, GLFW.GLFW_KEY_5);
        String diffModRange = km.getPresetRangeDisplay("tool_preset_1", "tool_preset_5");
        assertTrue(diffModRange.startsWith("Ctrl+") && diffModRange.contains("~Shift+"), diffModRange);
    }
}
