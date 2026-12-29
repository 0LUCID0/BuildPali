package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the three display densities, the command a tooltip names, and the key shown after a tool's or action's name. */
class ControlDensityTest {

    @Test
    void theThreeStepsAddTheNameThenTheCommand() {
        assertEquals(ControlDensity.ICONS, new EditorSettingsState().controlDensity);
        assertFalse(ControlDensity.ICONS.showsLabel());
        assertTrue(ControlDensity.LABELS.showsLabel());
        assertFalse(ControlDensity.LABELS.showsCommand());
        assertTrue(ControlDensity.COMMANDS.showsLabel() && ControlDensity.COMMANDS.showsCommand());
        assertEquals(ControlDensity.ICONS, ControlDensity.ICONS.next().next().next());
    }

    @Test
    void onlyACommandIsWrittenBesideTheName() {
        assertEquals("/bp history undo", ControlDensity.commandIn("/bp history undo\nRight-click to pin"));
        assertEquals("", ControlDensity.commandIn("1..64"));
        assertEquals("", ControlDensity.commandIn(null));
    }

    @Test
    void aNarrowTileKeepsTheEndOfTheCommand() {
        assertEquals("tool brush paint", ControlDensity.keywordsThatFit("/bp tool brush paint", 16, String::length));
        assertEquals("brush paint", ControlDensity.keywordsThatFit("/bp tool brush paint", 15, String::length));
        assertEquals("paint", ControlDensity.keywordsThatFit("/bp tool brush paint", 5, String::length));
        assertEquals("", ControlDensity.keywordsThatFit("/bp tool brush paint", 4, String::length));
        assertEquals("", ControlDensity.keywordsThatFit("", 0, String::length));
    }

    @Test
    void theKeyFollowsTheBindingAndOnlyItsOwnCommand() {
        var keys = BuildPaliKeybindingManager.get();
        keys.resetAllDefaults();
        assertEquals(keys.getEntry("copy").getPrimaryDisplay(), keys.hintForCommand("/bp clipboard copy -e"));
        assertEquals("", keys.hintForCommand("/bp clipboard rotate 180"));
        assertEquals("", keys.hintForCommand("/bp selection clearance"));
        try {
            keys.rebind("undo", true, true, true, GLFW.GLFW_KEY_U);
            assertEquals(keys.getEntry("undo").getPrimaryDisplay(), keys.hintForCommand("/bp history undo"));
        } finally {
            keys.resetAllDefaults();
        }
        for (var item : LeftToolCatalog.ITEMS) {
            if (item.keyAction() != null) assertNotNull(keys.getEntry(item.keyAction()), item.id());
        }
    }

    @Test
    void theBoxSelectIsNamedAfterItsShape() {
        var item = LeftToolCatalog.find("panel.sel.mode.box");
        EditorState st = EditorState.get();
        String was = st.selectionMode;
        try {
            st.selectionMode = "cuboid";
            assertEquals("gui.sel.mode.box", item.labelKey());
            st.selectionMode = "sphere";
            assertEquals("gui.sel.mode.sphere", item.labelKey());
            assertEquals("sphere", item.iconName());
        } finally {
            st.selectionMode = was;
        }
    }
}
