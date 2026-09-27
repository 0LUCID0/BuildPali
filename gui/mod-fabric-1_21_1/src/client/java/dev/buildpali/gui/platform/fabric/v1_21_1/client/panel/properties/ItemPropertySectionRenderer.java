package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.i18n.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.GuiColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.PanelPositionHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.List;

/**
 * Renders the content sections of the item properties panel (icons, fields, lore, enchants, NBT).
 */
public final class ItemPropertySectionRenderer {

    private ItemPropertySectionRenderer() {}

    public static void renderContent(
            DrawContext context,
            TextRenderer textRenderer,
            ItemStack selectedItem,
            ItemPropertyInputEditor inputEditor,
            ItemPropertyScrollHandler scrollHandler,
            int panelX,
            int panelY,
            int panelWidth,
            int panelHeight
    ) {
        // 1. Panel background
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, GuiColors.BACKGROUND_DARK);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, GuiColors.BACKGROUND_BORDER);
        context.fill(panelX + 2, panelY + 2, panelX + panelWidth - 2, panelY + panelHeight - 2, GuiColors.BACKGROUND_CONTENT);

        // 2. Title bar
        String title = selectedItem.isEmpty() ? GuiText.get("properties.title.empty") : GuiText.get("properties.title");
        ViewportRenderer.renderTitleBar(context, textRenderer, panelX, panelY, panelWidth, title, true);

        // 3. Viewport scissor
        ViewportRenderer.Viewport viewport = ViewportRenderer.beginViewport(
            context, panelX, panelY, panelWidth, panelHeight,
            scrollHandler.getScrollOffsetX(), scrollHandler.getScrollOffsetY());

        int contentX = viewport.contentX;
        int contentY = viewport.contentY;
        int currentY = contentY;
        int baseX = contentX;

        // 4. Item icon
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

        // 5. Basic info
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
            ViewportRenderer.renderVerticalScrollbar(context, panelX, panelY, panelWidth, panelHeight, scrollHandler.getScrollOffsetY(), 0);
            ViewportRenderer.renderHorizontalScrollbar(context, panelX, panelY, panelWidth, panelHeight, scrollHandler.getScrollOffsetX(), 0);
            return;
        }

        // Count
        currentY = renderTextField(context, textRenderer, inputEditor, GuiText.get("properties.field.count"), inputEditor.getCountInput(),
            ItemPropertyInputEditor.EditField.COUNT, fieldX, currentY, fieldWidth, fieldHeight);
        context.drawTextWithShadow(textRenderer, "/ " + selectedItem.getMaxCount(),
            fieldX + fieldWidth + 5, currentY - 16, 0xAAAAAA);
        currentY += 5;

        // Durability
        if (selectedItem.isDamageable()) {
            int maxDamage = selectedItem.getMaxDamage();
            currentY = renderTextField(context, textRenderer, inputEditor, GuiText.get("properties.field.durability"), inputEditor.getDamageInput(),
                ItemPropertyInputEditor.EditField.DAMAGE, fieldX, currentY, fieldWidth, fieldHeight);
            context.drawTextWithShadow(textRenderer, "/ " + maxDamage,
                fieldX + fieldWidth + 5, currentY - 16, 0xAAAAAA);
            currentY += 5;
        }

        // 6. Display info
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.section.display"), baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        currentY = renderTextField(context, textRenderer, inputEditor, GuiText.get("properties.field.display_name"), inputEditor.getDisplayNameInput(),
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

        // 7. Enchants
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

        currentY = renderTextField(context, textRenderer, inputEditor, GuiText.get("properties.field.nbt"), inputEditor.getNbtInput(),
            ItemPropertyInputEditor.EditField.NBT, fieldX, currentY, fieldWidth, fieldHeight * 3);
        currentY += 5;

        // 9. Apply button
        int buttonX = baseX + 20;
        int buttonY = currentY;
        int buttonWidth = 120;
        int buttonHeight = 25;
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1, buttonY + buttonHeight - 1, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, GuiText.get("properties.button.apply"), buttonX + 10, buttonY + 8, 0xFFFFFF);

        ViewportRenderer.endViewport(context);

        // 10. Scrollbar update and rendering
        int totalContentHeight = (buttonY + buttonHeight) - contentY;
        int totalContentWidth = 290;
        scrollHandler.updateMaxScroll(totalContentWidth, totalContentHeight, viewport.width, viewport.height);

        ViewportRenderer.renderVerticalScrollbar(context, panelX, panelY, panelWidth, panelHeight,
            scrollHandler.getScrollOffsetY(), scrollHandler.getMaxScrollOffsetY());
        ViewportRenderer.renderHorizontalScrollbar(context, panelX, panelY, panelWidth, panelHeight,
            scrollHandler.getScrollOffsetX(), scrollHandler.getMaxScrollOffsetX());
    }

    private static int renderTextField(
            DrawContext context,
            TextRenderer textRenderer,
            ItemPropertyInputEditor inputEditor,
            String label,
            String value,
            ItemPropertyInputEditor.EditField field,
            int fieldX,
            int currentY,
            int fieldWidth,
            int fieldHeight
    ) {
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
}
