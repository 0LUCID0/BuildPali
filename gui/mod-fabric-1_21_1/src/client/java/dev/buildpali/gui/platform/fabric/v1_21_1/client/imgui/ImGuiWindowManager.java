package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface.RegionSnapshot;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages ImGui Popups (max 1 transient), Modals (single blocking backdrop), and independent
 * draggable/closable Windows (multi-window with cascade placement and Escape priority).
 */
public final class ImGuiWindowManager {

    public static final class WindowRect {
        public final EditorScreenId id;
        public float x, y, width, height;
        public boolean repositionRequested = true;

        WindowRect(EditorScreenId id, float x, float y, float width, float height) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    private EditorScreenId activePopup;
    private float popupAnchorX = -1f, popupAnchorY = -1f;
    private EditorScreenId activeModal;
    private final Map<EditorScreenId, WindowRect> openWindows = new LinkedHashMap<>();
    private final Deque<EditorScreenId> windowFocusOrder = new ArrayDeque<>();
    private final Map<EditorScreenId, RegionSnapshot> renderedOverlays = new LinkedHashMap<>();

    private static final Map<EditorScreenId, float[]> REMEMBERED_BOUNDS = new LinkedHashMap<>();
    private static final List<EditorScreenId> LAST_SESSION_WINDOWS = new ArrayList<>();

    public EditorScreenId activePopup() { return activePopup; }
    public EditorScreenId activeModal() { return activeModal; }

    public boolean isOpen(EditorScreenId id) {
        if (id == null) return false;
        return id == activePopup || id == activeModal || openWindows.containsKey(id);
    }

    public boolean hasAnyOverlay() {
        return activePopup != null || activeModal != null || !openWindows.isEmpty();
    }

    public void openPopup(EditorScreenId id) {
        if (id == null) return;
        activePopup = id;
        popupAnchorX = -1f;
        popupAnchorY = -1f;
    }

    public void openPopupAt(EditorScreenId id, float x, float y) {
        if (id == null) return;
        activePopup = id;
        popupAnchorX = x;
        popupAnchorY = y;
    }

    public float popupAnchorX() { return popupAnchorX; }
    public float popupAnchorY() { return popupAnchorY; }

    public void openModal(EditorScreenId id) {
        if (id == null) return;
        activePopup = null;
        activeModal = id;
    }

    /**
     * Whether a window is as high as what it holds. Lists that grow and scroll (settings, files, blocks, brushes, keys)
     * have a size of their own instead.
     */
    public static boolean fitsContent(EditorScreenId id) {
        return switch (id) {
            case SETTINGS, SCHEMATIC_BROWSER, PATTERN, PICKER, KEYBIND_SHEET, COMMAND_PALETTE -> false;
            default -> true;
        };
    }

    public void openWindow(EditorScreenId id, int screenW, int screenH) {
        openWindowInViewport(id, 0f, 32f, screenW, Math.max(120f, screenH - 56f));
    }

    public void openWindowInViewport(EditorScreenId id, float vpX, float vpY, float vpW, float vpH) {
        if (id == null) return;
        WindowRect existing = openWindows.get(id);
        if (existing != null) {
            windowFocusOrder.remove(id);
            windowFocusOrder.addLast(id);
            return;
        }
        float safeVpW = Math.max(160f, vpW);
        float safeVpH = Math.max(120f, vpH);
        float[] remembered = REMEMBERED_BOUNDS.get(id);
        float w;
        float h;
        float x;
        float y;
        if (remembered != null && remembered.length == 4) {
            w = remembered[2];
            h = remembered[3];
            x = remembered[0];
            y = Math.max(vpY, remembered[1]);   // never over the top bar, also when it was put there in a smaller window
        } else {
            int idx = openWindows.size();
            if (id == EditorScreenId.PATTERN) {
                w = Math.min(Math.max(440f, safeVpW * 0.78f), Math.max(220f, safeVpW - 12f));
                h = Math.min(Math.max(320f, safeVpH * 0.80f), Math.max(180f, safeVpH - 12f));
                x = vpX + Math.max(6f, (safeVpW - w) * 0.5f);
                y = vpY + Math.max(6f, (safeVpH - h) * 0.5f);
            } else {
                w = Math.min(Math.max(220f, safeVpW * 0.52f), Math.max(160f, safeVpW - 12f));
                h = Math.min(Math.max(180f, safeVpH * 0.65f), Math.max(120f, safeVpH - 12f));
                x = vpX + safeVpW - w - 8f - idx * 20f;
                y = vpY + 8f + idx * 20f;
            }
            x = Math.max(vpX, Math.min(x, vpX + Math.max(0f, safeVpW - w)));
            y = Math.max(vpY, Math.min(y, vpY + Math.max(0f, safeVpH - h)));
        }
        openWindows.put(id, new WindowRect(id, x, y, w, h));
        windowFocusOrder.addLast(id);
    }

    public void rememberBounds(EditorScreenId id, float x, float y, float w, float h) {
        if (id == null) return;
        REMEMBERED_BOUNDS.put(id, new float[]{x, y, w, h});
    }

    public void saveSessionWindows() {
        LAST_SESSION_WINDOWS.clear();
        LAST_SESSION_WINDOWS.addAll(windowFocusOrder);
    }

    public void restoreSessionWindows(float vpX, float vpY, float vpW, float vpH) {
        if (!openWindows.isEmpty() || LAST_SESSION_WINDOWS.isEmpty()) return;
        for (EditorScreenId id : new ArrayList<>(LAST_SESSION_WINDOWS)) {
            openWindowInViewport(id, vpX, vpY, vpW, vpH);
        }
    }

    public void close(EditorScreenId id) {
        if (id == null) {
            activePopup = null;
            activeModal = null;
            openWindows.clear();
            windowFocusOrder.clear();
            renderedOverlays.clear();
            return;
        }
        if (activePopup == id) {
            activePopup = null;
            renderedOverlays.remove(id);
        }
        if (activeModal == id) {
            activeModal = null;
            renderedOverlays.remove(id);
        }
        if (openWindows.remove(id) != null) {
            windowFocusOrder.remove(id);
            renderedOverlays.remove(id);
        }
    }

    public void closePopup() {
        if (activePopup != null) {
            renderedOverlays.remove(activePopup);
            activePopup = null;
        }
    }

    public void closeModal() {
        if (activeModal != null) {
            renderedOverlays.remove(activeModal);
            activeModal = null;
        }
    }

    /** Escape priority per spec: Popup -> Modal -> top focused Window. */
    public boolean handleEscape() {
        if (activePopup != null) {
            closePopup();
            return true;
        }
        if (activeModal != null) {
            closeModal();
            return true;
        }
        EditorScreenId top = windowFocusOrder.pollLast();
        if (top != null) {
            openWindows.remove(top);
            renderedOverlays.remove(top);
            return true;
        }
        return false;
    }

    public List<WindowRect> windowsSnapshot() {
        return new ArrayList<>(openWindows.values());
    }

    public void markFocused(EditorScreenId id) {
        if (openWindows.containsKey(id)) {
            windowFocusOrder.remove(id);
            windowFocusOrder.addLast(id);
        }
    }

    public void recordOverlayBounds(EditorScreenId id, String snapshotId, int x, int y, int w, int h) {
        renderedOverlays.put(id, new RegionSnapshot(snapshotId, x, y, w, h, true, true));
    }

    public void clearFrameSnapshots() {
        renderedOverlays.clear();
    }

    public List<RegionSnapshot> overlaySnapshots() {
        return new ArrayList<>(renderedOverlays.values());
    }

    static void resetStaticStateForTest() {
        REMEMBERED_BOUNDS.clear();
        LAST_SESSION_WINDOWS.clear();
    }
}
