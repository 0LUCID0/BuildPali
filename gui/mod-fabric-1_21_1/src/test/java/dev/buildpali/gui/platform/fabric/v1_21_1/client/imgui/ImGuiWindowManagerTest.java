package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface.RegionSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks ImGui window management: popup/modal replacement, kept placement, cascading and clamping, Escape order,
 * session restore.
 */
class ImGuiWindowManagerTest {

    @BeforeEach
    void resetStatics() {
        ImGuiWindowManager.resetStaticStateForTest();
    }

    @Test
    void popupReplacementModalClearsPopupAndBoundsSnapshot() {
        ImGuiWindowManager mgr = new ImGuiWindowManager();
        mgr.openPopup(EditorScreenId.COMMAND_PALETTE);
        assertEquals(EditorScreenId.COMMAND_PALETTE, mgr.activePopup());
        assertTrue(mgr.isOpen(EditorScreenId.COMMAND_PALETTE));

        mgr.openPopup(EditorScreenId.PICKER);
        assertEquals(EditorScreenId.PICKER, mgr.activePopup());
        assertFalse(mgr.isOpen(EditorScreenId.COMMAND_PALETTE));

        mgr.openModal(EditorScreenId.MASK_BUILDER);
        assertNull(mgr.activePopup());
        assertEquals(EditorScreenId.MASK_BUILDER, mgr.activeModal());
        assertTrue(mgr.isOpen(EditorScreenId.MASK_BUILDER));

        mgr.recordOverlayBounds(EditorScreenId.MASK_BUILDER, "modal.mask_builder", 10, 20, 300, 200);
        List<RegionSnapshot> snaps = mgr.overlaySnapshots();
        assertEquals(1, snaps.size());
        assertEquals("modal.mask_builder", snaps.get(0).id());
        assertEquals(300, snaps.get(0).width());

        mgr.clearFrameSnapshots();
        assertTrue(mgr.overlaySnapshots().isEmpty());
    }

    @Test
    void reopenedWindowKeepsPlacementAcrossEitherDock() {
        ImGuiWindowManager mgr = new ImGuiWindowManager();
        for (int x : new int[]{100, 700}) {
            mgr.rememberBounds(EditorScreenId.PATTERN, x, 100, 320, 200);
            mgr.openWindowInViewport(EditorScreenId.PATTERN, 200, 32, 700, 500);
            assertEquals(x, mgr.windowsSnapshot().get(0).x);
            mgr.close(EditorScreenId.PATTERN);
        }
    }

    @Test
    void multiWindowCascadeAndViewportClamping() {
        ImGuiWindowManager mgr = new ImGuiWindowManager();
        mgr.openWindowInViewport(EditorScreenId.PATTERN, 200f, 32f, 700f, 500f);
        mgr.openWindowInViewport(EditorScreenId.DEFORM_STUDIO, 200f, 32f, 700f, 500f);
        mgr.openWindowInViewport(EditorScreenId.SCATTER_STUDIO, 200f, 32f, 700f, 500f);

        List<ImGuiWindowManager.WindowRect> rects = mgr.windowsSnapshot();
        assertEquals(3, rects.size());
        assertNotEquals(rects.get(0).x, rects.get(1).x);
        assertNotEquals(rects.get(1).y, rects.get(2).y);
        for (ImGuiWindowManager.WindowRect r : rects) {
            assertTrue(r.x >= 200f && r.x + r.width <= 900.01f, "x out of viewport: " + r.x);
            assertTrue(r.y >= 32f && r.y + r.height <= 532.01f, "y out of viewport: " + r.y);
            assertTrue(r.width >= 160f && r.height >= 120f);
        }

        ImGuiWindowManager tiny = new ImGuiWindowManager();
        tiny.openWindowInViewport(EditorScreenId.MULTI_GRADIENT, 0f, 32f, 180f, 140f);
        List<ImGuiWindowManager.WindowRect> tinyRects = tiny.windowsSnapshot();
        assertEquals(1, tinyRects.size());
        ImGuiWindowManager.WindowRect tr = tinyRects.get(0);
        assertTrue(tr.x >= 0f && tr.x + tr.width <= 180.01f);
        assertTrue(tr.y >= 32f && tr.y + tr.height <= 172.01f);
    }

    @Test
    void escapePriorityClosesPopupThenModalThenTopFocusedWindow() {
        ImGuiWindowManager mgr = new ImGuiWindowManager();
        mgr.openWindowInViewport(EditorScreenId.PATTERN, 0f, 32f, 800f, 600f);
        mgr.openWindowInViewport(EditorScreenId.DEFORM_STUDIO, 0f, 32f, 800f, 600f);
        mgr.markFocused(EditorScreenId.PATTERN);
        mgr.openModal(EditorScreenId.EXPORT);
        mgr.openPopup(EditorScreenId.CLIPBOARD_HISTORY);

        assertTrue(mgr.handleEscape());
        assertNull(mgr.activePopup());
        assertTrue(mgr.isOpen(EditorScreenId.EXPORT));

        assertTrue(mgr.handleEscape());
        assertNull(mgr.activeModal());
        assertTrue(mgr.isOpen(EditorScreenId.PATTERN));
        assertTrue(mgr.isOpen(EditorScreenId.DEFORM_STUDIO));

        assertTrue(mgr.handleEscape());
        assertFalse(mgr.isOpen(EditorScreenId.PATTERN));
        assertTrue(mgr.isOpen(EditorScreenId.DEFORM_STUDIO));

        assertTrue(mgr.handleEscape());
        assertFalse(mgr.isOpen(EditorScreenId.DEFORM_STUDIO));
        assertFalse(mgr.hasAnyOverlay());

        assertFalse(mgr.handleEscape());
    }

    @Test
    void sessionWindowsSaveAndRestorePreservesOpenWindows() {
        ImGuiWindowManager mgr = new ImGuiWindowManager();
        mgr.openWindowInViewport(EditorScreenId.DEFORM_STUDIO, 100f, 32f, 600f, 420f);
        mgr.openWindowInViewport(EditorScreenId.ENTITY_EDITOR, 100f, 32f, 600f, 420f);
        mgr.saveSessionWindows();

        mgr.close(null);
        assertFalse(mgr.hasAnyOverlay());

        mgr.restoreSessionWindows(100f, 32f, 600f, 420f);
        assertTrue(mgr.isOpen(EditorScreenId.DEFORM_STUDIO));
        assertTrue(mgr.isOpen(EditorScreenId.ENTITY_EDITOR));
    }
}
