package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.docking.DockingSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EventBatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.InputLatencyMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.MemoryProfiler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.RenderingPerformanceMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.SlotPositionCalculator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.TabDragHandler;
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
    private dev.buildpali.gui.platform.fabric.v1_21_1.client.menu.MenuHandler menuHandler;

    /**
     * owo-lib 메인 화면과 함께 사용할 때
     * 툴바 배경과 탭바를 owo-lib가 이미 그리므로 건너뜀.
     */
    private boolean skipChrome = false;

    public void setSkipChrome(boolean skip) { this.skipChrome = skip; }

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
     * 0. 메뉴 바 (최우선 - 항상 최상단 고정)
     * 1. 툴바 (배경)
     * 2. 줌 뷰포트 (중앙 영역)
     * 3. 정보 패널 (줌 정보)
     * 4. 도킹된 패널 (인벤토리, 크리에이티브 등) - Scissor로 메뉴 바 침범 방지
     * 5. 플로팅 패널 (Z-order에 따라)
     * 6. 드래그 중인 아이템
     * 7. UI 오버레이 (개수 선택, 분할 미리보기)
     * 8. 컨텍스트 메뉴 (최상위)
     *
     * 주의: 메뉴 바는 텍스트 배칭 때문에 가장 먼저 렌더링해야 함!
     */
    public void dispatch(DrawContext context, int mouseX, int mouseY, float delta,
                         GuiStateManager stateManager,
                         TabManager[] tabManagers,
                         DockablePanel inventoryPanel) {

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

        // 3. TabManager 정보 미리 가져오기 (중앙 뷰포트 계산용)
        TabManager left = tabManagers != null && tabManagers.length > 0 ? tabManagers[0] : null;
        TabManager leftTop = tabManagers != null && tabManagers.length > 1 ? tabManagers[1] : null;
        TabManager leftBottom = tabManagers != null && tabManagers.length > 2 ? tabManagers[2] : null;
        TabManager right = tabManagers != null && tabManagers.length > 3 ? tabManagers[3] : null;
        TabManager rightTop = tabManagers != null && tabManagers.length > 4 ? tabManagers[4] : null;
        TabManager rightBottom = tabManagers != null && tabManagers.length > 5 ? tabManagers[5] : null;

        // 4. 중앙 뷰포트 계산 (실제 패널 존재 여부에 따라 동적으로)
        boolean hasLeftPanel = (left != null && !left.getTabs().isEmpty()) ||
                              (leftTop != null && !leftTop.getTabs().isEmpty()) ||
                              (leftBottom != null && !leftBottom.getTabs().isEmpty());
        boolean hasRightPanel = (right != null && !right.getTabs().isEmpty()) ||
                               (rightTop != null && !rightTop.getTabs().isEmpty()) ||
                               (rightBottom != null && !rightBottom.getTabs().isEmpty());

        int centerX = hasLeftPanel ? GuiLayoutConstants.LEFT_PANEL_WIDTH : 0;
        int centerY = GuiLayoutConstants.TOOLBAR_HEIGHT;
        int rightOffset = hasRightPanel ? GuiLayoutConstants.RIGHT_PANEL_WIDTH : 0;
        int centerWidth = screenWidth - centerX - rightOffset;
        int centerHeight = screenHeight - GuiLayoutConstants.TOOLBAR_HEIGHT;

        // === Z-order Layer 0: 메뉴 바 (최우선 - 텍스트 배칭 문제 해결) ===
        renderMenuBar(context, stateManager, mouseX, mouseY);

        // === Z-order Layer 1: 툴바 (배경) ===
        renderToolbar(context);

        // === Z-order Layer 2: 줌 뷰포트 ===
        if (stateManager.zoom > 1.0f) {
            ZoomRenderer.renderZoomViewport(context, client, stateManager.zoom,
                    mouseX, mouseY, centerX, centerY, centerWidth, centerHeight);
        }

        // === Z-order Layer 3: 정보 패널 ===
        renderInfoPanel(context, centerX, stateManager);

        // 7. PanelContentRenderer에 GuiStateManager 설정 (마네킹 렌더링용)
        PanelContentRenderer.setStateManager(stateManager);

        // === Z-order Layer 4: 도킹된 패널 (Scissor로 메뉴 바 침범 방지) ===
        renderDockedPanels(context, mouseX, mouseY, delta, stateManager, tabManagers,
                          left, leftTop, leftBottom, right, rightTop, rightBottom);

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

    private void renderToolbar(DrawContext context) {
        if (skipChrome) return; // owo-lib가 처리
        context.fill(0, 0, screenWidth, GuiLayoutConstants.TOOLBAR_HEIGHT,
                    UIThemeManager.getColor("background"));
        context.fill(0, GuiLayoutConstants.TOOLBAR_HEIGHT - 1, screenWidth,
                    GuiLayoutConstants.TOOLBAR_HEIGHT, UIThemeManager.getColor("border"));
    }

    /**
     * 도킹된 패널 렌더링 (LEFT, RIGHT, SPLIT)
     */
    private void renderDockedPanels(DrawContext context, int mouseX, int mouseY, float delta,
                                    GuiStateManager stateManager, TabManager[] tabManagers,
                                    TabManager left, TabManager leftTop, TabManager leftBottom,
                                    TabManager right, TabManager rightTop, TabManager rightBottom) {
        // 탭을 메뉴 바로 아래에 배치 (겹치지 않음)
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT;
        int availableHeight = screenHeight - panelStartY;


        // 좌측/우측 각각 탭이 있는지 확인
        boolean hasLeftSplitTabs = (leftTop != null && !leftTop.getTabs().isEmpty()) ||
            (leftBottom != null && !leftBottom.getTabs().isEmpty());
        boolean hasRightSplitTabs = (rightTop != null && !rightTop.getTabs().isEmpty()) ||
            (rightBottom != null && !rightBottom.getTabs().isEmpty());

        // === 좌측 렌더링 ===
        if (!hasLeftSplitTabs) {
            // 분할 탭이 없을 때: 전체 패널 렌더링
            renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                left, 0, GuiLayoutConstants.LEFT_PANEL_WIDTH, availableHeight,
                0, panelStartY, GuiLayoutConstants.LEFT_PANEL_WIDTH, availableHeight);
        } else {
            // 분할 탭이 있을 때
            boolean hasLeftTop = leftTop != null && !leftTop.getTabs().isEmpty();
            boolean hasLeftBottom = leftBottom != null && !leftBottom.getTabs().isEmpty();

            if (hasLeftTop && hasLeftBottom) {
                // 상하 모두 있을 때: 비율대로 분할
                float splitRatio = 0.5f;
                DockablePanel leftTopPanel = leftTop.getActivePanel();
                if (leftTopPanel != null) {
                    splitRatio = leftTopPanel.splitRatio;
                } else {
                    DockablePanel leftBottomPanel = leftBottom.getActivePanel();
                    if (leftBottomPanel != null) {
                        splitRatio = leftBottomPanel.splitRatio;
                    }
                }

                int topHeight = (int)(availableHeight * splitRatio);
                int bottomHeight = availableHeight - topHeight;

                renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                    leftTop, 3, GuiLayoutConstants.LEFT_PANEL_WIDTH, topHeight,
                    0, panelStartY, GuiLayoutConstants.LEFT_PANEL_WIDTH, topHeight);

                renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                    leftBottom, 4, GuiLayoutConstants.LEFT_PANEL_WIDTH, bottomHeight,
                    0, panelStartY + topHeight, GuiLayoutConstants.LEFT_PANEL_WIDTH, bottomHeight);
            } else if (hasLeftTop && !hasLeftBottom) {
                // 상단만 있을 때: 전체 높이 사용 (좌측 전체로 확장)
                renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                    leftTop, 0, GuiLayoutConstants.LEFT_PANEL_WIDTH, availableHeight,
                    0, panelStartY, GuiLayoutConstants.LEFT_PANEL_WIDTH, availableHeight);
            } else if (!hasLeftTop && hasLeftBottom) {
                // 하단만 있을 때: 전체 높이 사용 (좌측 전체로 확장)
                renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                    leftBottom, 0, GuiLayoutConstants.LEFT_PANEL_WIDTH, availableHeight,
                    0, panelStartY, GuiLayoutConstants.LEFT_PANEL_WIDTH, availableHeight);
            }
        }

        // === 우측 렌더링 ===
        if (!hasRightSplitTabs) {
            // 분할 탭이 없을 때: 전체 패널 렌더링
            renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                right, 1, GuiLayoutConstants.RIGHT_PANEL_WIDTH, availableHeight,
                screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                GuiLayoutConstants.RIGHT_PANEL_WIDTH, availableHeight);
        } else {
            // 분할 탭이 있을 때
            boolean hasRightTop = rightTop != null && !rightTop.getTabs().isEmpty();
            boolean hasRightBottom = rightBottom != null && !rightBottom.getTabs().isEmpty();

            if (hasRightTop && hasRightBottom) {
                // 상하 모두 있을 때: 비율대로 분할
                float splitRatio = 0.5f;
                DockablePanel rightTopPanel = rightTop.getActivePanel();
                if (rightTopPanel != null) {
                    splitRatio = rightTopPanel.splitRatio;
                } else {
                    DockablePanel rightBottomPanel = rightBottom.getActivePanel();
                    if (rightBottomPanel != null) {
                        splitRatio = rightBottomPanel.splitRatio;
                    }
                }

                int topHeight = (int)(availableHeight * splitRatio);
                int bottomHeight = availableHeight - topHeight;

                renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                    rightTop, 5, GuiLayoutConstants.RIGHT_PANEL_WIDTH, topHeight,
                    screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, topHeight);

                renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                    rightBottom, 6, GuiLayoutConstants.RIGHT_PANEL_WIDTH, bottomHeight,
                    screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY + topHeight,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, bottomHeight);
            } else if (hasRightTop && !hasRightBottom) {
                // 상단만 있을 때: 전체 높이 사용 (우측 전체로 확장)
                renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                    rightTop, 1, GuiLayoutConstants.RIGHT_PANEL_WIDTH, availableHeight,
                    screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, availableHeight);
            } else if (!hasRightTop && hasRightBottom) {
                // 하단만 있을 때: 전체 높이 사용 (우측 전체로 확장)
                renderDockedPanel(context, mouseX, mouseY, delta, stateManager,
                    rightBottom, 1, GuiLayoutConstants.RIGHT_PANEL_WIDTH, availableHeight,
                    screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, availableHeight);
            }
        }

        // 탭 드래그 중인 경우 도킹 가능한 영역(Drop Target Zone) 하이라이트 표시
        if (stateManager.isDraggingTab && stateManager.draggedTabManager != null) {
            int sw = screenWidth;
            int sh = screenHeight;
            TabDragHandler dragHandler = new TabDragHandler(stateManager, sw, sh,
                GuiLayoutConstants.TOOLBAR_HEIGHT, GuiLayoutConstants.TAB_BAR_HEIGHT,
                GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH);
            
            int targetZone = dragHandler.getDragTargetZone(mouseX, mouseY, leftTop, leftBottom, rightTop, rightBottom);
            if (targetZone != -1) {
                int hx = 0, hy = 0, hw = 0, hh = 0;
                int topH = (int)(availableHeight * 0.5f);
                DockablePanel topLPanel = leftTop != null ? leftTop.getActivePanel() : null;
                if (topLPanel != null) topH = (int)(availableHeight * topLPanel.splitRatio);
                
                int topRH = (int)(availableHeight * 0.5f);
                DockablePanel topRPanel = rightTop != null ? rightTop.getActivePanel() : null;
                if (topRPanel != null) topRH = (int)(availableHeight * topRPanel.splitRatio);

                switch (targetZone) {
                    case 0: // LEFT_TOP
                        hx = 0; hy = panelStartY; hw = GuiLayoutConstants.LEFT_PANEL_WIDTH; hh = topH;
                        break;
                    case 1: // LEFT_BOTTOM
                        hx = 0; hy = panelStartY + topH; hw = GuiLayoutConstants.LEFT_PANEL_WIDTH; hh = availableHeight - topH;
                        break;
                    case 2: // LEFT_SINGLE
                        hx = 0; hy = panelStartY; hw = GuiLayoutConstants.LEFT_PANEL_WIDTH; hh = availableHeight;
                        break;
                    case 3: // RIGHT_TOP
                        hx = sw - GuiLayoutConstants.RIGHT_PANEL_WIDTH; hy = panelStartY; hw = GuiLayoutConstants.RIGHT_PANEL_WIDTH; hh = topRH;
                        break;
                    case 4: // RIGHT_BOTTOM
                        hx = sw - GuiLayoutConstants.RIGHT_PANEL_WIDTH; hy = panelStartY + topRH; hw = GuiLayoutConstants.RIGHT_PANEL_WIDTH; hh = availableHeight - topRH;
                        break;
                    case 5: // RIGHT_SINGLE
                        hx = sw - GuiLayoutConstants.RIGHT_PANEL_WIDTH; hy = panelStartY; hw = GuiLayoutConstants.RIGHT_PANEL_WIDTH; hh = availableHeight;
                        break;
                }

                if (hw > 0 && hh > 0) {
                    // 반투명 파란색 하이라이트 (0x5533B5E5)
                    context.fill(hx, hy, hx + hw, hy + hh, 0x5533B5E5);
                    // 테두리선 그리기
                    context.fill(hx, hy, hx + hw, hy + 1, 0xFF33B5E5);
                    context.fill(hx, hy + hh - 1, hx + hw, hy + hh, 0xFF33B5E5);
                    context.fill(hx, hy, hx + 1, hy + hh, 0xFF33B5E5);
                    context.fill(hx + hw - 1, hy, hx + hw, hy + hh, 0xFF33B5E5);
                }
            }
        }
    }

    /**
     * 단일 도킹 패널 렌더링
     */
    private void renderDockedPanel(DrawContext context, int mouseX, int mouseY, float delta,
                                   GuiStateManager stateManager,
                                   TabManager tabManager, int dockMode, int panelWidth, int panelHeight,
                                   int x, int y, int width, int height) {
        if (tabManager == null) return;

        // 탭 바 렌더링 — skipChrome 시 owo-lib가 이미 그리므로 건너뜀
        if (!skipChrome) {
            tabManager.renderTabs(context, x, y, width, textRenderer, mouseX, mouseY);
        }

        // 활성 패널 렌더링
        DockablePanel activePanel = tabManager.getActivePanel();
        if (activePanel != null) {
            activePanel.dockMode = dockMode;
            activePanel.x = x;
            activePanel.y = y + GuiLayoutConstants.TAB_BAR_HEIGHT;
            activePanel.width = width;
            activePanel.height = height - GuiLayoutConstants.TAB_BAR_HEIGHT;

            activePanel.render(context, mouseX, mouseY, textRenderer,
                screenWidth, screenHeight,
                GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                GuiLayoutConstants.TOOLBAR_HEIGHT);
        }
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
        int bgColor = UIThemeManager.getColor("surface");
        int borderColor = UIThemeManager.getColor("border");
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, bgColor);

        // 타이틀 바
        int titleBgColor = UIThemeManager.getColor("primary");
        boolean titleHovered = mouseX >= panelX && mouseX < panelX + panelWidth - 20 &&
                              mouseY >= panelY && mouseY < panelY + TITLE_BAR_HEIGHT;
        context.fill(panelX, panelY, panelX + panelWidth, panelY + TITLE_BAR_HEIGHT,
                    titleHovered ? 0xFF4A90E2 : titleBgColor);

        // 타이틀 텍스트
        TabManager.Tab activeTab = null;
        int activeIdx = panelState.tabManager.getActiveTabIndex();
        if (activeIdx >= 0 && activeIdx < panelState.tabManager.getTabs().size()) {
            activeTab = panelState.tabManager.getTabs().get(activeIdx);
        }
        String title = activeTab != null ? activeTab.name : panelState.panelId;
        context.drawTextWithShadow(textRenderer, title, panelX + 5, panelY + 8, 0xFFFFFFFF);

        // 닫기 버튼 (X)
        int closeX = panelX + panelWidth - 18;
        int closeY = panelY + 3;
        boolean closeHovered = mouseX >= closeX && mouseX < closeX + 16 &&
                              mouseY >= closeY && mouseY < closeY + 16;
        int closeColor = closeHovered ? 0xFFFF6B6B : 0xFF888888;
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
        int handleColor = UIThemeManager.getColor("border");
        int hoverColor = UIThemeManager.getColor("primary");
        context.fill(handleX, handleY, panelX + panelWidth, panelY + panelHeight,
                    resizeHovered ? hoverColor : handleColor);
    }

    private void renderInfoPanel(DrawContext context, int centerX, GuiStateManager stateManager) {
        int infoY = screenHeight - 15;
        ZoomRenderer.renderZoomInfo(context, textRenderer, stateManager.zoom, centerX, infoY);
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

    private void renderMenuBar(DrawContext context, GuiStateManager stateManager,
                               int mouseX, int mouseY) {
        // ========== Scissor 해제: 메뉴가 최상위 레이어로 렌더링되도록 보장 ==========
        // 혹시 이전 렌더링에서 scissor가 활성화되어 있을 수 있으므로 명시적으로 해제
        try {
            context.disableScissor();
        } catch (Exception ignored) {
            // scissor가 이미 비활성화되어 있을 수 있음
        }

        if (menuHandler == null) {
            menuHandler = new dev.buildpali.gui.platform.fabric.v1_21_1.client.menu.MenuHandler(stateManager);
        }
        menuHandler.renderMenuBar(context, mouseX, mouseY, textRenderer, screenWidth);
    }
}
