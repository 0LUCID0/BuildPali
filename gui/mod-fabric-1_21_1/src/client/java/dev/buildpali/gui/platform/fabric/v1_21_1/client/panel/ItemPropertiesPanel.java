package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.ItemPropertyDataSync;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.ItemPropertyInputEditor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.ItemPropertyMouseHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.ItemPropertyScrollHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.ItemPropertySectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * Panel for editing the selected item's name, lore, enchantments and NBT; owns its state and routes events to
 * helpers.
 *
 * Delegated components:
 * - {@link ItemPropertySectionRenderer}: Renders UI sections, inputs, enchants, and NBT fields.
 * - {@link ItemPropertyMouseHandler}: Hit-testing, clicking, lore additions/deletions, and apply button.
 * - {@link ItemPropertyInputEditor}: Manages active input fields and text edits.
 * - {@link ItemPropertyScrollHandler}: Manages horizontal and vertical viewport scrollbars.
 * - {@link ItemPropertyDataSync}: Reloads and applies ItemStack NBT and components.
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
        ItemPropertySectionRenderer.renderContent(
                context, textRenderer, selectedItem, inputEditor, scrollHandler,
                panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT
        );
    }

    public static boolean isCloseButtonClicked(double mouseX, double mouseY) {
        if (!isVisible) return false;
        return ViewportRenderer.isCloseButtonClicked(mouseX, mouseY, panelX, panelY, PANEL_WIDTH);
    }

    public static boolean handleClick(double mouseX, double mouseY) {
        if (!isVisible) return false;
        return ItemPropertyMouseHandler.handleClick(
                mouseX, mouseY, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT,
                selectedItem, inputEditor, scrollHandler,
                ItemPropertiesPanel::applyChanges, ItemPropertiesPanel::hide
        );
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
