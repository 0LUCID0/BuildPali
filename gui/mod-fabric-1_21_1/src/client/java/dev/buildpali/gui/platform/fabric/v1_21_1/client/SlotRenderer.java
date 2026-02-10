package dev.buildpali.gui.platform.fabric.v1_21_1.client;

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
        // 슬롯 배경
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0xFF8B8B8B);
        // 슬롯 테두리
        context.fill(x - 1, y - 1, x + SLOT_SIZE + 1, y + SLOT_SIZE + 1, 0xFF000000);

        // 아이템 렌더링
        if (!stack.isEmpty()) {
            context.getMatrices().push();
            context.getMatrices().translate(x + 1, y + 1, 0);
            context.drawItem(stack, 0, 0);
            context.drawItemInSlot(textRenderer, stack, 0, 0);
            context.getMatrices().pop();
        }
    }

    /**
     * 빈 슬롯 렌더링
     */
    public static void renderEmptySlot(DrawContext context, int x, int y) {
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0xFF8B8B8B);
        context.fill(x - 1, y - 1, x + SLOT_SIZE + 1, y + SLOT_SIZE + 1, 0xFF000000);
    }

    /**
     * 삭제 슬롯 렌더링 (빨간색 X 표시)
     */
    public static void renderDeleteSlot(DrawContext context, int x, int y) {
        // 삭제 슬롯 배경 (빨간색 톤)
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0xFFAA3333);
        // 슬롯 테두리
        context.fill(x - 1, y - 1, x + SLOT_SIZE + 1, y + SLOT_SIZE + 1, 0xFF000000);

        // X 표시 (빨간색)
        context.fill(x + 3, y + 3, x + SLOT_SIZE - 3, y + 5, 0xFFFF0000);
        context.fill(x + 3, y + SLOT_SIZE - 5, x + SLOT_SIZE - 3, y + SLOT_SIZE - 3, 0xFFFF0000);
        context.fill(x + 3, y + 3, x + 5, y + SLOT_SIZE - 3, 0xFFFF0000);
        context.fill(x + SLOT_SIZE - 5, y + 3, x + SLOT_SIZE - 3, y + SLOT_SIZE - 3, 0xFFFF0000);
    }
}

