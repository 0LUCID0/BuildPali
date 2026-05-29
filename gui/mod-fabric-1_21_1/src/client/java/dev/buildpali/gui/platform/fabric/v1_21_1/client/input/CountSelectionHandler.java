package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 인벤토리에서 아이템 개수를 선택하는 기능을 담당하는 모듈
 * 우클릭 드래그로 개수를 선택
 */
public class CountSelectionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-count-selection");

    /**
     * 개수 선택 시작
     */
    public static void startCountSelection(GuiStateManager stateManager, int mouseX, int itemStackCount, int maxCount) {
        stateManager.isSelectingCount = true;
        stateManager.dragStartX = mouseX;
        stateManager.selectedCount = itemStackCount;
        LOGGER.info("Started count selection: {} / max: {}", itemStackCount, maxCount);
    }

    /**
     * 개수 선택 업데이트
     * 마우스 X 위치에 따라 개수를 동적으로 계산
     */
    public static void updateCountSelection(GuiStateManager stateManager, int currentMouseX, int itemStackCount, int maxCount) {
        if (!stateManager.isSelectingCount) {
            return;
        }

        // 드래그 거리 계산 (10픽셀 = 1개)
        int dragDistance = currentMouseX - stateManager.dragStartX;
        int pixelsPerItem = 10;

        // 선택한 개수 계산
        int selectedCount = itemStackCount - (dragDistance / pixelsPerItem);
        selectedCount = Math.max(1, Math.min(selectedCount, maxCount));

        stateManager.selectedCount = selectedCount;
        LOGGER.debug("Count selection updated: {} items (drag distance: {} px)", selectedCount, dragDistance);
    }

    /**
     * 개수 선택 종료 - 선택한 개수로 아이템 분할
     */
    public static void endCountSelection(GuiStateManager stateManager, ItemStack slotStack) {
        if (!stateManager.isSelectingCount) {
            return;
        }

        stateManager.isSelectingCount = false;

        if (slotStack.isEmpty()) {
            LOGGER.warn("Attempted to select count from empty slot");
            return;
        }

        // 선택한 개수만큼 슬롯에서 분할하여 드래그 스택으로 옮기기
        ItemStack dragStack = slotStack.copy();
        dragStack.setCount(stateManager.selectedCount);
        stateManager.dragState.set(dragStack);

        // 슬롯에서 선택한 개수 제거
        slotStack.decrement(stateManager.selectedCount);

        LOGGER.info("Ended count selection: {} items picked up", stateManager.selectedCount);
    }

    /**
     * 개수 선택 취소
     */
    public static void cancelCountSelection(GuiStateManager stateManager) {
        if (!stateManager.isSelectingCount) {
            return;
        }

        stateManager.isSelectingCount = false;
        stateManager.selectedCount = 0;
        stateManager.dragStartX = 0;

        LOGGER.debug("Count selection cancelled");
    }

    /**
     * 개수 선택 화면 표시
     * 선택된 개수를 시각적으로 표시
     */
    public static int getSelectedCountForDisplay(GuiStateManager stateManager, int defaultCount) {
        if (stateManager.isSelectingCount) {
            return stateManager.selectedCount;
        }
        return defaultCount;
    }

    /**
     * 개수 선택 드래그 거리 계산
     */
    public static int calculateDragDistance(int startX, int currentX) {
        return currentX - startX;
    }

    /**
     * 개수 선택 진행률 계산 (0.0 ~ 1.0)
     */
    public static float getSelectionProgress(GuiStateManager stateManager, ItemStack slotStack) {
        if (!stateManager.isSelectingCount || slotStack.isEmpty()) {
            return 0.0f;
        }

        int maxCount = slotStack.getMaxCount();
        return (float) stateManager.selectedCount / maxCount;
    }

    /**
     * 유효한 개수 선택 상태 확인
     */
    public static boolean isValidCountSelection(GuiStateManager stateManager, ItemStack slotStack) {
        return stateManager.isSelectingCount &&
               !slotStack.isEmpty() &&
               stateManager.selectedCount > 0 &&
               stateManager.selectedCount <= slotStack.getMaxCount();
    }
}
