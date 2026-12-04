package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;

import java.util.List;

/**
 * UI-library-independent surface contract implemented by {@link BuildPaliEditorScreen}.
 * Used by input routing, viewport handlers, mixins, and the automated test harness.
 */
public interface EditorUiSurface {

    /** Bounding box of a rendered ImGui region or widget reported for layout auditing. */
    record RegionSnapshot(String id, int x, int y, int width, int height, boolean floating, boolean visible) {}

    ViewportBounds getViewportBounds();

    boolean isTextInputActive();

    boolean openScreen(String screenId);

    boolean closeOverlay(String screenId);

    boolean isScreenOpen(String screenId);

    String activeToolId();

    String activeRightActivityId();

    String activeRightPanelId();

    int leftDockWidth();

    int rightDockWidth();

    void setLeftDockWidth(int width);

    void setRightDockWidth(int width);

    boolean isLeftCollapsed();

    boolean isRightCollapsed();

    void setLeftCollapsed(boolean collapsed);

    void setRightCollapsed(boolean collapsed);

    boolean invokeAction(String actionId);

    default boolean setControlText(String controlId, String text) {
        return false;
    }

    default String controlText(String controlId) {
        return "";
    }

    default boolean isControlVisible(String controlId) {
        return false;
    }

    default boolean dispatchKey(int keyCode, int modifiers) {
        return false;
    }

    List<RegionSnapshot> captureLayoutSnapshot();
}
