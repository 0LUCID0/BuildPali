package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/** AI 섹션: 건축 스타일 / 프롬프트 / 실행 / 상태. */
public final class AiSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 350;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 건축 스타일");
        String[] styleLabels = WorldEditorPanelState.STYLE_LABELS;
        int halfW = (cw - ROW_GAP) / 2;
        for (int i = 0; i < styleLabels.length; i++) {
            int col = i % 2, row = i / 2;
            int bx = cx + col * (halfW + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean sel = s.aiStyleIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, by, halfW, BTN_H);
            drawButton(ctx, tr, bx, by, halfW, BTN_H, styleLabels[i], sel, hov, false);
        }
        int styleRows = (int) Math.ceil(styleLabels.length / 2.0);
        sy += styleRows * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 건축 프롬프트");
        int textAreaH = (LABEL_H + 2) * 3 + 6;
        ctx.fill(cx, sy, cx + cw, sy + textAreaH, UIThemeManager.isLightMode() ? 0xFFEEEEEE : 0xFF1E1E1E);
        ctx.fill(cx, sy, cx + cw, sy + 1, colBorder());
        ctx.fill(cx, sy + textAreaH - 1, cx + cw, sy + textAreaH, colBorder());
        ctx.fill(cx, sy, cx + 1, sy + textAreaH, colBorder());
        ctx.fill(cx + cw - 1, sy, cx + cw, sy + textAreaH, colBorder());
        if (s.aiPrompt.isEmpty()) {
            ctx.drawTextWithShadow(tr, "§8예: 중세식 성벽을 만들어줘", cx + 4, sy + 4, colMuted());
        } else {
            int visibleLines = 0;
            int lineY = sy + 4;
            int maxCharsPerLine = Math.max(8, (cw - 10) / 6);
            String withCaret = injectCaret(s.aiPrompt, s.aiPromptFocused, s.aiCursorPos);
            String[] logicalLines = withCaret.split("\\n", -1);
            for (String logical : logicalLines) {
                int start = 0;
                do {
                    if (visibleLines >= 3) break;
                    int end = Math.min(logical.length(), start + maxCharsPerLine);
                    String seg = logical.substring(start, end);
                    ctx.drawTextWithShadow(tr, seg, cx + 4, lineY, colText());
                    lineY += LABEL_H + 2;
                    visibleLines++;
                    if (logical.isEmpty()) break;
                    start = end;
                } while (start < logical.length());
                if (visibleLines >= 3) break;
            }
        }
        sy += textAreaH + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 실행");
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "🤖  AI 에이전트 실행", false);
        int qW = (cw - ROW_GAP * 2) / 3;
        boolean hH = isOver(mouseX, mouseY, cx, sy, qW, BTN_H);
        boolean hC = isOver(mouseX, mouseY, cx + qW + ROW_GAP, sy, qW, BTN_H);
        boolean hAp = isOver(mouseX, mouseY, cx + (qW + ROW_GAP) * 2, sy, qW, BTN_H);
        drawButton(ctx, tr, cx, sy, qW, BTN_H, "📖 히스토리", false, hH, false);
        drawButton(ctx, tr, cx + qW + ROW_GAP, sy, qW, BTN_H, "✅ 승인", false, hC, false);
        drawButton(ctx, tr, cx + (qW + ROW_GAP) * 2, sy, qW, BTN_H, "❌ 거부", false, hAp, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 상태");
        ctx.drawTextWithShadow(tr, "§7" + s.aiStatus, cx + 4, sy, colMuted());
    }

    @Override
    public boolean handleClick(double mx, double my,
                                int px, int py, int pw,
                                WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = skipSectionHeader(sy);
        String[] styleLabels = WorldEditorPanelState.STYLE_LABELS;
        for (int i = 0; i < styleLabels.length; i++) {
            int col = i % 2, row = i / 2;
            int bx = cx + col * (halfW + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, halfW, BTN_H)) {
                s.aiStyleIndex = i;
                s.aiPromptFocused = false;
                s.ioFileNameFocused = false;
                return true;
            }
        }
        int styleRows = (int) Math.ceil(styleLabels.length / 2.0);
        sy += styleRows * (BTN_H + ROW_GAP) + SEC_PAD;

        int textAreaH = (LABEL_H + 2) * 3 + 6;
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, textAreaH)) {
            s.aiPromptFocused = true;
            s.ioFileNameFocused = false;
            s.aiCursorPos = Math.min(s.aiCursorPos, s.aiPrompt.length());
            s.aiSelectionStart = s.aiCursorPos;
            s.aiSelectionEnd = s.aiCursorPos;
            return true;
        }
        s.aiPromptFocused = false;
        s.aiSelectionStart = -1;
        s.aiSelectionEnd = -1;
        sy += textAreaH + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);

        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendAiCommand(
                WorldEditorPanelState.STYLE_IDS[s.aiStyleIndex],
                s.aiPrompt.isEmpty() ? "build" : s.aiPrompt);
            s.aiStatus = "AI 처리 중...";
            return true;
        }
        sy += BTN_H + ROW_GAP;
        int qW = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, qW, BTN_H)) {
            CommandBuilder.sendCommand("ai history list"); return true;
        }
        if (isOver(mx, my, cx + qW + ROW_GAP, sy, qW, BTN_H)) {
            CommandBuilder.sendCommand("ai approve"); return true;
        }
        if (isOver(mx, my, cx + (qW + ROW_GAP) * 2, sy, qW, BTN_H)) {
            CommandBuilder.sendCommand("ai reject"); return true;
        }
        return false;
    }
}

