package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;

/**
 * 아이템 속성 패널
 * 아이템의 상세 정보를 표시하고 편집
 */
@Environment(EnvType.CLIENT)
public class ItemPropertiesPanel {
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 450;

    private static boolean isVisible = false;
    private static ItemStack selectedItem = ItemStack.EMPTY;
    private static int panelX = 0;
    private static int panelY = 0;
    private static int targetSlot = -1;

    // 편집 필드
    private static String countInput = "";
    private static String damageInput = "";
    private static boolean editingCount = false;
    private static boolean editingDamage = false;

    public static void show(int x, int y, ItemStack item, int slot) {
        isVisible = true;
        panelX = x;
        panelY = y;
        selectedItem = item.copy();
        targetSlot = slot;
        countInput = String.valueOf(item.getCount());
        damageInput = String.valueOf(item.getDamage());
        editingCount = false;
        editingDamage = false;
    }

    public static void hide() {
        isVisible = false;
        selectedItem = ItemStack.EMPTY;
        targetSlot = -1;
        editingCount = false;
        editingDamage = false;
    }

    public static boolean isVisible() {
        return isVisible;
    }

    public static void render(DrawContext context, TextRenderer textRenderer) {
        if (!isVisible || selectedItem.isEmpty()) return;

        // 패널 배경
        context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, 0xE0000000);
        context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + PANEL_WIDTH - 2, panelY + PANEL_HEIGHT - 2, 0xFF1E1E1E);

        // 제목
        context.drawTextWithShadow(textRenderer, "§l아이템 속성", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        context.fill(panelX + PANEL_WIDTH - 25, panelY + 5, panelX + PANEL_WIDTH - 5, panelY + 25, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", panelX + PANEL_WIDTH - 17, panelY + 10, 0xFFFFFF);

        int currentY = panelY + 35;

        // 아이템 정보
        context.drawTextWithShadow(textRenderer, "§e아이템:", panelX + 10, currentY, 0xFFFFFF);
        currentY += 15;
        context.drawTextWithShadow(textRenderer, "  " + selectedItem.getItem().toString(),
            panelX + 10, currentY, 0xAAAAAA);
        currentY += 20;

        // 개수 편집
        context.drawTextWithShadow(textRenderer, "§e개수:", panelX + 10, currentY, 0xFFFFFF);
        currentY += 15;

        // 개수 입력 필드
        int fieldX = panelX + 20;
        int fieldY = currentY - 2;
        int fieldWidth = 100;
        int fieldHeight = 16;
        context.fill(fieldX, fieldY, fieldX + fieldWidth, fieldY + fieldHeight, editingCount ? 0xFF3E3E3E : 0xFF2C2C2C);
        context.fill(fieldX + 1, fieldY + 1, fieldX + fieldWidth - 1, fieldY + fieldHeight - 1, 0xFF1C1C1C);
        context.drawTextWithShadow(textRenderer, countInput + (editingCount ? "_" : ""), fieldX + 5, fieldY + 4, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, "/ " + selectedItem.getMaxCount(), fieldX + fieldWidth + 5, fieldY + 4, 0xAAAAAA);
        currentY += 20;

        // 내구도 편집 (내구도 있는 아이템만)
        if (selectedItem.isDamageable()) {
            context.drawTextWithShadow(textRenderer, "§e내구도:", panelX + 10, currentY, 0xFFFFFF);
            currentY += 15;

            int maxDamage = selectedItem.getMaxDamage();
            int currentDurability = maxDamage - selectedItem.getDamage();

            // 내구도 입력 필드
            fieldY = currentY - 2;
            context.fill(fieldX, fieldY, fieldX + fieldWidth, fieldY + fieldHeight, editingDamage ? 0xFF3E3E3E : 0xFF2C2C2C);
            context.fill(fieldX + 1, fieldY + 1, fieldX + fieldWidth - 1, fieldY + fieldHeight - 1, 0xFF1C1C1C);
            context.drawTextWithShadow(textRenderer, damageInput + (editingDamage ? "_" : ""), fieldX + 5, fieldY + 4, 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, "/ " + maxDamage, fieldX + fieldWidth + 5, fieldY + 4, 0xAAAAAA);
            currentY += 20;
        } else {
            context.drawTextWithShadow(textRenderer, "§e내구도:", panelX + 10, currentY, 0xFFFFFF);
            currentY += 15;
            context.drawTextWithShadow(textRenderer, "  N/A", panelX + 10, currentY, 0xAAAAAA);
            currentY += 20;
        }

        // 적용 버튼
        int buttonX = panelX + 20;
        int buttonY = currentY;
        int buttonWidth = 80;
        int buttonHeight = 20;
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1, buttonY + buttonHeight - 1, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "적용", buttonX + buttonWidth / 2 - 10, buttonY + 6, 0xFFFFFF);
        currentY += 25;

        context.drawTextWithShadow(textRenderer, "§eNBT 데이터:", panelX + 10, currentY, 0xFFFFFF);
        currentY += 15;

        // NBT 데이터 표시
        NbtComponent nbtComponent = selectedItem.getComponents().get(DataComponentTypes.CUSTOM_DATA);
        if (nbtComponent != null) {
            NbtCompound nbt = nbtComponent.copyNbt();
            String nbtString = nbt.toString();
            if (nbtString.length() > 40) {
                nbtString = nbtString.substring(0, 37) + "...";
            }
            context.drawTextWithShadow(textRenderer, "  " + nbtString, panelX + 10, currentY, 0xAAAAAA);
        } else {
            context.drawTextWithShadow(textRenderer, "  없음", panelX + 10, currentY, 0xAAAAAA);
        }
        currentY += 20;

        // 인챈트 정보
        context.drawTextWithShadow(textRenderer, "§e인챈트:", panelX + 10, currentY, 0xFFFFFF);
        currentY += 15;
        if (selectedItem.hasEnchantments()) {
            context.drawTextWithShadow(textRenderer, "  있음", panelX + 10, currentY, 0xAAAAAA);
        } else {
            context.drawTextWithShadow(textRenderer, "  없음", panelX + 10, currentY, 0xAAAAAA);
        }
    }

    /**
     * 닫기 버튼 클릭 확인
     */
    public static boolean isCloseButtonClicked(double mouseX, double mouseY) {
        if (!isVisible) return false;

        int closeX = panelX + PANEL_WIDTH - 25;
        int closeY = panelY + 5;

        return mouseX >= closeX && mouseX < closeX + 20 &&
               mouseY >= closeY && mouseY < closeY + 20;
    }

    /**
     * 입력 필드 클릭 확인
     */
    public static boolean handleClick(double mouseX, double mouseY) {
        if (!isVisible) return false;

        int fieldX = panelX + 20;
        int fieldWidth = 100;
        int fieldHeight = 16;

        // 개수 필드 클릭
        int countFieldY = panelY + 35 + 15 + 15 - 2;
        if (mouseX >= fieldX && mouseX < fieldX + fieldWidth &&
            mouseY >= countFieldY && mouseY < countFieldY + fieldHeight) {
            editingCount = true;
            editingDamage = false;
            return true;
        }

        // 내구도 필드 클릭 (내구도 있는 아이템만)
        if (selectedItem.isDamageable()) {
            int damageFieldY = panelY + 35 + 15 + 20 + 15 + 15 - 2;
            if (mouseX >= fieldX && mouseX < fieldX + fieldWidth &&
                mouseY >= damageFieldY && mouseY < damageFieldY + fieldHeight) {
                editingCount = false;
                editingDamage = true;
                return true;
            }
        }

        // 적용 버튼 클릭
        int buttonX = panelX + 20;
        int buttonY = panelY + 35 + 15 + 20 + 15 + (selectedItem.isDamageable() ? 20 : 0) + 15;
        int buttonWidth = 80;
        int buttonHeight = 20;
        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= buttonY && mouseY < buttonY + buttonHeight) {
            applyChanges();
            return true;
        }

        // 외부 클릭 시 편집 종료
        editingCount = false;
        editingDamage = false;

        return false;
    }

    /**
     * 키 입력 처리
     */
    public static boolean handleKeyPress(int keyCode, int scanCode) {
        if (!isVisible) return false;

        if (editingCount) {
            if (keyCode == 259) { // Backspace
                if (!countInput.isEmpty()) {
                    countInput = countInput.substring(0, countInput.length() - 1);
                }
                return true;
            } else if (keyCode == 257 || keyCode == 335) { // Enter
                applyChanges();
                editingCount = false;
                return true;
            } else if (keyCode >= 48 && keyCode <= 57) { // 숫자 키
                char digit = (char) keyCode;
                if (countInput.length() < 3) {
                    countInput += digit;
                }
                return true;
            } else if (keyCode >= 320 && keyCode <= 329) { // 숫자패드
                char digit = (char) (keyCode - 272);
                if (countInput.length() < 3) {
                    countInput += digit;
                }
                return true;
            }
        }

        if (editingDamage) {
            if (keyCode == 259) { // Backspace
                if (!damageInput.isEmpty()) {
                    damageInput = damageInput.substring(0, damageInput.length() - 1);
                }
                return true;
            } else if (keyCode == 257 || keyCode == 335) { // Enter
                applyChanges();
                editingDamage = false;
                return true;
            } else if (keyCode >= 48 && keyCode <= 57) { // 숫자 키
                char digit = (char) keyCode;
                if (damageInput.length() < 5) {
                    damageInput += digit;
                }
                return true;
            } else if (keyCode >= 320 && keyCode <= 329) { // 숫자패드
                char digit = (char) (keyCode - 272);
                if (damageInput.length() < 5) {
                    damageInput += digit;
                }
                return true;
            }
        }

        return false;
    }

    /**
     * 변경사항 적용
     */
    private static void applyChanges() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || targetSlot == -1) return;

        ItemStack currentItem = client.player.getInventory().getStack(targetSlot);
        if (currentItem.isEmpty()) return;

        // 개수 적용
        try {
            int newCount = Integer.parseInt(countInput);
            if (newCount > 0 && newCount <= currentItem.getMaxCount()) {
                currentItem.setCount(newCount);
                selectedItem.setCount(newCount);
            }
        } catch (NumberFormatException e) {
            countInput = String.valueOf(currentItem.getCount());
        }

        // 내구도 적용
        if (currentItem.isDamageable()) {
            try {
                int newDurability = Integer.parseInt(damageInput);
                int maxDamage = currentItem.getMaxDamage();
                if (newDurability >= 0 && newDurability <= maxDamage) {
                    int newDamage = maxDamage - newDurability;
                    currentItem.setDamage(newDamage);
                    selectedItem.setDamage(newDamage);
                }
            } catch (NumberFormatException e) {
                damageInput = String.valueOf(currentItem.getMaxDamage() - currentItem.getDamage());
            }
        }
    }

    /**
     * 패널 드래그 확인
     */
    public static boolean isTitleBarClicked(double mouseX, double mouseY) {
        if (!isVisible) return false;

        return mouseX >= panelX && mouseX < panelX + PANEL_WIDTH &&
               mouseY >= panelY && mouseY < panelY + 30;
    }

    public static void drag(double deltaX, double deltaY) {
        panelX += (int)deltaX;
        panelY += (int)deltaY;
    }
}

