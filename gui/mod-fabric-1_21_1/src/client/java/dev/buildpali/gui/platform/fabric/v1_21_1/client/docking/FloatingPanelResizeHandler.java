package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;

import dev.buildpali.gui.common.layout.ResizeEdge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles resize edge calculations and coordinate updates for floating panels.
 */
public final class FloatingPanelResizeHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-docking");

    public static final int MIN_PANEL_WIDTH = 150;
    public static final int MIN_PANEL_HEIGHT = 120;

    private ResizeEdge resizingEdge = null;
    private String resizingPanelId = null;
    private double dragStartX = 0;
    private double dragStartY = 0;

    public void startResize(DockingSystem.FloatingPanelState state, ResizeEdge edge, double mouseX, double mouseY) {
        if (state != null && edge != null) {
            this.resizingEdge = edge;
            this.resizingPanelId = state.panelId;
            this.dragStartX = mouseX;
            this.dragStartY = mouseY;
            LOGGER.debug("Started resizing panel: {} edge: {}", state.panelId, edge);
        }
    }

    public void updateResize(DockingSystem.FloatingPanelState state, double mouseX, double mouseY) {
        if (resizingEdge == null || state == null || !state.panelId.equals(resizingPanelId)) return;

        int deltaX = (int) (mouseX - dragStartX);
        int deltaY = (int) (mouseY - dragStartY);

        switch (resizingEdge) {
            case LEFT:
                if (state.width - deltaX >= MIN_PANEL_WIDTH) {
                    state.x += deltaX;
                    state.width -= deltaX;
                    dragStartX = mouseX;
                }
                break;
            case RIGHT:
                if (state.width + deltaX >= MIN_PANEL_WIDTH) {
                    state.width += deltaX;
                    dragStartX = mouseX;
                }
                break;
            case TOP:
                if (state.height - deltaY >= MIN_PANEL_HEIGHT) {
                    state.y += deltaY;
                    state.height -= deltaY;
                    dragStartY = mouseY;
                }
                break;
            case BOTTOM:
                if (state.height + deltaY >= MIN_PANEL_HEIGHT) {
                    state.height += deltaY;
                    dragStartY = mouseY;
                }
                break;
            case TOP_LEFT:
                boolean canResizeX = state.width - deltaX >= MIN_PANEL_WIDTH;
                boolean canResizeY = state.height - deltaY >= MIN_PANEL_HEIGHT;
                if (canResizeX) {
                    state.x += deltaX;
                    state.width -= deltaX;
                }
                if (canResizeY) {
                    state.y += deltaY;
                    state.height -= deltaY;
                }
                if (canResizeX) dragStartX = mouseX;
                if (canResizeY) dragStartY = mouseY;
                break;
            case TOP_RIGHT:
                canResizeX = state.width + deltaX >= MIN_PANEL_WIDTH;
                canResizeY = state.height - deltaY >= MIN_PANEL_HEIGHT;
                if (canResizeX) {
                    state.width += deltaX;
                }
                if (canResizeY) {
                    state.y += deltaY;
                    state.height -= deltaY;
                }
                if (canResizeX) dragStartX = mouseX;
                if (canResizeY) dragStartY = mouseY;
                break;
            case BOTTOM_LEFT:
                canResizeX = state.width - deltaX >= MIN_PANEL_WIDTH;
                canResizeY = state.height + deltaY >= MIN_PANEL_HEIGHT;
                if (canResizeX) {
                    state.x += deltaX;
                    state.width -= deltaX;
                }
                if (canResizeY) {
                    state.height += deltaY;
                }
                if (canResizeX) dragStartX = mouseX;
                if (canResizeY) dragStartY = mouseY;
                break;
            case BOTTOM_RIGHT:
                if (state.width + deltaX >= MIN_PANEL_WIDTH) {
                    state.width += deltaX;
                    dragStartX = mouseX;
                }
                if (state.height + deltaY >= MIN_PANEL_HEIGHT) {
                    state.height += deltaY;
                    dragStartY = mouseY;
                }
                break;
        }

        state.updateLastInteraction();
    }

    public void endResize() {
        resizingEdge = null;
        resizingPanelId = null;
    }

    public boolean isResizing() {
        return resizingEdge != null;
    }

    public String getResizingPanelId() {
        return resizingPanelId;
    }

    public ResizeEdge getResizingEdge() {
        return resizingEdge;
    }
}
