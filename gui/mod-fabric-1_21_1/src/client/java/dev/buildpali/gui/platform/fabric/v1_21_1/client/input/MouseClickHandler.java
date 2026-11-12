package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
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
     * 탭 클릭 처리
     */
    public static boolean handleTabClick(double mouseX, double mouseY,
                                        TabManager leftTabManager, TabManager rightTabManager,
                                        int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                        int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                        int width, int height,
                                        GuiStateManager stateManager) {
        int panelStartY = TOOLBAR_HEIGHT;
        int rightTabX = width - RIGHT_PANEL_WIDTH;

        if (leftTabManager != null
            && mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH
            && mouseY >= panelStartY && mouseY < panelStartY + TAB_BAR_HEIGHT) {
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

        if (rightTabManager != null
            && mouseX >= rightTabX && mouseX < width
            && mouseY >= panelStartY && mouseY < panelStartY + TAB_BAR_HEIGHT) {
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
                    LOGGER.debug("Deleted all dragged items: {} x{}",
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

            LOGGER.debug("Left double-click collected items: {} x{} -> placed in slot {} and consolidated",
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
                LOGGER.debug("Started count selection: {} items (half of {}), use scroll to adjust",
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
            LOGGER.debug("Started dragging mannequin at position ({}, {})", mannequinX, mannequinY);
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
            LOGGER.debug("Deleted 1 item via right-click");
        }
    }
}
