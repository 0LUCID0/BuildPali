package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks client permission state: allow-all before the server summary, strict map after, required nodes, snapshot and
 * restore.
 */
class ClientPermissionStoreTest {

    private ClientPermissionStore.Snapshot saved;

    @BeforeEach
    void saveAndReset() {
        saved = ClientPermissionStore.snapshot();
        ClientPermissionStore.reset();
    }

    @AfterEach
    void restore() {
        ClientPermissionStore.restore(saved);
    }

    @Test
    void defaultsAllowBeforeSummaryThenEnforceStrictMap() {
        assertTrue(ClientPermissionStore.canOpenEditor());
        assertTrue(ClientPermissionStore.has("buildpali.edit"));

        ClientPermissionStore.set(Map.of(
            "buildpali.editor", true,
            "buildpali.selection", true,
            "buildpali.edit", false,
            "buildpali.brush", false
        ), true, false);

        assertTrue(ClientPermissionStore.canOpenEditor());
        assertTrue(ClientPermissionStore.has("buildpali.selection"));
        assertFalse(ClientPermissionStore.has("buildpali.edit"));
        assertFalse(ClientPermissionStore.has("buildpali.brush"));
        assertTrue(ClientPermissionStore.isLandProtectionActive());
        assertTrue(ClientPermissionStore.canApplyTutorialInWorld());
    }

    @Test
    void requiredNodesCoverCategoriesAndOverlays() {
        assertEquals("buildpali.selection", ClientPermissionStore.requiredNodeForCategory(LeftToolCatalog.Category.SELECT));
        assertEquals("buildpali.edit", ClientPermissionStore.requiredNodeForCategory(LeftToolCatalog.Category.EDIT));
        assertEquals("buildpali.generate", ClientPermissionStore.requiredNodeForCategory(LeftToolCatalog.Category.SHAPE));
        assertEquals("buildpali.sculpt", ClientPermissionStore.requiredNodeForCategory(LeftToolCatalog.Category.SCULPT));
        assertEquals("buildpali.brush", ClientPermissionStore.requiredNodeForCategory(LeftToolCatalog.Category.PAINT));
        assertEquals("buildpali.generate", ClientPermissionStore.requiredNodeForCategory(LeftToolCatalog.Category.GEN));

        assertEquals("buildpali.edit", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.MASK_BUILDER));
        assertEquals("buildpali.edit", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.DEFORM_STUDIO));
        assertEquals("buildpali.edit", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.SCATTER_STUDIO));
        assertEquals("buildpali.edit", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.MULTI_GRADIENT));
        assertEquals("buildpali.edit", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.ENTITY_EDITOR));
        assertEquals("buildpali.edit", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.BLOCK_ENTITY_EDITOR));
        assertEquals("buildpali.clipboard", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.CLIPBOARD_HISTORY));
        assertEquals("buildpali.schematic", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.SCHEMATIC_BROWSER));
        assertEquals("buildpali.schematic", ClientPermissionStore.requiredNodeForScreen(EditorScreenId.EXPORT));
        assertNull(ClientPermissionStore.requiredNodeForScreen(EditorScreenId.SETTINGS));
    }

    @Test
    void snapshotAndRestoreRoundTrip() {
        ClientPermissionStore.set(Map.of("buildpali.editor", false), false, true);
        ClientPermissionStore.Snapshot snap = ClientPermissionStore.snapshot();

        ClientPermissionStore.reset();
        assertTrue(ClientPermissionStore.canOpenEditor());

        ClientPermissionStore.restore(snap);
        assertFalse(ClientPermissionStore.canOpenEditor());
        assertTrue(ClientPermissionStore.canApplyTutorialInWorld());
    }
}
