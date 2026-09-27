package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Handles scrollbar click, drag, and release events for a DockablePanel.
 */
@Environment(EnvType.CLIENT)
public class PanelScrollbarDragHandler {

    private final DockablePanel panel;
    private final PanelScrollManager scrollManager;

    public boolean isDraggingScrollbar = false;
    public boolean isDraggingVertical = false; // true: 세로, false: 가로
    public int dragStartX = 0;
    public int dragStartY = 0;
    public int dragStartScrollX = 0;
    public int dragStartScrollY = 0;

    public PanelScrollbarDragHandler(DockablePanel panel, PanelScrollManager scrollManager) {
        this.panel = panel;
        this.scrollManager = scrollManager;
    }

    public boolean handleScrollbarClick(double mouseX, double mouseY) {
        if (!panel.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        int maxScrollY = PanelScrollGeometry.computeMaxScrollY(panel);
        int maxScrollX = PanelScrollGeometry.computeMaxScrollX(panel);
        int currentScrollY = scrollManager.getCurrentScrollY();
        int currentScrollX = scrollManager.getCurrentScrollX();

        // 세로 스크롤바 클릭 체크
        int newScrollY = ViewportRenderer.handleVerticalScrollbarClick(
            mouseX, mouseY, panel.x, panel.y, panel.width, panel.height, currentScrollY, maxScrollY);

        if (newScrollY >= 0) {
            isDraggingScrollbar = true;
            isDraggingVertical = true;
            dragStartX = (int) mouseX;
            dragStartY = (int) mouseY;
            dragStartScrollY = newScrollY;
            scrollManager.applyScrollOffset(newScrollY, currentScrollX);
            syncToManager();
            return true;
        }

        // 가로 스크롤바 클릭 체크
        int newScrollX = ViewportRenderer.handleHorizontalScrollbarClick(
            mouseX, mouseY, panel.x, panel.y, panel.width, panel.height, currentScrollX, maxScrollX);

        if (newScrollX >= 0) {
            isDraggingScrollbar = true;
            isDraggingVertical = false;
            dragStartX = (int) mouseX;
            dragStartY = (int) mouseY;
            dragStartScrollX = newScrollX;
            scrollManager.applyScrollOffset(currentScrollY, newScrollX);
            syncToManager();
            return true;
        }

        return false;
    }

    public void handleScrollbarDrag(double mouseX, double mouseY) {
        if (!isDraggingScrollbar) {
            return;
        }

        int maxScrollY = PanelScrollGeometry.computeMaxScrollY(panel);
        int maxScrollX = PanelScrollGeometry.computeMaxScrollX(panel);

        if (isDraggingVertical) {
            int newScrollY = ViewportRenderer.handleVerticalScrollbarDrag(
                mouseY, panel.y, panel.height, maxScrollY, dragStartY, dragStartScrollY);
            scrollManager.applyScrollOffset(newScrollY, scrollManager.getCurrentScrollX());
        } else {
            int newScrollX = ViewportRenderer.handleHorizontalScrollbarDrag(
                mouseX, panel.width, maxScrollX, dragStartX, dragStartScrollX);
            scrollManager.applyScrollOffset(scrollManager.getCurrentScrollY(), newScrollX);
        }
        syncToManager();
    }

    public void handleScrollbarRelease() {
        isDraggingScrollbar = false;
        syncToManager();
    }

    private void syncToManager() {
        scrollManager.isDraggingScrollbar = this.isDraggingScrollbar;
        scrollManager.isDraggingVertical = this.isDraggingVertical;
        scrollManager.dragStartX = this.dragStartX;
        scrollManager.dragStartY = this.dragStartY;
        scrollManager.dragStartScrollX = this.dragStartScrollX;
        scrollManager.dragStartScrollY = this.dragStartScrollY;
    }
}
