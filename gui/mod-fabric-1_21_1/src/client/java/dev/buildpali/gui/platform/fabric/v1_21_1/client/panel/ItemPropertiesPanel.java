package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.i18n.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.ItemPropertyDataSync;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.ItemPropertyInputEditor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.ItemPropertyScrollHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.GuiColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.PanelPositionHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.List;

/**
 * 아이템 속성 패널 (ItemPropertiesPanel)
 * 책임: SRP 원칙에 따라 순수 뷰포트 레이아웃 및 렌더링을 전담하며,
 * 유효성 검증(Validator), 스크롤(ScrollHandler), 입력 편집(InputEditor), 데이터 동기화(DataSync)를
 * 각각의 전문 서브모듈에 위임한다.
 */
@Environment(EnvType.CLIENT)
public class ItemPropertiesPanel {

    private static int PANEL_WIDTH = 300;
    private static int PANEL_HEIGHT = 600;

    private static boolean isVisible = false;
    private static ItemStack selectedItem = ItemStack.EMPTY;
    private static int panelX = 0;
    private static int panelY = 0;
    private static int targetSlot = -1;
    private static int lastItemHash = 0;

    // ── SRP 전문 도메인 서브모듈 ──
    private static final ItemPropertyScrollHandler scrollHandler = new ItemPropertyScrollHandler();
    private static final ItemPropertyInputEditor inputEditor = new ItemPropertyInputEditor();

    public static void show(int x, int y, ItemStack item, int slot) {
        showWithSize(x, y, PANEL_WIDTH, PANEL_HEIGHT, item, slot);
    }

    public static void showWithSize(int x, int y, int width, int height, ItemStack item, int slot) {
        isVisible = true;
        panelX = x;
        panelY = y;

        PANEL_WIDTH = Math.max(250, width);
        PANEL_HEIGHT = Math.max(300, height);

        selectedItem = item != null ? item.copy() : ItemStack.EMPTY;
        targetSlot = slot;
        scrollHandler.reset();

        ItemPropertyDataSync.reloadItemData(item, inputEditor);

        lastItemHash = (item == null || item.isEmpty()) ? 0 : ItemPropertyDataSync.computeItemHash(item);
    }

    public static void hide() {
        isVisible = false;
        selectedItem = ItemStack.EMPTY;
        targetSlot = -1;
        inputEditor.clear();
        scrollHandler.reset();
    }

    public static void updatePosition(int x, int y) {
        panelX = x;
        panelY = y;
    }

    public static void updatePositionAndSize(int x, int y, int width, int height) {
        panelX = x;
        panelY = y;
        PANEL_WIDTH = Math.max(250, width);
        PANEL_HEIGHT = Math.max(300, height);
    }

    public static boolean isVisible() {
        return isVisible;
    }

    public static void render(DrawContext context, TextRenderer textRenderer) {
        if (!isVisible) return;

        checkForExternalChanges();

        // 1. 패널 배경
        context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, GuiColors.BACKGROUND_DARK);
        context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, GuiColors.BACKGROUND_BORDER);
        context.fill(panelX + 2, panelY + 2, panelX + PANEL_WIDTH - 2, panelY + PANEL_HEIGHT - 2, GuiColors.BACKGROUND_CONTENT);

        // 2. 타이틀 바
        String title = selectedItem.isEmpty() ? GuiText.get("properties.title.empty") : GuiText.get("properties.title");
        ViewportRenderer.renderTitleBar(context, textRenderer, panelX, panelY, PANEL_WIDTH, title, true);

        // 3. Viewport 시작 (Scissor 적용)
        ViewportRenderer.Viewport viewport = ViewportRenderer.beginViewport(
            context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT,
            scrollHandler.getScrollOffsetX(), scrollHandler.getScrollOffsetY());

        int contentX = viewport.contentX;
        int contentY = viewport.contentY;
        int currentY = contentY;
        int baseX = contentX;

        // 4. 아이템 아이콘
        int iconSize = 32;
        int iconX = PanelPositionHelper.centerX(baseX, viewport.width, iconSize);
        int iconY = currentY + 5;

        context.fill(iconX - 2, iconY - 2, iconX + iconSize + 2, iconY + iconSize + 2, GuiColors.PANEL_BACKGROUND);
        context.fill(iconX - 1, iconY - 1, iconX + iconSize + 1, iconY + iconSize + 1, GuiColors.PANEL_BORDER);

        if (!selectedItem.isEmpty()) {
            context.getMatrices().push();
            context.getMatrices().translate(iconX, iconY, 0);
            context.getMatrices().scale(2.0f, 2.0f, 1.0f);
            context.drawItem(selectedItem, 0, 0);
            context.drawItemInSlot(textRenderer, selectedItem, 0, 0);
            context.getMatrices().pop();
        } else {
            context.drawTextWithShadow(textRenderer, "AIR", iconX + 4, iconY + 12, 0x808080);
        }
        currentY += 50;

        int fieldX = baseX + 20;
        int fieldWidth = 250;
        int fieldHeight = 16;

        // 5. 기본 정보
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.section.basic"), baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        context.drawTextWithShadow(textRenderer, "§eID:", baseX + 10, currentY, 0xFFFFFF);
        currentY += 15;
        String itemId = selectedItem.isEmpty() ? "minecraft:air" : Registries.ITEM.getId(selectedItem.getItem()).toString();
        context.drawTextWithShadow(textRenderer, "  " + itemId, baseX + 15, currentY, 0xAAAAAA);
        currentY += 20;

        if (selectedItem.isEmpty()) {
            context.drawTextWithShadow(textRenderer, GuiText.get("properties.field.type"), baseX + 10, currentY, 0xFFFFFF);
            currentY += 15;
            context.drawTextWithShadow(textRenderer, GuiText.get("properties.empty.air"), baseX + 15, currentY, 0xAAAAAA);
            currentY += 20;

            context.drawTextWithShadow(textRenderer, GuiText.get("properties.field.count"), baseX + 10, currentY, 0xFFFFFF);
            currentY += 15;
            context.drawTextWithShadow(textRenderer, "  0", baseX + 15, currentY, 0xAAAAAA);
            currentY += 20;

            context.drawTextWithShadow(textRenderer, GuiText.get("properties.empty.slot"), baseX + 10, currentY, 0x808080);

            ViewportRenderer.endViewport(context);
            ViewportRenderer.renderVerticalScrollbar(context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, scrollHandler.getScrollOffsetY(), 0);
            ViewportRenderer.renderHorizontalScrollbar(context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, scrollHandler.getScrollOffsetX(), 0);
            return;
        }

        // 개수
        currentY = renderTextField(context, textRenderer, GuiText.get("properties.field.count"), inputEditor.getCountInput(),
            ItemPropertyInputEditor.EditField.COUNT, fieldX, currentY, fieldWidth, fieldHeight);
        context.drawTextWithShadow(textRenderer, "/ " + selectedItem.getMaxCount(),
            fieldX + fieldWidth + 5, currentY - 16, 0xAAAAAA);
        currentY += 5;

        // 내구도
        if (selectedItem.isDamageable()) {
            int maxDamage = selectedItem.getMaxDamage();
            currentY = renderTextField(context, textRenderer, GuiText.get("properties.field.durability"), inputEditor.getDamageInput(),
                ItemPropertyInputEditor.EditField.DAMAGE, fieldX, currentY, fieldWidth, fieldHeight);
            context.drawTextWithShadow(textRenderer, "/ " + maxDamage,
                fieldX + fieldWidth + 5, currentY - 16, 0xAAAAAA);
            currentY += 5;
        }

        // 6. 표시 정보
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.section.display"), baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        currentY = renderTextField(context, textRenderer, GuiText.get("properties.field.display_name"), inputEditor.getDisplayNameInput(),
            ItemPropertyInputEditor.EditField.DISPLAY_NAME, fieldX, currentY, fieldWidth, fieldHeight);
        currentY += 5;

        // Lore
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.field.lore"), baseX + 10, currentY, 0xFFFFFF);
        currentY += 15;

        List<String> loreInputs = inputEditor.getLoreInputs();
        for (int i = 0; i < loreInputs.size(); i++) {
            boolean isEditing = (inputEditor.getCurrentEditField() == ItemPropertyInputEditor.EditField.LORE && inputEditor.getCurrentLoreIndex() == i);
            context.fill(fieldX, currentY, fieldX + fieldWidth, currentY + fieldHeight,
                isEditing ? 0xFF3E3E3E : 0xFF2C2C2C);
            context.fill(fieldX + 1, currentY + 1, fieldX + fieldWidth - 1, currentY + fieldHeight - 1, 0xFF1C1C1C);
            String displayText = loreInputs.get(i) + (isEditing ? "_" : "");
            context.drawTextWithShadow(textRenderer, displayText, fieldX + 5, currentY + 4, 0xFFFF55);

            // 삭제 버튼
            int deleteX = fieldX + fieldWidth + 5;
            context.fill(deleteX, currentY, deleteX + 15, currentY + fieldHeight, 0xFFFF0000);
            context.drawTextWithShadow(textRenderer, "-", deleteX + 5, currentY + 4, 0xFFFFFF);

            currentY += 18;
        }

        int addLoreX = fieldX;
        context.fill(addLoreX, currentY, addLoreX + 80, currentY + 16, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.button.add_lore"), addLoreX + 5, currentY + 4, 0xFFFFFF);
        currentY += 20;

        // Unbreakable
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.field.unbreakable"), baseX + 10, currentY, 0xFFFFFF);
        currentY += 15;
        int checkboxX = fieldX;
        context.fill(checkboxX, currentY, checkboxX + 14, currentY + 14, 0xFF3E3E3E);
        if (inputEditor.isUnbreakableInput()) {
            context.fill(checkboxX + 2, currentY + 2, checkboxX + 12, currentY + 12, 0xFF2D7D46);
        }
        context.drawTextWithShadow(textRenderer, inputEditor.isUnbreakableInput() ? GuiText.get("properties.toggle.on") : GuiText.get("properties.toggle.off"),
            checkboxX + 20, currentY + 2, inputEditor.isUnbreakableInput() ? 0x55FF55 : 0xAAAAAA);
        currentY += 20;

        // 7. 인챈트
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.section.enchant"), baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        var enchantments = selectedItem.getEnchantments();
        if (!enchantments.isEmpty()) {
            for (var entry : enchantments.getEnchantments()) {
                RegistryEntry<Enchantment> enchantment = entry;
                int level = enchantments.getLevel(enchantment);
                String name = enchantment.getIdAsString();
                context.drawTextWithShadow(textRenderer, "  " + name + " " + level,
                    baseX + 15, currentY, 0xFFAA00);
                currentY += 15;
            }
        } else {
            context.drawTextWithShadow(textRenderer, GuiText.get("properties.empty.enchant"), baseX + 15, currentY, 0xAAAAAA);
            currentY += 15;
        }
        currentY += 5;

        // 8. Custom NBT
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.section.nbt"), baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        currentY = renderTextField(context, textRenderer, GuiText.get("properties.field.nbt"), inputEditor.getNbtInput(),
            ItemPropertyInputEditor.EditField.NBT, fieldX, currentY, fieldWidth, fieldHeight * 3);
        currentY += 5;

        // 9. 적용 버튼
        int buttonX = baseX + 20;
        int buttonY = currentY;
        int buttonWidth = 120;
        int buttonHeight = 25;
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1, buttonY + buttonHeight - 1, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.button.apply"), buttonX + 10, buttonY + 8, 0xFFFFFF);

        // Viewport 종료
        ViewportRenderer.endViewport(context);

        // 10. 스크롤 업데이트 및 렌더링
        int totalContentHeight = (buttonY + buttonHeight) - contentY;
        int totalContentWidth = 290;

        scrollHandler.updateMaxScroll(totalContentWidth, totalContentHeight, viewport.width, viewport.height);

        ViewportRenderer.renderVerticalScrollbar(context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT,
            scrollHandler.getScrollOffsetY(), scrollHandler.getMaxScrollOffsetY());
        ViewportRenderer.renderHorizontalScrollbar(context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT,
            scrollHandler.getScrollOffsetX(), scrollHandler.getMaxScrollOffsetX());
    }

    private static int renderTextField(DrawContext context, TextRenderer textRenderer,
                                       String label, String value, ItemPropertyInputEditor.EditField field,
                                       int fieldX, int currentY, int fieldWidth, int fieldHeight) {
        context.drawTextWithShadow(textRenderer, label, fieldX - 10, currentY, 0xFFFFFF);
        currentY += 15;

        boolean isEditing = (inputEditor.getCurrentEditField() == field);
        context.fill(fieldX, currentY, fieldX + fieldWidth, currentY + fieldHeight,
            isEditing ? 0xFF3E3E3E : 0xFF2C2C2C);
        context.fill(fieldX + 1, currentY + 1, fieldX + fieldWidth - 1, currentY + fieldHeight - 1, 0xFF1C1C1C);

        String displayText = (value != null ? value : "") + (isEditing ? "_" : "");
        context.drawTextWithShadow(textRenderer, displayText, fieldX + 5, currentY + 4, 0xFFFFFF);

        return currentY + fieldHeight + 15;
    }

    public static boolean isCloseButtonClicked(double mouseX, double mouseY) {
        if (!isVisible) return false;
        return ViewportRenderer.isCloseButtonClicked(mouseX, mouseY, panelX, panelY, PANEL_WIDTH);
    }

    public static boolean handleClick(double mouseX, double mouseY) {
        if (!isVisible) return false;

        if (isCloseButtonClicked(mouseX, mouseY)) {
            hide();
            return true;
        }

        if (scrollHandler.handleScrollbarClicks(mouseX, mouseY, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT)) {
            return true;
        }

        int scrollAreaY = panelY + ViewportRenderer.TITLE_HEIGHT;
        int scrollAreaHeight = PANEL_HEIGHT - 75 - 30;

        if (mouseY < scrollAreaY || mouseY >= scrollAreaY + scrollAreaHeight) {
            return false;
        }

        int baseX = panelX - scrollHandler.getScrollOffsetX();
        int fieldX = baseX + 20;
        int fieldWidth = 250;
        int fieldHeight = 16;
        int currentY = scrollAreaY - scrollHandler.getScrollOffsetY();

        currentY += 20; // 기본 정보 헤더
        currentY += 15; // ID 라벨
        currentY += 20; // ID 값

        // 개수
        if (ItemPropertyInputEditor.isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight)) {
            inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.COUNT);
            return true;
        }
        currentY += 15 + fieldHeight + 15 + 5;

        // 내구도
        if (selectedItem.isDamageable()) {
            if (ItemPropertyInputEditor.isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight)) {
                inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.DAMAGE);
                return true;
            }
            currentY += 15 + fieldHeight + 15 + 5;
        }

        currentY += 20; // 표시 정보 헤더

        // 커스텀 이름
        if (ItemPropertyInputEditor.isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight)) {
            inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.DISPLAY_NAME);
            return true;
        }
        currentY += 15 + fieldHeight + 15 + 5;

        // Lore
        currentY += 15;
        List<String> loreInputs = inputEditor.getLoreInputs();
        for (int i = 0; i < loreInputs.size(); i++) {
            if (ItemPropertyInputEditor.isInField(mouseX, mouseY, fieldX, currentY, fieldWidth, fieldHeight)) {
                inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.LORE);
                inputEditor.setCurrentLoreIndex(i);
                return true;
            }

            int deleteX = fieldX + fieldWidth + 5;
            if (mouseX >= deleteX && mouseX < deleteX + 15 &&
                mouseY >= currentY && mouseY < currentY + fieldHeight) {
                loreInputs.remove(i);
                return true;
            }
            currentY += 18;
        }

        // Lore 추가
        if (mouseX >= fieldX && mouseX < fieldX + 80 &&
            mouseY >= currentY && mouseY < currentY + 16) {
            loreInputs.add("");
            inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.LORE);
            inputEditor.setCurrentLoreIndex(loreInputs.size() - 1);
            return true;
        }
        currentY += 20;

        // Unbreakable
        currentY += 15;
        int checkboxX = fieldX;
        if (mouseX >= checkboxX && mouseX < checkboxX + 14 &&
            mouseY >= currentY && mouseY < currentY + 14) {
            inputEditor.toggleUnbreakableInput();
            return true;
        }
        currentY += 20;

        // 인챈트 섹션 건너뛰기
        var enchantments = selectedItem.getEnchantments();
        int enchantCount = enchantments.isEmpty() ? 0 : enchantments.getEnchantments().size();
        currentY += 20 + (enchantCount == 0 ? 15 : enchantCount * 15) + 5;

        // Custom NBT
        currentY += 20;
        if (ItemPropertyInputEditor.isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight * 3)) {
            inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.NBT);
            return true;
        }
        currentY += 15 + fieldHeight * 3 + 5;

        // 적용 버튼
        int buttonX = baseX + 20;
        int buttonWidth = 120;
        int buttonHeight = 25;
        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= currentY && mouseY < currentY + buttonHeight) {
            applyChanges();
            return true;
        }

        // 외부 클릭 시 편집 종료
        inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.NONE);
        inputEditor.setCurrentLoreIndex(-1);

        return false;
    }

    public static boolean handleKeyPress(int keyCode, int scanCode) {
        if (!isVisible) return false;
        return inputEditor.handleKeyPress(keyCode, scanCode, ItemPropertiesPanel::applyChanges);
    }

    public static boolean handleCharTyped(char chr, int modifiers) {
        if (!isVisible) return false;
        return inputEditor.handleCharTyped(chr, modifiers);
    }

    private static void applyChanges() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || targetSlot == -1) return;

        ItemStack currentItem = client.player.getInventory().getStack(targetSlot);
        if (currentItem.isEmpty()) return;

        ItemPropertyDataSync.applyChanges(currentItem, inputEditor);

        client.player.getInventory().setStack(targetSlot, currentItem);
        selectedItem = currentItem.copy();
        lastItemHash = ItemPropertyDataSync.computeItemHash(currentItem);
    }

    private static void checkForExternalChanges() {
        if (!isVisible || targetSlot < 0 || targetSlot > 40) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        ItemStack currentItem = client.player.getInventory().getStack(targetSlot);
        int currentHash = ItemPropertyDataSync.computeItemHash(currentItem);
        if (currentHash != lastItemHash) {
            selectedItem = currentItem.copy();
            lastItemHash = currentHash;
            ItemPropertyDataSync.reloadItemData(currentItem, inputEditor);
        }
    }

    public static boolean isTitleBarClicked(double mouseX, double mouseY) {
        if (!isVisible) return false;
        return mouseX >= panelX && mouseX < panelX + PANEL_WIDTH &&
               mouseY >= panelY && mouseY < panelY + 30;
    }

    public static void drag(double deltaX, double deltaY) {
        panelX += (int) deltaX;
        panelY += (int) deltaY;
    }

    public static boolean handleMouseDrag(double mouseX, double mouseY) {
        if (!isVisible) return false;
        return scrollHandler.handleMouseDrag(mouseX, mouseY, PANEL_WIDTH, PANEL_HEIGHT);
    }

    public static boolean handleMouseRelease(double mouseX, double mouseY, int button) {
        return scrollHandler.handleMouseRelease(button);
    }

    public static boolean handleScroll(double mouseX, double mouseY, double amount) {
        if (!isVisible) return false;
        return scrollHandler.handleScroll(mouseX, mouseY, amount, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT);
    }
}
