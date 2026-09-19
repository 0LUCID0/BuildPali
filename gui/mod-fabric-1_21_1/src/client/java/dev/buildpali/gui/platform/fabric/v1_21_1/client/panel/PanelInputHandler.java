package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.integration.CommandBuilder;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * 패널 마우스 및 키보드 입력 핸들러
 *
 * 책임:
 * - 월드 에디터 및 속성 편집기 패널 마우스 클릭 처리
 * - 월드 에디터 패널의 텍스트 박스 입력/수정 키 처리 (Ctrl+A, C, V, X 및 방향키/백스페이스)
 * - 인벤토리/마네킹 슬롯 클릭 좌표 해석 및 슬롯 인덱스 반환
 */
@Environment(EnvType.CLIENT)
public class PanelInputHandler {

    private static final int SLOT_SIZE = 18;

    private final DockablePanel panel;
    private final PanelScrollManager scrollManager;

    public PanelInputHandler(DockablePanel panel, PanelScrollManager scrollManager) {
        this.panel = panel;
        this.scrollManager = scrollManager;
    }

    /**
     * 속성 패널 마우스 클릭 처리
     */
    public boolean handlePropertiesClick(double mouseX, double mouseY) {
        if (panel.panelType != DockablePanel.PanelType.PROPERTIES) {
            return false;
        }

        if (ItemPropertiesPanel.isVisible()) {
            return ItemPropertiesPanel.handleClick(mouseX, mouseY);
        }

        return false;
    }

    /**
     * 클릭된 인벤토리 슬롯 인덱스 반환
     */
    public int getClickedSlot(double mouseX, double mouseY) {
        if (panel.isCreativeBehavior() || (panel.panelType != DockablePanel.PanelType.INVENTORY && panel.panelType != DockablePanel.PanelType.CREATIVE)) {
            return -1;
        }

        if (mouseX < panel.x || mouseX >= panel.x + panel.width || mouseY < panel.y || mouseY >= panel.y + panel.height) {
            return -1;
        }

        int viewportY = panel.y;
        int contentY = panel.getSmartContentY(viewportY, DockablePanel.INVENTORY_CONTENT_HEIGHT, scrollManager.inventoryScrollY);

        int verticalOffset = contentY - viewportY;

        int contentStartY = panel.y + 5 + verticalOffset;
        int contentX = panel.x + 10 + 15;

        int adjustedStartY = contentStartY + 98;

        // 핫바 (0-8)
        int hotbarY = adjustedStartY + 12;
        for (int i = 0; i < 9; i++) {
            int slotX = contentX + (i * (SLOT_SIZE + 2));
            if (mouseX >= slotX - 1 && mouseX < slotX + SLOT_SIZE + 1 &&
                mouseY >= hotbarY - 1 && mouseY < hotbarY + SLOT_SIZE + 1) {
                return i;
            }
        }

        // 인벤토리 (9-35)
        int invY = hotbarY + SLOT_SIZE + 9;
        int invContentY = invY + 12;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = 9 + row * 9 + col;
                int slotX = contentX + (col * (SLOT_SIZE + 2));
                int slotY = invContentY + (row * (SLOT_SIZE + 2));
                if (mouseX >= slotX - 1 && mouseX < slotX + SLOT_SIZE + 1 &&
                    mouseY >= slotY - 1 && mouseY < slotY + SLOT_SIZE + 1) {
                    return slotIndex;
                }
            }
        }

        // 마네킹 근처 슬롯 (방어구, 왼손, 삭제칸)
        return getMannequinSlotClicked(mouseX, mouseY);
    }

    private int getMannequinSlotClicked(double mouseX, double mouseY) {
        int viewportY = panel.y;
        int contentY = panel.getSmartContentY(viewportY, DockablePanel.INVENTORY_CONTENT_HEIGHT, scrollManager.inventoryScrollY);

        int verticalOffset = contentY - viewportY;

        int contentStartY = panel.y + 5 + verticalOffset;
        int contentX = panel.x + 10 + 15;

        int inventoryStartX = contentX;
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + 2)) + SLOT_SIZE / 2;
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = contentStartY + 70;

        // 오른쪽 방어구 4개
        int rightArmorX = mannequinX + 45;
        int armorStartY = mannequinY - 55;
        for (int i = 0; i < 4; i++) {
            int slotIndex = 39 - i;
            int slotY = armorStartY + (i * (SLOT_SIZE + 3));
            if (mouseX >= rightArmorX - 1 && mouseX < rightArmorX + SLOT_SIZE + 1 &&
                mouseY >= slotY - 1 && mouseY < slotY + SLOT_SIZE + 1) {
                return slotIndex;
            }
        }

        // 왼손칸
        int leftOffhandX = mannequinX - 63;
        int offhandY = mannequinY - 25;
        if (mouseX >= leftOffhandX - 1 && mouseX < leftOffhandX + SLOT_SIZE + 1 &&
            mouseY >= offhandY - 1 && mouseY < offhandY + SLOT_SIZE + 1) {
            return 40;
        }

        // 삭제칸
        int deleteX = mannequinX - (SLOT_SIZE / 2);
        int deleteY = mannequinY + 15;
        if (mouseX >= deleteX - 1 && mouseX < deleteX + SLOT_SIZE + 1 &&
            mouseY >= deleteY - 1 && mouseY < deleteY + SLOT_SIZE + 1) {
            return 41;
        }

        return -1;
    }
}
