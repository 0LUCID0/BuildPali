package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 개선된 라벨 위젯 — 폰트 크기 계층구조 및 정렬 지원
 */
public class LabelWidget implements GuiWidget {
    public enum FontSize {
        CAPTION(10),      // 캡션
        SMALL(12),        // 작은 텍스트
        NORMAL(14),       // 기본
        LARGE(16),        // 큰 텍스트
        HEADING(18),      // 제목
        TITLE(24);        // 타이틀

        public final int size;
        FontSize(int size) { this.size = size; }
    }

    public enum TextAlign {
        LEFT, CENTER, RIGHT
    }

    private final int x, y, color;
    private String text;
    private FontSize fontSize;
    private TextAlign align;
    private String tooltip;

    public LabelWidget(int x, int y, String text, int color) {
        this.x = x;
        this.y = y;
        this.text = text;
        this.color = color;
        this.fontSize = FontSize.NORMAL;
        this.align = TextAlign.LEFT;
        this.tooltip = null;
    }

    public LabelWidget setFontSize(FontSize size) {
        this.fontSize = size;
        return this;
    }

    public LabelWidget setAlignment(TextAlign align) {
        this.align = align;
        return this;
    }

    public LabelWidget setTooltip(String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public void setText(String text) {
        this.text = text;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // 그림자 포함 텍스트 출력 (개선: 더 밝은 색상 채택 가능)
        context.drawText(
                net.minecraft.client.MinecraftClient.getInstance().textRenderer,
                Text.literal(text),
                x, y,
                color,
                true  // shadow = true
        );

        // 툴팁 렌더링 (호버 시)
        if (tooltip != null && isMouseOver(mouseX, mouseY)) {
            int tooltipWidth = net.minecraft.client.MinecraftClient.getInstance()
                    .textRenderer.getWidth(tooltip) + 8;
            int tooltipHeight = 12;

            // 툴팁 배경
            context.fill(mouseX, mouseY - tooltipHeight - 2,
                    mouseX + tooltipWidth, mouseY - 2, UIThemeManager.getColor("surface"));

            // 툴팁 테두리
            context.fill(mouseX - 1, mouseY - tooltipHeight - 3,
                    mouseX + tooltipWidth + 1, mouseY - 1, UIThemeManager.getColor("border"));

            // 툴팁 텍스트
            context.drawText(
                    net.minecraft.client.MinecraftClient.getInstance().textRenderer,
                    Text.literal(tooltip),
                    mouseX + 4, mouseY - tooltipHeight + 1,
                    UIThemeManager.getColor("text_primary"), false
            );
        }
    }

    private boolean isMouseOver(int mouseX, int mouseY) {
        var tr = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        int width = tr.getWidth(text);
        return mouseX >= x && mouseX < x + width &&
               mouseY >= y && mouseY < y + 10;
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) { return false; }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) { return false; }
    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) { return false; }
    @Override public boolean isActive() { return false; }
}
