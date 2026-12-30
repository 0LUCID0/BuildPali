package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiStatusBar.Widget;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks which widgets of the bottom bar stay when it gets narrower. */
class ImGuiStatusBarTest {

    private static Map<Widget, Float> all() {
        Map<Widget, Float> widths = new EnumMap<>(Widget.class);
        for (Widget w : Widget.values()) widths.put(w, 30f);
        return widths;
    }

    @Test
    void allStayWithoutTheButtonWhenTheyJustFit() {
        assertEquals(EnumSet.allOf(Widget.class), ImGuiStatusBar.fitting(all(), 210f, 26f));
    }

    @Test
    void theLeastImportantLeaveFirstAndTheButtonTakesItsRoom() {
        // 209 is one short of all seven; 180 for six and 26 for the button fit
        assertEquals(EnumSet.complementOf(EnumSet.of(Widget.FPS)), ImGuiStatusBar.fitting(all(), 209f, 26f));
        // 200: six and the button need 206
        assertEquals(EnumSet.complementOf(EnumSet.of(Widget.FPS, Widget.PLACE)), ImGuiStatusBar.fitting(all(), 200f, 26f));
    }

    @Test
    void theRunningJobsStayWhateverTheRoom() {
        assertEquals(Set.of(Widget.JOBS), ImGuiStatusBar.fitting(all(), 0f, 26f));
        Map<Widget, Float> widths = all();
        widths.remove(Widget.JOBS);
        assertTrue(ImGuiStatusBar.fitting(widths, 0f, 26f).isEmpty());
    }

    @Test
    void materialLabelShowsShortNameMixCountAndPatternFunction() {
        assertEquals("air", ImGuiStatusBar.materialLabel(""));
        assertEquals("oak_planks", ImGuiStatusBar.materialLabel("minecraft:oak_planks[facing=north]"));
        assertEquals("stone +1", ImGuiStatusBar.materialLabel("50%stone,50%andesite"));
        assertEquals("gradient(\u2026)", ImGuiStatusBar.materialLabel("gradient(stone,cobblestone)"));
        assertEquals("very_long_blo\u2026", ImGuiStatusBar.materialLabel("minecraft:very_long_block_name_here"));
    }

    @Test
    void mouseGuideIsSortedByButtonOrderLeftRightMiddleWheel() {
        var actions = new dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action[]{
            dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action.USE,
            dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action.LOOK,
            dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action.PAN,
            dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action.ZOOM
        };
        var sorted = ImGuiStatusBar.sortedGuide(actions, a -> switch (a) {
            case USE -> 1;   // right
            case LOOK -> 0;  // left
            case PAN -> 2;   // middle
            case ZOOM -> 3;  // wheel
            default -> 4;
        });
        assertEquals(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action.LOOK, sorted[0]);
        assertEquals(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action.USE, sorted[1]);
        assertEquals(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action.PAN, sorted[2]);
        assertEquals(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action.ZOOM, sorted[3]);
    }
}
