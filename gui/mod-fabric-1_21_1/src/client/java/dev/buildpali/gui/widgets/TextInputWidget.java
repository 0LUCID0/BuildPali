package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 바닐라 스타일 텍스트 입력 위젯.
 * 포커스 테두리, 클리핑, 커서 깜빡임 적용.
 */
public class TextInputWidget implements GuiWidget {
    private final int x, y, width, height;
    private StringBuilder text = new StringBuilder();
    private boolean focused = false;
    private int cursorPos = 0;
    private final String placeholder;

    public TextInputWidget(int x, int y, int width, int height, Text placeholder) {
        this.x = x; this.y = y; this.width = width; this.height = height;
        this.placeholder = placeholder.getString();
    }

    public String getText() { return text.toString(); }
    public void setText(String t) { this.text = new StringBuilder(t); cursorPos = text.length(); }
    public boolean isFocused() { return focused; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // 개선: 호버 상태 감지
        boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;

        // 개선: 테두리 색상 (포커스/호버/평상시 구분)
        int borderColor;
        int accent = UIThemeManager.getColor("primary");
        int border = UIThemeManager.getColor("border");
        if (focused) {
            borderColor = accent;
        } else if (hovered) {
            borderColor = UIThemeManager.getLightenColor(border, 0.18f);
        } else {
            borderColor = border;
        }

        // 외부 테두리 (2px로 강화)
        context.fill(x - 2, y - 2, x + width + 2, y + height + 2, borderColor);

        // 내부 배경: 더 어두운 검정 (밝은 텍스트와 대비 향상)
        int bgColor = UIThemeManager.getColor("surface");
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, bgColor);
        context.fill(x, y, x + width, y + height, UIThemeManager.getColor("background"));

        String displayText = text.length() > 0 ? text.toString() : placeholder;
        // 개선: 텍스트 색상 (더 밝은 흰색)
        int textColor = text.length() > 0 ? UIThemeManager.getColor("text_primary") : UIThemeManager.getColor("text_tertiary");

        // 긴 텍스트가 넘치지 않도록 클리핑
        context.enableScissor(x + 2, y, x + width - 2, y + height);
        context.drawText(MinecraftClient.getInstance().textRenderer,
                Text.literal(displayText), x + 4, y + (height - 8) / 2, textColor, false);
        context.disableScissor();

        // 커서 깜빡임 (포커스 상태에서만)
        if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cursorX = x + 4 + MinecraftClient.getInstance().textRenderer
                    .getWidth(text.substring(0, Math.min(cursorPos, text.length())));
            context.fill(cursorX, y + 2, cursorX + 1, y + height - 2, UIThemeManager.getColor("text_primary"));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean inBounds = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        focused = inBounds;
        if (inBounds) cursorPos = text.length();
        return inBounds;
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) { return false; }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!focused) return false;
        switch (keyCode) {
            case 256: focused = false; return true;        // ESC
            case 257: focused = false; return true;        // ENTER
            case 259: if (cursorPos > 0) { text.deleteCharAt(cursorPos - 1); cursorPos--; } return true; // BACKSPACE
            case 261: if (cursorPos < text.length()) text.deleteCharAt(cursorPos); return true; // DELETE
            case 263: cursorPos = Math.max(0, cursorPos - 1); return true;           // LEFT
            case 262: cursorPos = Math.min(text.length(), cursorPos + 1); return true; // RIGHT
        }
        return false;
    }

    public void typeCharacter(char c) {
        if (focused && c >= 32 && c < 127) { text.insert(cursorPos, c); cursorPos++; }
    }

    @Override public boolean isActive() { return focused; }
}
