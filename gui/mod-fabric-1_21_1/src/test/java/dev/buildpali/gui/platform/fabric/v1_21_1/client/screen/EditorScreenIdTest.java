package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that every right panel has a group and every overlay screen ID has a lang key, round-trips, and is
 * registered.
 */
class EditorScreenIdTest {

    @Test
    void everyRightPanelBelongsToARightGroupWithoutCircularNulls() {
        for (EditorScreenId id : EditorScreenId.values()) {
            if (id.presentation == EditorScreenId.Presentation.RIGHT_PANEL) {
                assertNotNull(id.rightGroup, () -> "Missing rightGroup for " + id);
                assertFalse(EditorScreenId.byRightGroup(id.rightGroup).isEmpty());
            }
        }
        for (EditorScreenId.RightGroup group : EditorScreenId.RightGroup.values()) {
            EditorScreenId primary = group.primaryPanel();
            assertNotNull(primary, () -> "primaryPanel() returned null for " + group);
            assertEquals(group, primary.rightGroup);
        }
    }

    @Test
    void everyOverlayPresentationHasCanonicalIdLangKeyAndRoundTrip() {
        var popups = EditorScreenId.byPresentation(EditorScreenId.Presentation.POPUP);
        var modals = EditorScreenId.byPresentation(EditorScreenId.Presentation.MODAL);
        var windows = EditorScreenId.byPresentation(EditorScreenId.Presentation.WINDOW);

        assertEquals(4, popups.size());
        assertEquals(5, modals.size());
        assertEquals(8, windows.size());

        for (var list : java.util.List.of(popups, modals, windows)) {
            for (EditorScreenId s : list) {
                assertNotNull(s.id);
                assertFalse(s.id.isBlank(), () -> "Blank id for " + s);
                assertNotNull(s.langKey);
                assertFalse(s.langKey.isBlank(), () -> "Blank langKey for " + s);
                assertEquals(s, EditorScreenId.find(s.id), () -> "find(id) failed for " + s.id);
                assertEquals(s, EditorScreenId.find(s.name()), () -> "find(name) failed for " + s.name());
            }
        }
    }

    @Test
    void allSpecOverlayIdsAreRegistered() {
        for (String id : java.util.List.of("command_palette", "picker", "clipboard_history", "section_popup")) {
            EditorScreenId found = EditorScreenId.find(id);
            assertNotNull(found, "Missing popup " + id);
            assertEquals(EditorScreenId.Presentation.POPUP, found.presentation);
        }
        for (String id : java.util.List.of("settings", "mask_builder", "schematic_browser", "export", "decision")) {
            EditorScreenId found = EditorScreenId.find(id);
            assertNotNull(found, "Missing modal " + id);
            assertEquals(EditorScreenId.Presentation.MODAL, found.presentation);
        }
        for (String id : java.util.List.of(
                "pattern", "keybind_sheet", "deform_studio", "scatter_studio",
                "multi_gradient", "action_studio", "entity_editor", "block_entity_editor")) {
            EditorScreenId found = EditorScreenId.find(id);
            assertNotNull(found, "Missing window " + id);
            assertEquals(EditorScreenId.Presentation.WINDOW, found.presentation);
        }
    }
}
