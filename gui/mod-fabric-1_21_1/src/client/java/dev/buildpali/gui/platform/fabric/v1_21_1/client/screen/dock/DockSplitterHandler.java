package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;


import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * 도크 스플리터 드래그 리사이징 및 화면 폭 맞춤 크기 계산 전담 핸들러.
 */
@Environment(EnvType.CLIENT)
public class DockSplitterHandler {

    public enum DraggingSplitter { NONE, LEFT, RIGHT }

    private DraggingSplitter draggingSplitter = DraggingSplitter.NONE;

    public DraggingSplitter getDraggingSplitter() {
        return draggingSplitter;
    }

    public boolean isDragging() {
        return draggingSplitter != DraggingSplitter.NONE;
    }

    /**
     * 마우스 클릭 시 스플리터 영역(±6px) 여부를 판정하여 드래그를 개시합니다.
     */
    public boolean handleMouseClick(double mouseX, double mouseY, int button, int screenWidth, BuildPaliActivitySidebar sidebar) {
        if (button == 0 && sidebar != null) {
            int leftSplitterX = sidebar.getLeftReservedWidth();
            if (!sidebar.isLeftDockCollapsed() && Math.abs(mouseX - leftSplitterX) <= 6) {
                draggingSplitter = DraggingSplitter.LEFT;
                return true;
            }
            int rightSplitterX = screenWidth - sidebar.getRightReservedWidth();
            if (!sidebar.isRightDockCollapsed() && Math.abs(mouseX - rightSplitterX) <= 6) {
                draggingSplitter = DraggingSplitter.RIGHT;
                return true;
            }
        }
        return false;
    }

    /**
     * 마우스 드래그 중인 스플리터의 새 폭을 계산하여 사이드바에 반영합니다.
     */
    public boolean handleMouseDrag(double mouseX, double mouseY, int button, int screenWidth, BuildPaliActivitySidebar sidebar) {
        if (draggingSplitter == DraggingSplitter.LEFT && sidebar != null) {
            int newWidth = (int) mouseX - sidebar.getLeftActivityWidth();
            sidebar.setLeftDockWidth(newWidth);
            return true;
        } else if (draggingSplitter == DraggingSplitter.RIGHT && sidebar != null) {
            int newWidth = screenWidth - (int) mouseX - sidebar.getRightActivityWidth();
            sidebar.setRightDockWidth(newWidth);
            return true;
        }
        return false;
    }

    /**
     * 마우스 릴리즈 시 드래그 상태를 해제합니다.
     */
    public boolean handleMouseRelease(int button) {
        if (draggingSplitter != DraggingSplitter.NONE) {
            draggingSplitter = DraggingSplitter.NONE;
            return true;
        }
        return false;
    }

    /**
     * 화면 폭에 맞추어 독 폭을 축소하고 중앙 뷰포트의 폭을 계산하여 갱신합니다.
     */
    public void updateBodyLayoutWidths(FlowLayout centerViewportContainer, BuildPaliActivitySidebar sidebar, int screenWidth) {
        if (centerViewportContainer == null || sidebar == null) return;
        sidebar.fitToScreenWidth(screenWidth);
        int centerWidth = Math.max(0, screenWidth - sidebar.getLeftReservedWidth() - sidebar.getRightReservedWidth());
        centerViewportContainer.sizing(Sizing.fixed(centerWidth), Sizing.fill());
    }
}
