package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ShapedBoxSelect;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Checks that every tool, brush, shape and screen asks for a picture that exists, and that one list never repeats a picture. */
class ToolIconsTest {

    private static final String ICONS = "gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/textures/gui/icons16";

    @Test
    void everyBrushHasItsOwnPicture() {
        Map<String, String> brushByIcon = new HashMap<>();
        for (String b : BrushToolLogic.INTERACTIVE_BRUSHES) {
            String icon = ToolIcons.brush(b);
            assertExists(icon, "brush " + b);
            assertNotEquals("brush", icon, "brush " + b + " has only the general picture");
            String other = brushByIcon.put(icon, b);
            assertNull(other, () -> "brushes " + b + " and " + other + " share " + icon);
        }
    }

    @Test
    void theLauncherAndTheToolInTheHandShowTheSamePicture() {
        for (LeftToolCatalog.ToolItem item : LeftToolCatalog.ITEMS) {
            assertExists(item.iconName(), item.id());
            switch (item.kind()) {
                case BRUSH_TYPE -> assertEquals(ToolIcons.active("left_brush", item.target(), null, null), item.iconName(), item.id());
                case SHAPE_TYPE -> assertEquals(ToolIcons.active("shape", null, "h" + item.target(), null), item.iconName(), item.id());
                default -> { }
            }
        }
        for (LeftToolCatalog.Category c : LeftToolCatalog.Category.values()) {
            assertExists(c.iconName, "category " + c.id);
            List<String> icons = new ArrayList<>();
            for (LeftToolCatalog.ToolItem item : LeftToolCatalog.itemsIn(c)) icons.add(item.iconName());
            assertEquals(icons.size(), new HashSet<>(icons).size(), () -> "category " + c.id + " repeats a picture: " + icons);
        }
        for (String[] use : QuickToolRegistry.iconUses()) assertExists(use[3], use[1]);
    }

    @Test
    void theBoxSelectShowsItsShapeAndCombineModesDiffer() {
        List<String> icons = new ArrayList<>();
        for (String mode : ShapedBoxSelect.MODES) icons.add(ToolIcons.active("region_select", null, null, mode));
        assertEquals(List.of("marquee", "sphere", "cylinder", "ellipsoid", "chunk"), icons);
        for (String mode : List.of("new", "union", "subtract", "intersect")) icons.add(ToolIcons.combine(mode));
        assertEquals(icons.size(), new HashSet<>(icons).size(), () -> "repeats a picture: " + icons);
        icons.addAll(List.of(ToolIcons.RADIUS, ToolIcons.MASK));
        for (String icon : icons) assertExists(icon, "select options");
    }

    @Test
    void everyScreenHasAPicture() {
        for (EditorScreenId s : EditorScreenId.values()) assertExists(PanelIcons.forScreen(s), s.id);
        assertEquals("mask", PanelIcons.forScreen(EditorScreenId.MASK));
        assertEquals("folder", PanelIcons.forScreen(EditorScreenId.IO));
    }

    private static void assertExists(String icon, String asker) {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.isDirectory(dir.resolve(ICONS))) dir = dir.getParent();
        assertNotNull(dir, ICONS + " not found");
        assertTrue(Files.isRegularFile(dir.resolve(ICONS).resolve(icon + ".png")), asker + " asks for a missing picture: " + icon);
    }
}
