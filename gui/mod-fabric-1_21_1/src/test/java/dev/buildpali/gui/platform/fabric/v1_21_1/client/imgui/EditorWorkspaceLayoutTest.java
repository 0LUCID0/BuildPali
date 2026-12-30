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
    void restoresDetachedActionsFromSavedBlockIds() {
        var layout = EditorWorkspaceLayout.fromJson("""
            {"blocks":[{"id":"COPY","slot":"FLOATING","order":0,"visible":true},
                       {"id":"FILL","slot":"FLOATING","order":1,"visible":true}]}
            """);
        layout.setFloatingBounds(BlockId.COPY, 70, 90, 100, 68, 1000, 600);
        var restored = EditorWorkspaceLayout.fromJson(layout.toJson());
        assertEquals(2, restored.blocksIn(Slot.FLOATING).size());
        assertEquals(layout.floatingPlacement(BlockId.COPY), restored.floatingPlacement(BlockId.COPY));
        restored.restoreToParent(BlockId.COPY);
        assertNull(restored.placementOf(BlockId.COPY));
        assertEquals(Slot.FLOATING, restored.placementOf(BlockId.FILL).slot());
    }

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
    void panelBodiesDetachWithoutRequiringTheirParentToBeVisible() {
        var layout = EditorWorkspaceLayout.defaults();
        layout.setVisible(BlockId.ACTIVITY_PANEL, false);
        for (BlockId unit : java.util.List.of(BlockId.PANEL_REGION_INFO, BlockId.PANEL_HISTORY)) {
            assertNull(layout.placementOf(unit));
            layout.placeAt(unit, Slot.FLOATING, 0);
        }
        var restored = EditorWorkspaceLayout.fromJson(layout.toJson());
        assertFalse(restored.placementOf(BlockId.ACTIVITY_PANEL).visible());
        assertEquals(2, restored.blocksIn(Slot.FLOATING).size());
        restored.restoreToParent(BlockId.PANEL_REGION_INFO);
        assertNull(restored.placementOf(BlockId.PANEL_REGION_INFO));
        assertTrue(restored.placementOf(BlockId.PANEL_HISTORY).visible());
    }

    @Test
    void defaultsStartWithSpecOrderLeftDockBlocks() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.defaults();
        var left = layout.blocksIn(Slot.LEFT_DOCK);
        assertEquals(java.util.List.of(BlockId.CATEGORIES, BlockId.MATERIAL_BAR, BlockId.TOOL_OPTIONS),
            left.stream().map(EditorWorkspaceLayout.BlockPlacement::id).toList());
        assertTrue(layout.blocksIn(Slot.TOP_CONTEXT_BAR).isEmpty());
        assertEquals(BlockId.ACTIVITY_PANEL, layout.blocksIn(Slot.RIGHT_DOCK).getFirst().id());
        assertTrue(layout.blocksIn(Slot.FLOATING).isEmpty());
        assertTrue(layout.shortcuts().isEmpty());
        layout.addShortcut(new ShortcutItem("tool:brush:smooth", "Smooth", ShortcutKind.TOOL, "brush:smooth"));
        assertTrue(layout.placementOf(BlockId.SHORTCUTS).visible(), "the first one pinned brings its block out");
    }

    @Test
    void movesToolOptionsBetweenSlotsAndRoundTripsJson() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.defaults();
        layout.setSlot(BlockId.TOOL_OPTIONS, Slot.TOP_CONTEXT_BAR);
        layout.addShortcut(new ShortcutItem("tool:brush:smooth", "Smooth", ShortcutKind.TOOL, "brush:smooth"));
        layout.addShortcut(new ShortcutItem("cmd:/bp history undo", "Undo", ShortcutKind.COMMAND, "/bp history undo"));
        layout.moveShortcut(1, -1);
        layout.setVisible(BlockId.SHORTCUTS, false);

        String json = layout.toJson();
        EditorWorkspaceLayout restored = EditorWorkspaceLayout.fromJson(json);

        assertEquals(Slot.TOP_CONTEXT_BAR, restored.placementOf(BlockId.TOOL_OPTIONS).slot());
        assertEquals(1, restored.blocksIn(Slot.TOP_CONTEXT_BAR).size());
        assertFalse(restored.placementOf(BlockId.SHORTCUTS).visible());
        assertEquals(2, restored.shortcuts().size());
        assertEquals("/bp history undo", restored.shortcuts().get(0).target());
    }

    @Test
    void invalidJsonFallsBackToSafeDefaults() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.fromJson("{broken json");
        assertEquals(3, layout.blocksIn(Slot.LEFT_DOCK).size());
        assertTrue(layout.shortcuts().isEmpty());
    }

    @Test
    void dockSplitsClampToThreeAndRoundTripWithTabGroups() {
        var layout = EditorWorkspaceLayout.defaults();
        assertEquals(1, layout.splitCount(Slot.LEFT_DOCK));
        assertEquals(0, layout.splitCount(Slot.TOP_CONTEXT_BAR));

        layout.setSplit(BlockId.CATEGORIES, 0);
        layout.setSplit(BlockId.MATERIAL_BAR, 1);
        layout.setSplit(BlockId.TOOL_OPTIONS, 99); // clamped to 2
        assertEquals(2, layout.splitOf(BlockId.TOOL_OPTIONS));
        assertEquals(3, layout.splitCount(Slot.LEFT_DOCK));
        assertEquals(java.util.List.of(BlockId.MATERIAL_BAR),
            layout.blocksIn(Slot.LEFT_DOCK, 1).stream().map(EditorWorkspaceLayout.BlockPlacement::id).toList());

        layout.setSplit(BlockId.MATERIAL_BAR, 0);
        layout.setTabGroup(BlockId.CATEGORIES, "tools");
        layout.setTabGroup(BlockId.MATERIAL_BAR, "tools");
        layout.setActiveTab("tools", BlockId.MATERIAL_BAR);

        var stacks = layout.tabStacksIn(Slot.LEFT_DOCK, 0);
        assertEquals(1, stacks.size());
        assertEquals(java.util.List.of(BlockId.CATEGORIES, BlockId.MATERIAL_BAR),
            stacks.get(0).stream().map(EditorWorkspaceLayout.BlockPlacement::id).toList());

        var restored = EditorWorkspaceLayout.fromJson(layout.toJson());
        assertEquals(2, restored.splitOf(BlockId.TOOL_OPTIONS));
        assertEquals("tools", restored.tabGroupOf(BlockId.CATEGORIES));
        assertEquals("tools", restored.tabGroupOf(BlockId.MATERIAL_BAR));
        assertEquals(BlockId.MATERIAL_BAR, restored.activeTab("tools"));
        assertEquals(3, restored.splitCount(Slot.LEFT_DOCK));

        restored.setTabGroup(BlockId.MATERIAL_BAR, "  ");
        assertEquals("", restored.tabGroupOf(BlockId.MATERIAL_BAR));
        restored.resetDefaults();
        assertEquals(1, restored.splitCount(Slot.LEFT_DOCK));
        assertNull(restored.activeTab("tools"));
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
