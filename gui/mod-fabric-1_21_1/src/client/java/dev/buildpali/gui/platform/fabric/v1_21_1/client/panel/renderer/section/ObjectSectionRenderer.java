package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/**
 * OBJECT 섹션: 3D 월드 복셀 객체 타겟팅, 이동, 회전, 3축 반전, 복제, 삭제, 재질 치환 및 절차적 레시피 확장 UI.
 * 모든 /bp object 명령어와 100% 대칭적인 1:1 대응 UI를 제공한다.
 */
public final class ObjectSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 540;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;
        int w3 = (cw - ROW_GAP * 2) / 3;

        // 1. 객체 선택 & 감지 도구 (/bp object target, scan, prev, next, deselect, info)
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "객체 탐지 및 선택 (Detection & Select)");
        boolean hTgt = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hScn = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "타겟 조준 선택", false, hTgt, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "주변 스캔 (15m)", false, hScn, false);
        sy += BTN_H + ROW_GAP;

        boolean hPrv = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hNxt = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "◀ 이전 객체", false, hPrv, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "다음 객체 ▶", false, hNxt, false);
        sy += BTN_H + ROW_GAP;

        boolean hDes = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hInf = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "선택 해제", false, hDes, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "객체 정보", false, hInf, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 2. 이동 (/bp object move <dx> <dy> <dz>)
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "객체 이동 (Transform Move)");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "이동 거리 (Step)", s.objMoveStep, 1, 32, 1);

        boolean hXm = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hXp = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "-X 이동", false, hXm, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "+X 이동", false, hXp, false);
        sy += BTN_H + ROW_GAP;

        boolean hYm = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hYp = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "-Y 하강", false, hYm, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "+Y 상승", false, hYp, false);
        sy += BTN_H + ROW_GAP;

        boolean hZm = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hZp = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "-Z 이동", false, hZm, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "+Z 이동", false, hZp, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 3. 회전 및 3축 반전 (/bp object rotate, /bp object flip x|y|z)
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "회전 및 반전 (Rotate / Flip)");
        boolean hR90 = isOver(mouseX, mouseY, cx, sy, w3, BTN_H);
        boolean hR18 = isOver(mouseX, mouseY, cx + w3 + ROW_GAP, sy, w3, BTN_H);
        boolean hR27 = isOver(mouseX, mouseY, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H);
        drawButton(ctx, tr, cx, sy, w3, BTN_H, "⟲ 90°", false, hR90, false);
        drawButton(ctx, tr, cx + w3 + ROW_GAP, sy, w3, BTN_H, "180°", false, hR18, false);
        drawButton(ctx, tr, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H, "⟳ 90°", false, hR27, false);
        sy += BTN_H + ROW_GAP;

        boolean hFx = isOver(mouseX, mouseY, cx, sy, w3, BTN_H);
        boolean hFy = isOver(mouseX, mouseY, cx + w3 + ROW_GAP, sy, w3, BTN_H);
        boolean hFz = isOver(mouseX, mouseY, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H);
        drawButton(ctx, tr, cx, sy, w3, BTN_H, "Flip X", false, hFx, false);
        drawButton(ctx, tr, cx + w3 + ROW_GAP, sy, w3, BTN_H, "Flip Y", false, hFy, false);
        drawButton(ctx, tr, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H, "Flip Z", false, hFz, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 4. 재질 치환 (/bp object replace <from> <to>)
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "객체 재질 치환 (Material Replace)");
        String repLabel = "치환: " + s.objReplaceFrom + " → " + s.objReplaceTo;
        boolean hRep = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, repLabel, false, hRep, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 5. 객체 관리 (/bp object clone, delete)
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "객체 관리 (Lifecycle)");
        boolean hCln = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hDel = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "객체 복제 (Clone)", false, hCln, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "객체 삭제 (Delete)", false, hDel, true);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 6. 절차적 형태 문법 확장 (/bp object recipe repeat <count>)
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "형태 문법 확장 (Shape Grammar)");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "반복 횟수", s.objRepeatCount, 1, 50, 1);
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "반복 구조물 실시간 확장 적용", false);
    }

    @Override
    public boolean handleClick(double mx, double my,
                                int px, int py, int pw,
                                WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;
        int w3 = (cw - ROW_GAP * 2) / 3;

        // 1. 객체 선택 도구
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectTargetCommand();
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectScanCommand(15);
            return true;
        }
        sy += BTN_H + ROW_GAP;

        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectPrevCommand();
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectNextCommand();
            return true;
        }
        sy += BTN_H + ROW_GAP;

        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectDeselectCommand();
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectInfoCommand();
            return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 2. 이동 조작
        sy = skipSectionHeader(sy);
        boolean[] stepHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, stepHit);
        if (stepHit[0]) { s.objMoveStep = Math.max(1, s.objMoveStep - 1); return true; }
        if (stepHit[1]) { s.objMoveStep = Math.min(32, s.objMoveStep + 1); return true; }

        int step = s.objMoveStep;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectMoveCommand(-step, 0, 0, false);
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectMoveCommand(step, 0, 0, false);
            return true;
        }
        sy += BTN_H + ROW_GAP;

        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectMoveCommand(0, -step, 0, false);
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectMoveCommand(0, step, 0, false);
            return true;
        }
        sy += BTN_H + ROW_GAP;

        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectMoveCommand(0, 0, -step, false);
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectMoveCommand(0, 0, step, false);
            return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 3. 회전 및 3축 반전
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, w3, BTN_H)) {
            CommandBuilder.sendObjectRotateCommand(270);
            return true;
        }
        if (isOver(mx, my, cx + w3 + ROW_GAP, sy, w3, BTN_H)) {
            CommandBuilder.sendObjectRotateCommand(180);
            return true;
        }
        if (isOver(mx, my, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H)) {
            CommandBuilder.sendObjectRotateCommand(90);
            return true;
        }
        sy += BTN_H + ROW_GAP;

        if (isOver(mx, my, cx, sy, w3, BTN_H)) {
            CommandBuilder.sendObjectFlipCommand("x");
            return true;
        }
        if (isOver(mx, my, cx + w3 + ROW_GAP, sy, w3, BTN_H)) {
            CommandBuilder.sendObjectFlipCommand("y");
            return true;
        }
        if (isOver(mx, my, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H)) {
            CommandBuilder.sendObjectFlipCommand("z");
            return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 4. 재질 치환
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendObjectReplaceCommand(s.objReplaceFrom, s.objReplaceTo);
            return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 5. 객체 관리 (Clone & Delete)
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectCloneCommand();
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendObjectDeleteCommand();
            return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 6. 절차적 레시피
        sy = skipSectionHeader(sy);
        boolean[] repHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, repHit);
        if (repHit[0]) { s.objRepeatCount = Math.max(1, s.objRepeatCount - 1); return true; }
        if (repHit[1]) { s.objRepeatCount = Math.min(50, s.objRepeatCount + 1); return true; }

        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendObjectRecipeRepeatCommand(s.objRepeatCount);
            return true;
        }

        return false;
    }
}
