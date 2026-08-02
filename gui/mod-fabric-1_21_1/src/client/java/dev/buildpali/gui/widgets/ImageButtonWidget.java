package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * Theme-aware image button widget for non-owo widget surfaces.
 */
public class ImageButtonWidget implements GuiWidget {
    private final int x, y, width, height;
    private final Identifier image;
    private final Runnable onPress;
    private final String tooltip;
    private boolean hovered = false;

    public ImageButtonWidget(int x, int y, int width, int height, Identifier image, String tooltip, Runnable onPress) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.image = image;
        this.tooltip = tooltip == null ? "" : tooltip;
        this.onPress = onPress;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        int border = hovered ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("border");
        int bg = hovered ? UIThemeManager.getLightenColor(UIThemeManager.getColor("surface_variant"), 0.08f)
                : UIThemeManager.getColor("surface_variant");

        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, border);
        context.fill(x, y, x + width, y + height, bg);

        int iconSize = Math.min(width - 6, height - 6);
        int iconX = x + (width - iconSize) / 2;
        int iconY = y + (height - iconSize) / 2;
        context.drawTexture(image, iconX, iconY, 0, 0, iconSize, iconSize, 16, 16);

        if (hovered && !tooltip.isEmpty()) {
            int tw = net.minecraft.client.MinecraftClient.getInstance().textRenderer.getWidth(tooltip) + 8;
            int th = 12;
            context.fill(mouseX, mouseY - th - 2, mouseX + tw, mouseY - 2, UIThemeManager.getColor("surface"));
            context.fill(mouseX - 1, mouseY - th - 3, mouseX + tw + 1, mouseY - 1, UIThemeManager.getColor("border"));
            context.drawText(net.minecraft.client.MinecraftClient.getInstance().textRenderer, tooltip, mouseX + 4, mouseY - th + 1, UIThemeManager.getColor("text_primary"), false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            if (onPress != null) onPress.run();
            return true;
        }
        return false;
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) { return false; }
    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) { return false; }
    @Override public boolean isActive() { return hovered; }
}
