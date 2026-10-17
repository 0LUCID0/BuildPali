package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * 패널 스크롤 관리 클래스
 *
 * 책임:
 * - 패널별 가로/세로 스크롤 오프셋 변수 보유 및 관리
 * - 마우스 휠 스크롤 감지 및 변위 적용
 * - 스크롤바 드래그 핸들러 위임
 */
@Environment(EnvType.CLIENT)
public final class PanelScrollManager {

    private final DockablePanel panel;
    private final PanelScrollbarDragHandler dragHandler;

    // 패널별 스크롤 오프셋
    public int inventoryScrollX = 0;
    public int inventoryScrollY = 0;
    public int creativeScrollX = 0;
    public int creativeScrollY = 0;
    public int nbtEditorScrollX = 0;
    public int nbtEditorScrollY = 0;
    public int recipeViewerScrollX = 0;
    public int recipeViewerScrollY = 0;
    public int entityManagerScrollX = 0;
    public int entityManagerScrollY = 0;
    public int monitoringScrollX = 0;
    public int monitoringScrollY = 0;

    // 크리에이티브 도구 패널들의 스크롤
    public int creativeToolScrollX = 0;
    public int creativeToolScrollY = 0;

    // 스크롤바 드래그 상태 (하위 호환성 유지)
    public boolean isDraggingScrollbar = false;
    public boolean isDraggingVertical = false;
    public int dragStartX = 0;
    public int dragStartY = 0;
    public int dragStartScrollX = 0;
    public int dragStartScrollY = 0;

    public PanelScrollManager(DockablePanel panel) {
        this.panel = panel;
        this.dragHandler = new PanelScrollbarDragHandler(panel, this);
    }

    /**
     * 스크롤 처리
     */
    public boolean handleScroll(double mouseX, double mouseY, double scrollDelta, boolean isShiftPressed) {
        if (!panel.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        int scrollAmount = (int) (scrollDelta * 10);

        if (isShiftPressed) {
            return handleHorizontalScroll(scrollAmount);
        } else {
            return handleVerticalScroll(scrollAmount);
        }
    }

    /**
     * 세로 스크롤 처리
     */
    private boolean handleVerticalScroll(int scrollAmount) {
        int maxScrollY = PanelScrollGeometry.computeMaxScrollY(panel);
        if (maxScrollY <= 0) {
            return false;
        }

        int current = getCurrentScrollY();
        int updated = Math.max(0, Math.min(maxScrollY, current - scrollAmount));
        if (updated != current) {
            applyScrollOffset(updated, getCurrentScrollX());
            return true;
        }
        return false;
    }

    /**
     * 가로 스크롤 처리
     */
    private boolean handleHorizontalScroll(int scrollAmount) {
        int maxScrollX = PanelScrollGeometry.computeMaxScrollX(panel);
        if (maxScrollX <= 0) {
            return false;
        }

        int current = getCurrentScrollX();
        int updated = Math.max(0, Math.min(maxScrollX, current - scrollAmount));
        if (updated != current) {
            applyScrollOffset(getCurrentScrollY(), updated);
            return true;
        }
        return false;
    }

    /**
     * 스크롤바 클릭 처리
     */
    public boolean handleScrollbarClick(double mouseX, double mouseY) {
        return dragHandler.handleScrollbarClick(mouseX, mouseY);
    }

    /**
     * 스크롤바 드래그 처리
     */
    public void handleScrollbarDrag(double mouseX, double mouseY) {
        dragHandler.handleScrollbarDrag(mouseX, mouseY);
    }

    /**
     * 스크롤바 드래그 종료
     */
    public void handleScrollbarRelease() {
        dragHandler.handleScrollbarRelease();
    }

    public int getCurrentScrollY() {
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        return switch (panelType) {
            case INVENTORY -> inventoryScrollY;
            case CREATIVE -> creativeScrollY;
            case NBT_EDITOR -> nbtEditorScrollY;
            case RECIPE_VIEWER -> recipeViewerScrollY;
            case ENTITY_MANAGER -> entityManagerScrollY;
            case MONITORING -> monitoringScrollY;
            case BLOCK_HISTORY, BLOCK_STATE_INSPECTOR, BLOCK_VIEWPORT_3D, GRADIENT_BUILDER,
                 PALETTE_MANAGER, COLOR_FILTER, CUSTOM_COLLECTION, PROPERTY_FILTER -> creativeToolScrollY;
            default -> 0;
        };
    }

    public int getCurrentScrollX() {
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        return switch (panelType) {
            case INVENTORY -> inventoryScrollX;
            case CREATIVE -> creativeScrollX;
            case NBT_EDITOR -> nbtEditorScrollX;
            case RECIPE_VIEWER -> recipeViewerScrollX;
            case ENTITY_MANAGER -> entityManagerScrollX;
            case MONITORING -> monitoringScrollX;
            default -> 0;
        };
    }

    public void applyScrollOffset(int scrollY, int scrollX) {
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY -> {
                inventoryScrollY = scrollY;
                inventoryScrollX = scrollX;
            }
            case CREATIVE -> {
                creativeScrollY = scrollY;
                creativeScrollX = scrollX;
            }
            case NBT_EDITOR -> {
                nbtEditorScrollY = scrollY;
                nbtEditorScrollX = scrollX;
            }
            case RECIPE_VIEWER -> {
                recipeViewerScrollY = scrollY;
                recipeViewerScrollX = scrollX;
            }
            case ENTITY_MANAGER -> {
                entityManagerScrollY = scrollY;
                entityManagerScrollX = scrollX;
            }
            case MONITORING -> {
                monitoringScrollY = scrollY;
                monitoringScrollX = scrollX;
            }
            case BLOCK_HISTORY, BLOCK_STATE_INSPECTOR, BLOCK_VIEWPORT_3D, GRADIENT_BUILDER,
                 PALETTE_MANAGER, COLOR_FILTER, CUSTOM_COLLECTION, PROPERTY_FILTER -> {
                creativeToolScrollY = scrollY;
                creativeToolScrollX = scrollX;
            }
            default -> {}
        }
    }
}
