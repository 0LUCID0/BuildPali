package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * Renders palette and collection management panels: Custom Collections, Gradient Builder, Share Codec, Palette Presets.
 */
@Environment(EnvType.CLIENT)
public final class PalettePanelsRenderer {
    private PalettePanelsRenderer() {}

    public static void renderCustomCollectionsPanel(DrawContext context, int startX, int startY,
                                                     int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§b커스텀 컬렉션", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        var collections = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager.getAllCollections();

        context.drawTextWithShadow(textRenderer, "§e내 컬렉션:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int index = 0;
        for (var collection : collections) {
            if (index >= 5) break;

            context.drawTextWithShadow(textRenderer,
                "§7" + collection.name + " (" + collection.getBlocks().size() + "개)",
                contentX + 5, currentY, 0xFFFFFF);
            currentY += 15;
            index++;
        }

        if (collections.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "§7컬렉션이 없습니다", contentX + 5, currentY, 0xFF888888);
        }

        currentY += 20;

        int buttonWidth = 120;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l+ 새 컬렉션",
            buttonX + 15, buttonY + 8, 0xFFFFFF);
    }

    public static void renderGradientBuilderPanel(DrawContext context, int startX, int startY,
                                                   int panelWidth, TextRenderer textRenderer,
                                                   EnhancedFeaturePanelManager panelManager) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§e그라데이션 빌더", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e시작 블록:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        var startBlock = panelManager.getGradientStartBlock();
        if (startBlock != null) {
            ItemStack stack = new ItemStack(startBlock);
            SlotRenderer.renderItemSlot(context, contentX, currentY, stack, textRenderer);
        } else {
            SlotRenderer.renderEmptySlot(context, contentX, currentY);
        }
        currentY += 25;

        context.drawTextWithShadow(textRenderer, "§e끝 블록:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        var endBlock = panelManager.getGradientEndBlock();
        if (endBlock != null) {
            ItemStack stack = new ItemStack(endBlock);
            SlotRenderer.renderItemSlot(context, contentX, currentY, stack, textRenderer);
        } else {
            SlotRenderer.renderEmptySlot(context, contentX, currentY);
        }
        currentY += 30;

        int buttonWidth = 100;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        context.fill(buttonX, currentY, buttonX + buttonWidth, currentY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l그라데이션 생성",
            buttonX + 5, currentY + 8, 0xFFFFFF);
    }

    public static void renderShareCodecPanel(DrawContext context, int startX, int startY,
                                              int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§9팔레트 공유", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e코드 내보내기:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int boxWidth = width - 30;
        context.fill(contentX, currentY, contentX + boxWidth, currentY + 40, 0xFF3E3E3E);
        context.fill(contentX + 1, currentY + 1, contentX + boxWidth - 1, currentY + 39, 0xFF1C1C1C);
        context.drawTextWithShadow(textRenderer, "§7[코드가 여기 표시됩니다]",
            contentX + 10, currentY + 15, 0xFF888888);

        currentY += 50;

        int buttonWidth = 80;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        context.fill(buttonX, currentY, buttonX + buttonWidth, currentY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l클립보드 복사",
            buttonX + 5, currentY + 8, 0xFFFFFF);
    }

    public static void renderPalettePresetPanel(DrawContext context, int startX, int startY,
                                                 int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§6팔레트 프리셋", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        var presets = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager.getAllPresets();

        context.drawTextWithShadow(textRenderer, "§e저장된 프리셋:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int index = 0;
        for (var preset : presets) {
            if (index >= 5) break;

            context.drawTextWithShadow(textRenderer,
                "§7" + preset.name + " (" + preset.blockIds.size() + "개)",
                contentX + 5, currentY, 0xFFFFFF);
            currentY += 15;
            index++;
        }

        if (presets.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "§7프리셋이 없습니다", contentX + 5, currentY, 0xFF888888);
        }

        currentY += 20;

        int buttonWidth = 140;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l현재 핫바 저장",
            buttonX + 20, buttonY + 8, 0xFFFFFF);
    }
}