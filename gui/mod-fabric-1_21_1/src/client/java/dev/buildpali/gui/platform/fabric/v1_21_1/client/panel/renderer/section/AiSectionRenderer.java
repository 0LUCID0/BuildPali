package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/** AI 섹션: 채팅형 UI 리디자인. */
public final class AiSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 360;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        // ── 1. AI 채팅 히스토리 영역 ─────────────────────
        int chatAreaH = 160;
        ctx.fill(cx, sy, cx + cw, sy + chatAreaH, UIThemeManager.isLightMode() ? 0xFFF5F3F1 : 0xFF181818);
        ctx.fill(cx, sy, cx + cw, sy + 1, colBorder());
        ctx.fill(cx, sy + chatAreaH - 1, cx + cw, sy + chatAreaH, colBorder());
        ctx.fill(cx, sy, cx + 1, sy + chatAreaH, colBorder());
        ctx.fill(cx + cw - 1, sy, cx + cw, sy + chatAreaH, colBorder());

        ctx.enableScissor(cx + 1, sy + 1, cx + cw - 1, sy + chatAreaH - 1);
        try {
            int my = sy + 4 - s.aiChatScrollOffset;
            for (WorldEditorPanelState.AiChatMessage msg : s.aiChatHistory) {
                boolean isUser = "user".equals(msg.role);
                int bubbleW = (int) (cw * 0.75f);
                int bubbleX = isUser ? (cx + cw - bubbleW - 4) : (cx + 4);

                // 텍스트 줄바꿈
                java.util.List<String> lines = new java.util.ArrayList<>();
                String text = msg.text;
                int maxChars = Math.max(5, (bubbleW - 10) / 6);
                int start = 0;
                while (start < text.length()) {
                    int end = Math.min(text.length(), start + maxChars);
                    lines.add(text.substring(start, end));
                    start = end;
                }

                int bubbleH = lines.size() * 11 + 6;
                // 말풍선 배경 그리기
                int bubbleColor = isUser
                        ? (UIThemeManager.isLightMode() ? 0xFFD0E1FD : 0xFF1D3557)
                        : (UIThemeManager.isLightMode() ? 0xFFE0E0E0 : 0xFF2A2A2A);
                ctx.fill(bubbleX, my, bubbleX + bubbleW, my + bubbleH, bubbleColor);

                int ly = my + 3;
                int textColor = isUser
                        ? (UIThemeManager.isLightMode() ? 0xFF000000 : 0xFFFFFFFF)
                        : (UIThemeManager.isLightMode() ? 0xFF111111 : 0xFFDDDDDD);
                for (String line : lines) {
                    ctx.drawTextWithShadow(tr, line, bubbleX + 5, ly, textColor);
                    ly += 11;
                }

                my += bubbleH + 6;
            }
        } finally {
            ctx.disableScissor();
        }
        sy += chatAreaH + SEC_PAD;

        // ── 2. 설정 및 입력 영역 ─────────────────────────
        // 스타일 선택 (클릭 순환)
        String currentStyle = WorldEditorPanelState.STYLE_LABELS[s.aiStyleIndex];
        boolean styleHover = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "스타일: " + currentStyle + " (클릭하여 변경)", false, styleHover, false);
        sy += BTN_H + ROW_GAP;

        // 프롬프트 입력 영역
        int textAreaH = (LABEL_H + 2) * 2 + 6;
        ctx.fill(cx, sy, cx + cw, sy + textAreaH, UIThemeManager.isLightMode() ? 0xFFEEEEEE : 0xFF1E1E1E);
        ctx.fill(cx, sy, cx + cw, sy + 1, colBorder());
        ctx.fill(cx, sy + textAreaH - 1, cx + cw, sy + textAreaH, colBorder());
        ctx.fill(cx, sy, cx + 1, sy + textAreaH, colBorder());
        ctx.fill(cx + cw - 1, sy, cx + cw, sy + textAreaH, colBorder());

        if (s.aiPrompt.isEmpty()) {
            ctx.drawTextWithShadow(tr, "프롬프트를 입력하세요...", cx + 4, sy + 4, colMuted());
        } else {
            int visibleLines = 0;
            int lineY = sy + 4;
            int maxCharsPerLine = Math.max(8, (cw - 10) / 6);
            String withCaret = injectCaret(s.aiPrompt, s.aiPromptFocused, s.aiCursorPos);
            String[] logicalLines = withCaret.split("\\n", -1);
            for (String logical : logicalLines) {
                int start = 0;
                do {
                    if (visibleLines >= 2) break;
                    int end = Math.min(logical.length(), start + maxCharsPerLine);
                    String seg = logical.substring(start, end);
                    ctx.drawTextWithShadow(tr, seg, cx + 4, lineY, colText());
                    lineY += LABEL_H + 2;
                    visibleLines++;
                    if (logical.isEmpty()) break;
                    start = end;
                } while (start < logical.length());
                if (visibleLines >= 2) break;
            }
        }
        sy += textAreaH + ROW_GAP;

        // 전송 버튼
        boolean sendHover = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "📤 질문 전송 (AI 실행)", false, sendHover, false);
        sy += BTN_H + ROW_GAP;

        // 액션 버튼 (히스토리, 승인, 거부)
        int qW = (cw - ROW_GAP * 2) / 3;
        boolean hH = isOver(mouseX, mouseY, cx, sy, qW, BTN_H);
        boolean hC = isOver(mouseX, mouseY, cx + qW + ROW_GAP, sy, qW, BTN_H);
        boolean hAp = isOver(mouseX, mouseY, cx + (qW + ROW_GAP) * 2, sy, qW, BTN_H);
        drawButton(ctx, tr, cx, sy, qW, BTN_H, "📖 히스토리", false, hH, false);
        drawButton(ctx, tr, cx + qW + ROW_GAP, sy, qW, BTN_H, "✅ 승인", false, hC, false);
        drawButton(ctx, tr, cx + (qW + ROW_GAP) * 2, sy, qW, BTN_H, "❌ 거부", false, hAp, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 상태 표시
        ctx.drawTextWithShadow(tr, "§7상태: §f" + s.aiStatus, cx + 4, sy, colText());
    }

    @Override
    public boolean handleClick(double mx, double my,
                                int px, int py, int pw,
                                WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        // 1. AI 채팅 히스토리 클릭 무시 (스크롤은 휠로 작동)
        int chatAreaH = 160;
        sy += chatAreaH + SEC_PAD;

        // 2. 스타일 순환 변경
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            s.aiStyleIndex = (s.aiStyleIndex + 1) % WorldEditorPanelState.STYLE_LABELS.length;
            s.aiPromptFocused = false;
            s.ioFileNameFocused = false;
            return true;
        }
        sy += BTN_H + ROW_GAP;

        // 3. 프롬프트 텍스트 에어리어 포커싱
        int textAreaH = (LABEL_H + 2) * 2 + 6;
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
        sy += textAreaH + ROW_GAP;

        // 4. 전송 버튼 클릭
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            if (!s.aiPrompt.isEmpty()) {
                String userPrompt = s.aiPrompt;
                String currentStyle = WorldEditorPanelState.STYLE_LABELS[s.aiStyleIndex];
                
                s.aiChatHistory.add(new WorldEditorPanelState.AiChatMessage("user", userPrompt));
                s.aiChatHistory.add(new WorldEditorPanelState.AiChatMessage("ai", "스타일 '" + currentStyle + "'으로 '" + userPrompt + "' 생성을 요청했습니다."));
                
                CommandBuilder.sendAiCommand(
                    WorldEditorPanelState.STYLE_IDS[s.aiStyleIndex],
                    userPrompt);
                
                s.aiPrompt = "";
                s.aiCursorPos = 0;
                s.aiStatus = "AI 처리 중...";
            }
            return true;
        }
        sy += BTN_H + ROW_GAP;

        // 5. 액션 버튼 (히스토리, 승인, 거부)
        int qW = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, qW, BTN_H)) {
            CommandBuilder.sendCommand("ai history list");
            return true;
        }
        if (isOver(mx, my, cx + qW + ROW_GAP, sy, qW, BTN_H)) {
            CommandBuilder.sendCommand("ai approve");
            s.aiChatHistory.add(new WorldEditorPanelState.AiChatMessage("ai", "AI 작업이 승인되었습니다."));
            return true;
        }
        if (isOver(mx, my, cx + (qW + ROW_GAP) * 2, sy, qW, BTN_H)) {
            CommandBuilder.sendCommand("ai reject");
            s.aiChatHistory.add(new WorldEditorPanelState.AiChatMessage("ai", "AI 작업이 반려되었습니다."));
            return true;
        }

        return false;
    }
}
