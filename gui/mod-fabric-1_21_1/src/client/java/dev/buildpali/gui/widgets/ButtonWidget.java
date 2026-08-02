package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import java.util.function.Consumer;

/**
 * 마인크래프트 네이티브 버튼 스프라이트(NineSlice) 기반 고퀄리티 버튼 위젯.
 */
public class ButtonWidget implements GuiWidget {
    private int x, y, width, height;
    private Text label;
    private Consumer<net.minecraft.client.gui.widget.ButtonWidget> onPress;
    private net.minecraft.client.gui.widget.ButtonWidget dummyButton;
    private boolean hovered = false;
    private boolean pressed = false;

    public ButtonWidget(int x, int y, int width, int height, Text label,
                        Consumer<net.minecraft.client.gui.widget.ButtonWidget> onPress) {
        this.x = x; this.y = y; this.width = width; this.height = height;
        this.label = label; this.onPress = onPress;
        this.dummyButton = net.minecraft.client.gui.widget.ButtonWidget
                .builder(label, btn -> {}).dimensions(x, y, width, height).build();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;

        // 개선: 테두리 색상 (호버/누름 상태 구분)
        int borderColor;
        int bgColor;
        int baseSurface = UIThemeManager.getColor("surface_variant");
        int accent = UIThemeManager.getColor("primary");
        
        if (pressed) {
            borderColor = UIThemeManager.getDarkenColor(accent, 0.2f);
            bgColor = UIThemeManager.getDarkenColor(baseSurface, 0.2f);
        } else if (hovered) {
            borderColor = accent;
            bgColor = UIThemeManager.getLightenColor(baseSurface, 0.08f);
        } else {
            borderColor = UIThemeManager.getColor("border");
            bgColor = baseSurface;
        }
        
        // 테두리
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, borderColor);
        
        // 배경 (네이티브 텍스처 대신 커스텀)
        context.fill(x, y, x + width, y + height, bgColor);
        
        // 호버 할 때 음영 강화
        if (hovered && !pressed) {
            context.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0x404CAF50);
        }
        
        // 누를 때 안쪽 음영
        if (pressed) {
            context.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0x2A7D3A);
        }

        // 그림자 (호버 시만)
        if (hovered) {
            context.fill(x + 2, y + height + 1, x + width + 2, y + height + 3, 0x40000000);
        }

        // 텍스트 (색상 개선)
        int tx = x + (width - MinecraftClient.getInstance().textRenderer.getWidth(label)) / 2;
        int ty = y + (height - 8) / 2;
        int textColor = hovered ? UIThemeManager.getColor("text_primary") : UIThemeManager.getColor("text_secondary");
        context.drawText(MinecraftClient.getInstance().textRenderer,
                label, tx, ty, textColor, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            pressed = true;
            onPress.accept(dummyButton);
            return true;
        }
        return false;
    }
    
    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) { return false; }
    @Override
    public boolean keyPressed(int k, int s, int m) { return false; }
    @Override
    public boolean isActive() { 
        return hovered || pressed;
    }
    
    public void onMouseRelease() {
        pressed = false;
    }

    public void setMessage(Text newLabel) {
        this.label = newLabel;
    }

    public Text getMessage() {
        return label;
    }
}
