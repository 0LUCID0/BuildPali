package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorSettingsDtoMapper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.EditorKeyActions;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks keybinding presets, rebinding and unbinding, conflict detection, secondary keys, custom slots and DTO round
 * trips.
 */
class BuildPaliKeybindingManagerTest {

    private Map<String, BuildPaliKeybindingManager.KeySnapshot> initialSnapshot;
    private Map<String, BuildPaliKeybindingManager.KeySnapshot> initialUserSlot;

    @BeforeEach
    void captureSnapshot() {
        initialSnapshot = BuildPaliKeybindingManager.get().takeSnapshot();
        initialUserSlot = KeymapPresetManager.getUserSlotSnapshot();
    }

    @AfterEach
    void restoreDefaultPreset() {
        BuildPaliKeybindingManager.get().restoreSnapshot(initialSnapshot);
        KeymapPresetManager.loadUserSlot(initialUserSlot);
    }

    @Test
    void everyKeymapPresetHasZeroSameScopeConflictsAndAvoidsVanillaF3() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        for (KeymapPresetManager.Preset preset : KeymapPresetManager.Preset.values()) {
            KeymapPresetManager.applyPreset(preset);
            for (BuildPaliKeybindingManager.KeyScope scope : BuildPaliKeybindingManager.KeyScope.values()) {
                Map<String, String> seen = new HashMap<>();
                for (BuildPaliKeybindingManager.KeyEntry e : km.getEntriesByScope(scope)) {
                    for (int slot = 0; slot < 2; slot++) {
                        BuildPaliKeybindingManager.KeyChord c = e.chordForSlot(slot);
                        if (c == null || !c.isBound()) continue;
                        assertFalse(c.keyCode() == GLFW.GLFW_KEY_F3 && !c.useCtrl() && !c.useShift() && !c.useAlt(),
                            preset + " binds bare F3 (conflicts with vanilla debug) on " + e.id + " slot " + slot);
                        String combo = c.useCtrl() + ":" + c.useShift() + ":" + c.useAlt() + ":" + c.keyCode();
                        String prev = seen.put(combo, e.id + "[" + slot + "]");
                        assertNull(prev, "Preset " + preset + " (" + scope + ") has duplicate binding "
                            + combo + " between " + prev + " and " + e.id + "[" + slot + "]");
                    }
                }
            }
        }
    }

    @Test
    void bothPresetsAreMutuallyDistinctAndResetNonPresetCustomKeys() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        Map<String, KeymapPresetManager.Preset> seenFingerprints = new HashMap<>();

        for (KeymapPresetManager.Preset preset : KeymapPresetManager.Preset.values()) {
            km.rebind("copy", true, true, true, GLFW.GLFW_KEY_F9);
            KeymapPresetManager.applyPreset(preset);

            assertFalse(km.isModified(km.getEntry("copy")),
                preset + " should reset non-preset custom binding back to default");
            assertTrue(KeymapPresetManager.matchesPreset(preset));
            assertEquals(preset, KeymapPresetManager.detectActivePreset());

            StringBuilder fp = new StringBuilder();
            for (BuildPaliKeybindingManager.KeyEntry e : km.getKeybindings().values()) {
                fp.append(e.id).append('=')
                        .append(e.useCtrl).append(':').append(e.useShift).append(':').append(e.useAlt).append(':').append(e.keyCode)
                        .append('|').append(e.secondaryChord()).append(';');
            }
            KeymapPresetManager.Preset prev = seenFingerprints.put(fp.toString(), preset);
            assertNull(prev, "Presets " + prev + " and " + preset + " must not be identical");
        }

        // the standard scheme turns with Ctrl+R / Ctrl+Shift+R and mirrors with Ctrl+F, as Axiom does; R alone still turns
        KeymapPresetManager.applyPreset(KeymapPresetManager.Preset.STANDARD);
        var rotate = km.getEntry("rotate");
        var rotateRev = km.getEntry("rotate_rev");
        var flip = km.getEntry("flip");
        assertTrue(rotate.useCtrl && !rotate.useShift && rotate.keyCode == GLFW.GLFW_KEY_R);
        assertEquals(new BuildPaliKeybindingManager.KeyChord(false, false, false, GLFW.GLFW_KEY_R), rotate.secondaryChord());
        assertEquals(new BuildPaliKeybindingManager.KeyChord(true, true, false, GLFW.GLFW_KEY_P), km.getEntry("command_palette").secondaryChord());
        assertTrue(rotateRev.useCtrl && rotateRev.useShift && rotateRev.keyCode == GLFW.GLFW_KEY_R);
        assertTrue(flip.useCtrl && !flip.useShift && flip.keyCode == GLFW.GLFW_KEY_F);

        // Modifying any non-preset key must clear detectActivePreset()
        km.rebind("copy", false, false, true, GLFW.GLFW_KEY_K);
        assertFalse(KeymapPresetManager.matchesPreset(KeymapPresetManager.Preset.STANDARD));
        assertNull(KeymapPresetManager.detectActivePreset());
    }

    @Test
    void choosingASchemeSetsKeysAndMouseTogetherAndAChangeIsTold() {
        var st = new dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState();
        for (KeymapPresetManager.Preset preset : KeymapPresetManager.Preset.values()) {
            st.viewportBindings = new int[] {5};
            KeymapPresetManager.applyControls(st, preset);
            assertEquals(preset.id, st.controlScheme);
            assertNull(st.viewportBindings);
            assertTrue(KeymapPresetManager.matchesPreset(preset));
            assertFalse(KeymapPresetManager.controlsModified(st));
            BuildPaliKeybindingManager.get().rebind("copy", true, true, true, GLFW.GLFW_KEY_F9);
            assertTrue(KeymapPresetManager.controlsModified(st));
        }
        assertEquals(KeymapPresetManager.Preset.STANDARD, KeymapPresetManager.Preset.of("maya"));
    }

    @Test
    void displayStringsReflectReboundAndUnboundKeys() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();

        // Unbound key renders as "-" in both full and compact display
        km.unbind("command_palette");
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

    @Test
    void defaultBindingModifiedUnbindAndResetAllWorkForAllEntries() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();

        for (BuildPaliKeybindingManager.KeyEntry entry : km.getKeybindings().values()) {
            assertNotNull(BuildPaliKeybindingManager.getDefaultBinding(entry.id), "Missing default for " + entry.id);
            assertFalse(km.isModified(entry), "Entry should start unmodified: " + entry.id);
        }
        assertEquals(0L, km.countModified());

        km.unbind("copy");
        assertTrue(km.isModified(km.getEntry("copy")));
        assertEquals("-", km.getDisplay("copy"));
        assertEquals(1L, km.countModified());

        km.rebind("gizmo_grab", true, true, false, GLFW.GLFW_KEY_M);
        assertEquals(2L, km.countModified());

        assertTrue(km.resetEntry("copy"));
        assertFalse(km.resetEntry("copy"));
        assertFalse(km.isModified(km.getEntry("copy")));
        assertEquals(1L, km.countModified());

        km.resetAllDefaults();
        assertEquals(0L, km.countModified());
        assertFalse(km.isModified(km.getEntry("gizmo_grab")));
    }

    @Test
    void conflictingEntriesAndPresetDetectionAreAccurate() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();

        km.rebind("copy", true, false, false, GLFW.GLFW_KEY_Z); // conflicts with undo in EDITOR
        var undoConflicts = km.getConflictingEntries(km.getEntry("undo"));
        assertEquals(1, undoConflicts.size());
        assertEquals("copy", undoConflicts.get(0).id);

        // Cross-scope binding (command_palette in GLOBAL -> Ctrl+Z) must not appear in EDITOR conflicts
        km.rebind("command_palette", true, false, false, GLFW.GLFW_KEY_Z);
        assertEquals(1, km.getConflictingEntries(km.getEntry("undo")).size());

        // Unbound keys do not conflict
        km.unbind("copy");
        assertTrue(km.getConflictingEntries(km.getEntry("undo")).isEmpty());

        KeymapPresetManager.applyPreset(KeymapPresetManager.Preset.BLENDER);
        assertEquals(KeymapPresetManager.Preset.BLENDER, KeymapPresetManager.detectActivePreset());

        KeymapPresetManager.applyPreset(KeymapPresetManager.Preset.STANDARD);
        assertEquals(KeymapPresetManager.Preset.STANDARD, KeymapPresetManager.detectActivePreset());

        km.rebind("flip", false, false, true, GLFW.GLFW_KEY_M);
        assertNull(KeymapPresetManager.detectActivePreset());
    }

    @Test
    void secondaryKeybindingMatchConflictUnbindAndDtoRoundTripWork() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();

        // redo merges redo_alt: Ctrl+Y primary and Ctrl+Shift+Z secondary
        assertNull(km.getEntry("redo_alt"));
        var redo = km.getEntry("redo");
        assertNotNull(redo);
        assertTrue(redo.hasPrimary() && redo.hasSecondary());
        assertTrue(km.matches("redo", GLFW.GLFW_KEY_Y, GLFW.GLFW_MOD_CONTROL));
        assertTrue(km.matches("redo", GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT));
        assertEquals("redo", EditorKeyActions.match(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT));

        // Any entry supports two keys simultaneously without duplicating itself
        km.rebindSecondary("rotate", false, false, true, GLFW.GLFW_KEY_R); // Alt+R
        assertTrue(km.matches("rotate", GLFW.GLFW_KEY_R, GLFW.GLFW_MOD_CONTROL));
        assertTrue(km.matches("rotate", GLFW.GLFW_KEY_R, GLFW.GLFW_MOD_ALT));
        assertTrue(km.getDisplay("rotate").contains(" / "));
        assertEquals(km.getEntry("rotate").primaryChord().getCompactDisplay(), km.getCompactDisplay("rotate"));
        assertFalse(km.getCompactDisplay("rotate").startsWith("Alt+"));

        km.rebindSecondary("rotate", true, false, false, GLFW.GLFW_KEY_R); // same as primary -> ignored
        assertTrue(km.getEntry("rotate").secondaryChord().useAlt());

        // Conflict checks catch primary-vs-secondary on exact slot
        km.rebindSecondary("copy", false, false, true, GLFW.GLFW_KEY_R); // collides with rotate secondary
        assertFalse(km.hasConflictForSlot(km.getEntry("copy"), 0));
        assertTrue(km.hasConflictForSlot(km.getEntry("copy"), 1));
        assertTrue(km.hasConflictForSlot(km.getEntry("rotate"), 1));

        // Independent slot unbind keeps the other slot working
        km.unbindSlot("copy", 1);
        assertFalse(km.hasConflict(km.getEntry("rotate")));
        assertTrue(km.matches("copy", GLFW.GLFW_KEY_C, GLFW.GLFW_MOD_CONTROL));

        km.unbindSlot("rotate", 0);
        assertFalse(km.matches("rotate", GLFW.GLFW_KEY_R, GLFW.GLFW_MOD_CONTROL));
        assertTrue(km.matches("rotate", GLFW.GLFW_KEY_R, GLFW.GLFW_MOD_ALT));

        // DTO serialization + legacy redo_alt JSON migration round-trip
        var dto = EditorSettingsDtoMapper.buildDto(new EditorSettingsState(), new String[4], km);
        assertNull(dto.keybindings.get("copy").secondary);
        assertNotNull(dto.keybindings.get("rotate").secondary);
        assertEquals(GLFW.GLFW_KEY_R, dto.keybindings.get("rotate").secondary.keyCode);

        dto.keybindings.get("redo").secondary = null;
        dto.keybindings.put("redo_alt", new EditorSettingsDtoMapper.KeyConfigDto(true, true, false, GLFW.GLFW_KEY_K));
        km.resetAllDefaults();
        EditorSettingsDtoMapper.restoreKeybindings(dto, km);
        assertTrue(km.matches("redo", GLFW.GLFW_KEY_K, GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT));
        assertTrue(km.matches("rotate", GLFW.GLFW_KEY_R, GLFW.GLFW_MOD_ALT));
    }

    @Test
    void customUserSlotLoadMatchApplyOverwriteAndDtoRoundTripWorkCleanly() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();
        KeymapPresetManager.loadUserSlot(null);
        assertFalse(KeymapPresetManager.hasUserSlot());
        assertFalse(KeymapPresetManager.matchesUserSlot());
        assertFalse(KeymapPresetManager.applyUserSlot());

        // Prepare custom snapshot with primary + secondary and load into user slot (no disk side effect)
        km.rebindBoth("rotate", false, false, true, GLFW.GLFW_KEY_R,
                new BuildPaliKeybindingManager.KeyChord(true, false, true, GLFW.GLFW_KEY_T));
        km.rebind("gizmo_grab", true, false, false, GLFW.GLFW_KEY_B);
        Map<String, BuildPaliKeybindingManager.KeySnapshot> customSnap = new LinkedHashMap<>(km.takeSnapshot());
        KeymapPresetManager.loadUserSlot(customSnap);

        assertTrue(KeymapPresetManager.hasUserSlot());
        assertTrue(KeymapPresetManager.matchesUserSlot());

        // Switch away to Blender, ensure mismatch, then apply user slot back
        KeymapPresetManager.applyPreset(KeymapPresetManager.Preset.BLENDER);
        assertFalse(KeymapPresetManager.matchesUserSlot());

        assertTrue(KeymapPresetManager.applyUserSlot());
        assertTrue(KeymapPresetManager.matchesUserSlot());
        assertTrue(km.getEntry("rotate").useAlt && km.getEntry("rotate").keyCode == GLFW.GLFW_KEY_R);
        assertNotNull(km.getEntry("rotate").secondaryChord());
        assertEquals(GLFW.GLFW_KEY_T, km.getEntry("rotate").secondaryChord().keyCode());
        assertTrue(km.getEntry("gizmo_grab").useCtrl && km.getEntry("gizmo_grab").keyCode == GLFW.GLFW_KEY_B);

        // Overwrite slot via loadUserSlot with updated snapshot and verify DTO round-trip
        km.rebind("flip", false, true, false, GLFW.GLFW_KEY_M);
        KeymapPresetManager.loadUserSlot(km.takeSnapshot());
        var dto = EditorSettingsDtoMapper.buildDto(new EditorSettingsState(), new String[4], km);
        assertEquals(km.getKeybindings().size(), dto.userKeymapPreset.size());

        KeymapPresetManager.loadUserSlot(null);
        assertFalse(KeymapPresetManager.hasUserSlot());

        EditorSettingsDtoMapper.restoreUserKeymapPreset(dto);
        assertTrue(KeymapPresetManager.hasUserSlot());
        assertTrue(KeymapPresetManager.matchesUserSlot());
    }

    @Test
    void defaultsFollowTheConventionsPeopleBringFromOtherEditors() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();
        var add = km.getEntry("add_selection");
        assertTrue(!add.useCtrl && !add.useShift && add.useAlt && add.keyCode == GLFW.GLFW_KEY_S, "Alt+S: no Ctrl/Shift with W/A/S/D (flying keys)");
        var off = km.getEntry("deselect");
        assertTrue(!off.useCtrl && off.useAlt && off.keyCode == GLFW.GLFW_KEY_A, "Alt+A, not Ctrl+D (boost + strafe right)");
        var flip = km.getEntry("flip");
        assertTrue(flip.useCtrl && !flip.useShift && flip.keyCode == GLFW.GLFW_KEY_F, "flip is Ctrl+F, as in Axiom");
        var frame = km.getEntry("pivot_focus");
        assertTrue(!frame.useCtrl && !frame.useShift && !frame.useAlt && frame.keyCode == GLFW.GLFW_KEY_F, "F frames the selection");
        assertNotNull(frame.secondaryChord(), ". stays as the second key");
        assertFalse(km.hasAnyConflict());

        KeymapPresetManager.applyPreset(KeymapPresetManager.Preset.BLENDER);
        var mirror = km.getEntry("flip");
        assertTrue(mirror.useCtrl && mirror.keyCode == GLFW.GLFW_KEY_M, "Blender mirrors with Ctrl+M");
        assertFalse(km.hasAnyConflict());
        km.resetAllDefaults();
    }

    @Test
    void individualToolSlotsAllowArbitraryMultiModifierChordsWithoutPresetConflicts() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        km.resetAllDefaults();
        assertFalse(km.hasAnyConflict());

        var box = km.getEntry("tool_select_box");
        var paint = km.getEntry("tool_brush_paint");
        assertNotNull(box);
        assertNotNull(paint);
        assertFalse(box.hasPrimary());
        assertFalse(paint.hasPrimary());

        km.rebind("tool_select_box", true, true, true, GLFW.GLFW_KEY_B);
        km.rebind("tool_brush_paint", false, true, true, GLFW.GLFW_KEY_M);
        assertTrue(box.matchesCombo(true, true, true, GLFW.GLFW_KEY_B));
        assertTrue(paint.matchesCombo(false, true, true, GLFW.GLFW_KEY_M));
        assertFalse(km.hasConflict(box));

        // Same-scope conflict check against another key in EDITOR scope
        km.rebind("tool_brush_paint", true, true, true, GLFW.GLFW_KEY_B);
        assertTrue(km.hasConflict(box));

        // DTO round-trip preserves unbound and custom multi-modifier tool chords
        var dto = EditorSettingsDtoMapper.buildDto(new EditorSettingsState(), new String[4], km);
        km.resetAllDefaults();
        assertFalse(km.getEntry("tool_select_box").hasPrimary());
        EditorSettingsDtoMapper.restoreKeybindings(dto, km);
        assertTrue(km.getEntry("tool_select_box").matchesCombo(true, true, true, GLFW.GLFW_KEY_B));
        km.resetAllDefaults();
    }
}
