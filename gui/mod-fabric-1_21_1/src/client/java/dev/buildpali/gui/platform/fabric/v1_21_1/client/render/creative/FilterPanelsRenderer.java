package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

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

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§a⚙ 속성 필터", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int sliderWidth = width - 30;

        var settings = enhancedTab.getPropertyFilter().getSettings();

        // 밝기 필터
        context.drawTextWithShadow(textRenderer, "§e밝기 레벨:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        boolean lightToggle = settings.filterByLight;
        FeatureWidgetRenderer.renderToggle(context, contentX, currentY, lightToggle);
        context.drawTextWithShadow(textRenderer, lightToggle ? "활성" : "비활성",
            contentX + 40, currentY + 2, lightToggle ? 0xFF00FF00 : 0xFF888888);
        currentY += 20;

        if (lightToggle) {
            context.drawTextWithShadow(textRenderer,
                String.format("최소: %d", settings.minLightLevel), contentX, currentY, 0xFFAAAAAA);
            currentY += 12;
            FeatureWidgetRenderer.renderSlider(context, contentX, currentY, sliderWidth, settings.minLightLevel, 0, 15);
            currentY += 20;

            context.drawTextWithShadow(textRenderer,
                String.format("최대: %d", settings.maxLightLevel), contentX, currentY, 0xFFAAAAAA);
            currentY += 12;
            FeatureWidgetRenderer.renderSlider(context, contentX, currentY, sliderWidth, settings.maxLightLevel, 0, 15);
            currentY += 20;
        }

        // 폭발 저항 필터
        context.drawTextWithShadow(textRenderer, "§e폭발 저항:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        boolean blastToggle = settings.filterByBlastResistance;
        FeatureWidgetRenderer.renderToggle(context, contentX, currentY, blastToggle);
        context.drawTextWithShadow(textRenderer, blastToggle ? "활성" : "비활성",
            contentX + 40, currentY + 2, blastToggle ? 0xFF00FF00 : 0xFF888888);
        currentY += 20;

        if (blastToggle) {
            context.drawTextWithShadow(textRenderer,
                String.format("최소: %.1f", settings.minBlastResistance), contentX, currentY, 0xFFAAAAAA);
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

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l필터 적용",
            buttonX + 20, buttonY + 8, 0xFFFFFF);
    }

    public static void renderColorFilterPanel(DrawContext context, int startX, int startY,
                                             int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 250;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§6색상 필터", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        int[] colors = {0xFFFF0000, 0xFFFF8800, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0088FF, 0xFF8800FF, 0xFFFF00FF};

        context.drawTextWithShadow(textRenderer, "§e색상 선택:", contentX, currentY, 0xFFFFFF);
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

        context.drawTextWithShadow(textRenderer, "§e유사도:", contentX, currentY, 0xFFFFFF);
        currentY += 15;
        FeatureWidgetRenderer.renderSlider(context, contentX, currentY, width - 30, 50, 0, 100);
        currentY += 20;

        context.drawTextWithShadow(textRenderer, "50%", contentX + (width - 30) / 2 - 10, currentY, 0xFFAAAAAA);
    }

    public static void renderBlockStateInspectorPanel(DrawContext context, int startX, int startY,
                                                      int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        FeatureWidgetRenderer.renderPanelBackground(context, panelX, panelY, width, height, "§d⚡ BlockState 에디터", textRenderer);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e사용 방법:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§71. 블록을 선택하세요", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§72. Ctrl+클릭으로 속성 편집", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§73. 방향, 상태 등을 변경", contentX + 5, currentY, 0xFFAAAAAA);
    }
}