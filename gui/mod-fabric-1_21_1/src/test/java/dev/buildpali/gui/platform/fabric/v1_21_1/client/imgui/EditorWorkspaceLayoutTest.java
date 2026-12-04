package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutKind;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.Slot;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the workspace layout: floating and detached blocks, defaults, moving tool options, JSON round trip, icons.
 */
class EditorWorkspaceLayoutTest {

    @Test
    void floatingBlocksCanOverlapAndKeepIndependentPositionsAfterReload() {
        var layout = EditorWorkspaceLayout.defaults();
        var first = BlockId.CATEGORIES;
        var second = BlockId.TOOL_OPTIONS;
        for (var id : java.util.List.of(first, second)) {
            layout.placeAt(id, Slot.FLOATING, 0);
            layout.setFloatingBounds(id, 100, 80, 200, 120, 1000, 600);
        }
        assertEquals(layout.floatingPlacement(first), layout.floatingPlacement(second));
        layout.setFloatingBounds(second, 127, 86, 170, 95, 1000, 600);
        var restored = EditorWorkspaceLayout.fromJson(layout.toJson());
        assertEquals(2, restored.blocksIn(Slot.FLOATING).size());
        assertEquals(new ImGuiLayoutState.Rect(100,80,200,120), restored.floatingPlacement(first).bounds(1000,600));
        assertEquals(new ImGuiLayoutState.Rect(127,86,170,95), restored.floatingPlacement(second).bounds(1000,600));
    }

    @Test
    void actionsAndPanelBodiesDetachWithoutRequiringTheirParentToBeVisible() {
        var layout = EditorWorkspaceLayout.defaults();
        layout.setVisible(BlockId.ACTIVITY_PANEL, false);
        for (BlockId unit : java.util.List.of(BlockId.COPY, BlockId.PANEL_HISTORY)) {
            assertNull(layout.placementOf(unit));
            layout.placeAt(unit, Slot.FLOATING, 0);
        }
        var restored = EditorWorkspaceLayout.fromJson(layout.toJson());
        assertFalse(restored.placementOf(BlockId.ACTIVITY_PANEL).visible());
        assertFalse(restored.placementOf(BlockId.GLOBAL_ACTIONS).visible());
        assertEquals(2, restored.blocksIn(Slot.FLOATING).size());
        restored.restoreToParent(BlockId.COPY);
        assertNull(restored.placementOf(BlockId.COPY));
        assertTrue(restored.placementOf(BlockId.PANEL_HISTORY).visible());
    }

    @Test
    void defaultsStartWithSpecOrderLeftDockBlocks() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.defaults();
        var left = layout.blocksIn(Slot.LEFT_DOCK);
        assertEquals(4, left.size());
        assertEquals(BlockId.MATERIAL_BAR, left.get(0).id());
        assertEquals(BlockId.CATEGORIES, left.get(1).id());
        assertEquals(BlockId.SHORTCUTS, left.get(2).id());
        assertEquals(BlockId.TOOL_OPTIONS, left.get(3).id());
        assertFalse(layout.placementOf(BlockId.SELECTION_ACTIONS).visible());
        assertFalse(layout.placementOf(BlockId.GLOBAL_ACTIONS).visible());
        assertTrue(layout.blocksIn(Slot.TOP_CONTEXT_BAR).isEmpty());
        assertEquals(BlockId.ACTIVITY_PANEL, layout.blocksIn(Slot.RIGHT_DOCK).getFirst().id());
        assertTrue(layout.blocksIn(Slot.FLOATING).isEmpty());
        assertTrue(layout.shortcuts().isEmpty());
    }

    @Test
    void movesToolOptionsBetweenSlotsAndRoundTripsJson() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.defaults();
        layout.setSlot(BlockId.TOOL_OPTIONS, Slot.TOP_CONTEXT_BAR);
        layout.setVisible(BlockId.GLOBAL_ACTIONS, false);
        layout.addShortcut(new ShortcutItem("tool:brush:smooth", "Smooth", ShortcutKind.TOOL, "brush:smooth"));
        layout.addShortcut(new ShortcutItem("cmd:/bp history undo", "Undo", ShortcutKind.COMMAND, "/bp history undo"));
        layout.moveShortcut(1, -1);

        String json = layout.toJson();
        EditorWorkspaceLayout restored = EditorWorkspaceLayout.fromJson(json);

        assertEquals(Slot.TOP_CONTEXT_BAR, restored.placementOf(BlockId.TOOL_OPTIONS).slot());
        assertEquals(1, restored.blocksIn(Slot.TOP_CONTEXT_BAR).size());
        assertFalse(restored.placementOf(BlockId.GLOBAL_ACTIONS).visible());
        assertEquals(2, restored.shortcuts().size());
        assertEquals("/bp history undo", restored.shortcuts().get(0).target());
    }

    @Test
    void invalidJsonFallsBackToSafeDefaults() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.fromJson("{broken json");
        assertEquals(4, layout.blocksIn(Slot.LEFT_DOCK).size());
        assertFalse(layout.placementOf(BlockId.SELECTION_ACTIONS).visible());
        assertTrue(layout.shortcuts().isEmpty());
    }

    @Test
    void everyLeftCatalogCategoryAndToolHasExistingIconTexture() {
        Path iconDir = Path.of("src/main/resources/assets/buildpali/textures/gui/icons16");
        if (!Files.isDirectory(iconDir)) {
            iconDir = Path.of("gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/textures/gui/icons16");
        }
        assertTrue(Files.isDirectory(iconDir), "icons16 directory missing: " + iconDir);
        for (LeftToolCatalog.Category c : LeftToolCatalog.Category.values()) {
            assertNotNull(c.iconName);
            assertFalse(c.iconName.isBlank());
            assertTrue(Files.isRegularFile(iconDir.resolve(c.iconName + ".png")),
                "Missing icon16 texture for category " + c + ": " + c.iconName + ".png");
        }
        for (LeftToolCatalog.ToolItem item : LeftToolCatalog.ITEMS) {
            assertNotNull(item.iconName());
            assertFalse(item.iconName().isBlank());
            assertTrue(Files.isRegularFile(iconDir.resolve(item.iconName() + ".png")),
                "Missing icon16 texture for tool " + item.id() + ": " + item.iconName() + ".png");
        }
    }
}
