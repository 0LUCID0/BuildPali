package dev.buildpali.gui.platform.fabric.v1_21_1.client.layout;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;

/**
 * 슬롯 위치 계산 유틸리티
 * 책임: 인벤토리 슬롯의 화면 좌표 계산 (중앙 정렬 지원)
 */
public class SlotPositionCalculator {

    private static final int SLOT_SIZE = GuiLayoutConstants.SLOT_SIZE;
    private static final int SLOT_SPACING = GuiLayoutConstants.SLOT_SPACING;
    private static final int INVENTORY_CONTENT_HEIGHT = 220;  // DockablePanel과 동일

    /**
     * 슬롯 인덱스로부터 화면 좌표 계산 (중앙 정렬 적용)
     *
     * @param slotIndex 슬롯 인덱스 (0-41)
     * @param panel 인벤토리 패널
     * @return [x, y] 좌표 배열, 또는 null
     */
    public static int[] getSlotScreenPosition(int slotIndex, DockablePanel panel) {
        if (panel == null) {
            return null;
        }

        // DockablePanel.getSmartContentY와 정확히 동일한 로직
        int viewportY = panel.y;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int scrollY = panel.getInventoryScrollY(); // 패널의 스크롤 값 사용

        // 스마트 Y 좌표 계산 (중앙 정렬 또는 스크롤)
        int contentY;
        if (INVENTORY_CONTENT_HEIGHT <= viewportHeight) {
            // 중앙 정렬
            int verticalPadding = (viewportHeight - INVENTORY_CONTENT_HEIGHT) / 2;
            contentY = viewportY + verticalPadding;
        } else {
            // 스크롤 적용
            contentY = viewportY - scrollY;
        }

        // 컨텐츠 시작 위치
        int startX = panel.x + 5;
        int startY = contentY + 5;

        // 핫바 위치 계산 (PanelContentRenderer와 동일)
        int adjustedStartY = startY + 98;  // "핫바" 텍스트 위치
        int hotbarY = adjustedStartY + 12; // 실제 핫바 슬롯 시작

        // 핫바 슬롯 (0-8)
        if (slotIndex >= 0 && slotIndex <= 8) {
            int slotX = startX + (slotIndex * (SLOT_SIZE + SLOT_SPACING));
            return new int[] {slotX, hotbarY};
        }

        // 인벤토리 슬롯 (9-35)
        if (slotIndex >= 9 && slotIndex <= 35) {
            int invY = hotbarY + SLOT_SIZE + 9;     // "인벤토리" 텍스트 위치
            int invContentY = invY + 12;            // 실제 인벤토리 슬롯 시작
            int index = slotIndex - 9;
            int row = index / 9;
            int col = index % 9;
            int slotX = startX + (col * (SLOT_SIZE + SLOT_SPACING));
            int slotY = invContentY + (row * (SLOT_SIZE + SLOT_SPACING));
            return new int[] {slotX, slotY};
        }

        // 마네킹 관련 슬롯 계산
        int inventoryStartX = startX;  // 이미 panel.x + 5임
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + SLOT_SPACING)) + (SLOT_SIZE / 2);
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = startY + 65;  // PanelContentRenderer: startY + 70이지만 startY가 다름

        // 방어구 슬롯 (36-39)
        if (slotIndex >= 36 && slotIndex <= 39) {
            int rightArmorX = mannequinX + 45;
            int armorStartY = mannequinY - 55;
            int armorIndex = 39 - slotIndex;
            int slotY = armorStartY + (armorIndex * (SLOT_SIZE + 3));
            return new int[] {rightArmorX, slotY};
        }

        // 왼손 슬롯 (40)
        if (slotIndex == 40) {
            int leftOffhandX = mannequinX - 63;
            int offhandY = mannequinY - 25;
            return new int[] {leftOffhandX, offhandY};
        }

        // 삭제 슬롯 (41)
        if (slotIndex == 41) {
            int deleteX = mannequinX - (SLOT_SIZE / 2);
            int deleteY = mannequinY + 15;
            return new int[] {deleteX, deleteY};
        }

        return null;
    }
}

