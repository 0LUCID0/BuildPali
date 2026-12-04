package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolsetGridModel.Entry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolsetGridModel.EntryKind;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolsetGridModel.ViewMode;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the toolset grid: every tool once by default, folder identity and depth, JSON round trip and recent tools.
 */
class ToolsetGridModelTest {

    @Test
    void renamedGroupsKeepTheirIdentityAndContentsWhenWorkspaceReopens() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.defaults();
        ToolsetGridModel model = layout.toolset();
        String mergedId = model.mergeIntoFolder("brush:paint", null, "brush:replace");
        assertNotNull(mergedId);
        for (String id : java.util.List.of("folder:shape", mergedId)) {
            Entry before = model.findEntry(id);
            int index = model.indexOfEntry(id);
            assertTrue(model.renameFolder(id, "  내 도구 50%  "));
            var restored = EditorWorkspaceLayout.fromJson(layout.toJson()).toolset();
            Entry after = restored.findEntry(id);
            assertEquals("내 도구 50%", after.customLabel());
            assertEquals(before.itemIds(), after.itemIds());
            assertEquals(index, restored.indexOfEntry(id));
            assertTrue(restored.renameFolder(id, " "));
            assertNull(restored.findEntry(id).customLabel());
            assertEquals(before.labelKey(), restored.findEntry(id).labelKey());
        }
        assertFalse(model.renameFolder("panel.sel.mode.box", "도구"));
    }

    @Test
    void defaultsCoverEveryLeftToolCatalogItemWithoutDuplicates() {
        ToolsetGridModel model = ToolsetGridModel.defaults();
        assertEquals(16, model.entries().size());
        assertEquals(ViewMode.GRID, model.viewMode());

        Set<String> seen = new HashSet<>();
        for (Entry entry : model.entries()) {
            assertFalse(entry.itemIds().isEmpty(), "Entry has no items: " + entry.id());
            if (entry.kind() == EntryKind.TOOL) {
                assertEquals(1, entry.itemIds().size());
                assertTrue(seen.add(entry.id()), "Duplicate item: " + entry.id());
            } else {
                assertTrue(entry.itemIds().size() >= 2, "Folder has <2 children: " + entry.id());
                for (String child : entry.itemIds()) {
                    assertNotNull(LeftToolCatalog.find(child), "Unknown child: " + child);
                    assertTrue(seen.add(child), "Duplicate child item: " + child);
                }
            }
        }
        assertEquals(LeftToolCatalog.ITEMS.size(), seen.size());
        for (LeftToolCatalog.ToolItem item : LeftToolCatalog.ITEMS) {
            assertTrue(seen.contains(item.id()), "Missing catalog item: " + item.id());
        }
    }

    @Test
    void promoteFromFolderUnwrapsSingleRemainingChildAndPreservesItems() {
        ToolsetGridModel model = ToolsetGridModel.defaults();
        // folder:biome starts with 2 items: quick.tool.biome and panel.world.mode.clent
        assertTrue(model.promoteFromFolder("folder:biome", "quick.tool.biome", 0));

        assertEquals("quick.tool.biome", model.entries().get(0).id());
        assertEquals(EntryKind.TOOL, model.entries().get(0).kind());
        assertNull(model.findEntry("folder:biome"), "1-item folder should unwrap into standalone tile");
        Entry clent = model.findEntry("panel.world.mode.clent");
        assertNotNull(clent);
        assertEquals(EntryKind.TOOL, clent.kind());
    }

    @Test
    void mergeAndDockIntoFolderEnforceMaxDepthAndSupportUngroup() {
        ToolsetGridModel model = ToolsetGridModel.defaults();
        String customFolder = model.mergeIntoFolder("brush:replace", null, "brush:paint");
        assertNotNull(customFolder);
        Entry created = model.findEntry(customFolder);
        assertNotNull(created);
        assertEquals(EntryKind.FOLDER, created.kind());
        assertTrue(created.itemIds().contains("brush:paint"));
        assertTrue(created.itemIds().contains("brush:replace"));
        assertNull(model.findEntry("brush:replace"));

        // Docking another standalone tool succeeds; nesting folder-in-folder is impossible
        assertTrue(model.dockIntoFolder("quick.tool.text", null, customFolder));
        assertEquals(3, model.findEntry(customFolder).itemIds().size());
        assertFalse(model.dockIntoFolder(customFolder, null, "folder:sculpt"));

        // Ungroup restores all 3 as standalone top-level tiles
        assertTrue(model.ungroupFolder(customFolder));
        assertNull(model.findEntry(customFolder));
        assertNotNull(model.findEntry("brush:paint"));
        assertNotNull(model.findEntry("brush:replace"));
        assertNotNull(model.findEntry("quick.tool.text"));
    }

    @Test
    void roundTripsInsideWorkspaceLayoutJsonAndReconcilesUnknownOrMissingItems() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.defaults();
        layout.toolset().setViewMode(ViewMode.LIST);
        assertTrue(layout.toolset().promoteFromFolder("folder:sculpt", "brush:smooth", 2));
        layout.toolset().rememberLastUsed("folder:sculpt", "brush:raise");

        String json = layout.toJson();
        EditorWorkspaceLayout restored = EditorWorkspaceLayout.fromJson(json);

        assertEquals(ViewMode.LIST, restored.toolset().viewMode());
        assertEquals("brush:smooth", restored.toolset().entries().get(2).id());
        assertEquals("brush:raise", restored.toolset().preferredItemForFolder("folder:sculpt"));

        // Reconcile malformed DTO (unknown item + omitted item + 1-child folder)
        ToolsetGridModel.ToolsetDto broken = new ToolsetGridModel.ToolsetDto();
        ToolsetGridModel.EntryDto bogusFolder = new ToolsetGridModel.EntryDto();
        bogusFolder.id = "folder:tiny";
        bogusFolder.kind = "FOLDER";
        bogusFolder.itemIds.add("does.not.exist");
        bogusFolder.itemIds.add("panel.sel.mode.box");
        broken.entries.add(bogusFolder);

        ToolsetGridModel reconciled = ToolsetGridModel.defaults();
        reconciled.loadFromDto(broken);
        assertNull(reconciled.findEntry("folder:tiny"));
        assertEquals(EntryKind.TOOL, reconciled.findEntry("panel.sel.mode.box").kind());
        for (LeftToolCatalog.ToolItem item : LeftToolCatalog.ITEMS) {
            boolean present = reconciled.findEntry(item.id()) != null || reconciled.findFolderContaining(item.id()) != null;
            assertTrue(present, "Reconciliation dropped catalog item: " + item.id());
        }
    }

    @Test
    void recordsRecentToolsWithDeduplicationMaxCapAndJsonRoundTrip() {
        EditorWorkspaceLayout layout = EditorWorkspaceLayout.defaults();
        ToolsetGridModel model = layout.toolset();
        assertEquals(3, model.recentToolIds().size());

        model.recordRecentTool("brush:smooth");
        model.recordRecentTool("shape:sphere");
        model.recordRecentTool("brush:paint");
        model.recordRecentTool("quick.tool.text");
        model.recordRecentTool("brush:smooth"); // moves back to front without duplicates
        model.recordRecentTool("unknown.tool.id"); // ignored

        assertEquals(4, model.recentToolIds().size());
        assertEquals("brush:smooth", model.recentToolIds().get(0));
        assertEquals("quick.tool.text", model.recentToolIds().get(1));
        assertEquals("brush:paint", model.recentToolIds().get(2));
        assertEquals("shape:sphere", model.recentToolIds().get(3));

        EditorWorkspaceLayout restored = EditorWorkspaceLayout.fromJson(layout.toJson());
        assertEquals(model.recentToolIds(), restored.toolset().recentToolIds());
    }
}
