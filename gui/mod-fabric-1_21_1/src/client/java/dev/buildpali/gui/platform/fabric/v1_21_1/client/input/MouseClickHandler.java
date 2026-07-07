package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.menu.MenuHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 마우스 클릭 이벤트 처리 전담 모듈
 */
public class MouseClickHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-mouse-click");

    /**
     * 메뉴 바 클릭 처리
     */
    public static boolean handleMenuBarClick(double mouseX, double mouseY, GuiStateManager stateManager,
                                            MenuHandler menuHandler) {
        int menuX = 10;
        int menuY = 10;
        int menuSpacing = 80;

        for (int i = 0; i < 3; i++) {
            int mx = menuX + (i * menuSpacing);
            if (mouseX >= mx && mouseX < mx + 70 && mouseY >= menuY && mouseY < menuY + 20) {
                stateManager.openedMenuIndex = (stateManager.openedMenuIndex == i) ? -1 : i;
                return true;
            }
        }

        // 드롭다운 메뉴 클릭
        if (stateManager.openedMenuIndex != -1) {
            int itemClicked = menuHandler.getDropdownMenuClickedItem(mouseX, mouseY, stateManager.openedMenuIndex);
            if (itemClicked != -1) {
                return true; // 메뉴 아이템 클릭 처리는 외부에서
            }
            // 메뉴 외부 클릭 시 닫기
            menuHandler.closeMenu();
        }

        return false;
    }

    /**
     * 탭 클릭 처리
     */
    public static boolean handleTabClick(double mouseX, double mouseY,
                                        TabManager leftTabManager, TabManager rightTabManager,
                                        TabManager leftTopTabManager, TabManager leftBottomTabManager,
                                        TabManager rightTopTabManager, TabManager rightBottomTabManager,
                                        int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                        int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                        int width, int height,
                                        GuiStateManager stateManager) {
        // 탭이 TOOLBAR_HEIGHT부터 렌더링됨 (GuiRenderDispatcher와 일치)
        int panelStartY = TOOLBAR_HEIGHT;

        // 좌측/우측 분할 탭 확인
        boolean hasLeftSplitTabs = (leftTopTabManager != null && !leftTopTabManager.getTabs().isEmpty()) ||
            (leftBottomTabManager != null && !leftBottomTabManager.getTabs().isEmpty());

        // === 좌측 탭 처리 ===
        if (!hasLeftSplitTabs) {
            // 분할 없음: leftTabManager가 panelStartY에 렌더링됨
            if (leftTabManager != null && mouseY >= panelStartY && mouseY < panelStartY + TAB_BAR_HEIGHT) {
                if (mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH) {
                    if (leftTabManager.handleTabClick(mouseX, mouseY, 0, panelStartY, LEFT_PANEL_WIDTH)) {
                        return true;
                    }
                    if (leftTabManager.startTabDrag(mouseX, mouseY, 0, panelStartY, LEFT_PANEL_WIDTH)) {
                        stateManager.isDraggingTab = true;
                        stateManager.draggedTabManager = leftTabManager;
                        stateManager.draggedTabIndex = leftTabManager.getDraggedTabIndex();
                        return true;
                    }
                }
            }
        } else {
            // 분할 있음: leftTop 또는 leftBottom이 렌더링됨
            boolean hasLeftTop = leftTopTabManager != null && !leftTopTabManager.getTabs().isEmpty();
            boolean hasLeftBottom = leftBottomTabManager != null && !leftBottomTabManager.getTabs().isEmpty();

            if (hasLeftTop) {
                // 좌측 상단 탭 (항상 panelStartY에 렌더링됨)
                int leftTopTabY = panelStartY;
                if (mouseY >= leftTopTabY && mouseY < leftTopTabY + TAB_BAR_HEIGHT &&
                    mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH) {
                    if (leftTopTabManager.handleTabClick(mouseX, mouseY, 0, leftTopTabY, LEFT_PANEL_WIDTH)) {
                        return true;
                    }
                    if (leftTopTabManager.startTabDrag(mouseX, mouseY, 0, leftTopTabY, LEFT_PANEL_WIDTH)) {
                        stateManager.isDraggingTab = true;
                        stateManager.draggedTabManager = leftTopTabManager;
                        stateManager.draggedTabIndex = leftTopTabManager.getDraggedTabIndex();
                        return true;
                    }
                }
            }

            if (hasLeftBottom) {
                // 좌측 하단 탭
                int availableHeight = height - panelStartY - 1;
                DockablePanel anyTopPanel = leftTopTabManager != null ? leftTopTabManager.getActivePanel() : null;
                float splitRatio = (anyTopPanel != null) ? anyTopPanel.splitRatio : 0.5f;
                int topHeight = hasLeftTop ? (int)(availableHeight * splitRatio) : 0;
                int bottomTabY = panelStartY + topHeight;

                if (mouseY >= bottomTabY && mouseY < bottomTabY + TAB_BAR_HEIGHT &&
                    mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH) {
                    if (leftBottomTabManager.handleTabClick(mouseX, mouseY, 0, bottomTabY, LEFT_PANEL_WIDTH)) {
                        return true;
                    }
                    if (leftBottomTabManager.startTabDrag(mouseX, mouseY, 0, bottomTabY, LEFT_PANEL_WIDTH)) {
                        stateManager.isDraggingTab = true;
                        stateManager.draggedTabManager = leftBottomTabManager;
                        stateManager.draggedTabIndex = leftBottomTabManager.getDraggedTabIndex();
                        return true;
                    }
                }
            }
        }

        // 우측 탭 (기본) - split이 없을 때
        int rightTabX = width - RIGHT_PANEL_WIDTH;
        boolean hasRightSplit = (rightTopTabManager != null && !rightTopTabManager.getTabs().isEmpty()) ||
            (rightBottomTabManager != null && !rightBottomTabManager.getTabs().isEmpty());

        if (!hasRightSplit && rightTabManager != null && mouseY >= panelStartY && mouseY < panelStartY + TAB_BAR_HEIGHT) {
            if (mouseX >= rightTabX && mouseX < width) {
                if (rightTabManager.handleTabClick(mouseX, mouseY, rightTabX, panelStartY, RIGHT_PANEL_WIDTH)) {
                    return true;
                }
                if (rightTabManager.startTabDrag(mouseX, mouseY, rightTabX, panelStartY, RIGHT_PANEL_WIDTH)) {
                    stateManager.isDraggingTab = true;
                    stateManager.draggedTabManager = rightTabManager;
                    stateManager.draggedTabIndex = rightTabManager.getDraggedTabIndex();
                    return true;
                }
            }
        }

        // 우측 상단 탭 (분할 모드)
        if (hasRightSplit && mouseY >= panelStartY && mouseY < panelStartY + TAB_BAR_HEIGHT) {
            if (mouseX >= rightTabX && mouseX < width) {
                TabManager topManager = (rightTopTabManager != null && !rightTopTabManager.getTabs().isEmpty())
                    ? rightTopTabManager : rightTabManager;
                if (topManager != null && !topManager.getTabs().isEmpty()) {
                    if (topManager.handleTabClick(mouseX, mouseY, rightTabX, panelStartY, RIGHT_PANEL_WIDTH)) {
                        return true;
                    }
                    if (topManager.startTabDrag(mouseX, mouseY, rightTabX, panelStartY, RIGHT_PANEL_WIDTH)) {
                        stateManager.isDraggingTab = true;
                        stateManager.draggedTabManager = topManager;
                        stateManager.draggedTabIndex = topManager.getDraggedTabIndex();
                        return true;
                    }
                }
            }
        }

        // 우측 하단 탭
        if (rightBottomTabManager != null && !rightBottomTabManager.getTabs().isEmpty()) {
            int availableHeight = height - panelStartY - 1;

            // 우측 상단 탭이 있는지 확인
            boolean hasRightTopTabs = (rightTopTabManager != null && !rightTopTabManager.getTabs().isEmpty()) ||
                (hasRightSplit && rightTabManager != null && !rightTabManager.getTabs().isEmpty());

            int bottomTabY;
            if (hasRightTopTabs) {
                // 상단 탭이 있을 때: 분할 비율 적용
                DockablePanel anyTopPanel = (rightTopTabManager != null && !rightTopTabManager.getTabs().isEmpty())
                    ? rightTopTabManager.getActivePanel()
                    : (rightTabManager != null ? rightTabManager.getActivePanel() : null);
                float splitRatio = (anyTopPanel != null) ? anyTopPanel.splitRatio : 0.5f;
                int topHeight = (int)(availableHeight * splitRatio);
                bottomTabY = panelStartY + topHeight;
            } else {
                // 하단 탭만 있을 때: panelStartY부터 시작
                bottomTabY = panelStartY;
            }

            if (mouseY >= bottomTabY && mouseY < bottomTabY + TAB_BAR_HEIGHT &&
                mouseX >= rightTabX && mouseX < width) {
                if (rightBottomTabManager.handleTabClick(mouseX, mouseY, rightTabX, bottomTabY, RIGHT_PANEL_WIDTH)) {
                    return true;
                }
                if (rightBottomTabManager.startTabDrag(mouseX, mouseY, rightTabX, bottomTabY, RIGHT_PANEL_WIDTH)) {
                    stateManager.isDraggingTab = true;
                    stateManager.draggedTabManager = rightBottomTabManager;
                    stateManager.draggedTabIndex = rightBottomTabManager.getDraggedTabIndex();
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * 인벤토리 슬롯 클릭 처리
     */
    public static boolean handleInventorySlotClick(DockablePanel panel, double mouseX, double mouseY,
                                                   boolean isRightClick, MinecraftClient client,
                                                   GuiStateManager stateManager,
                                                   Runnable lockMouseCallback) {
        if (panel == null || panel.panelType != DockablePanel.PanelType.INVENTORY ||
            client == null || client.player == null) {
            return false;
        }

        int clickedSlot = panel.getClickedSlot(mouseX, mouseY);
        if (clickedSlot == -1) {
            return false;
        }

        // 삭제칸 처리
        if (clickedSlot == 41) {
            if (isRightClick) {
                deleteOneFromHand(stateManager);
            } else {
                ItemStack draggedStack = stateManager.dragState.getStack();
                if (!draggedStack.isEmpty()) {
                    LOGGER.info("Deleted all dragged items: {} x{}",
                        draggedStack.getItem(), draggedStack.getCount());
                    stateManager.dragState.clear();
                }
            }
            return true;
        }

        // Shift+클릭: 빠른 이동
        if (Screen.hasShiftDown()) {
            InventoryClickHandler.handleQuickMove(client.player, clickedSlot);
            return true;
        }

        // 더블클릭 감지 (400ms 내에 같은 슬롯을 다시 클릭)
        long currentTime = System.currentTimeMillis();
        long timeSinceLastClick = currentTime - stateManager.lastClickSlotTime;

        // 더블클릭 조건: 좌클릭만 + 커서에 아이템이 있어야 함
        boolean isDoubleClick = (!isRightClick && // 좌클릭만
                                stateManager.lastClickSlotTime > 0 &&
                                timeSinceLastClick < 400 &&
                                stateManager.lastClickSlotIndex == clickedSlot &&
                                !stateManager.dragState.isEmpty()); // 커서에 아이템이 있어야 함

        if (isDoubleClick) {
            // 좌클릭 더블클릭 모으기 - 커서의 아이템과 같은 것을 수집
            ItemStack cursorItem = stateManager.dragState.getStack();

            // 1단계: 클릭한 슬롯은 이미 커서로 옮겼으므로 제외하고 수집
            InventoryClickHandler.handleCollectItemsFromCursorExcept(client.player, cursorItem, clickedSlot);

            // 2단계: 모은 아이템을 다시 원래 슬롯에 놓기
            client.player.getInventory().setStack(clickedSlot, cursorItem.copy());
            stateManager.dragState.clear();

            // 3단계: 남은 슬롯들도 병합 (더블클릭한 슬롯이 우선적으로 최대값을 채움!)
            InventoryClickHandler.consolidateSameItems(client.player, cursorItem, clickedSlot);

            LOGGER.info("Left double-click collected items: {} x{} → placed in slot {} and consolidated",
                       cursorItem.getItem(), cursorItem.getCount(), clickedSlot);

            // 더블클릭 상태를 장시간 리셋하여 연속 더블클릭 방지 (500ms)
            stateManager.lastClickSlotTime = currentTime + 500;
            stateManager.lastClickSlotIndex = -1;
            stateManager.isDoubleClickJustDetected = true; // 드래그 방지 플래그 설정
            return true;
        }

        // 일반 클릭 - 새로운 타이머 시작
        stateManager.lastClickSlotTime = currentTime;
        stateManager.lastClickSlotIndex = clickedSlot;

        // 포커싱은 Ctrl+클릭에서만 처리 (InventoryPanelClickHandler에서)

        // 우클릭 시 개수 선택 모드 시작 (스크롤로 조절)
        if (isRightClick) {
            ItemStack slotStack = client.player.getInventory().getStack(clickedSlot);
            if (stateManager.dragState.isEmpty() && !slotStack.isEmpty()) {
                stateManager.isSelectingCount = true;
                stateManager.dragStartSlot = clickedSlot;
                // 기본값을 전체 개수의 반으로 설정 (최소 1개)
                stateManager.selectedCount = Math.max(1, slotStack.getCount() / 2);
                LOGGER.info("Started count selection: {} items (half of {}), use scroll to adjust",
                           stateManager.selectedCount, slotStack.getCount());
                return true;
            }
        }

        InventoryClickHandler.handleSlotClick(client.player, clickedSlot, isRightClick,
            stateManager.dragState.getStack(), stateManager.dragState);
        return true;
    }

    /**
     * 마네킹 클릭/드래그 처리
     */
    public static boolean handleMannequinClick(DockablePanel panel, double mouseX, double mouseY,
                                              GuiStateManager stateManager, Runnable lockMouseCallback) {
        if (panel == null) {
            return false;
        }

        // 인벤토리 패널에서만 마네킹 클릭 활성화
        if (panel.panelType != DockablePanel.PanelType.INVENTORY) {
            return false;
        }

        int inventoryStartX = panel.x + 10;
        int SLOT_SIZE = 18;
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + 4)) + SLOT_SIZE / 2;
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = panel.y + 75;

        // 마네킹 몸체 영역 확인
        if (mouseX >= mannequinX - 20 && mouseX < mannequinX + 30 &&
            mouseY >= mannequinY - 50 && mouseY < mannequinY + 20) {

            // 마네킹 드래그 시작
            stateManager.isDraggingMannequin = true;
            stateManager.lastDragMouseX = mouseX;
            if (lockMouseCallback != null) {
                lockMouseCallback.run();
            }
            LOGGER.info("Started dragging mannequin at position ({}, {})", mannequinX, mannequinY);
            return true;
        }

        return false;
    }

    /**
     * 손 하나 제거
     */
    private static void deleteOneFromHand(GuiStateManager stateManager) {
        ItemStack draggedStack = stateManager.dragState.getStack();
        if (!draggedStack.isEmpty()) {
            draggedStack.decrement(1);
            if (draggedStack.isEmpty()) {
                stateManager.dragState.clear();
            }
            LOGGER.info("Deleted 1 item via right-click");
        }
    }
}

