package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.inventory;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PlayerMannequinRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/**
 * 플레이어 인벤토리 렌더링 전담 클래스
 *
 * 책임:
 * - 플레이어 인벤토리 슬롯 렌더링 (핫바, 인벤토리 그리드)
 * - 3D 플레이어 마네킹 렌더링 위임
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

        int adjustedStartY = startY + 98;
        int contentX = startX + 10;

        // 핫바 타이틀 및 슬롯 렌더링
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.inventory.hotbar").getString(), contentX, adjustedStartY, 0xFFFFFF);
        int hotbarY = adjustedStartY + 12;

        int selectedSlot = client.player.getInventory().selectedSlot;
        int focusedSlot = InventoryClickHandler.getFocusedSlot();

        for (int i = 0; i < 9; i++) {
            int slotX = contentX + (i * (SLOT_SIZE + 2));
            ItemStack stack = client.player.getInventory().getStack(i);
            SlotRenderer.renderItemSlot(context, slotX, hotbarY, stack, textRenderer);

            // 포커싱된 슬롯 하이라이트
            if (focusedSlot == i) {
                renderFocusedSlotHighlight(context, slotX, hotbarY);
            }
        }

        int selectedSlotX = contentX + (selectedSlot * (SLOT_SIZE + 2));
        renderSelectedSlotHighlight(context, selectedSlotX, hotbarY);

        // 인벤토리 타이틀 및 슬롯 렌더링
        int invY = hotbarY + SLOT_SIZE + 9;
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.inventory.title").getString(), contentX, invY, 0xFFFFFF);
        int invContentY = invY + 12;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = 9 + row * 9 + col;
                int slotX = contentX + (col * (SLOT_SIZE + 2));
                int slotY = invContentY + (row * (SLOT_SIZE + 2));
                ItemStack stack = client.player.getInventory().getStack(slotIndex);
                SlotRenderer.renderItemSlot(context, slotX, slotY, stack, textRenderer);

                // 포커싱된 슬롯 하이라이트
                if (focusedSlot == slotIndex) {
                    renderFocusedSlotHighlight(context, slotX, slotY);
                }
            }
        }

        // 마네킹 렌더링
        int hotbarCenterX = contentX + (4 * (SLOT_SIZE + 2)) + SLOT_SIZE / 2;
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = startY + 70;

        float yaw = (stateManager != null) ? stateManager.playerMannequinYaw : client.player.getYaw();
        float pitch = (stateManager != null) ? stateManager.playerMannequinPitch : client.player.getPitch();

        PlayerMannequinRenderer.renderMannequin(context, mannequinX, mannequinY, 30.0f,
            client.player, yaw, pitch, client);
    }

    /**
     * 선택된 슬롯 강조 표시
     */
    private void renderSelectedSlotHighlight(DrawContext context, int x, int y) {
        context.fill(x - 2, y - 3, x + SLOT_SIZE + 2, y - 1, 0xFFFFAA00);
        context.fill(x - 2, y + SLOT_SIZE + 1, x + SLOT_SIZE + 2, y + SLOT_SIZE + 3, 0xFFFFAA00);
        context.fill(x - 3, y - 1, x - 1, y + SLOT_SIZE + 1, 0xFFFFAA00);
        context.fill(x + SLOT_SIZE + 1, y - 1, x + SLOT_SIZE + 3, y + SLOT_SIZE + 1, 0xFFFFAA00);
    }

    /**
     * 포커싱된 슬롯 하이라이트 (파란색 테두리)
     */
    private void renderFocusedSlotHighlight(DrawContext context, int x, int y) {
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0x550088FF);

        context.fill(x - 2, y - 2, x + SLOT_SIZE + 2, y, 0xFF0088FF);  // 상단
        context.fill(x - 2, y + SLOT_SIZE, x + SLOT_SIZE + 2, y + SLOT_SIZE + 2, 0xFF0088FF);  // 하단
        context.fill(x - 2, y, x, y + SLOT_SIZE, 0xFF0088FF);  // 좌측
        context.fill(x + SLOT_SIZE, y, x + SLOT_SIZE + 2, y + SLOT_SIZE, 0xFF0088FF);  // 우측
    }

    /**
     * 손 바꾸기 버튼 렌더링
     */
    public void renderHandSwapButton(DrawContext context, int offhandSlotX, int offhandSlotY) {
        int buttonX = offhandSlotX + 2;
        int buttonY = offhandSlotY + SLOT_SIZE + 4;
        int buttonWidth = SLOT_SIZE - 4;
        int buttonHeight = 16;

        // 버튼 배경
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1, buttonY + buttonHeight - 1, 0xFF1C1C1C);

        // 버튼 텍스트 (손 바꾸기 기호)
        MinecraftClient client = MinecraftClient.getInstance();
        context.drawTextWithShadow(client.textRenderer, "⇄",
            buttonX + buttonWidth / 2 - 3, buttonY + 4, 0xFFFFFF);
    }

    /**
     * 손 바꾸기 버튼 클릭 처리
     */
    public boolean handleHandSwapButtonClick(double mouseX, double mouseY, int offhandSlotX, int offhandSlotY) {
        int buttonX = offhandSlotX + 2;
        int buttonY = offhandSlotY + SLOT_SIZE + 4;
        int buttonWidth = SLOT_SIZE - 4;
        int buttonHeight = 16;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= buttonY && mouseY < buttonY + buttonHeight) {

            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                ItemStack mainHand = client.player.getMainHandStack();
                ItemStack offHand = client.player.getOffHandStack();

                client.player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, offHand.copy());
                client.player.setStackInHand(net.minecraft.util.Hand.OFF_HAND, mainHand.copy());

                return true;
            }
        }

        return false;
    }
}
