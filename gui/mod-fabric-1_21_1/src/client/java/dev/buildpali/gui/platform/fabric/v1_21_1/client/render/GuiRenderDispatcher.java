package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.docking.DockingSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.EventBatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.InputLatencyMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.MemoryProfiler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.RenderingPerformanceMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.SlotPositionCalculator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.item.ItemStack;

/**
 * GUI 렌더링 디스패처
 * 책임: render() 메서드에서 각 렌더링 모듈 호출만 담당
 */
public class GuiRenderDispatcher {

    private final TextRenderer textRenderer;
    private final int screenWidth;
    private final int screenHeight;
    private final MinecraftClient client;

    public GuiRenderDispatcher(MinecraftClient client, TextRenderer textRenderer, int screenWidth, int screenHeight) {
        this.client = client;
        this.textRenderer = textRenderer;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    /**
     * 모든 렌더링 작업 조율
     *
     * Z-order (렌더링 순서 - 뒤에서 앞으로):
     * 1. 줌 뷰포트 (중앙 영역)
     * 2. 플로팅 패널 (Z-order에 따라)
     * 3. 드래그 중인 아이템
     * 4. UI 오버레이 (개수 선택, 분할 미리보기)
     * 5. 컨텍스트 메뉴 (최상위)
     *
     * 메뉴 바·툴바·정보 패널·도킹 패널은 owo-lib 메인 화면이 그린다(예전 chrome 경로는 2026-09-20 에 지웠다).
     */
    public void dispatch(DrawContext context, int mouseX, int mouseY, float delta,
                         GuiStateManager stateManager,
                         TabManager[] tabManagers,
                         DockablePanel inventoryPanel,
                         int leftActivityWidth,
                         int leftDockWidth,
                         int rightDockWidth,
                         int rightActivityWidth) {

        // 1. 성능 모니터링 시작
        RenderingPerformanceMonitor.startFrame();
        MemoryProfiler.update();
        EventBatcher.processBatch();

        // 2. inventoryPanel이 null이면 tabManagers에서 찾기
        DockablePanel actualInventoryPanel = inventoryPanel;
        if (actualInventoryPanel == null && tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                        actualInventoryPanel = panel;
                        break;
                    }
                }
            }
        }

        // 4. 중앙 뷰포트 계산 (좌/우 예약 폭 기반 단일 계산)
        ViewportBounds viewport = ViewportBounds.fromSidebarWidths(
            screenWidth, screenHeight, GuiLayoutConstants.TOOLBAR_HEIGHT,
            leftActivityWidth, leftDockWidth,
            rightDockWidth, rightActivityWidth
        );

        // === Z-order Layer 2: 줌 뷰포트 ===
        if (stateManager.zoom > 1.0f) {
            ZoomRenderer.renderZoomViewport(context, client, stateManager.zoom,
                    mouseX, mouseY, viewport.x, viewport.y, viewport.width, viewport.height);
        }

        // 7. PanelContentRenderer에 GuiStateManager 설정 (마네킹 렌더링용)
        PanelContentRenderer.setStateManager(stateManager);

        // === Z-order Layer 5: 플로팅 패널 ===
        renderFloatingPanels(context, mouseX, mouseY, delta, stateManager);

        // === Z-order Layer 6: 드래그 중인 아이템 ===
        renderDraggedItem(context, stateManager, mouseX, mouseY);

        // === Z-order Layer 7-8: UI 오버레이 + 컨텍스트 메뉴 ===
        renderUIOverlays(context, stateManager, mouseX, mouseY, actualInventoryPanel, tabManagers);

        // 13. 성능 모니터링 종료
        RenderingPerformanceMonitor.endFrame();
        InputLatencyMonitor.recordRender();
    }

    /**
     * 플로팅 패널 렌더링 (모든 플로팅 패널을 Z-order대로)
     */
    private void renderFloatingPanels(DrawContext context, int mouseX, int mouseY, float delta,
                                      GuiStateManager stateManager) {
        for (DockingSystem.FloatingPanelState panelState : stateManager.dockingSystem.getFloatingPanels()) {
            renderSingleFloatingPanel(context, mouseX, mouseY, delta, stateManager, panelState);
        }
    }

    /**
     * 단일 플로팅 패널 렌더링
     */
    private void renderSingleFloatingPanel(DrawContext context, int mouseX, int mouseY, float delta,
                                          GuiStateManager stateManager,
                                          DockingSystem.FloatingPanelState panelState) {
        if (panelState == null || panelState.tabManager == null) return;

        int panelX = panelState.x;
        int panelY = panelState.y;
        int panelWidth = panelState.width;
        int panelHeight = panelState.height;
        final int TITLE_BAR_HEIGHT = 25;

        // 패널 배경
        int bgColor = EditorStyle.get(EditorStyle.Token.SECTION_BG);
        int borderColor = EditorStyle.get(EditorStyle.Token.BORDER);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, bgColor);

        // 타이틀 바
        int titleBgColor = EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG);
        int titleHoverColor = EditorStyle.get(EditorStyle.Token.ACCENT);
        boolean titleHovered = mouseX >= panelX && mouseX < panelX + panelWidth - 20 &&
                              mouseY >= panelY && mouseY < panelY + TITLE_BAR_HEIGHT;
        int activeTitleBg = titleHovered ? titleHoverColor : titleBgColor;
        context.fill(panelX, panelY, panelX + panelWidth, panelY + TITLE_BAR_HEIGHT, activeTitleBg);

        // 타이틀 텍스트
        TabManager.Tab activeTab = null;
        int activeIdx = panelState.tabManager.getActiveTabIndex();
        if (activeIdx >= 0 && activeIdx < panelState.tabManager.getTabs().size()) {
            activeTab = panelState.tabManager.getTabs().get(activeIdx);
        }
        String title = activeTab != null ? activeTab.name : panelState.panelId;
        context.drawTextWithShadow(textRenderer, title, panelX + 5, panelY + 8, EditorStyle.contrastTextOn(activeTitleBg));

        // 닫기 버튼 (X)
        int closeX = panelX + panelWidth - 18;
        int closeY = panelY + 3;
        boolean closeHovered = mouseX >= closeX && mouseX < closeX + 16 &&
                              mouseY >= closeY && mouseY < closeY + 16;
        int closeColor = closeHovered ? EditorStyle.semanticDangerText() : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        context.drawCenteredTextWithShadow(textRenderer, "X", closeX + 8, closeY + 4, closeColor);

        // 탭 바
        int tabsY = panelY + TITLE_BAR_HEIGHT;
        panelState.tabManager.renderTabs(context, panelX, tabsY, panelWidth, textRenderer, mouseX, mouseY);

        // 패널 콘텐츠
        DockablePanel activePanel = panelState.tabManager.getActivePanel();
        if (activePanel != null) {
            activePanel.dockMode = DockingSystem.DOCK_FLOATING;
            activePanel.x = panelX;
            activePanel.y = tabsY + GuiLayoutConstants.TAB_BAR_HEIGHT;
            activePanel.width = panelWidth;
            activePanel.height = panelHeight - TITLE_BAR_HEIGHT - GuiLayoutConstants.TAB_BAR_HEIGHT;

            activePanel.render(context, mouseX, mouseY, textRenderer,
                screenWidth, screenHeight,
                GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                GuiLayoutConstants.TOOLBAR_HEIGHT);
        }

        // 테두리
        context.fill(panelX - 1, panelY - 1, panelX + panelWidth + 1, panelY + 1, borderColor);
        context.fill(panelX - 1, panelY + panelHeight - 1, panelX + panelWidth + 1, panelY + panelHeight, borderColor);
        context.fill(panelX - 1, panelY, panelX + 1, panelY + panelHeight, borderColor);
        context.fill(panelX + panelWidth - 1, panelY, panelX + panelWidth + 1, panelY + panelHeight, borderColor);

        // 리사이징 핸들 (우측 아래 모서리)
        final int RESIZE_EDGE = 5;
        int handleX = panelX + panelWidth - RESIZE_EDGE;
        int handleY = panelY + panelHeight - RESIZE_EDGE;
        boolean resizeHovered = mouseX >= handleX && mouseX < panelX + panelWidth &&
                               mouseY >= handleY && mouseY < panelY + panelHeight;
        int handleColor = EditorStyle.get(EditorStyle.Token.BORDER);
        int hoverColor = EditorStyle.get(EditorStyle.Token.ACCENT);
        context.fill(handleX, handleY, panelX + panelWidth, panelY + panelHeight,
                    resizeHovered ? hoverColor : handleColor);
    }

    private void renderDraggedItem(DrawContext context, GuiStateManager stateManager,
                                   int mouseX, int mouseY) {
        ItemStack displayStack = stateManager.dragState.getStack().copy();

        // 분할 드래그 중일 때 나머지만 표시
        if (stateManager.dragStartSlotForSplit != -1 && !stateManager.dragBackupStack.isEmpty()) {
            int totalItems = stateManager.dragBackupStack.getCount();
            int visitedSlots = stateManager.dragOriginalSlots.size();

            if (visitedSlots > 0) {
                int remainder;

                // 우클릭 드래그: 각 슬롯에 1개씩 배치
                if (stateManager.dragButton == 1) {
                    remainder = totalItems - Math.min(totalItems, visitedSlots);
                }
                // 좌클릭 드래그: 균등 분배
                else {
                    remainder = totalItems % visitedSlots;
                }

                if (remainder > 0) {
                    ItemStack remainingDisplay = stateManager.dragBackupStack.copy();
                    remainingDisplay.setCount(remainder);
                    displayStack = remainingDisplay;
                } else {
                    displayStack = ItemStack.EMPTY;
                }
            }
        }

        RenderingModule.renderDraggedItem(context, displayStack, mouseX, mouseY, textRenderer);
    }

    private void renderUIOverlays(DrawContext context, GuiStateManager stateManager,
                                  int mouseX, int mouseY, DockablePanel inventoryPanel,
                                  TabManager[] tabManagers) {
        // inventoryPanel이 null이면 tabManagers에서 찾기
        DockablePanel panelForRendering = inventoryPanel;
        if (panelForRendering == null && tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager == null) continue;
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    panelForRendering = panel;
                    break;
                }
            }
        }
        // 그래도 null이면 모든 탭을 훑어 INVENTORY 패널 찾기
        if (panelForRendering == null && tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager == null) continue;
                for (TabManager.Tab tab : manager.getTabs()) {
                    if (tab.panel != null && tab.panel.panelType == DockablePanel.PanelType.INVENTORY) {
                        panelForRendering = tab.panel;
                        break;
                    }
                }
                if (panelForRendering != null) break;
            }
        }

        // 개수 선택 UI
        if (stateManager.isSelectingCount) {
            int[] slotPos = SlotPositionCalculator.getSlotScreenPosition(
                    stateManager.dragStartSlot, panelForRendering);
            RenderingModule.renderCountSelection(context, stateManager.selectedCount,
                    stateManager.dragStartSlot, slotPos, mouseX, mouseY, textRenderer);
        }

        // 좌클릭/우클릭 분할 미리보기
        if (stateManager.dragStartSlotForSplit != -1 && stateManager.dragEndSlotForPreview != -1) {
            boolean isRightClick = stateManager.dragButton == 1;
            RenderingModule.renderDragSplitPreview(context, stateManager.dragState.getStack(),
                stateManager.dragStartSlotForSplit, stateManager.dragEndSlotForPreview,
                isRightClick,
                mouseX, mouseY, textRenderer);
        }

        // 컨텍스트 메뉴 (맨 마지막에 렌더링 - 최상위 레이어)
        ContextMenuRenderer.render(context, mouseX, mouseY, textRenderer);
    }

}
