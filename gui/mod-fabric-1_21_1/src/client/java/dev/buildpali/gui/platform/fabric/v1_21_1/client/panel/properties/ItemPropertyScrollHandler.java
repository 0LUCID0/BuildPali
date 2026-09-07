package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.minecraft.client.gui.screen.Screen;

/**
 * 아이템 속성 패널 스크롤 핸들러 (ItemPropertyScrollHandler)
 * 책임: 속성 패널의 가로/세로 뷰포트 스크롤 오프셋 계산, 마우스 휠, 스크롤바 드래그 전담
 */
public class ItemPropertyScrollHandler {

    private int scrollOffsetY = 0;
    private int scrollOffsetX = 0;
    private int maxScrollOffsetY = 0;
    private int maxScrollOffsetX = 0;

    private boolean isDraggingScrollBarY = false;
    private boolean isDraggingScrollBarX = false;
    private int scrollBarDragStartY = 0;
    private int scrollBarDragStartX = 0;
    private int scrollBarDragStartOffsetY = 0;
    private int scrollBarDragStartOffsetX = 0;

    public void reset() {
        scrollOffsetY = 0;
        scrollOffsetX = 0;
        maxScrollOffsetY = 0;
        maxScrollOffsetX = 0;
        isDraggingScrollBarY = false;
        isDraggingScrollBarX = false;
    }

    public void updateMaxScroll(int totalContentWidth, int totalContentHeight, int viewportWidth, int viewportHeight) {
        maxScrollOffsetY = Math.max(0, totalContentHeight - viewportHeight);
        maxScrollOffsetX = Math.max(0, totalContentWidth - viewportWidth);

        scrollOffsetY = Math.max(0, Math.min(scrollOffsetY, maxScrollOffsetY));
        scrollOffsetX = Math.max(0, Math.min(scrollOffsetX, maxScrollOffsetX));
    }

    public boolean handleScrollbarClicks(double mouseX, double mouseY, int panelX, int panelY, int panelWidth, int panelHeight) {
        // 세로 스크롤바 클릭 처리
        int newScrollY = ViewportRenderer.handleVerticalScrollbarClick(
            mouseX, mouseY, panelX, panelY + ViewportRenderer.TITLE_HEIGHT, panelWidth,
            panelHeight - ViewportRenderer.TITLE_HEIGHT, scrollOffsetY, maxScrollOffsetY);
        if (newScrollY >= 0) {
            isDraggingScrollBarY = true;
            scrollBarDragStartY = (int) mouseY;
            scrollBarDragStartOffsetY = scrollOffsetY;
            scrollOffsetY = newScrollY;
            return true;
        }

        // 가로 스크롤바 클릭 처리
        int newScrollX = ViewportRenderer.handleHorizontalScrollbarClick(
            mouseX, mouseY, panelX, panelY, panelWidth, panelHeight, scrollOffsetX, maxScrollOffsetX);
        if (newScrollX >= 0) {
            isDraggingScrollBarX = true;
            scrollBarDragStartX = (int) mouseX;
            scrollBarDragStartOffsetX = scrollOffsetX;
            scrollOffsetX = newScrollX;
            return true;
        }

        return false;
    }

    public boolean handleMouseDrag(double mouseX, double mouseY, int panelWidth, int panelHeight) {
        // 세로 스크롤 바 드래그
        if (isDraggingScrollBarY) {
            int scrollBarHeight = panelHeight - 75;
            int dragDelta = (int) mouseY - scrollBarDragStartY;

            int totalContentHeight = scrollBarHeight + maxScrollOffsetY;
            float handleRatio = (float) scrollBarHeight / totalContentHeight;
            int handleHeight = Math.max(20, (int) (scrollBarHeight * handleRatio));
            int maxHandleY = scrollBarHeight - handleHeight;

            if (maxHandleY > 0) {
                float dragRatio = (float) dragDelta / maxHandleY;
                scrollOffsetY = scrollBarDragStartOffsetY + (int) (maxScrollOffsetY * dragRatio);
                scrollOffsetY = Math.max(0, Math.min(scrollOffsetY, maxScrollOffsetY));
            }
            return true;
        }

        // 가로 스크롤 바 드래그
        if (isDraggingScrollBarX) {
            int scrollBarWidth = panelWidth - 20;
            int dragDelta = (int) mouseX - scrollBarDragStartX;

            int visibleWidth = panelWidth - 40;
            int totalContentWidth = visibleWidth + maxScrollOffsetX;
            float handleRatio = (float) scrollBarWidth / totalContentWidth;
            int handleWidth = Math.max(20, (int) (scrollBarWidth * handleRatio));
            int maxHandleX = scrollBarWidth - handleWidth;

            if (maxHandleX > 0) {
                float dragRatio = (float) dragDelta / maxHandleX;
                scrollOffsetX = scrollBarDragStartOffsetX + (int) (maxScrollOffsetX * dragRatio);
                scrollOffsetX = Math.max(0, Math.min(scrollOffsetX, maxScrollOffsetX));
            }
            return true;
        }

        return false;
    }

    public boolean handleMouseRelease(int button) {
        if (button == 0) {
            if (isDraggingScrollBarY || isDraggingScrollBarX) {
                isDraggingScrollBarY = false;
                isDraggingScrollBarX = false;
                return true;
            }
        }
        return false;
    }

    public boolean handleScroll(double mouseX, double mouseY, double amount, int panelX, int panelY, int panelWidth, int panelHeight) {
        if (mouseX >= panelX && mouseX < panelX + panelWidth &&
            mouseY >= panelY && mouseY < panelY + panelHeight) {

            boolean isShiftPressed = Screen.hasShiftDown();

            if (isShiftPressed && maxScrollOffsetX > 0) {
                scrollOffsetX -= (int) (amount * 20);
                if (scrollOffsetX < 0) scrollOffsetX = 0;
                if (scrollOffsetX > maxScrollOffsetX) scrollOffsetX = maxScrollOffsetX;
            } else {
                scrollOffsetY -= (int) (amount * 20);
                if (scrollOffsetY < 0) scrollOffsetY = 0;
                if (maxScrollOffsetY > 0 && scrollOffsetY > maxScrollOffsetY) {
                    scrollOffsetY = maxScrollOffsetY;
                }
            }
            return true;
        }
        return false;
    }

    public int getScrollOffsetY() { return scrollOffsetY; }
    public int getScrollOffsetX() { return scrollOffsetX; }
    public int getMaxScrollOffsetY() { return maxScrollOffsetY; }
    public int getMaxScrollOffsetX() { return maxScrollOffsetX; }
    public void setScrollOffsetY(int y) { this.scrollOffsetY = y; }
}
