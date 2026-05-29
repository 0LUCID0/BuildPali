package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * 바닐라 스타일 토글 위젯 — 네이티브 체크박스 스프라이트 사용.
 */
public class ToggleWidget implements GuiWidget {
    private final int x, y, width, height;
    private boolean value;

    private static final Identifier CHECKBOX_ON    = Identifier.of("minecraft", "widget/checkbox_selected");
    private static final Identifier CHECKBOX_ON_H  = Identifier.of("minecraft", "widget/checkbox_selected_highlighted");
    private static final Identifier CHECKBOX_OFF   = Identifier.of("minecraft", "widget/checkbox");
    private static final Identifier CHECKBOX_OFF_H = Identifier.of("minecraft", "widget/checkbox_highlighted");

    public ToggleWidget(int x, int y, int width, int height, boolean defaultValue) {
        this.x = x; this.y = y; this.width = width; this.height = height;
        this.value = defaultValue;
    }

    public boolean getValue() { return value; }
    public void setValue(boolean value) { this.value = value; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        Identifier tex = value ? (hovered ? CHECKBOX_ON_H : CHECKBOX_ON)
                               : (hovered ? CHECKBOX_OFF_H : CHECKBOX_OFF);
        context.drawGuiTexture(tex, x, y, width, height);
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
