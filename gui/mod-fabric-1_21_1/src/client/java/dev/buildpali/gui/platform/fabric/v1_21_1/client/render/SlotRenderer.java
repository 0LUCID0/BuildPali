package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.item.ItemStack;

/**
 * 슬롯 렌더링 유틸리티 클래스
 */
@Environment(EnvType.CLIENT)
public class SlotRenderer {
    private static final int SLOT_SIZE = 18;

    /**
     * 아이템이 있는 슬롯 렌더링
     */
    public static void renderItemSlot(DrawContext context, int x, int y, ItemStack stack, TextRenderer textRenderer) {
        int slotBg = UIThemeManager.isLightMode() ? 0xFFD4D4D4 : 0xFF8B8B8B;
        int slotBorder = UIThemeManager.getColor("border");

        // 테두리를 먼저 그리기 (더 큰 사각형)
        context.fill(x - 1, y - 1, x + SLOT_SIZE + 1, y + SLOT_SIZE + 1, slotBorder);
        // 슬롯 배경을 나중에 그리기 (테두리 안쪽)
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, slotBg);

        // 아이템 렌더링 (16x16 아이템을 18x18 슬롯 중앙에 배치)
        if (!stack.isEmpty()) {
            int itemX = x + 1;  // 슬롯 중앙 (18-16)/2 = 1
            int itemY = y + 1;
            context.drawItem(stack, itemX, itemY);
            context.drawItemInSlot(textRenderer, stack, itemX, itemY);
        }
    }

    /**
     * 빈 슬롯 렌더링
     */
    public static void renderEmptySlot(DrawContext context, int x, int y) {
        int slotBg = UIThemeManager.isLightMode() ? 0xFFD4D4D4 : 0xFF8B8B8B;
        int slotBorder = UIThemeManager.getColor("border");

        // 테두리를 먼저 그리기 (더 큰 사각형)
        context.fill(x - 1, y - 1, x + SLOT_SIZE + 1, y + SLOT_SIZE + 1, slotBorder);
        // 슬롯 배경을 나중에 그리기 (테두리 안쪽)
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, slotBg);
    }

    /**
     * 삭제 슬롯 렌더링 (빨간색 X 표시)
     */
    public static void renderDeleteSlot(DrawContext context, int x, int y) {
        // 슬롯 테두리를 먼저 그리기
        context.fill(x - 1, y - 1, x + SLOT_SIZE + 1, y + SLOT_SIZE + 1, 0xFF000000);
        // 삭제 슬롯 배경을 나중에 그리기 (빨간색 톤)
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0xFFAA3333);

        // X 표시 (빨간색)
        context.fill(x + 3, y + 3, x + SLOT_SIZE - 3, y + 5, 0xFFFF0000);
        context.fill(x + 3, y + SLOT_SIZE - 5, x + SLOT_SIZE - 3, y + SLOT_SIZE - 3, 0xFFFF0000);
        context.fill(x + 3, y + 3, x + 5, y + SLOT_SIZE - 3, 0xFFFF0000);
        context.fill(x + SLOT_SIZE - 5, y + 3, x + SLOT_SIZE - 3, y + SLOT_SIZE - 3, 0xFFFF0000);
    }
}
