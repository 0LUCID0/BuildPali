package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * Common UI widget rendering utilities for creative overlay panels.
 */
@Environment(EnvType.CLIENT)
public final class FeatureWidgetRenderer {
    private FeatureWidgetRenderer() {}

    public static void renderPanelBackground(DrawContext context, int panelX, int panelY,
                                            int width, int height, String title,
                                            TextRenderer textRenderer) {
        // Semi-transparent background
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // Title
        context.drawTextWithShadow(textRenderer, title, panelX + 10, panelY + 10, 0xFFFFFF);

        // Close button
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);
    }

    public static void renderToggle(DrawContext context, int x, int y, boolean enabled) {
        int bgColor = enabled ? 0xFF2D7D46 : 0xFF3E3E3E;
        context.fill(x, y, x + 30, y + 14, bgColor);
        context.fill(x + 1, y + 1, x + 29, y + 13, 0xFF1C1C1C);

        if (enabled) {
            context.fill(x + 16, y + 3, x + 27, y + 11, 0xFF00FF00);
        } else {
            context.fill(x + 3, y + 3, x + 14, y + 11, 0xFF888888);
        }
    }

    public static void renderSlider(DrawContext context, int x, int y, int width, int value, int min, int max) {
        context.fill(x, y, x + width, y + 4, 0xFF3E3E3E);

        int range = max - min;
        int normalizedValue = value - min;
        int handleX = x + (range > 0 ? (width * normalizedValue / range) : 0);

        context.fill(x, y, handleX, y + 4, 0xFF4A9EFF);
        context.fill(handleX - 3, y - 3, handleX + 3, y + 7, 0xFFFFFFFF);
    }
}