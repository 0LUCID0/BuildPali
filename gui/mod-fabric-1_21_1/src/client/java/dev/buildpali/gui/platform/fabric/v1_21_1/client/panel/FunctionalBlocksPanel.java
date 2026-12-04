package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.CustomEnchantmentScreenHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.*;
import net.minecraft.text.Text;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.gui.screen.ingame.CartographyTableScreen;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.client.gui.screen.ingame.EnchantmentScreen;
import net.minecraft.client.gui.screen.ingame.LoomScreen;
import net.minecraft.client.gui.screen.ingame.SmithingScreen;
import net.minecraft.client.gui.screen.ingame.StonecutterScreen;
import net.minecraft.screen.ScreenHandler;

/**
 * Popup that opens crafting, anvil, enchanting and other workstation screens anywhere, without placing the block.
 */
@Environment(EnvType.CLIENT)
public class FunctionalBlocksPanel {
    private static final int PANEL_WIDTH = 250;
    private static final int PANEL_HEIGHT = 350;
    private static final int BUTTON_HEIGHT = 30;

    private static boolean isVisible = false;
    private static int panelX = 0;
    private static int panelY = 0;
    private static int enchantmentPower = 15;

    private static final String[] BLOCK_NAMES = {
        "Crafting Table", "Anvil", "Enchanting Table",
        "Smithing Table", "Cartography Table", "Loom", "Stonecutter"
    };

    public static void show(int x, int y) {
        // 이미 표시되고 있으면 토글 (닫기)
        if (isVisible) {
            isVisible = false;
            return;
        }
        // 새로 열기
        isVisible = true;
        panelX = x;
        panelY = y;
    }

    public static void hide() {
        isVisible = false;
    }

    public static boolean isVisible() {
        return isVisible;
    }

    public static void render(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        if (!isVisible) return;

        int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);
        int windowBg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        int accentCol = EditorStyle.get(EditorStyle.Token.ACCENT);
        int dangerCol = EditorStyle.semanticDangerText();

        context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, borderCol);
        context.fill(panelX + 2, panelY + 2, panelX + PANEL_WIDTH - 2, panelY + PANEL_HEIGHT - 2, windowBg);

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.functional_blocks.title").getString(), panelX + 10, panelY + 10, textCol);

        context.fill(panelX + PANEL_WIDTH - 25, panelY + 5, panelX + PANEL_WIDTH - 5, panelY + 25, dangerCol);
        context.drawTextWithShadow(textRenderer, "X", panelX + PANEL_WIDTH - 17, panelY + 10, EditorStyle.contrastTextOn(dangerCol));

        int currentY = panelY + 40;

        for (int i = 0; i < BLOCK_NAMES.length; i++) {
            int buttonX = panelX + 10;
            int buttonY = currentY + (i * (BUTTON_HEIGHT + 5));
            int buttonWidth = PANEL_WIDTH - 20;

            boolean isHovered = mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
                              mouseY >= buttonY && mouseY < buttonY + BUTTON_HEIGHT;

            int bgColor = isHovered ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED) : EditorStyle.get(EditorStyle.Token.BUTTON);
            context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + BUTTON_HEIGHT, borderCol);
            context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1, buttonY + BUTTON_HEIGHT - 1, bgColor);

            int textColor = isHovered ? accentCol : textCol;
            context.drawTextWithShadow(textRenderer, BLOCK_NAMES[i], buttonX + 10, buttonY + 10, textColor);
        }

        int sliderY = currentY + (BLOCK_NAMES.length * (BUTTON_HEIGHT + 5)) + 10;
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.functional_blocks.enchant_power").getString(), panelX + 10, sliderY, textCol);
        sliderY += 15;

        int sliderX = panelX + 10;
        int sliderWidth = PANEL_WIDTH - 20;
        int sliderHeight = 4;

        context.fill(sliderX, sliderY, sliderX + sliderWidth, sliderY + sliderHeight, borderCol);

        int handleX = sliderX + (enchantmentPower * sliderWidth / 15);
        context.fill(handleX - 3, sliderY - 3, handleX + 3, sliderY + sliderHeight + 3, accentCol);

        context.drawTextWithShadow(textRenderer, enchantmentPower + " bookshelves (Level " + (enchantmentPower * 2) + ")",
            panelX + 10, sliderY + 10, mutedCol);
    }

    public static boolean isCloseButtonClicked(double mouseX, double mouseY) {
        if (!isVisible) return false;

        int closeX = panelX + PANEL_WIDTH - 25;
        int closeY = panelY + 5;

        return mouseX >= closeX && mouseX < closeX + 20 &&
               mouseY >= closeY && mouseY < closeY + 20;
    }

    public static boolean handleClick(double mouseX, double mouseY) {
        if (!isVisible) return false;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;

        int currentY = panelY + 40;

        for (int i = 0; i < BLOCK_NAMES.length; i++) {
            int buttonX = panelX + 10;
            int buttonY = currentY + (i * (BUTTON_HEIGHT + 5));
            int buttonWidth = PANEL_WIDTH - 20;

            if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
                mouseY >= buttonY && mouseY < buttonY + BUTTON_HEIGHT) {
                openFunctionalBlock(i, client);
                return true;
            }
        }

        int sliderY = currentY + (BLOCK_NAMES.length * (BUTTON_HEIGHT + 5)) + 10 + 15;
        int sliderX = panelX + 10;
        int sliderWidth = PANEL_WIDTH - 20;
        int sliderHeight = 4;

        if (mouseX >= sliderX && mouseX < sliderX + sliderWidth &&
            mouseY >= sliderY - 3 && mouseY < sliderY + sliderHeight + 3) {
            double ratio = (mouseX - sliderX) / sliderWidth;
            enchantmentPower = Math.max(0, Math.min(15, (int)(ratio * 15)));
            return true;
        }

        return false;
    }

    private static void openFunctionalBlock(int index, MinecraftClient client) {
        if (client.player == null) return;

        PlayerInventory playerInventory = client.player.getInventory();
        ScreenHandlerContext context = ScreenHandlerContext.EMPTY;

        switch (index) {
            case 0: {
                CraftingScreenHandler handler = new CraftingScreenHandler(0, playerInventory, context);
                openHandledScreen(client, handler, new CraftingScreen(
                    handler, playerInventory, Text.translatable("container.crafting")
                ));
                break;
            }
            case 1: {
                AnvilScreenHandler handler = new AnvilScreenHandler(0, playerInventory, context);
                openHandledScreen(client, handler, new AnvilScreen(
                    handler, playerInventory, Text.translatable("container.repair")
                ));
                break;
            }
            case 2: {
                CustomEnchantmentScreenHandler handler = new CustomEnchantmentScreenHandler(0, playerInventory, context, enchantmentPower);
                openHandledScreen(client, handler, new EnchantmentScreen(
                    handler, playerInventory, Text.translatable("container.enchant")
                ));
                break;
            }
            case 3: {
                SmithingScreenHandler handler = new SmithingScreenHandler(0, playerInventory, context);
                openHandledScreen(client, handler, new SmithingScreen(
                    handler, playerInventory, Text.translatable("container.upgrade")
                ));
                break;
            }
            case 4: {
                CartographyTableScreenHandler handler = new CartographyTableScreenHandler(0, playerInventory, context);
                openHandledScreen(client, handler, new CartographyTableScreen(
                    handler, playerInventory, Text.translatable("container.cartography_table")
                ));
                break;
            }
            case 5: {
                LoomScreenHandler handler = new LoomScreenHandler(0, playerInventory, context);
                openHandledScreen(client, handler, new LoomScreen(
                    handler, playerInventory, Text.translatable("container.loom")
                ));
                break;
            }
            case 6: {
                StonecutterScreenHandler handler = new StonecutterScreenHandler(0, playerInventory, context);
                openHandledScreen(client, handler, new StonecutterScreen(
                    handler, playerInventory, Text.translatable("container.stonecutter")
                ));
                break;
            }
        }
    }

    private static void openHandledScreen(MinecraftClient client, ScreenHandler handler, HandledScreen<?> screen) {
        client.player.currentScreenHandler = handler;
        client.setScreen(screen);

        // 기능 블록 화면을 닫으면 BuildPali GUI로 복귀하도록 설정
        // (화면이 닫힐 때 자동으로 BuildPali GUI를 다시 열도록 플래그 설정)
    }

    public static int getEnchantmentPower() {
        return enchantmentPower;
    }

    public static void setEnchantmentPower(int power) {
        enchantmentPower = Math.max(0, Math.min(15, power));
    }
}
