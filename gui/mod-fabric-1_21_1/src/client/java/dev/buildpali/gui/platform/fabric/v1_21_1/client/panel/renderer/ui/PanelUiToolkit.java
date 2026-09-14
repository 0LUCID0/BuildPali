package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 월드 에디터 패널 렌더링을 위한 UI 프리미티브 툴킷.
 *
 * <p>SRP: 이 클래스는 오직 "낮은 수준의 UI 위젯 그리기 + 히트 테스트" 책임만 갖는다.
 * 섹션 렌더러들은 이 툴킷에만 의존하며, 특정 도메인(WorldEdit)에는 관심이 없다.</p>
 *
 * <p>OCP: 새로운 위젯이 필요하면 기존 코드 변경 없이 메서드를 추가만 하면 된다.</p>
 *
 * <h3>레이아웃 상수</h3>
 * 모든 섹션은 이 상수들을 사용해 격자형 레이아웃을 구성한다.
 * 클릭 감지가 렌더링과 좌표 계산을 재현해야 하므로 상수는 이 곳에서만 정의한다.
 */
public final class PanelUiToolkit {

    private PanelUiToolkit() {}

    // ═══════════════════ 레이아웃 상수 ═══════════════════
    public static final int PAD     = 8;
    public static final int BTN_H   = 20;
    public static final int ROW_GAP = 3;
    public static final int SEC_H   = 13;
    public static final int SEC_PAD = 5;
    public static final int LABEL_H = 12;

    // ═══════════════════ 색상 팔레트 ═══════════════════
    public static int colText()    { return UIThemeManager.getColor("text_primary"); }
    public static int colMuted()   { return UIThemeManager.getColor("text_secondary"); }
    public static int colAccent()  { return UIThemeManager.getColor("primary"); }
    public static int colBorder()  { return UIThemeManager.getColor("border"); }
    public static int colBtnNorm() { return UIThemeManager.isLightMode() ? 0xFFD0D0D0 : 0xFF3A3A3A; }
    public static int colBtnSel()  { return UIThemeManager.isLightMode() ? 0xFF7EB4EA : 0xFF1A5FAD; }
    public static int colBtnHov()  { return UIThemeManager.isLightMode() ? 0xFFBBD8F5 : 0xFF2A7ACC; }
    public static int colDanger()  { return 0xFFB03030; }

    // ═══════════════════ 히트 테스트 ═══════════════════

    public static boolean isOver(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static boolean isInGrid(double mx, double my,
                                    int gx, int gy, int gw,
                                    int cols, int unusedTotalItems, int unusedTotalRows,
                                    int cellH, int gap,
                                    int col, int row) {
        int cellW = (gw - (cols - 1) * gap) / cols;
        int bx = gx + col * (cellW + gap);
        int by = gy + row * (cellH + gap);
        return isOver(mx, my, bx, by, cellW, cellH);
    }

    // ═══════════════════ 섹션 헤더 ═══════════════════

    /** 섹션 헤더 렌더링. 다음 y 좌표 반환. */
    public static int drawSectionHeader(DrawContext ctx, TextRenderer tr,
                                        int x, int y, int w, String title) {
        int bg = UIThemeManager.isLightMode() ? 0xFFD3D3D3 : 0xFF303050;
        ctx.fill(x, y, x + w, y + SEC_H + 2, bg);
        ctx.drawTextWithShadow(tr, "§l" + title, x + 3, y + 2, colAccent());
        return y + SEC_H + 2 + SEC_PAD;
    }

    /** 클릭 처리 시 섹션 헤더 스킵. */
    public static int skipSectionHeader(int y) {
        return y + SEC_H + 2 + SEC_PAD;
    }

    // ═══════════════════ 버튼 ═══════════════════

    public static void drawButton(DrawContext ctx, TextRenderer tr,
                                  int x, int y, int w, int h,
                                  String label, boolean selected, boolean hovered, boolean danger) {
        int bg;
        if (selected)     bg = colBtnSel();
        else if (hovered) bg = colBtnHov();
        else              bg = colBtnNorm();
        if (danger && !selected) bg = hovered ? 0xFFCC4444 : colDanger();
        ctx.fill(x, y, x + w, y + h, bg);
        ctx.fill(x, y, x + w, y + 1, colBorder());
        ctx.fill(x, y + h - 1, x + w, y + h, colBorder());
        ctx.fill(x, y, x + 1, y + h, colBorder());
        ctx.fill(x + w - 1, y, x + w, y + h, colBorder());
        int textColor = selected || danger ? 0xFFFFFFFF : colText();
        int textW = tr.getWidth(label);
        int tx = x + Math.max(2, (w - textW) / 2);
        int ty = y + (h - 8) / 2;
        ctx.drawTextWithShadow(tr, label, tx, ty, textColor);
    }

    /** 전체 너비 버튼. 다음 y 반환. */
    public static int drawFullBtn(DrawContext ctx, TextRenderer tr,
                                  int mouseX, int mouseY,
                                  int x, int y, int w, String label, boolean selected) {
        boolean hov = isOver(mouseX, mouseY, x, y, w, BTN_H);
        drawButton(ctx, tr, x, y, w, BTN_H, label, selected, hov, false);
        return y + BTN_H + ROW_GAP;
    }

    // ═══════════════════ 스텝퍼 ═══════════════════

    /** [-] value [+] 스텝퍼 렌더. 다음 y 반환. */
    public static int drawStepper(DrawContext ctx, TextRenderer tr,
                                  int mouseX, int mouseY,
                                  int x, int y, int w,
                                  String label, double value, double min, double max, double step) {
        int arrowW = 22;
        int labelW = tr.getWidth(label + ": ");
        ctx.drawTextWithShadow(tr, label + ":", x, y + (BTN_H - 8) / 2, colText());
        int dispX = x + labelW + 4;
        int remaining = w - labelW - 4;
        int btnW = Math.min(arrowW, remaining / 4);
        int verW = remaining - btnW * 2 - ROW_GAP * 2;

        boolean hMin = isOver(mouseX, mouseY, dispX, y, btnW, BTN_H);
        boolean hMax = isOver(mouseX, mouseY, dispX + btnW + ROW_GAP + verW + ROW_GAP, y, btnW, BTN_H);
        drawButton(ctx, tr, dispX, y, btnW, BTN_H, "◄", false, hMin, false);

        int vx = dispX + btnW + ROW_GAP;
        double ratio = (max <= min) ? 0 : (value - min) / (max - min);
        ctx.fill(vx, y, vx + verW, y + BTN_H, UIThemeManager.isLightMode() ? 0xFFDDDDDD : 0xFF222222);
        int fillW = (int)(verW * ratio);
        if (fillW > 0) ctx.fill(vx, y, vx + fillW, y + BTN_H, colAccent());
        ctx.fill(vx, y, vx + verW, y + 1, colBorder());
        ctx.fill(vx, y + BTN_H - 1, vx + verW, y + BTN_H, colBorder());
        String valStr = (step < 1.0) ? String.format("%.1f", value) : String.format("%.0f", value);
        int valW = tr.getWidth(valStr);
        ctx.drawTextWithShadow(tr, valStr, vx + (verW - valW) / 2, y + (BTN_H - 8) / 2, 0xFFFFFFFF);

        drawButton(ctx, tr, vx + verW + ROW_GAP, y, btnW, BTN_H, "►", false, hMax, false);
        return y + BTN_H + ROW_GAP;
    }

    /** 스텝퍼 클릭 처리 (out: {minClicked, maxClicked}). 다음 y 반환. */
    public static int handleStepperClick(double mx, double my,
                                         int x, int y, int w,
                                         boolean[] hit) {
        int arrowW = 22;
        int labelW = 50; // 클릭 처리 시 라벨 너비는 알 수 없으므로 고정 추정치
        int dispX = x + labelW + 4;
        int remaining = w - labelW - 4;
        int btnW = Math.min(arrowW, remaining / 4);
        int verW = remaining - btnW * 2 - ROW_GAP * 2;

        hit[0] = isOver(mx, my, dispX, y, btnW, BTN_H);
        hit[1] = isOver(mx, my, dispX + btnW + ROW_GAP + verW + ROW_GAP, y, btnW, BTN_H);
        return y + BTN_H + ROW_GAP;
    }

    // ═══════════════════ 인풋 필드 ═══════════════════

    public static void drawInputField(DrawContext ctx, TextRenderer tr,
                                      int x, int y, int w, int h, String text,
                                      boolean focused, int cursorPos,
                                      int selectionStart, int selectionEnd) {
        ctx.fill(x, y, x + w, y + h, UIThemeManager.isLightMode() ? 0xFFFFFFFF : 0xFF1E1E1E);
        ctx.fill(x, y, x + w, y + 1, colBorder());
        ctx.fill(x, y + h - 1, x + w, y + h, colBorder());
        ctx.fill(x, y, x + 1, y + h, colBorder());
        ctx.fill(x + w - 1, y, x + w, y + h, colBorder());
        if (focused) {
            int focusCol = colAccent();
            ctx.fill(x, y, x + w, y + 1, focusCol);
            ctx.fill(x, y + h - 1, x + w, y + h, focusCol);
        }
        String safeText = text == null ? "" : text;
        int padX = x + 4;
        int textY = y + (h - 8) / 2;

        if (focused && selectionStart >= 0 && selectionEnd >= 0
                && selectionStart != selectionEnd && !safeText.isEmpty()) {
            int selStart = Math.max(0, Math.min(selectionStart, selectionEnd));
            int selEnd = Math.min(safeText.length(), Math.max(selectionStart, selectionEnd));
            int charW = 6;
            int sx = padX + selStart * charW;
            int ex = padX + selEnd * charW;
            int rightLimit = x + w - 4;
            if (sx < rightLimit) {
                ex = Math.min(ex, rightLimit);
                if (ex > sx) {
                    int selBg = UIThemeManager.isLightMode() ? 0xAA7FB8F0 : 0xAA1F5E9A;
                    ctx.fill(sx, y + 2, ex, y + h - 2, selBg);
                }
            }
        }

        String display = withCaretPreview(safeText, focused, cursorPos, safeText.isEmpty(), (w / 6));
        if (display.isEmpty()) display = Text.translatable("gui.toolkit.empty").getString();
        ctx.drawTextWithShadow(tr, display, padX, textY, safeText.isEmpty() ? colMuted() : colText());
    }

    public static String withCaretPreview(String text, boolean focused, int cursorPos,
                                          boolean placeholder, int maxChars) {
        if (placeholder) return text;
        String safe = text == null ? "" : text;
        int cursor = Math.max(0, Math.min(cursorPos, safe.length()));
        boolean blink = (System.currentTimeMillis() / 350L) % 2L == 0L;
        String withCaret = focused && blink
            ? safe.substring(0, cursor) + "|" + safe.substring(cursor)
            : safe;
        if (withCaret.length() <= Math.max(4, maxChars)) return withCaret;
        return withCaret.substring(0, Math.max(4, maxChars) - 3) + "...";
    }

    public static String injectCaret(String text, boolean focused, int cursorPos) {
        String safe = text == null ? "" : text;
        if (!focused) return safe;
        boolean blink = (System.currentTimeMillis() / 350L) % 2L == 0L;
        if (!blink) return safe;
        int cursor = Math.max(0, Math.min(cursorPos, safe.length()));
        return safe.substring(0, cursor) + "|" + safe.substring(cursor);
    }

    // ═══════════════════ 토글 ═══════════════════

    public static void drawToggle(DrawContext ctx, TextRenderer tr,
                                  int x, int y, int w, int h, boolean on) {
        int trackBg = on ? colBtnSel() : colBtnNorm();
        ctx.fill(x, y + 3, x + w, y + h - 3, trackBg);
        ctx.fill(x, y + 3, x + w, y + 4, colBorder());
        ctx.fill(x, y + h - 4, x + w, y + h - 3, colBorder());
        int thumbX = on ? x + w - h + 2 : x + 2;
        ctx.fill(thumbX, y + 2, thumbX + h - 4, y + h - 2, 0xFFFFFFFF);
        ctx.drawTextWithShadow(tr, on ? "§aON" : "§7OFF",
            x + (on ? 2 : h - 2), y + (h - 8) / 2 - 1, 0xFFFFFFFF);
    }
}

