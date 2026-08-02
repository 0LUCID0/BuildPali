package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.gui.DrawContext;

/**
 * 바닐라 스타일 토글 위젯 — 네이티브 체크박스 스프라이트 사용.
 */
public class ToggleWidget implements GuiWidget {
    private final int x, y, width, height;
    private boolean value;

    public ToggleWidget(int x, int y, int width, int height, boolean defaultValue) {
        this.x = x; this.y = y; this.width = width; this.height = height;
        this.value = defaultValue;
    }

    public boolean getValue() { return value; }
    public void setValue(boolean value) { this.value = value; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        int border = hovered ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("border");
        int bg = value ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("surface");
        int mark = UIThemeManager.getColor("text_primary");
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, border);
        context.fill(x, y, x + width, y + height, bg);
        if (value) {
            int inset = Math.max(2, width / 4);
            context.fill(x + inset, y + inset, x + width - inset, y + height - inset, mark);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            value = !value;
            return true;
        }
        return false;
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) { return false; }
    @Override public boolean keyPressed(int k, int s, int m) { return false; }
    @Override public boolean isActive() { return false; }
}
