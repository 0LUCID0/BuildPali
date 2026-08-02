package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * 마인크래프트 네이티브 슬라이더 스프라이트 기반 고퀄리티 슬라이더 위젯.
 */
public class SliderWidget implements GuiWidget {
    private final int x, y, width, height;
    private final double minValue, maxValue;
    private double currentValue;
    private boolean dragging = false;

    public SliderWidget(int x, int y, int width, int height,
                        double minValue, double maxValue, double defaultValue) {
        this.x = x; this.y = y; this.width = width; this.height = height;
        this.minValue = minValue; this.maxValue = maxValue;
        this.currentValue = MathHelper.clamp(defaultValue, minValue, maxValue);
    }

    public void setValue(double value) { currentValue = MathHelper.clamp(value, minValue, maxValue); }
    public double getValue() { return currentValue; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean hovered = isMouseOver(mouseX, mouseY) || dragging;
        int accent = UIThemeManager.getColor("primary");
        int border = UIThemeManager.getColor("border");
        int surface = UIThemeManager.getColor("surface");
        int surfaceVariant = UIThemeManager.getColor("surface_variant");
        int textPrimary = UIThemeManager.getColor("text_primary");

        // 개선: 배경 테두리 (호버/드래그 시 강조)
        int borderColor = hovered || dragging ? accent : border;
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, borderColor);
        
        // 배경 색상 (더 어두운 톤)
        context.fill(x, y, x + width, y + height, surface);
        
        // 호버 할 때 배경 강조
        if (hovered) {
            context.fill(x + 1, y + 1, x + width - 1, y + height - 1, surfaceVariant);
        }

        // 핸들 (핸들 너비 8px 기준)
        double ratio = (currentValue - minValue) / (maxValue - minValue);
        int handleX = x + (int) ((width - 8) * ratio);
        
        // 개선: 핸들 배경 테두리
        context.fill(handleX - 1, y - 1, handleX + 9, y + height + 1,
                hovered || dragging ? accent : border);
        
        // 핸들 배경
        context.fill(handleX, y, handleX + 8, y + height, accent);
        
        // 호버 시 핸들 강조
        if (hovered || dragging) {
            context.fill(handleX + 1, y + 1, handleX + 7, y + height - 1, UIThemeManager.getLightenColor(accent, 0.1f));
        }

        // 현재 값 텍스트 (표시)
        String valText = String.format("%.1f", currentValue);
        int tw = MinecraftClient.getInstance().textRenderer.getWidth(valText);
        int tx = x + (width - tw) / 2;
        context.drawText(MinecraftClient.getInstance().textRenderer,
                Text.literal(valText), tx, y + (height - 8) / 2, textPrimary, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        if (isMouseOver(mouseX, mouseY)) {
            dragging = true;
            updateValue(mouseX);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (isMouseOver(mouseX, mouseY)) {
            setValue(currentValue + (maxValue - minValue) / 20.0 * vertical);
            return true;
        }
        return false;
    }

    @Override public boolean keyPressed(int k, int s, int m) { return false; }
    @Override public boolean isActive() { return dragging; }
    public void onMouseRelease() { dragging = false; }
    public void updateMousePosition(double mouseX) { if (dragging) updateValue(mouseX); }

    private void updateValue(double mouseX) {
        double ratio = MathHelper.clamp((mouseX - x) / width, 0, 1);
        currentValue = minValue + (maxValue - minValue) * ratio;
    }

    private boolean isMouseOver(double mx, double my) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }
}
