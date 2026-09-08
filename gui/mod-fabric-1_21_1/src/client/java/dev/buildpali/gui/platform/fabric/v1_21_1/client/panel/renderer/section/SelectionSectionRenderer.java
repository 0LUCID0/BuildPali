package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/** SELECTION 섹션: 마법 지팡이/확대/축소/모드/불리언 등 선택 조작. */
public final class SelectionSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 540;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.sel.section.tools").getString());
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.sel.btn.wand").getString(), false);
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.sel.btn.expand_5").getString(), false);
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.sel.btn.contract_5").getString(), false);
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.sel.btn.clear").getString(), false);

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.sel.section.raytrace").getString());
        int halfW = (cw - ROW_GAP) / 2;
        boolean hH1 = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hH2 = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "HPos1", false, hH1, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "HPos2", false, hH2, false);
        sy += BTN_H + ROW_GAP;

        // ── AXIOM 스타일 Pos 지정 (프리뷰 후 좌클릭 확정) ──────────
        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.sel.section.axiom_pos").getString());
        EditorState edState = EditorState.get();
        boolean pos1Active = edState.selectionPosToolActive && edState.selectionPosToolIndex == 1;
        boolean pos2Active = edState.selectionPosToolActive && edState.selectionPosToolIndex == 2;
        String statusTxt;
        if (pos1Active)      statusTxt = Text.translatable("gui.sel.pos1_active").getString();
        else if (pos2Active) statusTxt = Text.translatable("gui.sel.pos2_active").getString();
        else                 statusTxt = Text.translatable("gui.sel.pos_inactive").getString();
        ctx.drawTextWithShadow(tr, statusTxt, cx + 4, sy, colText());
        sy += LABEL_H + ROW_GAP;
        boolean hAx1 = !pos1Active && isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hAx2 = !pos2Active && isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, Text.translatable("gui.sel.btn.pos1").getString(), pos1Active, hAx1, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, Text.translatable("gui.sel.btn.pos2").getString(), pos2Active, hAx2, false);
        sy += BTN_H + ROW_GAP;
        // 힌트: G 키로 면 잡기 (이미 존재하는 기능을 UI 에 노출)
        ctx.drawTextWithShadow(tr, Text.translatable("gui.sel.face_grab_hint").getString(), cx + 4, sy, colMuted());
        sy += LABEL_H + ROW_GAP;

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.sel.section.chunk_move").getString());
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.sel.btn.current_chunk").getString(), false);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.sel.stepper.move_amount").getString(), s.selShiftAmount, 1, 64, 1);
        int w3 = (cw - ROW_GAP * 2) / 3;
        boolean hSh = isOver(mouseX, mouseY, cx, sy, w3, BTN_H);
        boolean hIn = isOver(mouseX, mouseY, cx + w3 + ROW_GAP, sy, w3, BTN_H);
        boolean hOu = isOver(mouseX, mouseY, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H);
        drawButton(ctx, tr, cx, sy, w3, BTN_H, "Shift", false, hSh, false);
        drawButton(ctx, tr, cx + w3 + ROW_GAP, sy, w3, BTN_H, "Inset", false, hIn, false);
        drawButton(ctx, tr, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H, "Outset", false, hOu, false);
        sy += BTN_H + ROW_GAP;

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.sel.section.info").getString());
        ctx.drawTextWithShadow(tr, Text.translatable("gui.sel.current_info_hint").getString(), cx + 4, sy, colMuted());
        sy += LABEL_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.sel.section.mode").getString());
        String[] modeLbls = WorldEditorPanelState.getSelModeLabels();
        int mw = (cw - ROW_GAP * (modeLbls.length - 1)) / modeLbls.length;
        for (int i = 0; i < modeLbls.length; i++) {
            int bx = cx + i * (mw + ROW_GAP);
            boolean selM = s.selModeIndex == i;
            boolean hovM = !selM && isOver(mouseX, mouseY, bx, sy, mw, BTN_H);
            drawButton(ctx, tr, bx, sy, mw, BTN_H, modeLbls[i], selM, hovM, false);
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.sel.section.boolean").getString());
        ctx.drawTextWithShadow(tr, Text.translatable("gui.sel.boolean_hint").getString(), cx + 4, sy, colMuted());
        sy += LABEL_H + ROW_GAP;
        int boolW = (cw - ROW_GAP * 2) / 3;
        boolean hUn  = isOver(mouseX, mouseY, cx, sy, boolW, BTN_H);
        boolean hInt = isOver(mouseX, mouseY, cx + boolW + ROW_GAP, sy, boolW, BTN_H);
        boolean hSub = isOver(mouseX, mouseY, cx + (boolW + ROW_GAP) * 2, sy, boolW, BTN_H);
        drawButton(ctx, tr, cx, sy, boolW, BTN_H, Text.translatable("gui.sel.btn.union").getString(), false, hUn, false);
        drawButton(ctx, tr, cx + boolW + ROW_GAP, sy, boolW, BTN_H, Text.translatable("gui.sel.btn.intersect").getString(), false, hInt, false);
        drawButton(ctx, tr, cx + (boolW + ROW_GAP) * 2, sy, boolW, BTN_H, Text.translatable("gui.sel.btn.subtract").getString(), false, hSub, false);
        sy += BTN_H + ROW_GAP;
        boolean hStore  = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hChunkS = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, Text.translatable("gui.sel.btn.save_current").getString(), false, hStore, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, Text.translatable("gui.sel.btn.expand_chunk").getString(), false, hChunkS, false);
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

        // AXIOM 스타일 Pos 지정 (프리뷰 후 좌클릭 확정) — render() 와 좌표 동기화
        sy = skipSectionHeader(sy);
        sy += LABEL_H + ROW_GAP; // status 라벨 줄
        EditorState edState = EditorState.get();
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            // Pos1 도구 토글
            if (edState.selectionPosToolActive && edState.selectionPosToolIndex == 1) {
                edState.deactivateSelectionPosTool();
            } else {
                edState.activateSelectionPosTool(1);
            }
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            // Pos2 도구 토글
            if (edState.selectionPosToolActive && edState.selectionPosToolIndex == 2) {
                edState.deactivateSelectionPosTool();
            } else {
                edState.activateSelectionPosTool(2);
            }
            return true;
        }
        sy += BTN_H + ROW_GAP;
        sy += LABEL_H + ROW_GAP; // 힌트 라벨 줄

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

