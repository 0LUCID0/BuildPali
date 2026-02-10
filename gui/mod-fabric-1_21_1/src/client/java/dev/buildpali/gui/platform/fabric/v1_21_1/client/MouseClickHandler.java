package dev.buildpali.gui.platform.fabric.v1_21_1.client;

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
        String[] menus = {"도구", "창", "설정"};

        for (int i = 0; i < menus.length; i++) {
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
                                        int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                        int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                        int width, int height,
                                        GuiStateManager stateManager) {
        // 좌측 탭
        if (leftTabManager != null && mouseY >= TOOLBAR_HEIGHT && mouseY < TOOLBAR_HEIGHT + TAB_BAR_HEIGHT) {
            if (mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH) {
                if (leftTabManager.handleTabClick(mouseX, mouseY, 0, TOOLBAR_HEIGHT, LEFT_PANEL_WIDTH)) {
                    return true;
                }
                if (leftTabManager.startTabDrag(mouseX, mouseY, 0, TOOLBAR_HEIGHT, LEFT_PANEL_WIDTH)) {
                    stateManager.isDraggingTab = true;
                    stateManager.draggedTabManager = leftTabManager;
                    stateManager.draggedTabIndex = leftTabManager.getDraggedTabIndex();
                    return true;
                }
            }
        }

        // 좌측 상단 탭
        if (leftTopTabManager != null && !leftTopTabManager.getTabs().isEmpty() &&
            mouseY >= TOOLBAR_HEIGHT && mouseY < TOOLBAR_HEIGHT + TAB_BAR_HEIGHT) {
            if (mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH) {
                if (leftTopTabManager.handleTabClick(mouseX, mouseY, 0, TOOLBAR_HEIGHT, LEFT_PANEL_WIDTH)) {
                    return true;
                }
            }
        }

        // 좌측 하단 탭
        if (leftBottomTabManager != null && !leftBottomTabManager.getTabs().isEmpty()) {
            int panelStartY = TOOLBAR_HEIGHT + TAB_BAR_HEIGHT;
            int availableHeight = height - panelStartY - 1;
            DockablePanel anyTopPanel = leftTopTabManager.getActivePanel();
            float splitRatio = (anyTopPanel != null) ? anyTopPanel.splitRatio : 0.5f;
            int topHeight = (int)(availableHeight * splitRatio);
            int bottomTabY = panelStartY + topHeight;

            if (mouseY >= bottomTabY && mouseY < bottomTabY + TAB_BAR_HEIGHT) {
                if (mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH) {
                    if (leftBottomTabManager.handleTabClick(mouseX, mouseY, 0, bottomTabY, LEFT_PANEL_WIDTH)) {
                        return true;
                    }
                }
            }
        }

        // 우측 탭
        if (rightTabManager != null && mouseY >= TOOLBAR_HEIGHT && mouseY < TOOLBAR_HEIGHT + TAB_BAR_HEIGHT) {
            int rightTabX = width - RIGHT_PANEL_WIDTH;
            if (mouseX >= rightTabX && mouseX < width) {
                if (rightTabManager.handleTabClick(mouseX, mouseY, rightTabX, TOOLBAR_HEIGHT, RIGHT_PANEL_WIDTH)) {
                    return true;
                }
                if (rightTabManager.startTabDrag(mouseX, mouseY, rightTabX, TOOLBAR_HEIGHT, RIGHT_PANEL_WIDTH)) {
                    stateManager.isDraggingTab = true;
                    stateManager.draggedTabManager = rightTabManager;
                    stateManager.draggedTabIndex = rightTabManager.getDraggedTabIndex();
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

        // 더블클릭 감지
        long currentTime = System.currentTimeMillis();
        if (currentTime - stateManager.lastClickSlotTime < 300 && stateManager.lastClickSlotIndex == clickedSlot) {
            InventoryClickHandler.handleCollectItems(client.player, clickedSlot);
            stateManager.lastClickSlotTime = 0;
            stateManager.lastClickSlotIndex = -1;
            return true;
        }

        // 일반 클릭
        stateManager.lastClickSlotTime = currentTime;
        stateManager.lastClickSlotIndex = clickedSlot;

        if (clickedSlot != 41) {
            InventoryClickHandler.setFocusedSlot(clickedSlot);
        }

        // 우클릭 시 개수 선택 드래그 시작
        if (isRightClick) {
            ItemStack slotStack = client.player.getInventory().getStack(clickedSlot);
            if (stateManager.dragState.isEmpty() && !slotStack.isEmpty()) {
                stateManager.isSelectingCount = true;
                stateManager.dragStartX = (int)mouseX;
                stateManager.dragStartSlot = clickedSlot;
                stateManager.selectedCount = slotStack.getCount();
                if (lockMouseCallback != null) {
                    lockMouseCallback.run();
                }
                LOGGER.info("Started count selection: {} items", stateManager.selectedCount);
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
        if (panel == null || panel.panelType != DockablePanel.PanelType.INVENTORY) {
            return false;
        }

        int inventoryStartX = panel.x + 10;
        int SLOT_SIZE = 18;
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + 4)) + SLOT_SIZE / 2;
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = panel.y + 75;

        // 마네킹 몸체 영역
        if (mouseX >= mannequinX - 15 && mouseX < mannequinX + 25 &&
            mouseY >= mannequinY - 40 && mouseY < mannequinY + 15) {
            stateManager.isDraggingMannequin = true;
            stateManager.lastDragMouseX = mouseX;
            if (lockMouseCallback != null) {
                lockMouseCallback.run();
            }
            LOGGER.info("Started dragging mannequin");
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

