package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Renders filter and inspection panels: Property Filter, Color Filter, BlockState Inspector.
 */
@Environment(EnvType.CLIENT)
public final class FilterPanelsRenderer {
    private FilterPanelsRenderer() {}

    public static void renderPropertyFilterPanel(DrawContext context, int startX, int startY,
                                                int panelWidth, TextRenderer textRenderer,
                                                EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height,
            Text.translatable("gui.creative.filter.property_title").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int sliderWidth = width - 30;

        var settings = enhancedTab.getPropertyFilter().getSettings();

        // 밝기 필터
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        int okCol = EditorStyle.semanticSuccessText();
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.light_level").getString(), contentX, currentY, textCol);
        currentY += 15;

        boolean lightToggle = settings.filterByLight;
        FeatureWidgetRenderer.renderToggle(context, contentX, currentY, lightToggle);
        context.drawTextWithShadow(textRenderer,
            lightToggle ? Text.translatable("gui.creative.filter.active").getString() : Text.translatable("gui.creative.filter.inactive").getString(),
            contentX + 40, currentY + 2, lightToggle ? okCol : mutedCol);
        currentY += 20;

        if (lightToggle) {
            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.filter.min_val", String.valueOf(settings.minLightLevel)).getString(), contentX, currentY, mutedCol);
            currentY += 12;
            FeatureWidgetRenderer.renderSlider(context, contentX, currentY, sliderWidth, settings.minLightLevel, 0, 15);
            currentY += 20;

            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.filter.max_val", String.valueOf(settings.maxLightLevel)).getString(), contentX, currentY, mutedCol);
            currentY += 12;
            FeatureWidgetRenderer.renderSlider(context, contentX, currentY, sliderWidth, settings.maxLightLevel, 0, 15);
            currentY += 20;
        }

        // 폭발 저항 필터
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.blast_resistance").getString(), contentX, currentY, textCol);
        currentY += 15;

        boolean blastToggle = settings.filterByBlastResistance;
        FeatureWidgetRenderer.renderToggle(context, contentX, currentY, blastToggle);
        context.drawTextWithShadow(textRenderer,
            blastToggle ? Text.translatable("gui.creative.filter.active").getString() : Text.translatable("gui.creative.filter.inactive").getString(),
            contentX + 40, currentY + 2, blastToggle ? okCol : mutedCol);
        currentY += 20;

        if (blastToggle) {
            context.drawTextWithShadow(textRenderer,
                Text.translatable("gui.creative.filter.min_val", String.format("%.1f", settings.minBlastResistance)).getString(), contentX, currentY, mutedCol);
            currentY += 12;
            FeatureWidgetRenderer.renderSlider(context, contentX, currentY, sliderWidth,
                (int)(settings.minBlastResistance * 10), 0, 1000);
            currentY += 20;
        }

        // 적용 버튼
        int buttonWidth = 100;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        int applyBg = EditorStyle.get(EditorStyle.Token.ACCENT);
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, applyBg);
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.apply").getString(),
            buttonX + 20, buttonY + 8, EditorStyle.contrastTextOn(applyBg));
    }

    public static void renderColorFilterPanel(DrawContext context, int startX, int startY,
                                             int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 250;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height,
            Text.translatable("gui.creative.filter.color_title").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

        int[] colors = {0xFFFF0000, 0xFFFF8800, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0088FF, 0xFF8800FF, 0xFFFF00FF};

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.select_color").getString(), contentX, currentY, textCol);
        currentY += 15;

        for (int i = 0; i < 8; i++) {
            int row = i / 4;
            int col = i % 4;
            int colorX = contentX + (col * 50);
            int colorY = currentY + (row * 50);

            context.fill(colorX, colorY, colorX + 40, colorY + 40, colors[i]);
            context.fill(colorX + 1, colorY + 1, colorX + 39, colorY + 39, colors[i] | 0xFF000000);
        }

        currentY += 110;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.similarity").getString(), contentX, currentY, textCol);
        currentY += 15;
        FeatureWidgetRenderer.renderSlider(context, contentX, currentY, width - 30, 50, 0, 100);
        currentY += 20;

        context.drawTextWithShadow(textRenderer, "50%", contentX + (width - 30) / 2 - 10, currentY, mutedCol);
    }

    public static void renderBlockStateInspectorPanel(DrawContext context, int startX, int startY,
                                                      int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height,
            Text.translatable("gui.creative.filter.blockstate_title").getString(), textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.usage").getString(), contentX, currentY, EditorStyle.get(EditorStyle.Token.TEXT));
        currentY += 15;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.step1").getString(), contentX + 5, currentY, mutedCol);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.step2").getString(), contentX + 5, currentY, mutedCol);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative.filter.step3").getString(), contentX + 5, currentY, mutedCol);
    }
}