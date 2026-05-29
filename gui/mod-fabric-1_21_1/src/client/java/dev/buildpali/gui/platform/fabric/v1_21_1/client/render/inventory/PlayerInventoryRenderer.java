package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.inventory;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

/**
 * 플레이어 인벤토리 렌더링 전담 클래스
 *
 * 책임:
 * - 플레이어 인벤토리 슬롯 렌더링
 * - 핫바, 인벤토리, 방어구, 왼손 슬롯 렌더링
 * - 포커싱 및 선택 하이라이트 렌더링
 * - 손 교체 버튼 렌더링 및 처리
 */
@Environment(EnvType.CLIENT)
public class PlayerInventoryRenderer {

    private static final int SLOT_SIZE = 18;

    private dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager stateManager = null;

    /**
     * GuiStateManager 설정
     */
    public void setStateManager(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager stateManager) {
        this.stateManager = stateManager;
    }

    /**
     * 플레이어 인벤토리 렌더링
     */
    public void render(DrawContext context, int startX, int startY, TextRenderer textRenderer) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        PlayerEntity player = client.player;
        int adjustedStartY = startY + 98; // 마네킹 공간 확보

        // 핫바 렌더링 (슬롯 0-8)
        renderHotbar(context, startX, adjustedStartY, player, textRenderer);

        // 인벤토리 렌더링 (슬롯 9-35)
        renderMainInventory(context, startX, adjustedStartY + 30, player, textRenderer);

        // 왼손 슬롯 렌더링 (슬롯 40)
        renderOffhandSlot(context, startX, adjustedStartY + 110, player, textRenderer);
    }

    private void renderHotbar(DrawContext context, int startX, int adjustedStartY,
                             PlayerEntity player, TextRenderer textRenderer) {
        for (int i = 0; i < 9; i++) {
            int slotX = startX + (i * (SLOT_SIZE + 2)) + 10;
            int slotY = adjustedStartY + 12;
            ItemStack stack = player.getInventory().getStack(i);

            SlotRenderer.renderItemSlot(context, slotX, slotY, stack, textRenderer);
            renderSlotHighlights(context, slotX, slotY, i);
        }
    }

    private void renderMainInventory(DrawContext context, int startX, int adjustedStartY,
                                     PlayerEntity player, TextRenderer textRenderer) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = 9 + row * 9 + col;
                int slotX = startX + (col * (SLOT_SIZE + 2)) + 10;
                int slotY = adjustedStartY + (row * (SLOT_SIZE + 2));

                ItemStack stack = player.getInventory().getStack(slotIndex);
                SlotRenderer.renderItemSlot(context, slotX, slotY, stack, textRenderer);
                renderSlotHighlights(context, slotX, slotY, slotIndex);
            }
        }
    }

    private void renderOffhandSlot(DrawContext context, int startX, int adjustedStartY,
                                   PlayerEntity player, TextRenderer textRenderer) {
        int slotX = startX + 10;
        int slotY = adjustedStartY;

        ItemStack offhandStack = player.getInventory().getStack(40);
        SlotRenderer.renderItemSlot(context, slotX, slotY, offhandStack, textRenderer);
        renderSlotHighlights(context, slotX, slotY, 40);
    }

    private void renderSlotHighlights(DrawContext context, int x, int y, int slotIndex) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        // 선택된 슬롯 하이라이트 (초록색 테두리)
        int selectedSlot = client.player.getInventory().selectedSlot;
        if (slotIndex == selectedSlot) {
            renderSelectedSlotHighlight(context, x, y);
        }

        // 포커싱된 슬롯 하이라이트 (파란색 테두리)
        int focusedSlot = InventoryClickHandler.getFocusedSlot();
        if (slotIndex == focusedSlot) {
            renderFocusedSlotHighlight(context, x, y);
        }
    }

    private void renderSelectedSlotHighlight(DrawContext context, int x, int y) {
        // 초록색 반투명 오버레이
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0x5500FF00);

        // 초록색 테두리 (2px)
        context.fill(x - 2, y - 2, x + SLOT_SIZE + 2, y, 0xFF00FF00);  // 상단
        context.fill(x - 2, y + SLOT_SIZE, x + SLOT_SIZE + 2, y + SLOT_SIZE + 2, 0xFF00FF00);  // 하단
        context.fill(x - 2, y, x, y + SLOT_SIZE, 0xFF00FF00);  // 좌측
        context.fill(x + SLOT_SIZE, y, x + SLOT_SIZE + 2, y + SLOT_SIZE, 0xFF00FF00);  // 우측
    }

    private void renderFocusedSlotHighlight(DrawContext context, int x, int y) {
        // 파란색 반투명 오버레이
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0x550088FF);

        // 파란색 테두리 (2px)
        context.fill(x - 2, y - 2, x + SLOT_SIZE + 2, y, 0xFF0088FF);  // 상단
        context.fill(x - 2, y + SLOT_SIZE, x + SLOT_SIZE + 2, y + SLOT_SIZE + 2, 0xFF0088FF);  // 하단
        context.fill(x - 2, y, x, y + SLOT_SIZE, 0xFF0088FF);  // 좌측
        context.fill(x + SLOT_SIZE, y, x + SLOT_SIZE + 2, y + SLOT_SIZE, 0xFF0088FF);  // 우측
    }

    /**
     * 손 교체 버튼 렌더링
     */
    public void renderHandSwapButton(DrawContext context, int offhandSlotX, int offhandSlotY) {
        int buttonX = offhandSlotX + SLOT_SIZE + 5;
        int buttonY = offhandSlotY;
        int buttonWidth = 30;
        int buttonHeight = SLOT_SIZE;

        // 버튼 배경
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1,
            buttonY + buttonHeight - 1, 0xFF1C1C1C);

        // 화살표 아이콘
        context.fill(buttonX + 8, buttonY + 6, buttonX + 10, buttonY + 12, 0xFFFFFFFF);
        context.fill(buttonX + 10, buttonY + 8, buttonX + 14, buttonY + 10, 0xFFFFFFFF);
        context.fill(buttonX + 20, buttonY + 6, buttonX + 22, buttonY + 12, 0xFFFFFFFF);
        context.fill(buttonX + 16, buttonY + 8, buttonX + 20, buttonY + 10, 0xFFFFFFFF);
    }

    /**
     * 손 교체 버튼 클릭 처리
     */
    public boolean handleHandSwapButtonClick(double mouseX, double mouseY,
                                            int offhandSlotX, int offhandSlotY) {
        int buttonX = offhandSlotX + SLOT_SIZE + 5;
        int buttonY = offhandSlotY;
        int buttonWidth = 30;
        int buttonHeight = SLOT_SIZE;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= buttonY && mouseY < buttonY + buttonHeight) {

            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                // 주 손과 보조 손 교체
                ItemStack mainHand = client.player.getMainHandStack().copy();
                ItemStack offHand = client.player.getOffHandStack().copy();

                int selectedSlot = client.player.getInventory().selectedSlot;
                client.player.getInventory().setStack(selectedSlot, offHand);
                client.player.getInventory().setStack(40, mainHand);

                return true;
            }
        }

        return false;
    }
}

