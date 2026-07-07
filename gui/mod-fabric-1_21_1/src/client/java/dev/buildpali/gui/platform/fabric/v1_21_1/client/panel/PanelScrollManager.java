package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * 패널 스크롤 관리 클래스
 *
 * 책임:
 * - 패널별 가로/세로 스크롤 오프셋 변수 보유 및 관리
 * - 마우스 휠 스크롤 감지 및 변위 적용
 * - 스크롤바 영역 클릭 및 드래그 제어
 */
@Environment(EnvType.CLIENT)
public class PanelScrollManager {

    private final DockablePanel panel;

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

    // 스크롤바 드래그 상태
    public boolean isDraggingScrollbar = false;
    public boolean isDraggingVertical = false; // true: 세로, false: 가로
    public int dragStartX = 0;
    public int dragStartY = 0;
    public int dragStartScrollX = 0;
    public int dragStartScrollY = 0;

    public PanelScrollManager(DockablePanel panel) {
        this.panel = panel;
    }

    /**
     * 스크롤 처리
     */
    public boolean handleScroll(double mouseX, double mouseY, double scrollDelta, boolean isShiftPressed) {
        if (!panel.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        int scrollAmount = (int)(scrollDelta * 10);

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
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY:
                return handleInventoryScroll(scrollAmount);
            case CREATIVE:
                return handleCreativeScroll(scrollAmount);
            case NBT_EDITOR:
                return handleNBTEditorScroll(scrollAmount);
            case RECIPE_VIEWER:
                return handleRecipeViewerScroll(scrollAmount);
            case ENTITY_MANAGER:
                return handleEntityManagerScroll(scrollAmount);
            case MONITORING:
                return handleMonitoringScroll(scrollAmount);
            case PROPERTIES:
                return false;
            case BLOCK_HISTORY:
            case BLOCK_STATE_INSPECTOR:
            case BLOCK_VIEWPORT_3D:
            case GRADIENT_BUILDER:
            case PALETTE_MANAGER:
            case COLOR_FILTER:
            case CUSTOM_COLLECTION:
            case PROPERTY_FILTER:
                return handleCreativeToolScroll(scrollAmount);
            case SHAPE:
            case SELECTION:
            case CLIPBOARD:
            case HISTORY:
            case TERRAIN:
            case IO:
            case AI:
            case SETTINGS:
                return handleWorldEditorScroll(scrollAmount);
            default:
                return false;
        }
    }

    /**
     * 가로 스크롤 처리
     */
    private boolean handleHorizontalScroll(int scrollAmount) {
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int maxScrollX = 0;

        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY:
                maxScrollX = Math.max(0, DockablePanel.INVENTORY_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    inventoryScrollX = Math.max(0, Math.min(maxScrollX, inventoryScrollX - scrollAmount));
                    return true;
                }
                break;
            case CREATIVE:
                maxScrollX = Math.max(0, DockablePanel.CREATIVE_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    creativeScrollX = Math.max(0, Math.min(maxScrollX, creativeScrollX - scrollAmount));
                    return true;
                }
                break;
            case NBT_EDITOR:
                maxScrollX = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    nbtEditorScrollX = Math.max(0, Math.min(maxScrollX, nbtEditorScrollX - scrollAmount));
                    return true;
                }
                break;
            case RECIPE_VIEWER:
                maxScrollX = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    recipeViewerScrollX = Math.max(0, Math.min(maxScrollX, recipeViewerScrollX - scrollAmount));
                    return true;
                }
                break;
            case ENTITY_MANAGER:
                maxScrollX = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    entityManagerScrollX = Math.max(0, Math.min(maxScrollX, entityManagerScrollX - scrollAmount));
                    return true;
                }
                break;
            case MONITORING:
                maxScrollX = Math.max(0, DockablePanel.MONITORING_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    monitoringScrollX = Math.max(0, Math.min(maxScrollX, monitoringScrollX - scrollAmount));
                    return true;
                }
                break;
            default:
                return false;
        }

        return false;
    }

    private boolean handleInventoryScroll(int scrollAmount) {
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, DockablePanel.INVENTORY_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            inventoryScrollY = Math.max(0, Math.min(maxScrollY, inventoryScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleCreativeScroll(int scrollAmount) {
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, DockablePanel.CREATIVE_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            creativeScrollY = Math.max(0, Math.min(maxScrollY, creativeScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleNBTEditorScroll(int scrollAmount) {
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            nbtEditorScrollY = Math.max(0, Math.min(maxScrollY, nbtEditorScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleRecipeViewerScroll(int scrollAmount) {
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            recipeViewerScrollY = Math.max(0, Math.min(maxScrollY, recipeViewerScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleEntityManagerScroll(int scrollAmount) {
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            entityManagerScrollY = Math.max(0, Math.min(maxScrollY, entityManagerScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleMonitoringScroll(int scrollAmount) {
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, DockablePanel.MONITORING_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            monitoringScrollY = Math.max(0, Math.min(maxScrollY, monitoringScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleCreativeToolScroll(int scrollAmount) {
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, DockablePanel.CREATIVE_TOOL_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            creativeToolScrollY = Math.max(0, Math.min(maxScrollY, creativeToolScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleWorldEditorScroll(int scrollAmount) {
        WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
        int contentH = panel.getWorldEditorContentHeight();
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, contentH - viewportHeight);
        if (maxScrollY > 0) {
            state.scrollY = Math.max(0, Math.min(maxScrollY, state.scrollY - scrollAmount));
            return true;
        }
        return false;
    }

    /**
     * 스크롤바 클릭 처리
     */
    public boolean handleScrollbarClick(double mouseX, double mouseY) {
        if (!panel.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        int maxScrollY;
        int maxScrollX;
        int currentScrollY;
        int currentScrollX;

        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY:
                maxScrollY = Math.max(0, DockablePanel.INVENTORY_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.INVENTORY_CONTENT_WIDTH - viewportWidth);
                currentScrollY = inventoryScrollY;
                currentScrollX = inventoryScrollX;
                break;
            case CREATIVE:
                maxScrollY = Math.max(0, DockablePanel.CREATIVE_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.CREATIVE_CONTENT_WIDTH - viewportWidth);
                currentScrollY = creativeScrollY;
                currentScrollX = creativeScrollX;
                break;
            case NBT_EDITOR:
                maxScrollY = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_WIDTH - viewportWidth);
                currentScrollY = nbtEditorScrollY;
                currentScrollX = nbtEditorScrollX;
                break;
            case RECIPE_VIEWER:
                maxScrollY = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);
                currentScrollY = recipeViewerScrollY;
                currentScrollX = recipeViewerScrollX;
                break;
            case ENTITY_MANAGER:
                maxScrollY = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);
                currentScrollY = entityManagerScrollY;
                currentScrollX = entityManagerScrollX;
                break;
            case MONITORING:
                maxScrollY = Math.max(0, DockablePanel.MONITORING_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.MONITORING_CONTENT_WIDTH - viewportWidth);
                currentScrollY = monitoringScrollY;
                currentScrollX = monitoringScrollX;
                break;
            default:
                return false;
        }

        // 세로 스크롤바 클릭 체크
        int newScrollY = ViewportRenderer.handleVerticalScrollbarClick(
            mouseX, mouseY, panel.x, panel.y, panel.width, panel.height, currentScrollY, maxScrollY);

        if (newScrollY >= 0) {
            isDraggingScrollbar = true;
            isDraggingVertical = true;
            dragStartX = (int)mouseX;
            dragStartY = (int)mouseY;
            dragStartScrollY = newScrollY;
            applyScrollOffset(newScrollY, currentScrollX);
            return true;
        }

        // 가로 스크롤바 클릭 체크
        int newScrollX = ViewportRenderer.handleHorizontalScrollbarClick(
            mouseX, mouseY, panel.x, panel.y, panel.width, panel.height, currentScrollX, maxScrollX);

        if (newScrollX >= 0) {
            isDraggingScrollbar = true;
            isDraggingVertical = false;
            dragStartX = (int)mouseX;
            dragStartY = (int)mouseY;
            dragStartScrollX = newScrollX;
            applyScrollOffset(currentScrollY, newScrollX);
            return true;
        }

        return false;
    }

    /**
     * 스크롤바 드래그 처리
     */
    public void handleScrollbarDrag(double mouseX, double mouseY) {
        if (!isDraggingScrollbar) {
            return;
        }

        int maxScrollY;
        int maxScrollX;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY:
                maxScrollY = Math.max(0, DockablePanel.INVENTORY_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.INVENTORY_CONTENT_WIDTH - viewportWidth);
                break;
            case CREATIVE:
                maxScrollY = Math.max(0, DockablePanel.CREATIVE_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.CREATIVE_CONTENT_WIDTH - viewportWidth);
                break;
            case NBT_EDITOR:
                maxScrollY = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_WIDTH - viewportWidth);
                break;
            case RECIPE_VIEWER:
                maxScrollY = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);
                break;
            case ENTITY_MANAGER:
                maxScrollY = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);
                break;
            case MONITORING:
                maxScrollY = Math.max(0, DockablePanel.MONITORING_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, DockablePanel.MONITORING_CONTENT_WIDTH - viewportWidth);
                break;
            default:
                return;
        }

        if (isDraggingVertical) {
            int newScrollY = ViewportRenderer.handleVerticalScrollbarDrag(
                mouseY, panel.y, panel.height, maxScrollY, dragStartY, dragStartScrollY);
            applyScrollOffset(newScrollY, getCurrentScrollX());
        } else {
            int newScrollX = ViewportRenderer.handleHorizontalScrollbarDrag(
                mouseX, panel.width, maxScrollX, dragStartX, dragStartScrollX);
            applyScrollOffset(getCurrentScrollY(), newScrollX);
        }
    }

    /**
     * 스크롤바 드래그 종료
     */
    public void handleScrollbarRelease() {
        isDraggingScrollbar = false;
    }

    public int getCurrentScrollY() {
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY: return inventoryScrollY;
            case CREATIVE: return creativeScrollY;
            case NBT_EDITOR: return nbtEditorScrollY;
            case RECIPE_VIEWER: return recipeViewerScrollY;
            case ENTITY_MANAGER: return entityManagerScrollY;
            case MONITORING: return monitoringScrollY;
            default: return 0;
        }
    }

    public int getCurrentScrollX() {
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY: return inventoryScrollX;
            case CREATIVE: return creativeScrollX;
            case NBT_EDITOR: return nbtEditorScrollX;
            case RECIPE_VIEWER: return recipeViewerScrollX;
            case ENTITY_MANAGER: return entityManagerScrollX;
            case MONITORING: return monitoringScrollX;
            default: return 0;
        }
    }

    public void applyScrollOffset(int scrollY, int scrollX) {
        DockablePanel.PanelType panelType = panel.isCreativeBehavior() ? DockablePanel.PanelType.CREATIVE : panel.panelType;
        switch (panelType) {
            case INVENTORY:
                inventoryScrollY = scrollY;
                inventoryScrollX = scrollX;
                break;
            case CREATIVE:
                creativeScrollY = scrollY;
                creativeScrollX = scrollX;
                break;
            case NBT_EDITOR:
                nbtEditorScrollY = scrollY;
                nbtEditorScrollX = scrollX;
                break;
            case RECIPE_VIEWER:
                recipeViewerScrollY = scrollY;
                recipeViewerScrollX = scrollX;
                break;
            case ENTITY_MANAGER:
                entityManagerScrollY = scrollY;
                entityManagerScrollX = scrollX;
                break;
            case MONITORING:
                monitoringScrollY = scrollY;
                monitoringScrollX = scrollX;
                break;
        }
    }
}
