package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.item.ItemStack;

/**
 * GUI 렌더링 로직 모듈화 - EditorStyle 디자인 토큰 통합
 * Axiom 스타일의 세련된 렌더링 구현
 */
public class RenderingModule {

    /**
     * 드래그 중인 아이템 렌더링 (테마 색상 적용)
     */
    public static void renderDraggedItem(DrawContext context, ItemStack draggedStack,
                                        double mouseX, double mouseY, TextRenderer textRenderer) {
        if (!draggedStack.isEmpty()) {
            context.getMatrices().push();
            context.getMatrices().translate(0, 0, 200);
            context.drawItem(draggedStack, (int)mouseX - 8, (int)mouseY - 8);
            context.drawItemInSlot(textRenderer, draggedStack, (int)mouseX - 8, (int)mouseY - 8);
            context.getMatrices().pop();
        }
    }

    /**
     * 개수 선택 드래그 UI 렌더링 (Axiom 스타일)
     */
    public static void renderCountSelection(DrawContext context, int selectedCount,
                                           int dragStartSlot, int[] slotPos,
                                           double mouseX, double mouseY, TextRenderer textRenderer) {
        String countText = "Count: " + selectedCount;
        int textWidth = textRenderer.getWidth(countText);
        int displayX;
        int displayY;

        if (slotPos != null) {
            displayX = slotPos[0] + 9 - textWidth / 2;
            displayY = slotPos[1] - 18;
        } else {
            displayX = (int)mouseX - textWidth / 2;
            displayY = (int)mouseY - 25;
        }

        // 테마 색상 적용
        int bgColor = EditorStyle.get(EditorStyle.Token.SECTION_BG);
        int borderColor = EditorStyle.get(EditorStyle.Token.ACCENT);
        int textColor = EditorStyle.get(EditorStyle.Token.TEXT);

        // 배경
        context.fill(displayX - 6, displayY - 6, displayX + textWidth + 6, displayY + 16, bgColor);
        // 테두리
        context.fill(displayX - 6, displayY - 6, displayX + textWidth + 6, displayY - 4, borderColor);

        context.drawTextWithShadow(textRenderer, countText, displayX, displayY, textColor);
    }

    /**
     * 드래그 분배 미리보기 렌더링 (좌/우클릭 구분)
     */
    public static void renderDragSplitPreview(DrawContext context, ItemStack previewStack,
                                             int dragStartSlotForSplit, int dragEndSlotForPreview,
                                             boolean isRightClick,
                                             double mouseX, double mouseY, TextRenderer textRenderer) {
        if (previewStack.isEmpty()) return;

        int startSlot = dragStartSlotForSplit;
        int endSlot = dragEndSlotForPreview;
        int minSlot = Math.min(startSlot, endSlot);
        int maxSlot = Math.max(startSlot, endSlot);

        int totalItems = previewStack.getCount();
        int numSlots = maxSlot - minSlot + 1;

        String previewText;
        if (isRightClick) {
            // 우클릭: 각 슬롯에 1개씩
            int itemsToPlace = Math.min(totalItems, numSlots);
            previewText = String.format("Drop 1 per slot (%d slots)", itemsToPlace);
        } else {
            // 좌클릭: 균등 분배
            int itemsPerSlot = totalItems / numSlots;
            int remainder = totalItems % numSlots;
            previewText = String.format("Distribute %d items (%d each", totalItems, itemsPerSlot);
            if (remainder > 0) {
                previewText += String.format(", +%d)", remainder);
            } else {
                previewText += ")";
            }
        }

        int textWidth = textRenderer.getWidth(previewText);
        int previewX = (int)mouseX - textWidth / 2;
        int previewY = (int)mouseY - 35;

        int bgColor = EditorStyle.get(EditorStyle.Token.SECTION_BG);
        int textColor = EditorStyle.semanticSuccessText();

        // 배경
        context.fill(previewX - 6, previewY - 3, previewX + textWidth + 6, previewY + 13, bgColor);
        // 텍스트
        context.drawTextWithShadow(textRenderer, previewText, previewX, previewY, textColor);
    }
}

