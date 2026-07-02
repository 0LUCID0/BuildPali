package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/** SELECTION 섹션: 마법 지팡이/확대/축소/모드/불리언 등 선택 조작. */
public final class SelectionSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 480;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 선택 도구");
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "🪄  마법 지팡이 (Wand) 활성화", false);
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "➕  선택 영역 확대 (+5칸)", false);
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "➖  선택 영역 축소 (-5칸)", false);
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "⬛  선택 초기화", false);

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 레이트레이스 선택 (바라보기)");
        int halfW = (cw - ROW_GAP) / 2;
        boolean hH1 = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hH2 = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "🎯 HPos1", false, hH1, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "🎯 HPos2", false, hH2, false);
        sy += BTN_H + ROW_GAP;

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 청크 / 이동");
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "🗺  현재 청크 선택", false);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "이동량", s.selShiftAmount, 1, 64, 1);
        int w3 = (cw - ROW_GAP * 2) / 3;
        boolean hSh = isOver(mouseX, mouseY, cx, sy, w3, BTN_H);
        boolean hIn = isOver(mouseX, mouseY, cx + w3 + ROW_GAP, sy, w3, BTN_H);
        boolean hOu = isOver(mouseX, mouseY, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H);
        drawButton(ctx, tr, cx, sy, w3, BTN_H, "Shift", false, hSh, false);
        drawButton(ctx, tr, cx + w3 + ROW_GAP, sy, w3, BTN_H, "Inset", false, hIn, false);
        drawButton(ctx, tr, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H, "Outset", false, hOu, false);
        sy += BTN_H + ROW_GAP;

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 선택 정보");
        ctx.drawTextWithShadow(tr, "§7현재: §f(클릭으로 정보 갱신)", cx + 4, sy, colMuted());
        sy += LABEL_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 선택 모드");
        String[] modeLbls = WorldEditorPanelState.SEL_MODE_LABELS;
        int mw = (cw - ROW_GAP * (modeLbls.length - 1)) / modeLbls.length;
        for (int i = 0; i < modeLbls.length; i++) {
            int bx = cx + i * (mw + ROW_GAP);
            boolean selM = s.selModeIndex == i;
            boolean hovM = !selM && isOver(mouseX, mouseY, bx, sy, mw, BTN_H);
            drawButton(ctx, tr, bx, sy, mw, BTN_H, modeLbls[i], selM, hovM, false);
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 영역 불리언");
        ctx.drawTextWithShadow(tr, "§7현재 선택 + 마지막 저장 영역", cx + 4, sy, colMuted());
        sy += LABEL_H + ROW_GAP;
        int boolW = (cw - ROW_GAP * 2) / 3;
        boolean hUn  = isOver(mouseX, mouseY, cx, sy, boolW, BTN_H);
        boolean hInt = isOver(mouseX, mouseY, cx + boolW + ROW_GAP, sy, boolW, BTN_H);
        boolean hSub = isOver(mouseX, mouseY, cx + (boolW + ROW_GAP) * 2, sy, boolW, BTN_H);
        drawButton(ctx, tr, cx, sy, boolW, BTN_H, "∪ 합집합", false, hUn, false);
        drawButton(ctx, tr, cx + boolW + ROW_GAP, sy, boolW, BTN_H, "∩ 교집합", false, hInt, false);
        drawButton(ctx, tr, cx + (boolW + ROW_GAP) * 2, sy, boolW, BTN_H, "∖ 차집합", false, hSub, false);
        sy += BTN_H + ROW_GAP;
        boolean hStore  = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hChunkS = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "📌 현재 저장", false, hStore, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "🗺 청크 확장", false, hChunkS, false);
    }

    @Override
    public boolean handleClick(double mx, double my,
                                int px, int py, int pw,
                                WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { CommandBuilder.sendWandCommand(); return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { CommandBuilder.sendExpandCommand(5); return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { CommandBuilder.sendContractCommand(5); return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { CommandBuilder.sendClearSelectionCommand(); return true; }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // hpos1 / hpos2
        sy = skipSectionHeader(sy);
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) { CommandBuilder.sendSelHPos1Command(); return true; }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) { CommandBuilder.sendSelHPos2Command(); return true; }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 청크 / 이동
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { CommandBuilder.sendCommand("sel chunk"); return true; }
        sy += BTN_H + ROW_GAP;
        // "이동량" 스텝퍼: 원본은 selShift 필드에만 반응
        boolean[] shiftHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, shiftHit);
        if (shiftHit[0]) { s.selShiftAmount = Math.max(1, s.selShiftAmount - 1); return true; }
        if (shiftHit[1]) { s.selShiftAmount = Math.min(64, s.selShiftAmount + 1); return true; }
        int w3 = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, w3, BTN_H)) { CommandBuilder.sendCommand("sel shift " + s.selShiftAmount); return true; }
        if (isOver(mx, my, cx + w3 + ROW_GAP, sy, w3, BTN_H)) { CommandBuilder.sendCommand("sel inset " + s.selShiftAmount); return true; }
        if (isOver(mx, my, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H)) { CommandBuilder.sendCommand("sel outset " + s.selShiftAmount); return true; }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 선택 정보
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, LABEL_H + 2)) { CommandBuilder.sendCommand("sel info"); return true; }
        sy += LABEL_H + ROW_GAP + SEC_PAD;

        // 선택 모드
        sy = skipSectionHeader(sy);
        String[] modeIds = WorldEditorPanelState.SEL_MODE_IDS;
        int mw = (cw - ROW_GAP * (modeIds.length - 1)) / modeIds.length;
        for (int i = 0; i < modeIds.length; i++) {
            int bx = cx + i * (mw + ROW_GAP);
            if (isOver(mx, my, bx, sy, mw, BTN_H)) {
                s.selModeIndex = i;
                CommandBuilder.sendSelModeCommand(modeIds[i]);
                return true;
            }
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // Boolean 연산
        sy = skipSectionHeader(sy);
        sy += LABEL_H + ROW_GAP;
        int boolW = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, boolW, BTN_H)) { CommandBuilder.sendSelUnionCommand(); return true; }
        if (isOver(mx, my, cx + boolW + ROW_GAP, sy, boolW, BTN_H)) { CommandBuilder.sendSelIntersectCommand(); return true; }
        if (isOver(mx, my, cx + (boolW + ROW_GAP) * 2, sy, boolW, BTN_H)) { CommandBuilder.sendSelSubtractCommand(); return true; }
        sy += BTN_H + ROW_GAP;
        int halfWb = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfWb, BTN_H)) { CommandBuilder.sendCommand("sel store"); return true; }
        if (isOver(mx, my, cx + halfWb + ROW_GAP, sy, halfWb, BTN_H)) { CommandBuilder.sendSelChunkExpandCommand(); return true; }
        return false;
    }
}

