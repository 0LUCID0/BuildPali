package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/** HISTORY 섹션: undo/redo/기록 리스트/스냅샷. */
public final class HistorySectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 500;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 실행 취소 / 다시 실행");
        int halfW = (cw - ROW_GAP) / 2;
        boolean hU = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hRe = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "↩ 실행 취소 (Z)", false, hU, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "↪ 다시 실행 (Y)", false, hRe, false);
        sy += BTN_H + ROW_GAP;
        boolean hClr = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "🗑  히스토리 초기화", false, hClr, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 작업 내역");
        int shownCount = Math.min(s.historyItems.size(), 20);
        for (int i = shownCount - 1; i >= 0; i--) {
            String item = s.historyItems.get(i);
            boolean hov = isOver(mouseX, mouseY, cx, sy, cw, LABEL_H + 2);
            int bg = hov ? (UIThemeManager.isLightMode() ? 0x22000000 : 0x22FFFFFF) : 0;
            if (bg != 0) ctx.fill(cx, sy, cx + cw, sy + LABEL_H + 2, bg);
            ctx.drawTextWithShadow(tr, "§7[" + (i + 1) + "]§r " + item, cx + 4, sy + 1, colText());
            sy += LABEL_H + 2 + ROW_GAP;
        }
        if (s.historyItems.isEmpty()) {
            ctx.drawTextWithShadow(tr, "§8(히스토리 없음)", cx + 4, sy, colMuted());
            sy += LABEL_H + ROW_GAP;
        }
        sy += SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 스냅샷");
        int halfWs = (cw - ROW_GAP) / 2;
        ctx.drawTextWithShadow(tr, "§7이름:", cx, sy + 5, colText());
        drawInputField(ctx, tr, cx + 36, sy, cw - 36, BTN_H,
            s.historySnapName, s.historySnapFocused, s.historySnapCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        boolean hSnap    = isOver(mouseX, mouseY, cx, sy, halfWs, BTN_H);
        boolean hRestore = isOver(mouseX, mouseY, cx + halfWs + ROW_GAP, sy, halfWs, BTN_H);
        drawButton(ctx, tr, cx, sy, halfWs, BTN_H, "📷 저장", false, hSnap, false);
        drawButton(ctx, tr, cx + halfWs + ROW_GAP, sy, halfWs, BTN_H, "📂 복원", false, hRestore, false);
    }

    @Override
    public boolean handleClick(double mx, double my,
                                int px, int py, int pw,
                                WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = skipSectionHeader(sy);
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) { CommandBuilder.sendUndoCommand(); return true; }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) { CommandBuilder.sendRedoCommand(); return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { s.historyItems.clear(); return true; }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 작업 내역 항목 (클릭 시 아무 동작 없음, 스크롤만)
        int shownCount = Math.min(s.historyItems.size(), 20);
        sy += shownCount * (LABEL_H + 2 + ROW_GAP);
        if (s.historyItems.isEmpty()) sy += LABEL_H + ROW_GAP;
        sy += SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 36, sy, cw - 36, BTN_H)) {
            s.historySnapFocused = true; return true;
        }
        s.historySnapFocused = false;
        sy += BTN_H + ROW_GAP;
        int halfWs = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfWs, BTN_H)) {
            CommandBuilder.sendSnapshotCommand(s.historySnapName);
            return true;
        }
        if (isOver(mx, my, cx + halfWs + ROW_GAP, sy, halfWs, BTN_H)) {
            CommandBuilder.sendRestoreCommand(s.historySnapName);
            return true;
        }
        return false;
    }
}

