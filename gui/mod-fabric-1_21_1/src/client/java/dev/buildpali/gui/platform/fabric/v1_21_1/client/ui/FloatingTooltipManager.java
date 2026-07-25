package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 플로팅 레이블(툴팁) 통합 관리자
 * 아이콘 버튼 호버 시 화면 최상단 레이어에 부드러운 다크 툴팁 패널을 렌더링한다.
 */
public class FloatingTooltipManager {

    private static String activeTooltipText = null;
    private static String activeHotkeyHint = null;
    private static int tooltipX = 0;
    private static int tooltipY = 0;
    private static boolean isVisible = false;

    public static void setTooltip(String title, String hotkeyHint, int mouseX, int mouseY) {
        activeTooltipText = title;
        activeHotkeyHint = hotkeyHint;
        tooltipX = mouseX + 12;
        tooltipY = mouseY + 12;
        isVisible = true;
    }

    public static void clear() {
        isVisible = false;
        activeTooltipText = null;
        activeHotkeyHint = null;
    }

    public static void render(DrawContext context, TextRenderer textRenderer, int screenWidth, int screenHeight) {
        if (!isVisible || activeTooltipText == null || activeTooltipText.isEmpty() || textRenderer == null) {
            return;
        }

        String displayText = activeTooltipText;
        if (activeHotkeyHint != null && !activeHotkeyHint.isEmpty()) {
            displayText += " (" + activeHotkeyHint + ")";
        }

        int padding = 4;
        int textWidth = textRenderer.getWidth(displayText);
        int boxWidth = textWidth + padding * 2;
        int boxHeight = 11 + padding * 2;

        int renderX = tooltipX;
        int renderY = tooltipY;

        // 화면 경계 이탈 방지
        if (renderX + boxWidth > screenWidth - 4) {
            renderX = screenWidth - boxWidth - 4;
        }
        if (renderY + boxHeight > screenHeight - 4) {
            renderY = renderY - boxHeight - 16;
        }

        // 1. 툴팁 배경 (딥 다크 0xF0121212)
        context.fill(renderX, renderY, renderX + boxWidth, renderY + boxHeight, 0xF0121212);

        // 2. 테두리선 (은은한 보더 0xFF3A3A3C)
        context.fill(renderX, renderY, renderX + boxWidth, renderY + 1, 0xFF3A3A3C);
        context.fill(renderX, renderY + boxHeight - 1, renderX + boxWidth, renderY + boxHeight, 0xFF3A3A3C);
        context.fill(renderX, renderY, renderX + 1, renderY + boxHeight, 0xFF3A3A3C);
        context.fill(renderX + boxWidth - 1, renderY, renderX + boxWidth, renderY + boxHeight, 0xFF3A3A3C);

        // 3. 텍스트 렌더링
        context.drawTextWithShadow(textRenderer, Text.literal(displayText), renderX + padding, renderY + padding + 1, 0xFFFFFFFF);

        // 프레임 종료 시 리셋
        clear();
    }
}
