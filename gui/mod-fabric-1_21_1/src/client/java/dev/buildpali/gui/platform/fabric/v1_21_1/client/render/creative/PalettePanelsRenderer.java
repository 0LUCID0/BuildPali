package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlotRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;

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

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height,
            Text.translatable("gui.creative.palette.custom_collection").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        var collections = CustomCollectionManager.getAllCollections();

        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.my_collections").getString(), contentX, currentY, textCol);
        currentY += 15;

        int index = 0;
        for (var collection : collections) {
            if (index >= 5) break;

            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.palette.collection_entry", collection.name, String.valueOf(collection.getBlocks().size())).getString(),
                contentX + 5, currentY, textCol);
            currentY += 15;
            index++;
        }

        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        int accentBg = EditorStyle.get(EditorStyle.Token.ACCENT);
        int onAccent = EditorStyle.contrastTextOn(accentBg);

        if (collections.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.no_collections").getString(), contentX + 5, currentY, mutedCol);
        }

        currentY += 20;

        int buttonWidth = 120;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, accentBg);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.new_collection").getString(),
            buttonX + 15, buttonY + 8, onAccent);
    }

    public static void renderGradientBuilderPanel(DrawContext context, int startX, int startY,
                                                   int panelWidth, TextRenderer textRenderer,
                                                   EnhancedFeaturePanelManager panelManager) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height,
            Text.translatable("gui.creative.palette.gradient_builder").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int accentBg = EditorStyle.get(EditorStyle.Token.ACCENT);

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.start_block").getString(), contentX, currentY, textCol);
        currentY += 15;

        var startBlock = panelManager.getGradientStartBlock();
        if (startBlock != null) {
            ItemStack stack = new ItemStack(startBlock);
            SlotRenderer.renderItemSlot(context, contentX, currentY, stack, textRenderer);
        } else {
            SlotRenderer.renderEmptySlot(context, contentX, currentY);
        }
        currentY += 25;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.end_block").getString(), contentX, currentY, textCol);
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

        context.fill(buttonX, currentY, buttonX + buttonWidth, currentY + buttonHeight, accentBg);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.create_gradient").getString(),
            buttonX + 5, currentY + 8, EditorStyle.contrastTextOn(accentBg));
    }

    public static void renderShareCodecPanel(DrawContext context, int startX, int startY,
                                              int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height,
            Text.translatable("gui.creative.palette.palette_share").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int accentBg = EditorStyle.get(EditorStyle.Token.ACCENT);

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.export_code").getString(),
            contentX, currentY, EditorStyle.get(EditorStyle.Token.TEXT));
        currentY += 15;

        int boxWidth = width - 30;
        context.fill(contentX, currentY, contentX + boxWidth, currentY + 40, EditorStyle.get(EditorStyle.Token.BORDER));
        context.fill(contentX + 1, currentY + 1, contentX + boxWidth - 1, currentY + 39, EditorStyle.get(EditorStyle.Token.SECTION_BG));
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.code_placeholder").getString(),
            contentX + 10, currentY + 15, EditorStyle.get(EditorStyle.Token.TEXT_MUTED));

        currentY += 50;

        int buttonWidth = 80;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        context.fill(buttonX, currentY, buttonX + buttonWidth, currentY + buttonHeight, accentBg);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.copy_clipboard").getString(),
            buttonX + 5, currentY + 8, EditorStyle.contrastTextOn(accentBg));
    }

    public static void renderPalettePresetPanel(DrawContext context, int startX, int startY,
                                                 int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height,
            Text.translatable("gui.creative.palette.palette_preset").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        int accentBg = EditorStyle.get(EditorStyle.Token.ACCENT);

        var presets = PalettePresetManager.getAllPresets();

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.saved_presets").getString(), contentX, currentY, textCol);
        currentY += 15;

        int index = 0;
        for (var preset : presets) {
            if (index >= 5) break;

            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.palette.preset_entry", preset.name, String.valueOf(preset.blockIds.size())).getString(),
                contentX + 5, currentY, textCol);
            currentY += 15;
            index++;
        }

        if (presets.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.no_presets").getString(), contentX + 5, currentY, mutedCol);
        }

        currentY += 20;

        int buttonWidth = 140;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, accentBg);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.palette.save_current_hotbar").getString(),
            buttonX + 20, buttonY + 8, EditorStyle.contrastTextOn(accentBg));
    }
}