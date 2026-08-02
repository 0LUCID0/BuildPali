package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Multi-line text area widget.
 */
public class TextAreaWidget implements GuiWidget {
    private final int x, y, width, height;
    private StringBuilder text = new StringBuilder();
    private boolean focused = false;
    private final String placeholder;
    private int scrollOffset = 0;

    public TextAreaWidget(int x, int y, int width, int height, Text placeholder) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.placeholder = placeholder.getString();
    }

    public String getText() {
        return text.toString();
    }

    public void setText(String text) {
        this.text = new StringBuilder(text);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int border = focused ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("border");
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, border);
        context.fill(x, y, x + width, y + height, UIThemeManager.getColor("surface"));
        context.fill(x + 1, y + 1, x + width - 1, y + height - 1, UIThemeManager.getColor("background"));

        String displayText = text.length() > 0 ? text.toString() : placeholder;
        int textColor = text.length() > 0 ? UIThemeManager.getColor("text_primary") : UIThemeManager.getColor("text_tertiary");

        var tr = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        int maxCharsPerLine = (width - 6) / tr.getWidth("M");

        String[] lines = displayText.split("\n");
        int lineHeight = tr.fontHeight + 2;
        int currentY = y + 3;

        for (int i = 0; i < Math.min(lines.length, (height - 6) / lineHeight); i++) {
            if (currentY + lineHeight > y + height) break;

            String line = lines[i].length() > maxCharsPerLine ?
                    lines[i].substring(0, maxCharsPerLine) : lines[i];

            context.drawText(tr, Text.literal(line), x + 3, currentY, textColor, false);
            currentY += lineHeight;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean wasInBounds = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        focused = wasInBounds;
        return wasInBounds;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            scrollOffset -= (int) vertical;
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!focused) return false;

        if (keyCode == 256) { // ESC
            focused = false;
            return true;
        } else if (keyCode == 257) { // ENTER
            text.append("\n");
            return true;
        } else if (keyCode == 259) { // BACKSPACE
            if (text.length() > 0) {
                text.deleteCharAt(text.length() - 1);
            }
            return true;
        }
        return false;
    }

    public void typeCharacter(char c) {
        if (focused && c >= 32 && c < 127) {
            text.append(c);
        }
    }

    @Override
    public boolean isActive() {
        return focused;
    }
}
