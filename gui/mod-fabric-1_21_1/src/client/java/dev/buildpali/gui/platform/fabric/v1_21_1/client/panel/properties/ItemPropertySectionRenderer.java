package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.PanelPositionHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;

import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

/**
 * Renders the content sections of the item properties panel (icons, fields, lore, enchants, NBT).
 */
public final class ItemPropertySectionRenderer {

    private ItemPropertySectionRenderer() {}

    private static String tr(String key) {
        return Text.translatable(key).getString();
    }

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
        int textPrimary = EditorStyle.get(EditorStyle.Token.TEXT);
        int textMuted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);
        int sectionBg = EditorStyle.get(EditorStyle.Token.SECTION_BG);
        int windowBg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);

        // 1. Panel background
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, borderCol);
        context.fill(panelX + 2, panelY + 2, panelX + panelWidth - 2, panelY + panelHeight - 2, windowBg);

        // 2. Title bar
        String title = selectedItem.isEmpty() ? tr("properties.title.empty") : tr("properties.title");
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

        context.fill(iconX - 2, iconY - 2, iconX + iconSize + 2, iconY + iconSize + 2, sectionBg);
        context.fill(iconX - 1, iconY - 1, iconX + iconSize + 1, iconY + iconSize + 1, borderCol);

        if (!selectedItem.isEmpty()) {
            context.getMatrices().push();
            context.getMatrices().translate(iconX, iconY, 0);
            context.getMatrices().scale(2.0f, 2.0f, 1.0f);
            context.drawItem(selectedItem, 0, 0);
            context.drawItemInSlot(textRenderer, selectedItem, 0, 0);
            context.getMatrices().pop();
        } else {
            context.drawTextWithShadow(textRenderer, "AIR", iconX + 4, iconY + 12, textMuted);
        }
        currentY += 50;

        int fieldX = baseX + 20;
        int fieldWidth = 250;
        int fieldHeight = 16;

        // 5. Basic info
        context.drawTextWithShadow(textRenderer, tr("properties.section.basic"), baseX + 10, currentY, textPrimary);
        currentY += 20;

        context.drawTextWithShadow(textRenderer, "ID:", baseX + 10, currentY, EditorStyle.get(EditorStyle.Token.ACCENT));
        currentY += 15;
        String itemId = selectedItem.isEmpty() ? "minecraft:air" : Registries.ITEM.getId(selectedItem.getItem()).toString();
        context.drawTextWithShadow(textRenderer, "  " + itemId, baseX + 15, currentY, textMuted);
        currentY += 20;

        if (selectedItem.isEmpty()) {
            context.drawTextWithShadow(textRenderer, tr("properties.field.type"), baseX + 10, currentY, textPrimary);
            currentY += 15;
            context.drawTextWithShadow(textRenderer, tr("properties.empty.air"), baseX + 15, currentY, textMuted);
            currentY += 20;

            context.drawTextWithShadow(textRenderer, tr("properties.field.count"), baseX + 10, currentY, textPrimary);
            currentY += 15;
            context.drawTextWithShadow(textRenderer, "  0", baseX + 15, currentY, textMuted);
            currentY += 20;

            context.drawTextWithShadow(textRenderer, tr("properties.empty.slot"), baseX + 10, currentY, textMuted);

            ViewportRenderer.endViewport(context);
            ViewportRenderer.renderVerticalScrollbar(context, panelX, panelY, panelWidth, panelHeight, scrollHandler.getScrollOffsetY(), 0);
            ViewportRenderer.renderHorizontalScrollbar(context, panelX, panelY, panelWidth, panelHeight, scrollHandler.getScrollOffsetX(), 0);
            return;
        }

        // Count
        currentY = renderTextField(context, textRenderer, inputEditor, tr("properties.field.count"), inputEditor.getCountInput(),
            ItemPropertyInputEditor.EditField.COUNT, fieldX, currentY, fieldWidth, fieldHeight);
        context.drawTextWithShadow(textRenderer, "/ " + selectedItem.getMaxCount(),
            fieldX + fieldWidth + 5, currentY - 16, textMuted);
        currentY += 5;

        // Durability
        if (selectedItem.isDamageable()) {
            int maxDamage = selectedItem.getMaxDamage();
            currentY = renderTextField(context, textRenderer, inputEditor, tr("properties.field.durability"), inputEditor.getDamageInput(),
                ItemPropertyInputEditor.EditField.DAMAGE, fieldX, currentY, fieldWidth, fieldHeight);
            context.drawTextWithShadow(textRenderer, "/ " + maxDamage,
                fieldX + fieldWidth + 5, currentY - 16, textMuted);
            currentY += 5;
        }

        // 6. Display info
        context.drawTextWithShadow(textRenderer, tr("properties.section.display"), baseX + 10, currentY, textPrimary);
        currentY += 20;

        currentY = renderTextField(context, textRenderer, inputEditor, tr("properties.field.display_name"), inputEditor.getDisplayNameInput(),
            ItemPropertyInputEditor.EditField.DISPLAY_NAME, fieldX, currentY, fieldWidth, fieldHeight);
        currentY += 5;

        // Lore
        context.drawTextWithShadow(textRenderer, tr("properties.field.lore"), baseX + 10, currentY, textPrimary);
        currentY += 15;

        List<String> loreInputs = inputEditor.getLoreInputs();
        for (int i = 0; i < loreInputs.size(); i++) {
            boolean isEditing = (inputEditor.getCurrentEditField() == ItemPropertyInputEditor.EditField.LORE && inputEditor.getCurrentLoreIndex() == i);
            context.fill(fieldX, currentY, fieldX + fieldWidth, currentY + fieldHeight,
                isEditing ? borderCol : sectionBg);
            context.fill(fieldX + 1, currentY + 1, fieldX + fieldWidth - 1, currentY + fieldHeight - 1, windowBg);
            int dangerBg = EditorStyle.semanticDangerText();
            int accentBg = EditorStyle.get(EditorStyle.Token.ACCENT);
            String displayText = loreInputs.get(i) + (isEditing ? "_" : "");
            context.drawTextWithShadow(textRenderer, displayText, fieldX + 5, currentY + 4, EditorStyle.semanticWarningText());

            int deleteX = fieldX + fieldWidth + 5;
            context.fill(deleteX, currentY, deleteX + 15, currentY + fieldHeight, dangerBg);
            context.drawTextWithShadow(textRenderer, "-", deleteX + 5, currentY + 4, EditorStyle.contrastTextOn(dangerBg));

            currentY += 18;
        }

        int accentBg = EditorStyle.get(EditorStyle.Token.ACCENT);
        int onAccent = EditorStyle.contrastTextOn(accentBg);
        int addLoreX = fieldX;
        context.fill(addLoreX, currentY, addLoreX + 80, currentY + 16, accentBg);
        context.drawTextWithShadow(textRenderer, tr("properties.button.add_lore"), addLoreX + 5, currentY + 4, onAccent);
        currentY += 20;

        // Unbreakable
        context.drawTextWithShadow(textRenderer, tr("properties.field.unbreakable"), baseX + 10, currentY, textPrimary);
        currentY += 15;
        int checkboxX = fieldX;
        boolean unbreakable = inputEditor.isUnbreakableInput();
        LeverComponent.drawSwitch(context, checkboxX, currentY + 2, unbreakable, unbreakable ? 1f : 0f);
        context.drawTextWithShadow(textRenderer, unbreakable ? tr("properties.toggle.on") : tr("properties.toggle.off"),
            checkboxX + 26, currentY + 3, unbreakable ? EditorStyle.semanticSuccessText() : textMuted);
        currentY += 20;

        // 7. Enchants
        context.drawTextWithShadow(textRenderer, tr("properties.section.enchant"), baseX + 10, currentY, textPrimary);
        currentY += 20;

        var enchantments = selectedItem.getEnchantments();
        if (!enchantments.isEmpty()) {
            int warnCol = EditorStyle.semanticWarningText();
            for (var entry : enchantments.getEnchantments()) {
                RegistryEntry<Enchantment> enchantment = entry;
                int level = enchantments.getLevel(enchantment);
                String name = enchantment.getIdAsString();
                context.drawTextWithShadow(textRenderer, "  " + name + " " + level,
                    baseX + 15, currentY, warnCol);
                currentY += 15;
            }
        } else {
            context.drawTextWithShadow(textRenderer, tr("properties.empty.enchant"), baseX + 15, currentY, textMuted);
            currentY += 15;
        }
        currentY += 5;

        // 8. Custom NBT
        context.drawTextWithShadow(textRenderer, tr("properties.section.nbt"), baseX + 10, currentY, textPrimary);
        currentY += 20;

        currentY = renderTextField(context, textRenderer, inputEditor, tr("properties.field.nbt"), inputEditor.getNbtInput(),
            ItemPropertyInputEditor.EditField.NBT, fieldX, currentY, fieldWidth, fieldHeight * 3);
        currentY += 5;

        // 9. Apply button
        int buttonX = baseX + 20;
        int buttonY = currentY;
        int buttonWidth = 120;
        int buttonHeight = 25;
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, borderCol);
        context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1, buttonY + buttonHeight - 1, accentBg);
        context.drawTextWithShadow(textRenderer, tr("properties.button.apply"), buttonX + 10, buttonY + 8, onAccent);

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
        context.drawTextWithShadow(textRenderer, label, fieldX - 10, currentY, EditorStyle.get(EditorStyle.Token.TEXT));
        currentY += 15;

        boolean isEditing = (inputEditor.getCurrentEditField() == field);
        context.fill(fieldX, currentY, fieldX + fieldWidth, currentY + fieldHeight,
            isEditing ? EditorStyle.get(EditorStyle.Token.BORDER) : EditorStyle.get(EditorStyle.Token.SECTION_BG));
        context.fill(fieldX + 1, currentY + 1, fieldX + fieldWidth - 1, currentY + fieldHeight - 1,
            EditorStyle.get(EditorStyle.Token.WINDOW_BG));

        String displayText = (value != null ? value : "") + (isEditing ? "_" : "");
        context.drawTextWithShadow(textRenderer, displayText, fieldX + 5, currentY + 4, EditorStyle.get(EditorStyle.Token.TEXT));

        return currentY + fieldHeight + 15;
    }
}
