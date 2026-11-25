package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

/**
 * Common UI widget rendering utilities for creative overlay panels.
 */
@Environment(EnvType.CLIENT)
public final class FeatureWidgetRenderer {
    private FeatureWidgetRenderer() {}

    public static void renderPanelBackground(DrawContext context, int panelX, int panelY,
                                            int width, int height, String title,
                                            TextRenderer textRenderer) {
        int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);
        int bgCol = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
        context.fill(panelX, panelY, panelX + width, panelY + height, borderCol);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, bgCol);

        // Title
        context.drawTextWithShadow(textRenderer, title, panelX + 10, panelY + 10, EditorStyle.get(EditorStyle.Token.TEXT));

        // Close button
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        int dangerBg = EditorStyle.semanticDangerText();
        context.fill(closeX, closeY, closeX + 20, closeY + 20, dangerBg);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, EditorStyle.contrastTextOn(dangerBg));
    }

    /** An on/off switch drawn as the editor's levers draw theirs, in the 30x14 place clicks are taken. */
    public static void renderToggle(DrawContext context, int x, int y, boolean enabled) {
        LeverComponent.drawSwitch(context, x + 5, y + 2, enabled, enabled ? 1f : 0f);
    }

    public static void renderSlider(DrawContext context, int x, int y, int width, int value, int min, int max) {
        context.fill(x, y, x + width, y + 4, EditorStyle.get(EditorStyle.Token.BORDER));

        int range = max - min;
        int normalizedValue = value - min;
        int handleX = x + (range > 0 ? (width * normalizedValue / range) : 0);

        context.fill(x, y, handleX, y + 4, EditorStyle.get(EditorStyle.Token.ACCENT));
        context.fill(handleX - 3, y - 3, handleX + 3, y + 7, EditorStyle.get(EditorStyle.Token.TEXT));
    }
}