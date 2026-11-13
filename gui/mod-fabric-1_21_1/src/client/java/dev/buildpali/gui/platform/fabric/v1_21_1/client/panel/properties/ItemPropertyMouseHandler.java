package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.minecraft.item.ItemStack;

import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

/**
 * Handles mouse hit-testing, clicks, checkbox toggles, and button events for the item properties panel.
 */
public final class ItemPropertyMouseHandler {

    private ItemPropertyMouseHandler() {}

    public static boolean handleClick(
            double mouseX,
            double mouseY,
            int panelX,
            int panelY,
            int panelWidth,
            int panelHeight,
            ItemStack selectedItem,
            ItemPropertyInputEditor inputEditor,
            ItemPropertyScrollHandler scrollHandler,
            Runnable onApply,
            Runnable onHide
    ) {
        if (ViewportRenderer.isCloseButtonClicked(mouseX, mouseY, panelX, panelY, panelWidth)) {
            onHide.run();
            return true;
        }

        if (scrollHandler.handleScrollbarClicks(mouseX, mouseY, panelX, panelY, panelWidth, panelHeight)) {
            return true;
        }

        int scrollAreaY = panelY + ViewportRenderer.TITLE_HEIGHT;
        int scrollAreaHeight = panelHeight - 75 - 30;

        if (mouseY < scrollAreaY || mouseY >= scrollAreaY + scrollAreaHeight) {
            return false;
        }

        int baseX = panelX - scrollHandler.getScrollOffsetX();
        int fieldX = baseX + 20;
        int fieldWidth = 250;
        int fieldHeight = 16;
        int currentY = scrollAreaY - scrollHandler.getScrollOffsetY();

        currentY += 20; // Basic info header
        currentY += 15; // ID label
        currentY += 20; // ID value

        // Count
        if (ItemPropertyInputEditor.isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight)) {
            inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.COUNT);
            return true;
        }
        currentY += 15 + fieldHeight + 15 + 5;

        // Durability
        if (selectedItem.isDamageable()) {
            if (ItemPropertyInputEditor.isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight)) {
                inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.DAMAGE);
                return true;
            }
            currentY += 15 + fieldHeight + 15 + 5;
        }

        currentY += 20; // Display info header

        // Display name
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

        // Add lore
        if (mouseX >= fieldX && mouseX < fieldX + 80 &&
            mouseY >= currentY && mouseY < currentY + 16) {
            loreInputs.add("");
            inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.LORE);
            inputEditor.setCurrentLoreIndex(loreInputs.size() - 1);
            return true;
        }
        currentY += 20;

        // Unbreakable checkbox
        currentY += 15;
        int checkboxX = fieldX;
        if (mouseX >= checkboxX && mouseX < checkboxX + LeverComponent.SWITCH_W + 2 &&
            mouseY >= currentY && mouseY < currentY + 14) {
            inputEditor.toggleUnbreakableInput();
            return true;
        }
        currentY += 20;

        // Enchants header skip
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

        // Apply button
        int buttonX = baseX + 20;
        int buttonWidth = 120;
        int buttonHeight = 25;
        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= currentY && mouseY < currentY + buttonHeight) {
            onApply.run();
            return true;
        }

        // Click outside field cancels active input focus
        inputEditor.setCurrentEditField(ItemPropertyInputEditor.EditField.NONE);
        inputEditor.setCurrentLoreIndex(-1);

        return false;
    }
}
