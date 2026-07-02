package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.legacy;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.SculptPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/**
 * 미사용(legacy) 월드 에디터 섹션 렌더러 모음.
 *
 * <p>과거 {@code WorldEditorPanelRenderer}에 정의되어 있었으나 현재
 * {@code DockablePanel}에서 호출되지 않는 7개 섹션의 원본 구현을 보존한다:</p>
 * <ul>
 *   <li>Operations (Fill/Set/Replace/Structure/Stack/Deform)</li>
 *   <li>Brush (고급 브러시 + Sculpt 모드)</li>
 *   <li>Generate (나무/광석/노이즈/높이맵/미로/레이어)</li>
 *   <li>Mask (프리셋/커스텀/GMask)</li>
 *   <li>Pattern (9-슬롯 팔레트)</li>
 *   <li>Biome (검색/선택/적용)</li>
 *   <li>RegionInfo (측정/카운트/분포)</li>
 * </ul>
 *
 * <p>새 섹션을 활성화할 때는 각 pair를 개별 {@code *SectionRenderer} 클래스로
 * 승격시켜 {@code section/} 하위에 배치하고 파사드에서 등록한다.</p>
 */
@Deprecated
public final class LegacyPanelRenderers {

    private LegacyPanelRenderers() {}

    // ══════════════════════════════════════════════════
    //  OPERATIONS 패널
    // ══════════════════════════════════════════════════

    public static void renderOperations(DrawContext ctx, TextRenderer tr,
                                        int px, int py, int pw, int ph,
                                        int mouseX, int mouseY,
                                        WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 채우기 (Fill / Set)");
        ctx.drawTextWithShadow(tr, "블록:", cx, sy + (BTN_H - 8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30 - halfW - ROW_GAP, BTN_H,
            s.opsFillBlock, s.opsFillFocused, s.opsFillCursor, -1, -1);
        boolean hFill = isOver(mouseX, mouseY, cx + cw - halfW, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx + cw - halfW, sy, halfW, BTN_H, "⬛ Fill", false, hFill, false);
        sy += BTN_H + ROW_GAP;
        boolean hSet  = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hOver = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "Set", false, hSet, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "Overlay", false, hOver, false);
        sy += BTN_H + ROW_GAP;
        boolean hNat  = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hWall = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "Naturalize", false, hNat, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "Walls", false, hWall, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 대체 (Replace)");
        ctx.drawTextWithShadow(tr, "대상:", cx, sy + (BTN_H - 8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30, BTN_H,
            s.opsReplaceFrom, s.opsReplaceFocused, s.opsReplaceCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        ctx.drawTextWithShadow(tr, "교체:", cx, sy + (BTN_H - 8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30 - halfW - ROW_GAP, BTN_H,
            s.opsReplaceTo, s.opsReplaceToFocused, s.opsReplaceToCount, -1, -1);
        boolean hReplace = isOver(mouseX, mouseY, cx + cw - halfW, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx + cw - halfW, sy, halfW, BTN_H, "🔄 Replace", false, hReplace, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 구조 변형");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "두께", s.opsHollowThickness, 1, 10, 1);
        int w3 = (cw - ROW_GAP * 2) / 3;
        boolean hHol  = isOver(mouseX, mouseY, cx, sy, w3, BTN_H);
        boolean hFace = isOver(mouseX, mouseY, cx + w3 + ROW_GAP, sy, w3, BTN_H);
        boolean hSmoo = isOver(mouseX, mouseY, cx + (w3+ROW_GAP)*2, sy, w3, BTN_H);
        drawButton(ctx, tr, cx, sy, w3, BTN_H, "Hollow", false, hHol, false);
        drawButton(ctx, tr, cx + w3 + ROW_GAP, sy, w3, BTN_H, "Faces", false, hFace, false);
        drawButton(ctx, tr, cx + (w3+ROW_GAP)*2, sy, w3, BTN_H, "Smooth", false, hSmoo, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ Stack / Move");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "Stack 횟수", s.opsStackCount, 1, 64, 1);
        String[] dirLabels = WorldEditorPanelState.OPS_DIRECTION_LABELS;
        for (int i = 0; i < dirLabels.length; i++) {
            int col = i % 3, row = i / 3;
            int bx = cx + col * ((cw + ROW_GAP) / 3);
            int bw = (cw - 2 * ROW_GAP) / 3;
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean sel = s.opsStackDirIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, by, bw, BTN_H);
            drawButton(ctx, tr, bx, by, bw, BTN_H, dirLabels[i], sel, hov, false);
        }
        sy += 2 * (BTN_H + ROW_GAP);
        boolean hStack = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hMove  = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "⬛ Stack", false, hStack, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "↗ Move", false, hMove, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ Deform 표현식");
        drawInputField(ctx, tr, cx, sy, cw - halfW - ROW_GAP, BTN_H,
            s.opsDeformExpr, s.opsDeformFocused, s.opsDeformCursor, -1, -1);
        boolean hDeform = isOver(mouseX, mouseY, cx + cw - halfW, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx + cw - halfW, sy, halfW, BTN_H, "실행", false, hDeform, false);
    }

    public static boolean handleOperationsClick(double mx, double my,
                                                int px, int py, int pw,
                                                WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 30, sy, cw - 30 - halfW - ROW_GAP, BTN_H)) {
            s.opsFillFocused = true; return true;
        }
        if (isOver(mx, my, cx + cw - halfW, sy, halfW, BTN_H)) {
            CommandBuilder.sendFillCommand(s.opsFillBlock); return true;
        }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendSetCommand(s.opsFillBlock); return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendOverlayCommand(s.opsFillBlock); return true;
        }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) { CommandBuilder.sendNaturalizeCommand(); return true; }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendWallsCommand(s.opsFillBlock); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 30, sy, cw - 30, BTN_H)) { s.opsReplaceFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx + 30, sy, cw - 30 - halfW - ROW_GAP, BTN_H)) {
            s.opsReplaceToFocused = true; return true;
        }
        if (isOver(mx, my, cx + cw - halfW, sy, halfW, BTN_H)) {
            CommandBuilder.sendReplaceCommand(s.opsReplaceFrom, s.opsReplaceTo); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        boolean[] thickHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, thickHit);
        if (thickHit[0]) { s.opsHollowThickness = Math.max(1, s.opsHollowThickness - 1); return true; }
        if (thickHit[1]) { s.opsHollowThickness = Math.min(10, s.opsHollowThickness + 1); return true; }
        int w3 = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, w3, BTN_H)) {
            CommandBuilder.sendHollowCommand((int) s.opsHollowThickness); return true;
        }
        if (isOver(mx, my, cx + w3 + ROW_GAP, sy, w3, BTN_H)) {
            CommandBuilder.sendFacesCommand(s.opsFillBlock); return true;
        }
        if (isOver(mx, my, cx + (w3+ROW_GAP)*2, sy, w3, BTN_H)) {
            CommandBuilder.sendSmoothCommand(s.opsSmoothIter); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        boolean[] stackHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, stackHit);
        if (stackHit[0]) { s.opsStackCount = Math.max(1, s.opsStackCount - 1); return true; }
        if (stackHit[1]) { s.opsStackCount = Math.min(64, s.opsStackCount + 1); return true; }
        String[] dirLabels = WorldEditorPanelState.OPS_DIRECTION_LABELS;
        for (int i = 0; i < dirLabels.length; i++) {
            int col = i % 3, row = i / 3;
            int bx = cx + col * ((cw + ROW_GAP) / 3);
            int bw = (cw - 2 * ROW_GAP) / 3;
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, bw, BTN_H)) { s.opsStackDirIndex = i; return true; }
        }
        sy += 2 * (BTN_H + ROW_GAP);
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendStackCommand(s.opsStackCount, WorldEditorPanelState.OPS_DIRECTION_IDS[s.opsStackDirIndex]);
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendMoveCommand(s.opsMoveAmount, WorldEditorPanelState.OPS_DIRECTION_IDS[s.opsMoveDirIndex]);
            return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw - halfW - ROW_GAP, BTN_H)) { s.opsDeformFocused = true; return true; }
        if (isOver(mx, my, cx + cw - halfW, sy, halfW, BTN_H)) {
            CommandBuilder.sendDeformCommand(s.opsDeformExpr); return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════
    //  BRUSH 패널 (고급)
    // ══════════════════════════════════════════════════

    public static void renderBrush(DrawContext ctx, TextRenderer tr,
                                   int px, int py, int pw, int ph,
                                   int mouseX, int mouseY,
                                   WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 브러시 종류");
        String[] labels = WorldEditorPanelState.BRUSH_TYPE_LABELS;
        int cols = 4;
        int bw = (cw - (cols-1)*ROW_GAP) / cols;
        for (int i = 0; i < labels.length; i++) {
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean sel = s.brushTypeIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, by, bw, BTN_H);
            drawButton(ctx, tr, bx, by, bw, BTN_H, labels[i], sel, hov, false);
        }
        int rows = (int) Math.ceil(labels.length / (double) cols);
        sy += rows * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 브러시 설정");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "반경", s.brushRadius, 1, 50, 1);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "강도", s.brushIntensity, 0.1, 5.0, 0.1);

        ctx.drawTextWithShadow(tr, "블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30, BTN_H,
            s.brushBlock, s.brushBlockFocused, s.brushBlockCursor, -1, -1);
        sy += BTN_H + ROW_GAP;

        if (s.brushTypeIndex == 2) {
            sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "높이", s.brushFlattenH, 1, 255, 1);
        }
        sy += SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 제어");
        int halfW = (cw - ROW_GAP) / 2;
        boolean hAct = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hClr = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H,
            s.brushActive ? "🔴 비활성화" : "🟢 활성화", s.brushActive, hAct, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "초기화", false, hClr, false);
        sy += BTN_H + ROW_GAP;
        boolean hApp = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "▶ 현재 위치에 적용", false, hApp, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        boolean sculptOn = SculptModeHandler.isActive();
        sy = drawSectionHeader(ctx, tr, cx, sy, cw,
            "▶ 🗿 Sculpt 모드" + (sculptOn ? " §a●" : ""));
        ctx.drawTextWithShadow(tr, "§7마우스 드래그로 연속 페인팅", cx + 4, sy, colMuted());
        sy += LABEL_H + ROW_GAP;
        ctx.drawTextWithShadow(tr, "§a좌클릭§7=추가  §c우클릭§7=제거", cx + 4, sy, colMuted());
        sy += LABEL_H + ROW_GAP;
        boolean hSculpt = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        String sculptLabel = sculptOn ? "🟥 Sculpt 중지" : "🟩 Sculpt 시작";
        drawButton(ctx, tr, cx, sy, cw, BTN_H, sculptLabel, sculptOn, hSculpt, false);
        sy += BTN_H + ROW_GAP;

        boolean prevOn  = SculptPreviewRenderer.isEnabled();
        boolean hPrev   = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H,
            prevOn ? "§b🔵 미리보기 ON" : "§7⚫ 미리보기 OFF",
            prevOn, hPrev, false);
    }

    public static boolean handleBrushClick(double mx, double my,
                                           int px, int py, int pw,
                                           WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int cols = 4;
        int bw = (cw - (cols-1)*ROW_GAP) / cols;

        sy = skipSectionHeader(sy);
        String[] labels = WorldEditorPanelState.BRUSH_TYPE_LABELS;
        for (int i = 0; i < labels.length; i++) {
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, bw, BTN_H)) { s.brushTypeIndex = i; return true; }
        }
        int rows = (int) Math.ceil(labels.length / (double) cols);
        sy += rows * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = skipSectionHeader(sy);
        boolean[] rHit = new boolean[2], iHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, rHit);
        if (rHit[0]) { s.brushRadius = Math.max(1, s.brushRadius - 1); return true; }
        if (rHit[1]) { s.brushRadius = Math.min(50, s.brushRadius + 1); return true; }
        sy = handleStepperClick(mx, my, cx, sy, cw, iHit);
        if (iHit[0]) { s.brushIntensity = Math.max(0.1, Math.round((s.brushIntensity-0.1)*10)/10.0); return true; }
        if (iHit[1]) { s.brushIntensity = Math.min(5.0, Math.round((s.brushIntensity+0.1)*10)/10.0); return true; }
        if (isOver(mx, my, cx + 30, sy, cw - 30, BTN_H)) { s.brushBlockFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        if (s.brushTypeIndex == 2) {
            boolean[] fHit = new boolean[2];
            sy = handleStepperClick(mx, my, cx, sy, cw, fHit);
            if (fHit[0]) { s.brushFlattenH = Math.max(1, s.brushFlattenH - 1); return true; }
            if (fHit[1]) { s.brushFlattenH = Math.min(255, s.brushFlattenH + 1); return true; }
        }
        sy += SEC_PAD;
        sy = skipSectionHeader(sy);
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            s.brushActive = !s.brushActive;
            String brushId = WorldEditorPanelState.BRUSH_TYPE_IDS[s.brushTypeIndex];
            if (s.brushActive) CommandBuilder.sendBrushCommand(brushId, s.brushRadius, s.brushBlock);
            else CommandBuilder.sendBrushClearCommand();
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            s.brushActive = false;
            CommandBuilder.sendBrushClearCommand(); return true;
        }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { CommandBuilder.sendBrushApplyCommand(); return true; }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        sy += LABEL_H + ROW_GAP;
        sy += LABEL_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendSculptToggle();
            s.brushActive = SculptModeHandler.isActive();
            return true;
        }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            SculptPreviewRenderer.setEnabled(!SculptPreviewRenderer.isEnabled());
            return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════
    //  GENERATE 패널
    // ══════════════════════════════════════════════════

    public static void renderGenerate(DrawContext ctx, TextRenderer tr,
                                      int px, int py, int pw, int ph,
                                      int mouseX, int mouseY,
                                      WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 나무 생성");
        String[] treeLabels = WorldEditorPanelState.GEN_TREE_LABELS;
        int cols = 4;
        int bw = (cw - (cols-1)*ROW_GAP) / cols;
        for (int i = 0; i < treeLabels.length; i++) {
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean sel = s.genTreeIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, by, bw, BTN_H);
            drawButton(ctx, tr, bx, by, bw, BTN_H, treeLabels[i], sel, hov, false);
        }
        int treeRows = (int) Math.ceil(treeLabels.length / (double) cols);
        sy += treeRows * (BTN_H + ROW_GAP);
        boolean hTree = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "🌲 선택 영역에 나무 생성", false, hTree, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 광석 생성");
        ctx.drawTextWithShadow(tr, "블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30, BTN_H,
            s.genOreBlock, s.genOreFocused, s.genOreCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "크기", s.genOreSize, 1, 64, 1);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "시도", s.genOreCount, 1, 32, 1);
        boolean hOre = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "⛏ 광석 생성", false, hOre, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 노이즈 지형");
        String[] noiseLabels = WorldEditorPanelState.GEN_NOISE_LABELS;
        int noiseW = (cw - (noiseLabels.length - 1) * ROW_GAP) / noiseLabels.length;
        for (int i = 0; i < noiseLabels.length; i++) {
            int bx = cx + i * (noiseW + ROW_GAP);
            boolean sel = s.genNoiseIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, sy, noiseW, BTN_H);
            drawButton(ctx, tr, bx, sy, noiseW, BTN_H, noiseLabels[i], sel, hov, false);
        }
        sy += BTN_H + ROW_GAP;
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "스케일", s.genNoiseScale, 0.01, 1.0, 0.01);
        boolean hNoise = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "🌊 노이즈 적용", false, hNoise, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 높이맵 식 / 동굴");
        ctx.drawTextWithShadow(tr, "식:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 20, sy, cw - 20 - halfW - ROW_GAP, BTN_H,
            s.genHeightmapExpr, s.genHeightFocused, s.genHeightCursor, -1, -1);
        boolean hHmap = isOver(mouseX, mouseY, cx + cw - halfW, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx + cw - halfW, sy, halfW, BTN_H, "높이맵", false, hHmap, false);
        sy += BTN_H + ROW_GAP;
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "밀도", s.genCaveDensity, 0.1, 1.0, 0.05);
        boolean hCave = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "🕳 동굴 생성", false, hCave, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 파일 높이맵 (PNG→지형)");
        ctx.drawTextWithShadow(tr, "파일:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 28, sy, cw - 28, BTN_H,
            s.genHmFile, s.genHmFileFocused, s.genHmFileCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        ctx.drawTextWithShadow(tr, "블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 28, sy, cw - 28, BTN_H,
            s.genHmPattern, s.genHmPatternFocused, s.genHmPatternCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "최고", s.genHmMaxHeight, 1, 256, 8);
        boolean hHmFile = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "🗺 파일 높이맵 적용", false, hHmFile, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 미로 생성");
        ctx.drawTextWithShadow(tr, "벽 블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 44, sy, cw - 44, BTN_H,
            s.genMazeWallBlock, s.genMazeWallFocused, s.genMazeWallCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "방 크기", s.genMazeRoomSize, 1, 20, 1);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "벽 두께", s.genMazeWallThickness, 1, 5, 1);
        String[] mazeAlgoLabels = WorldEditorPanelState.GEN_MAZE_ALGO_LABELS;
        int mazeW = (cw - (mazeAlgoLabels.length - 1) * ROW_GAP) / mazeAlgoLabels.length;
        for (int i = 0; i < mazeAlgoLabels.length; i++) {
            int bx = cx + i * (mazeW + ROW_GAP);
            boolean sel = s.genMazeAlgoIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, sy, mazeW, BTN_H);
            drawButton(ctx, tr, bx, sy, mazeW, BTN_H, mazeAlgoLabels[i], sel, hov, false);
        }
        sy += BTN_H + ROW_GAP;
        boolean hMaze = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "🏰 미로 생성", false, hMaze, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 레이어 생성");
        ctx.drawTextWithShadow(tr, "§8형식: 3*stone,2*dirt,1*grass_block", cx, sy, colMuted());
        sy += LABEL_H;
        drawInputField(ctx, tr, cx, sy, cw, BTN_H,
            s.genLayersExpr, s.genLayersFocused, s.genLayersCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        boolean hLayers = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "📐 레이어 적용", false, hLayers, false);
    }

    public static boolean handleGenerateClick(double mx, double my,
                                              int px, int py, int pw,
                                              WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;
        int cols = 4;
        int bw = (cw - (cols-1)*ROW_GAP) / cols;

        sy = skipSectionHeader(sy);
        String[] treeLabels = WorldEditorPanelState.GEN_TREE_LABELS;
        for (int i = 0; i < treeLabels.length; i++) {
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, bw, BTN_H)) { s.genTreeIndex = i; return true; }
        }
        int treeRows = (int) Math.ceil(treeLabels.length / (double) cols);
        sy += treeRows * (BTN_H + ROW_GAP);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendGenTreeCommand(WorldEditorPanelState.GEN_TREE_IDS[s.genTreeIndex]); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 30, sy, cw - 30, BTN_H)) { s.genOreFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        boolean[] szHit = new boolean[2], ctHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, szHit);
        if (szHit[0]) { s.genOreSize = Math.max(1, s.genOreSize - 1); return true; }
        if (szHit[1]) { s.genOreSize = Math.min(64, s.genOreSize + 1); return true; }
        sy = handleStepperClick(mx, my, cx, sy, cw, ctHit);
        if (ctHit[0]) { s.genOreCount = Math.max(1, s.genOreCount - 1); return true; }
        if (ctHit[1]) { s.genOreCount = Math.min(32, s.genOreCount + 1); return true; }
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendGenOreCommand(s.genOreBlock, (int)s.genOreSize, (int)s.genOreCount); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        String[] noiseLabels = WorldEditorPanelState.GEN_NOISE_LABELS;
        int noiseW = (cw - (noiseLabels.length - 1) * ROW_GAP) / noiseLabels.length;
        for (int i = 0; i < noiseLabels.length; i++) {
            int bx = cx + i * (noiseW + ROW_GAP);
            if (isOver(mx, my, bx, sy, noiseW, BTN_H)) { s.genNoiseIndex = i; return true; }
        }
        sy += BTN_H + ROW_GAP;
        boolean[] scHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, scHit);
        if (scHit[0]) { s.genNoiseScale = Math.max(0.01, Math.round((s.genNoiseScale-0.01)*100)/100.0); return true; }
        if (scHit[1]) { s.genNoiseScale = Math.min(1.0, Math.round((s.genNoiseScale+0.01)*100)/100.0); return true; }
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendGenNoiseCommand(WorldEditorPanelState.GEN_NOISE_IDS[s.genNoiseIndex], s.genNoiseScale);
            return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 20, sy, cw - 20 - halfW - ROW_GAP, BTN_H)) { s.genHeightFocused = true; return true; }
        if (isOver(mx, my, cx + cw - halfW, sy, halfW, BTN_H)) {
            CommandBuilder.sendGenHeightmapCommand(s.genHeightmapExpr); return true;
        }
        sy += BTN_H + ROW_GAP;
        boolean[] cdHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, cdHit);
        if (cdHit[0]) { s.genCaveDensity = Math.max(0.1, Math.round((s.genCaveDensity-0.05)*20)/20.0); return true; }
        if (cdHit[1]) { s.genCaveDensity = Math.min(1.0, Math.round((s.genCaveDensity+0.05)*20)/20.0); return true; }
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendGenCavesCommand(s.genCaveDensity); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 28, sy, cw - 28, BTN_H)) { s.genHmFileFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx + 28, sy, cw - 28, BTN_H)) { s.genHmPatternFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        boolean[] hmHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, hmHit);
        if (hmHit[0]) { s.genHmMaxHeight = Math.max(1, s.genHmMaxHeight - 8); return true; }
        if (hmHit[1]) { s.genHmMaxHeight = Math.min(256, s.genHmMaxHeight + 8); return true; }
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendGenHeightmapFileCommand(s.genHmFile, s.genHmPattern, s.genHmMaxHeight); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 44, sy, cw - 44, BTN_H)) { s.genMazeWallFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        boolean[] mrHit = new boolean[2], mwHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, mrHit);
        if (mrHit[0]) { s.genMazeRoomSize = Math.max(1, s.genMazeRoomSize - 1); return true; }
        if (mrHit[1]) { s.genMazeRoomSize = Math.min(20, s.genMazeRoomSize + 1); return true; }
        sy = handleStepperClick(mx, my, cx, sy, cw, mwHit);
        if (mwHit[0]) { s.genMazeWallThickness = Math.max(1, s.genMazeWallThickness - 1); return true; }
        if (mwHit[1]) { s.genMazeWallThickness = Math.min(5, s.genMazeWallThickness + 1); return true; }
        String[] mazeAlgoLabels = WorldEditorPanelState.GEN_MAZE_ALGO_LABELS;
        int mazeW = (cw - (mazeAlgoLabels.length - 1) * ROW_GAP) / mazeAlgoLabels.length;
        for (int i = 0; i < mazeAlgoLabels.length; i++) {
            int bx = cx + i * (mazeW + ROW_GAP);
            if (isOver(mx, my, bx, sy, mazeW, BTN_H)) { s.genMazeAlgoIndex = i; return true; }
        }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendGenMazeCommand(s.genMazeWallBlock, s.genMazeRoomSize, s.genMazeWallThickness,
                WorldEditorPanelState.GEN_MAZE_ALGO_IDS[s.genMazeAlgoIndex]); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        sy += LABEL_H;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { s.genLayersFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendGenLayersCommand(s.genLayersExpr); return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════
    //  MASK 패널
    // ══════════════════════════════════════════════════

    public static void renderMask(DrawContext ctx, TextRenderer tr,
                                  int px, int py, int pw, int ph,
                                  int mouseX, int mouseY,
                                  WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 마스크 (현재 작업용)");
        String maskState = s.maskEnabled ? "§a● 활성" : "§c○ 비활성";
        ctx.drawTextWithShadow(tr, "마스크: " + maskState, cx, sy + 2, colText());
        sy += LABEL_H + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 프리셋");
        String[] presets = WorldEditorPanelState.MASK_PRESET_LABELS;
        int cols = 3;
        int bw = (cw - (cols-1)*ROW_GAP) / cols;
        for (int i = 0; i < presets.length; i++) {
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean sel = s.maskPresetIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, by, bw, BTN_H);
            drawButton(ctx, tr, bx, by, bw, BTN_H, presets[i], sel, hov, false);
        }
        int presetRows = (int) Math.ceil(presets.length / (double) cols);
        sy += presetRows * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 커스텀 표현식");
        drawInputField(ctx, tr, cx, sy, cw, BTN_H,
            s.maskCustomExpr, s.maskCustomFocused, s.maskCustomCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        boolean hApply = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hClear = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "✔ 마스크 적용", false, hApply, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "✖ 마스크 해제", false, hClear, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 전역 마스크 (GMask)");
        String gmaskState = s.gmaskEnabled ? "§a● 활성" : "§c○ 비활성";
        ctx.drawTextWithShadow(tr, "GMask: " + gmaskState, cx, sy + 2, colText());
        sy += LABEL_H + SEC_PAD;
        drawInputField(ctx, tr, cx, sy, cw, BTN_H,
            s.gmaskExpr, s.gmaskFocused, s.gmaskCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        boolean hGApply = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hGClear = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "✔ GMask 적용", false, hGApply, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "✖ GMask 해제", false, hGClear, false);
    }

    public static boolean handleMaskClick(double mx, double my,
                                          int px, int py, int pw,
                                          WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;
        int cols = 3;
        int bw = (cw - (cols-1)*ROW_GAP) / cols;

        sy = skipSectionHeader(sy);
        sy += LABEL_H + SEC_PAD;

        sy = skipSectionHeader(sy);
        String[] presets = WorldEditorPanelState.MASK_PRESET_LABELS;
        for (int i = 0; i < presets.length; i++) {
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, bw, BTN_H)) {
                s.maskPresetIndex = i;
                s.maskCustomExpr = WorldEditorPanelState.MASK_PRESET_VALUES[i];
                return true;
            }
        }
        int presetRows = (int) Math.ceil(presets.length / (double) cols);
        sy += presetRows * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { s.maskCustomFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            s.maskEnabled = true;
            CommandBuilder.sendMaskCommand(s.maskCustomExpr); return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            s.maskEnabled = false;
            CommandBuilder.sendMaskClearCommand(); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        sy += LABEL_H + SEC_PAD;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { s.gmaskFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            s.gmaskEnabled = true;
            CommandBuilder.sendGlobalMaskCommand(s.gmaskExpr); return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            s.gmaskEnabled = false;
            CommandBuilder.sendGlobalMaskCommand(""); return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════
    //  PATTERN 패널
    // ══════════════════════════════════════════════════

    public static void renderPattern(DrawContext ctx, TextRenderer tr,
                                     int px, int py, int pw, int ph,
                                     int mouseX, int mouseY,
                                     WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 블록 패턴 팔레트 (9-슬롯)");

        int slotSize = Math.min(40, (cw - 2 * ROW_GAP) / 3);
        for (int i = 0; i < 9; i++) {
            int col = i % 3, row = i / 3;
            int bx = cx + col * (slotSize + ROW_GAP);
            int by = sy + row * (slotSize + ROW_GAP);
            boolean sel = s.patternSelected == i;
            int bg = sel ? colBtnSel() : (isOver(mouseX, mouseY, bx, by, slotSize, slotSize) ? colBtnHov() : colBtnNorm());
            ctx.fill(bx, by, bx + slotSize, by + slotSize, bg);
            ctx.fill(bx, by, bx + slotSize, by + 1, colBorder());
            ctx.fill(bx, by + slotSize - 1, bx + slotSize, by + slotSize, colBorder());
            ctx.fill(bx, by, bx + 1, by + slotSize, colBorder());
            ctx.fill(bx + slotSize - 1, by, bx + slotSize, by + slotSize, colBorder());
            String slotLabel = (s.patternSlots[i] != null && !s.patternSlots[i].isEmpty())
                ? s.patternSlots[i].replace("minecraft:", "").replace("_", " ")
                : (i + 1) + "";
            String wStr = String.format("%.0f%%", s.patternWeights[i]);
            int tw = tr.getWidth(slotLabel);
            ctx.drawTextWithShadow(tr, slotLabel.length() > 6 ? slotLabel.substring(0, 5) + "." : slotLabel,
                bx + (slotSize - Math.min(tw, slotSize - 4)) / 2, by + (slotSize - 16) / 2, 0xFFFFFFFF);
            ctx.drawTextWithShadow(tr, wStr, bx + 2, by + slotSize - 9, colMuted());
        }
        sy += 3 * (slotSize + ROW_GAP) + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 슬롯 편집 [" + (s.patternSelected + 1) + "]");
        ctx.drawTextWithShadow(tr, "블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30, BTN_H,
            s.patternSlots[s.patternSelected] != null ? s.patternSlots[s.patternSelected] : "",
            s.patternFocused, s.patternCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "가중치",
            s.patternWeights[s.patternSelected], 0, 100, 5);
        sy += SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 빠른 선택");
        String[] common = WorldEditorPanelState.PATTERN_COMMON_BLOCKS;
        int qCols = 6, qBw = (cw - (qCols-1)*ROW_GAP) / qCols;
        for (int i = 0; i < Math.min(common.length, 24); i++) {
            int col = i % qCols, row = i / qCols;
            int bx = cx + col * (qBw + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean hov = isOver(mouseX, mouseY, bx, by, qBw, BTN_H);
            String shortName = common[i].replace("_block","").replace("_","").substring(0,
                Math.min(4, common[i].replace("_block","").replace("_","").length()));
            drawButton(ctx, tr, bx, by, qBw, BTN_H, shortName, false, hov, false);
        }
        int qRows = (int) Math.ceil(Math.min(common.length, 24) / (double) qCols);
        sy += qRows * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 패턴");
        String patternExpr = s.buildPatternExpr();
        String preview = patternExpr.length() > (cw / 6) ? patternExpr.substring(0, cw/6) + "…" : patternExpr;
        ctx.drawTextWithShadow(tr, "§7" + preview, cx, sy + 2, colMuted());
        sy += LABEL_H + SEC_PAD;
        int halfW = (cw - ROW_GAP) / 2;
        boolean hApply = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hCopy  = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "✔ 패턴 적용", false, hApply, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "📋 복사", false, hCopy, false);
    }

    public static boolean handlePatternClick(double mx, double my,
                                             int px, int py, int pw,
                                             WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int slotSize = Math.min(40, (cw - 2 * ROW_GAP) / 3);

        sy = skipSectionHeader(sy);
        for (int i = 0; i < 9; i++) {
            int col = i % 3, row = i / 3;
            int bx = cx + col * (slotSize + ROW_GAP);
            int by = sy + row * (slotSize + ROW_GAP);
            if (isOver(mx, my, bx, by, slotSize, slotSize)) { s.patternSelected = i; return true; }
        }
        sy += 3 * (slotSize + ROW_GAP) + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 30, sy, cw - 30, BTN_H)) { s.patternFocused = true; return true; }
        sy += BTN_H + ROW_GAP;
        boolean[] wHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, wHit);
        if (wHit[0]) {
            s.patternWeights[s.patternSelected] = Math.max(0, s.patternWeights[s.patternSelected] - 5);
            return true;
        }
        if (wHit[1]) {
            s.patternWeights[s.patternSelected] = Math.min(100, s.patternWeights[s.patternSelected] + 5);
            return true;
        }
        sy += SEC_PAD;

        sy = skipSectionHeader(sy);
        String[] common = WorldEditorPanelState.PATTERN_COMMON_BLOCKS;
        int qCols = 6, qBw = (cw - (qCols-1)*ROW_GAP) / qCols;
        for (int i = 0; i < Math.min(common.length, 24); i++) {
            int col = i % qCols, row = i / qCols;
            int bx = cx + col * (qBw + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, qBw, BTN_H)) {
                s.patternSlots[s.patternSelected] = common[i];
                if (s.patternWeights[s.patternSelected] == 0) s.patternWeights[s.patternSelected] = 100;
                return true;
            }
        }
        int qRows = (int) Math.ceil(Math.min(common.length, 24) / (double) qCols);
        sy += qRows * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = skipSectionHeader(sy);
        sy += LABEL_H + SEC_PAD;
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            CommandBuilder.sendPatternSetCommand(s.buildPatternExpr()); return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════
    //  BIOME 패널
    // ══════════════════════════════════════════════════

    public static void renderBiome(DrawContext ctx, TextRenderer tr,
                                   int px, int py, int pw, int ph,
                                   int mouseX, int mouseY,
                                   WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 바이옴 검색");
        drawInputField(ctx, tr, cx, sy, cw, BTN_H,
            s.biomeSearchQuery, s.biomeSearchFocused, s.biomeSearchCursor, -1, -1);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 바이옴 선택");
        int[] filtered = s.filteredBiomeIndices();
        int listH = BTN_H + 2;
        int maxVisible = 10;
        for (int fi = 0; fi < Math.min(filtered.length, maxVisible); fi++) {
            int bi = filtered[fi];
            boolean sel = s.biomeSelectedIndex == bi;
            boolean hov = isOver(mouseX, mouseY, cx, sy, cw, listH);
            int bg = sel ? colBtnSel() : (hov ? colBtnHov() : (UIThemeManager.isLightMode() ? 0xFFE0E0E0 : 0xFF282828));
            ctx.fill(cx, sy, cx + cw, sy + listH, bg);
            ctx.fill(cx, sy + listH, cx + cw, sy + listH + 1, colBorder());
            int tc = sel ? 0xFFFFFFFF : colText();
            ctx.drawTextWithShadow(tr, WorldEditorPanelState.BIOME_LABELS[bi], cx + 4, sy + (listH - 8)/2, tc);
            ctx.drawTextWithShadow(tr, "§8" + WorldEditorPanelState.BIOME_IDS[bi].replace("minecraft:", ""),
                cx + cw - tr.getWidth(WorldEditorPanelState.BIOME_IDS[bi].replace("minecraft:", "")) - 4,
                sy + (listH - 8)/2, colMuted());
            sy += listH + 1;
        }
        if (filtered.length > maxVisible) {
            ctx.drawTextWithShadow(tr, "§8...외 " + (filtered.length - maxVisible) + "개", cx + 4, sy + 2, colMuted());
            sy += LABEL_H + 4;
        }
        sy += SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 현재 선택");
        if (s.biomeSelectedIndex >= 0 && s.biomeSelectedIndex < WorldEditorPanelState.BIOME_LABELS.length) {
            ctx.drawTextWithShadow(tr, "§f" + WorldEditorPanelState.BIOME_LABELS[s.biomeSelectedIndex],
                cx + 4, sy, colText());
            ctx.drawTextWithShadow(tr, "§7" + WorldEditorPanelState.BIOME_IDS[s.biomeSelectedIndex],
                cx + 4, sy + LABEL_H + 2, colMuted());
        }
        sy += (LABEL_H + 2) * 2 + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 모드");
        boolean hSet  = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hFill = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "Set (포인트)", !s.biomeReplaceMode, hSet, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "Fill (영역)", s.biomeReplaceMode, hFill, false);
        sy += BTN_H + ROW_GAP;
        boolean hApply = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, "🌍 바이옴 적용: " +
            (s.biomeSelectedIndex >= 0 ? WorldEditorPanelState.BIOME_LABELS[s.biomeSelectedIndex] : "?"),
            false, hApply, false);
    }

    public static boolean handleBiomeClick(double mx, double my,
                                           int px, int py, int pw,
                                           WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { s.biomeSearchFocused = true; return true; }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        int[] filtered = s.filteredBiomeIndices();
        int listH = BTN_H + 2;
        for (int fi = 0; fi < Math.min(filtered.length, 10); fi++) {
            int bi = filtered[fi];
            if (isOver(mx, my, cx, sy, cw, listH)) { s.biomeSelectedIndex = bi; return true; }
            sy += listH + 1;
        }
        if (filtered.length > 10) sy += LABEL_H + 4;
        sy += SEC_PAD;

        sy = skipSectionHeader(sy);
        sy += (LABEL_H + 2) * 2 + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) { s.biomeReplaceMode = false; return true; }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) { s.biomeReplaceMode = true; return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H) && s.biomeSelectedIndex >= 0) {
            String biomeId = WorldEditorPanelState.BIOME_IDS[s.biomeSelectedIndex];
            if (s.biomeReplaceMode) CommandBuilder.sendBiomeFillCommand(biomeId);
            else CommandBuilder.sendBiomeSetCommand(biomeId);
            return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════
    //  REGION INFO 패널
    // ══════════════════════════════════════════════════

    public static void renderRegionInfo(DrawContext ctx, TextRenderer tr,
                                        int px, int py, int pw, int ph,
                                        int mouseX, int mouseY,
                                        WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 영역 정보");
        String[] infoLines = s.regionInfoText.split("\\n");
        for (String line : infoLines) {
            ctx.drawTextWithShadow(tr, "§7" + line, cx + 4, sy + 1, colText());
            sy += LABEL_H + 2;
        }
        sy += SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 측정 도구");
        int w3 = (cw - 2 * ROW_GAP) / 3;
        boolean hSize   = isOver(mouseX, mouseY, cx, sy, w3, BTN_H);
        boolean hCenter = isOver(mouseX, mouseY, cx + w3 + ROW_GAP, sy, w3, BTN_H);
        boolean hDistr  = isOver(mouseX, mouseY, cx + (w3+ROW_GAP)*2, sy, w3, BTN_H);
        drawButton(ctx, tr, cx, sy, w3, BTN_H, "📐 크기", false, hSize, false);
        drawButton(ctx, tr, cx + w3 + ROW_GAP, sy, w3, BTN_H, "⊕ 중심", false, hCenter, false);
        drawButton(ctx, tr, cx + (w3+ROW_GAP)*2, sy, w3, BTN_H, "📊 분포", false, hDistr, false);
        sy += BTN_H + ROW_GAP;
        boolean hPos1 = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hPos2 = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "📍 Pos1 설정", false, hPos1, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "📍 Pos2 설정", false, hPos2, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 블록 카운트");
        ctx.drawTextWithShadow(tr, "블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30 - halfW - ROW_GAP, BTN_H,
            s.regionCountQuery, s.regionCountFocused, s.regionCountCursor, -1, -1);
        boolean hCount = isOver(mouseX, mouseY, cx + cw - halfW, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx + cw - halfW, sy, halfW, BTN_H, "Count", false, hCount, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 블록 분포 (%)");
        for (String line : s.regionDistrLines) {
            boolean hov = isOver(mouseX, mouseY, cx, sy, cw, LABEL_H + 2);
            if (hov) ctx.fill(cx, sy, cx + cw, sy + LABEL_H + 2, UIThemeManager.isLightMode() ? 0x22000000 : 0x22FFFFFF);
            ctx.drawTextWithShadow(tr, "§7" + line, cx + 4, sy + 1, colText());
            int pct = 0;
            try { pct = Integer.parseInt(line.replaceAll("[^0-9]", "")); } catch (Exception ignored) {}
            if (pct > 0) {
                int barX = cx + 4 + tr.getWidth(line) + 6;
                int barW = Math.min(pct * 2, cw - (barX - cx) - 4);
                if (barW > 0) {
                    ctx.fill(barX, sy + 2, barX + barW, sy + LABEL_H - 2, colAccent());
                }
            }
            sy += LABEL_H + 2 + ROW_GAP;
        }
    }

    public static boolean handleRegionInfoClick(double mx, double my,
                                                int px, int py, int pw,
                                                WorldEditorPanelState s) {
        int cx = px + PAD, cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = skipSectionHeader(sy);
        String[] infoLines = s.regionInfoText.split("\\n");
        sy += infoLines.length * (LABEL_H + 2) + SEC_PAD;

        sy = skipSectionHeader(sy);
        int w3 = (cw - 2 * ROW_GAP) / 3;
        if (isOver(mx, my, cx, sy, w3, BTN_H)) { CommandBuilder.sendRegionSizeCommand(); return true; }
        if (isOver(mx, my, cx + w3 + ROW_GAP, sy, w3, BTN_H)) { CommandBuilder.sendRegionCenterCommand(); return true; }
        if (isOver(mx, my, cx + (w3+ROW_GAP)*2, sy, w3, BTN_H)) { CommandBuilder.sendRegionDistrCommand(); return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) { CommandBuilder.sendRegionPos1Command(); return true; }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) { CommandBuilder.sendRegionPos2Command(); return true; }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 30, sy, cw - 30 - halfW - ROW_GAP, BTN_H)) { s.regionCountFocused = true; return true; }
        if (isOver(mx, my, cx + cw - halfW, sy, halfW, BTN_H)) {
            CommandBuilder.sendRegionCountCommand(s.regionCountQuery); return true;
        }
        return false;
    }
}

