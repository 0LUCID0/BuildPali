package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;

/**
 * 월드 에디터 패널 렌더러
 *
 * BuildPaliGuiScreen 의 도킹 패널 시스템에 통합되는
 * 베드락 수준의 월드 에디터 패널들을 렌더링한다.
 *
 * 지원 패널: SHAPE, SELECTION, CLIPBOARD, HISTORY, TERRAIN, IO, AI, SETTINGS
 *
 * 레이아웃 시스템:
 * - 고정 ROW_H 기반 격자형 레이아웃
 * - 클릭 감지는 동일한 좌표 수식을 재계산
 * - 버튼 hover 효과를 위해 mouseX/mouseY 전달
 */
public class WorldEditorPanelRenderer {

    // ──────────────────────────────────────────────────
    //  레이아웃 상수
    // ──────────────────────────────────────────────────
    public static final int PAD        = 8;   // 패널 내부 패딩
    public static final int BTN_H      = 20;  // 버튼 높이
    public static final int ROW_GAP    = 3;   // 행 사이 간격
    public static final int SEC_H      = 13;  // 섹션 헤더 텍스트 높이
    public static final int SEC_PAD    = 5;   // 섹션 아래 여백
    public static final int LABEL_H    = 12;  // 라벨 높이

    // ──────────────────────────────────────────────────
    //  색상 (UIThemeManager 로 접근)
    // ──────────────────────────────────────────────────
    private static int colText()    { return UIThemeManager.getColor("text_primary"); }
    private static int colMuted()   { return UIThemeManager.getColor("text_secondary"); }
    private static int colAccent()  { return UIThemeManager.getColor("primary"); }
    private static int colBg()      { return UIThemeManager.getColor("surface"); }
    private static int colBorder()  { return UIThemeManager.getColor("border"); }
    private static int colBtnNorm() { return UIThemeManager.isLightMode() ? 0xFFD0D0D0 : 0xFF3A3A3A; }
    private static int colBtnSel()  { return UIThemeManager.isLightMode() ? 0xFF7EB4EA : 0xFF1A5FAD; }
    private static int colBtnHov()  { return UIThemeManager.isLightMode() ? 0xFFBBD8F5 : 0xFF2A7ACC; }
    private static int colBtnAct()  { return UIThemeManager.isLightMode() ? 0xFF5096D4 : 0xFF0E4C9A; } // pressed
    private static int colDanger()  { return 0xFFB03030; }
    private static int colSuccess() { return 0xFF2E8B2E; }

    // ══════════════════════════════════════════════════
    //  콘텐츠 높이 상수 (스크롤 계산에 사용)
    // ══════════════════════════════════════════════════
    public static final int SHAPE_CONTENT_H      = 360;
    public static final int SELECTION_CONTENT_H  = 480;
    public static final int CLIPBOARD_CONTENT_H  = 260;
    public static final int HISTORY_CONTENT_H    = 500;
    public static final int TERRAIN_CONTENT_H    = 300;
    public static final int IO_CONTENT_H         = 400;
    public static final int AI_CONTENT_H         = 350;
    public static final int SETTINGS_CONTENT_H   = 260;
    public static final int OPERATIONS_CONTENT_H = 600;
    public static final int BRUSH_CONTENT_H      = 360;
    public static final int GENERATE_CONTENT_H   = 900;
    public static final int MASK_CONTENT_H       = 350;
    public static final int PATTERN_CONTENT_H    = 420;
    public static final int BIOME_CONTENT_H      = 480;
    public static final int REGION_CONTENT_H     = 380;

    // ══════════════════════════════════════════════════
    //  섹션별 렌더링 진입점
    // ══════════════════════════════════════════════════

    /** SHAPE 패널 렌더링 */
    public static void renderShape(DrawContext ctx, TextRenderer tr,
                                   int px, int py, int pw, int ph,
                                   int mouseX, int mouseY,
                                   WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        // ── AXIOM 스타일: 크로스헤어 타겟 표시 ────────
        net.minecraft.util.math.BlockPos crosshair = dev.buildpali.gui.integration.CommandBuilder.getCrosshairTarget();
        String targetStr = crosshair != null
            ? "§6🎯 §f" + crosshair.getX() + ", " + crosshair.getY() + ", " + crosshair.getZ()
            : "§7🎯 타겟 없음";
        ctx.drawTextWithShadow(tr, targetStr, cx, sy + 2, 0xFFFFFF);
        sy += LABEL_H + SEC_PAD;

        // ── 도형 선택 ────────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 도형 선택");
        int cols3 = 3;
        String[] shapeLabels = WorldEditorPanelState.SHAPE_TYPE_LABELS;
        for (int i = 0; i < shapeLabels.length; i++) {
            int row = i / cols3, col = i % cols3;
            boolean sel  = s.shapeTypeIndex == i;
            boolean hov  = !sel && isInGrid(mouseX, mouseY, cx, sy, cw, cols3, cols3, 2, BTN_H, ROW_GAP, col, row);
            int bx = cx + col * ((cw + ROW_GAP) / cols3);
            int bw = (cw - (cols3 - 1) * ROW_GAP) / cols3;
            int by = sy + row * (BTN_H + ROW_GAP);
            drawButton(ctx, tr, bx, by, bw, BTN_H, shapeLabels[i], sel, hov, false);
        }
        int shapeRows = (int) Math.ceil(shapeLabels.length / (double) cols3);
        sy += shapeRows * (BTN_H + ROW_GAP) + SEC_PAD;

        // ── 재질 선택 ────────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 블록 재질");
        int cols5 = 5;
        String[] matLabels = WorldEditorPanelState.MATERIAL_LABELS;
        for (int i = 0; i < matLabels.length; i++) {
            int row = i / cols5, col = i % cols5;
            boolean sel  = s.shapeMaterialIndex == i;
            boolean hov  = !sel && isInGrid(mouseX, mouseY, cx, sy, cw, cols5, cols5, 2, BTN_H, ROW_GAP, col, row);
            int bx = cx + col * ((cw + ROW_GAP) / cols5);
            int bw = (cw - (cols5 - 1) * ROW_GAP) / cols5;
            int by = sy + row * (BTN_H + ROW_GAP);
            drawButton(ctx, tr, bx, by, bw, BTN_H, matLabels[i], sel, hov, false);
        }
        int matRows = (int) Math.ceil(matLabels.length / (double) cols5);
        sy += matRows * (BTN_H + ROW_GAP) + SEC_PAD;

        // ── 반경 / 높이 ──────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 크기 설정");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "반경", s.shapeRadius, 1.0, 100.0, 1.0);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "높이", s.shapeHeight, 1.0, 100.0, 1.0);
        sy += ROW_GAP;

        // ── AXIOM 스타일 도구 활성화 ────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 도구 (AXIOM 스타일)");
        dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState edState =
            dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState.get();
        boolean toolActive = edState.shapePreviewActive && "shape".equals(edState.activeTool);
        // 상태 텍스트
        String statusTxt = toolActive ? "§a● 활성 — 월드 좌클릭으로 배치 | ESC 취소" : "§7○ 비활성";
        ctx.drawTextWithShadow(tr, statusTxt, cx + 4, sy, colText());
        sy += LABEL_H + ROW_GAP;

        int halfW = (cw - ROW_GAP) / 2;
        boolean hovAct = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hovDe  = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "🔨 도구 활성화", toolActive, hovAct, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "✖ 비활성화", false, hovDe, false);
    }

    /** SHAPE 패널 클릭 처리 */
    public static boolean handleShapeClick(double mx, double my,
                                           int px, int py, int pw,
                                           WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        // 도형 선택
        sy = skipSectionHeader(sy);
        int cols3 = 3;
        String[] shapeLabels = WorldEditorPanelState.SHAPE_TYPE_LABELS;
        for (int i = 0; i < shapeLabels.length; i++) {
            int row = i / cols3, col = i % cols3;
            int bx = cx + col * ((cw + ROW_GAP) / cols3);
            int bw = (cw - (cols3 - 1) * ROW_GAP) / cols3;
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, bw, BTN_H)) { s.shapeTypeIndex = i; return true; }
        }
        int shapeRows = (int) Math.ceil(shapeLabels.length / (double) cols3);
        sy += shapeRows * (BTN_H + ROW_GAP) + SEC_PAD;

        // 재질 선택
        sy = skipSectionHeader(sy);
        int cols5 = 5;
        String[] matLabels = WorldEditorPanelState.MATERIAL_LABELS;
        for (int i = 0; i < matLabels.length; i++) {
            int row = i / cols5, col = i % cols5;
            int bx = cx + col * ((cw + ROW_GAP) / cols5);
            int bw = (cw - (cols5 - 1) * ROW_GAP) / cols5;
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, bw, BTN_H)) { s.shapeMaterialIndex = i; return true; }
        }
        int matRows = (int) Math.ceil(matLabels.length / (double) cols5);
        sy += matRows * (BTN_H + ROW_GAP) + SEC_PAD;

        // 반경 / 높이 stepper
        sy = skipSectionHeader(sy);
        boolean[] radiusHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, radiusHit);
        if (radiusHit[0]) { s.shapeRadius = Math.max(1, s.shapeRadius - 1); return true; }
        if (radiusHit[1]) { s.shapeRadius = Math.min(100, s.shapeRadius + 1); return true; }

        boolean[] heightHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, heightHit);
        if (heightHit[0]) { s.shapeHeight = Math.max(1, s.shapeHeight - 1); return true; }
        if (heightHit[1]) { s.shapeHeight = Math.min(100, s.shapeHeight + 1); return true; }

        sy += ROW_GAP;

        // 실행 버튼 — AXIOM 스타일: 도구 활성화 (실제 배치는 월드 좌클릭)
        sy = skipSectionHeader(sy);
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            // "도구 활성화" — 고스트 프리뷰 ON, 월드 좌클릭으로 배치
            dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState.get().activateShapeTool(
                WorldEditorPanelState.SHAPE_TYPE_IDS[s.shapeTypeIndex],
                WorldEditorPanelState.MATERIAL_IDS[s.shapeMaterialIndex],
                s.shapeRadius, s.shapeHeight);
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            // "비활성화"
            dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState.get().deactivateShapeTool();
            return true;
        }
        return false;
    }

    // ──────────────────────────────────────────────

    /** SELECTION 패널 렌더링 */
    public static void renderSelection(DrawContext ctx, TextRenderer tr,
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
    }

    /** SELECTION 클릭 처리 */
    public static boolean handleSelectionClick(double mx, double my,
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
        // stepper는 스텝 처리
        int stepperH = BTN_H;
        sy = handleStepperClick(mx, my, cx, sy, cw, "이동량", s, "selShift");
        int w3 = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, w3, BTN_H)) { CommandBuilder.sendCommand("sel shift " + s.selShiftAmount); return true; }
        if (isOver(mx, my, cx + w3 + ROW_GAP, sy, w3, BTN_H)) { CommandBuilder.sendCommand("sel inset " + s.selShiftAmount); return true; }
        if (isOver(mx, my, cx + (w3 + ROW_GAP) * 2, sy, w3, BTN_H)) { CommandBuilder.sendCommand("sel outset " + s.selShiftAmount); return true; }
        return false;
    }

    /** 스텝퍼 클릭 처리 헬퍼 (이동량용) */
    private static int handleStepperClick(double mx, double my, int cx, int sy, int cw, String label, WorldEditorPanelState s, String field) {
        int labelW = 70;
        int btnW = 22;
        int valW = cw - labelW - btnW * 2 - ROW_GAP * 2;
        int minusBx = cx + labelW;
        int plusBx = cx + labelW + valW + btnW + ROW_GAP;
        if (isOver(mx, my, minusBx, sy, btnW, BTN_H) && "selShift".equals(field)) {
            s.selShiftAmount = Math.max(1, s.selShiftAmount - 1);
        } else if (isOver(mx, my, plusBx, sy, btnW, BTN_H) && "selShift".equals(field)) {
            s.selShiftAmount = Math.min(64, s.selShiftAmount + 1);
        }
        return sy + BTN_H + ROW_GAP;
    }

    // ──────────────────────────────────────────────

    /** CLIPBOARD 패널 렌더링 */
    public static void renderClipboard(DrawContext ctx, TextRenderer tr,
                                       int px, int py, int pw, int ph,
                                       int mouseX, int mouseY,
                                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 클립보드 작업");
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "📋  복사  (Ctrl+C)", false);
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "📌  붙여넣기  (Ctrl+V)", false);

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 변형");
        int halfW = (cw - ROW_GAP) / 2;
        boolean hR = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hF = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "🔄 회전 90°", false, hR, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "↔ 뒤집기", false, hF, false);
        sy += BTN_H + ROW_GAP;

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 이동 간격 (칸)");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "오프셋", 0, 0, 64, 1);
    }

    /** CLIPBOARD 클릭 처리 */
    public static boolean handleClipboardClick(double mx, double my,
                                               int px, int py, int pw,
                                               WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { CommandBuilder.sendCopyCommand(); return true; }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx, sy, cw, BTN_H)) { CommandBuilder.sendPasteCommand(); return true; }
        sy += BTN_H + ROW_GAP;
        sy += SEC_PAD;
        sy = skipSectionHeader(sy);
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) { CommandBuilder.sendRotateCommand(90); return true; }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) { CommandBuilder.sendFlipCommand("north"); return true; }
        return false;
    }

    // ──────────────────────────────────────────────

    /** HISTORY 패널 렌더링 */
    public static void renderHistory(DrawContext ctx, TextRenderer tr,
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
        }
    }

    /** HISTORY 클릭 처리 */
    public static boolean handleHistoryClick(double mx, double my,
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
        return false;
    }

    // ──────────────────────────────────────────────

    /** TERRAIN 패널 렌더링 */
    public static void renderTerrain(DrawContext ctx, TextRenderer tr,
                                     int px, int py, int pw, int ph,
                                     int mouseX, int mouseY,
                                     WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 브러시 종류");
        String[] brushLabels = WorldEditorPanelState.BRUSH_LABELS;
        int halfW = (cw - ROW_GAP) / 2;
        for (int i = 0; i < brushLabels.length; i++) {
            int col = i % 2, row = i / 2;
            int bx = cx + col * (halfW + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean sel = s.terrainBrushIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, by, halfW, BTN_H);
            drawButton(ctx, tr, bx, by, halfW, BTN_H, brushLabels[i], sel, hov, false);
        }
        sy += 2 * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 브러시 크기 & 강도");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "크기", s.terrainSize, 1, 50, 1);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "강도", s.terrainStrength, 0.1, 5.0, 0.1);

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 빠른 실행");
        int w3 = (cw - ROW_GAP * 2) / 3;
        boolean h0 = isOver(mouseX, mouseY, cx, sy, w3, BTN_H);
        boolean h1 = isOver(mouseX, mouseY, cx + w3 + ROW_GAP, sy, w3, BTN_H);
        boolean h2 = isOver(mouseX, mouseY, cx + (w3 + ROW_GAP)*2, sy, w3, BTN_H);
        drawButton(ctx, tr, cx, sy, w3, BTN_H, "부드럽게", false, h0, false);
        drawButton(ctx, tr, cx + w3 + ROW_GAP, sy, w3, BTN_H, "평탄화", false, h1, false);
        drawButton(ctx, tr, cx + (w3 + ROW_GAP)*2, sy, w3, BTN_H, "지형 적용", false, h2, false);
    }

    /** TERRAIN 클릭 처리 */
    public static boolean handleTerrainClick(double mx, double my,
                                             int px, int py, int pw,
                                             WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = skipSectionHeader(sy);
        String[] brushLabels = WorldEditorPanelState.BRUSH_LABELS;
        for (int i = 0; i < brushLabels.length; i++) {
            int col = i % 2, row = i / 2;
            int bx = cx + col * (halfW + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, halfW, BTN_H)) { s.terrainBrushIndex = i; return true; }
        }
        sy += 2 * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = skipSectionHeader(sy);
        boolean[] sizeHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, sizeHit);
        if (sizeHit[0]) { s.terrainSize = Math.max(1, s.terrainSize - 1); return true; }
        if (sizeHit[1]) { s.terrainSize = Math.min(50, s.terrainSize + 1); return true; }

        boolean[] strHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, strHit);
        if (strHit[0]) { s.terrainStrength = Math.max(0.1, Math.round((s.terrainStrength - 0.1)*10)/10.0); return true; }
        if (strHit[1]) { s.terrainStrength = Math.min(5.0, Math.round((s.terrainStrength + 0.1)*10)/10.0); return true; }

        sy += SEC_PAD;
        sy = skipSectionHeader(sy);
        int w3 = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, w3, BTN_H)) {
            CommandBuilder.sendTerrainBrushCommand("smooth", (int)s.terrainSize, s.terrainStrength);
            CommandBuilder.sendTerrainApplyCommand(); return true;
        }
        if (isOver(mx, my, cx + w3 + ROW_GAP, sy, w3, BTN_H)) {
            CommandBuilder.sendTerrainGenerateCommand("flat", (int)s.terrainSize); return true;
        }
        if (isOver(mx, my, cx + (w3+ROW_GAP)*2, sy, w3, BTN_H)) {
            CommandBuilder.sendTerrainBrushCommand(
                WorldEditorPanelState.BRUSH_IDS[s.terrainBrushIndex],
                (int)s.terrainSize, s.terrainStrength);
            CommandBuilder.sendTerrainApplyCommand(); return true;
        }
        return false;
    }

    // ──────────────────────────────────────────────

    /** IO 패널 렌더링 */
    public static void renderIo(DrawContext ctx, TextRenderer tr,
                                int px, int py, int pw, int ph,
                                int mouseX, int mouseY,
                                WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 파일 형식");
        String[] fmts = WorldEditorPanelState.FORMAT_LABELS;
        int fw = (cw - ROW_GAP * (fmts.length - 1)) / fmts.length;
        for (int i = 0; i < fmts.length; i++) {
            int bx = cx + i * (fw + ROW_GAP);
            boolean sel = s.ioFormatIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, sy, fw, BTN_H);
            drawButton(ctx, tr, bx, sy, fw, BTN_H, fmts[i], sel, hov, false);
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 저장된 파일");
        int listItemH = LABEL_H + 4;
        for (int i = 0; i < s.ioFileList.size(); i++) {
            boolean sel = s.ioSelectedFile == i;
            boolean hov = isOver(mouseX, mouseY, cx, sy, cw, listItemH);
            int itemBg = sel ? colBtnSel() : (hov ? colBtnHov() : (UIThemeManager.isLightMode() ? 0xFFE8E8E8 : 0xFF2A2A2A));
            ctx.fill(cx, sy, cx + cw, sy + listItemH, itemBg);
            ctx.fill(cx, sy + listItemH, cx + cw, sy + listItemH + 1, colBorder());
            int tc = sel ? 0xFFFFFFFF : colText();
            ctx.drawTextWithShadow(tr, s.ioFileList.get(i), cx + 4, sy + 3, tc);
            sy += listItemH + 1;
        }
        if (s.ioFileList.isEmpty()) {
            ctx.drawTextWithShadow(tr, "§8(파일 없음)", cx + 4, sy + 3, colMuted());
            sy += listItemH;
        }
        sy += SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 파일 이름");
        drawInputField(ctx, tr, cx, sy, cw, BTN_H, s.ioFileName, s.ioFileNameFocused,
            s.ioCursorPos, s.ioSelectionStart, s.ioSelectionEnd);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 작업");
        int bw4 = (cw - ROW_GAP * 3) / 4;
        String[] btnLabels = {"목록 갱신", "불러오기", "내보내기", "삭제"};
        for (int i = 0; i < 4; i++) {
            int bx = cx + i * (bw4 + ROW_GAP);
            boolean hov = isOver(mouseX, mouseY, bx, sy, bw4, BTN_H);
            boolean danger = i == 3;
            int bg = danger ? (hov ? 0xFFCC4444 : colDanger()) : (hov ? colBtnHov() : colBtnNorm());
            ctx.fill(bx, sy, bx + bw4, sy + BTN_H, bg);
            ctx.fill(bx, sy, bx + bw4, sy + 1, colBorder());
            ctx.fill(bx, sy + BTN_H - 1, bx + bw4, sy + BTN_H, colBorder());
            ctx.fill(bx, sy, bx + 1, sy + BTN_H, colBorder());
            ctx.fill(bx + bw4 - 1, sy, bx + bw4, sy + BTN_H, colBorder());
            String lbl = btnLabels[i];
            int textW = tr.getWidth(lbl);
            ctx.drawTextWithShadow(tr, lbl, bx + (bw4 - textW) / 2, sy + (BTN_H - 8) / 2, 0xFFFFFFFF);
        }
    }

    /** IO 클릭 처리 */
    public static boolean handleIoClick(double mx, double my,
                                        int px, int py, int pw,
                                        WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = skipSectionHeader(sy);
        String[] fmts = WorldEditorPanelState.FORMAT_LABELS;
        int fw = (cw - ROW_GAP * (fmts.length - 1)) / fmts.length;
        for (int i = 0; i < fmts.length; i++) {
            int bx = cx + i * (fw + ROW_GAP);
            if (isOver(mx, my, bx, sy, fw, BTN_H)) {
                s.ioFormatIndex = i;
                s.ioFileNameFocused = false;
                s.ioMouseSelecting = false;
                s.ioSelectionStart = -1;
                s.ioSelectionEnd = -1;
                s.aiPromptFocused = false;
                return true;
            }
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        int listItemH = LABEL_H + 5;
        for (int i = 0; i < s.ioFileList.size(); i++) {
            if (isOver(mx, my, cx, sy, cw, listItemH)) {
                s.ioSelectedFile = i;
                s.ioFileNameFocused = false;
                s.ioMouseSelecting = false;
                s.ioSelectionStart = -1;
                s.ioSelectionEnd = -1;
                s.aiPromptFocused = false;
                return true;
            }
            sy += listItemH + 1;
        }
        if (s.ioFileList.isEmpty()) sy += listItemH;
        sy += SEC_PAD;

        // 파일명 입력 필드
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            s.ioFileNameFocused = true;
            s.aiPromptFocused = false;
            int clickOffset = (int) mx - (cx + 4);
            int estimated = Math.max(0, clickOffset / 6);
            s.ioCursorPos = Math.max(0, Math.min(estimated, s.ioFileName.length()));
            s.ioSelectionStart = s.ioCursorPos;
            s.ioSelectionEnd = s.ioCursorPos;
            s.ioMouseSelecting = true;
            return true;
        }
        s.ioFileNameFocused = false;
        s.ioMouseSelecting = false;
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        int bw4 = (cw - ROW_GAP * 3) / 4;
        for (int i = 0; i < 4; i++) {
            int bx = cx + i * (bw4 + ROW_GAP);
            if (isOver(mx, my, bx, sy, bw4, BTN_H)) {
                s.ioFileNameFocused = false;
                s.ioMouseSelecting = false;
                s.ioSelectionStart = -1;
                s.ioSelectionEnd = -1;
                s.aiPromptFocused = false;
                switch (i) {
                    case 0 -> CommandBuilder.sendSchematicListCommand();
                    case 1 -> {
                        String t = s.ioSelectedFile >= 0 && s.ioSelectedFile < s.ioFileList.size()
                            ? s.ioFileList.get(s.ioSelectedFile) : s.ioFileName;
                        if (!t.isBlank()) CommandBuilder.sendSchematicLoadCommand(t);
                    }
                    case 2 -> {
                        if (!s.ioFileName.isBlank()) CommandBuilder.sendSchematicSaveCommand(s.ioFileName);
                    }
                    case 3 -> {
                        String t = s.ioSelectedFile >= 0 && s.ioSelectedFile < s.ioFileList.size()
                            ? s.ioFileList.get(s.ioSelectedFile) : s.ioFileName;
                        if (!t.isBlank()) {
                            CommandBuilder.sendSchematicDeleteCommand(t);
                            if (s.ioSelectedFile >= 0 && s.ioSelectedFile < s.ioFileList.size())
                                s.ioFileList.remove(s.ioSelectedFile);
                            s.ioSelectedFile = -1;
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }

    // ──────────────────────────────────────────────

    /** AI 패널 렌더링 */
    public static void renderAi(DrawContext ctx, TextRenderer tr,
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
        // 여러 줄 텍스트 영역 표시 (3줄)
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
                while (start < logical.length() || (logical.isEmpty() && start == 0)) {
                    if (visibleLines >= 3) break;
                    int end = Math.min(logical.length(), start + maxCharsPerLine);
                    String seg = logical.substring(start, end);
                    ctx.drawTextWithShadow(tr, seg, cx + 4, lineY, colText());
                    lineY += LABEL_H + 2;
                    visibleLines++;
                    if (logical.isEmpty()) break;
                    start = end;
                }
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

    /** AI 클릭 처리 */
    public static boolean handleAiClick(double mx, double my,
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
            s.aiCursorPos = Math.max(0, Math.min(s.aiCursorPos, s.aiPrompt.length()));
            s.aiSelectionStart = s.aiCursorPos;
            s.aiSelectionEnd = s.aiCursorPos;
            return true;
        }
        s.aiPromptFocused = false;
        s.aiSelectionStart = -1;
        s.aiSelectionEnd = -1;
        sy += textAreaH + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);

        // 실행 버튼
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            s.aiPromptFocused = false;
            CommandBuilder.sendAiCommand(
                WorldEditorPanelState.STYLE_IDS[s.aiStyleIndex],
                s.aiPrompt.isEmpty() ? "build" : s.aiPrompt);
            s.aiStatus = "AI 처리 중...";
            return true;
        }
        sy += BTN_H + ROW_GAP;
        int qW = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, qW, BTN_H)) {
            s.aiPromptFocused = false;
            CommandBuilder.sendCommand("ai history list"); return true;
        }
        if (isOver(mx, my, cx + qW + ROW_GAP, sy, qW, BTN_H)) {
            s.aiPromptFocused = false;
            CommandBuilder.sendCommand("ai approve"); return true;
        }
        if (isOver(mx, my, cx + (qW + ROW_GAP) * 2, sy, qW, BTN_H)) {
            s.aiPromptFocused = false;
            CommandBuilder.sendCommand("ai reject"); return true;
        }
        return false;
    }

    // ──────────────────────────────────────────────

    /** SETTINGS 패널 렌더링 */
    public static void renderSettings(DrawContext ctx, TextRenderer tr,
                                      int px, int py, int pw, int ph,
                                      int mouseX, int mouseY,
                                      WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 테마");
        String themeLabel = UIThemeManager.isLightMode() ? "☀ 라이트 모드 (클릭으로 전환)" : "🌙 다크 모드 (클릭으로 전환)";
        boolean hT = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, themeLabel, false, hT, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 옵션");
        int toggleW = 45;
        int labelW = cw - toggleW - ROW_GAP;
        ctx.drawTextWithShadow(tr, "실시간 미리보기", cx, sy + 5, colText());
        drawToggle(ctx, tr, cx + labelW + ROW_GAP, sy, toggleW, BTN_H, s.settingsPreviewEnabled);
        sy += BTN_H + ROW_GAP;
        ctx.drawTextWithShadow(tr, "자동 저장", cx, sy + 5, colText());
        drawToggle(ctx, tr, cx + labelW + ROW_GAP, sy, toggleW, BTN_H, s.settingsAutoSave);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 작업 속도");
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "속도", s.settingsSpeed, 0.1, 3.0, 0.1);

        sy += SEC_PAD;
        int halfW = (cw - ROW_GAP) / 2;
        boolean hReset = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hSave = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "기본값 초기화", false, hReset, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "설정 저장", false, hSave, false);
    }

    /** SETTINGS 클릭 처리 */
    public static boolean handleSettingsClick(double mx, double my,
                                              int px, int py, int pw,
                                              WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            UIThemeManager.toggleTheme(); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        int toggleW = 45;
        int labelW = cw - toggleW - ROW_GAP;
        if (isOver(mx, my, cx + labelW + ROW_GAP, sy, toggleW, BTN_H)) {
            s.settingsPreviewEnabled = !s.settingsPreviewEnabled; return true;
        }
        sy += BTN_H + ROW_GAP;
        if (isOver(mx, my, cx + labelW + ROW_GAP, sy, toggleW, BTN_H)) {
            s.settingsAutoSave = !s.settingsAutoSave; return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        boolean[] stepHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, stepHit);
        if (stepHit[0]) { s.settingsSpeed = Math.max(0.1, Math.round((s.settingsSpeed - 0.1)*10)/10.0); return true; }
        if (stepHit[1]) { s.settingsSpeed = Math.min(3.0, Math.round((s.settingsSpeed + 0.1)*10)/10.0); return true; }

        sy += SEC_PAD;
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            s.settingsPreviewEnabled = true; s.settingsAutoSave = true; s.settingsSpeed = 1.0; return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            // 향후: config 파일에 쓰기
            return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════
    //  공통 드로우 헬퍼
    // ══════════════════════════════════════════════════

    /** 섹션 헤더 (배경 바 + 텍스트) — 반환값: 다음 y */
    private static int drawSectionHeader(DrawContext ctx, TextRenderer tr,
                                         int x, int y, int w, String title) {
        int sy = y;
        int bg = UIThemeManager.isLightMode() ? 0xFFD3D3D3 : 0xFF303050;
        ctx.fill(x, sy, x + w, sy + SEC_H + 2, bg);
        ctx.drawTextWithShadow(tr, "§l" + title, x + 3, sy + 2, colAccent());
        return sy + SEC_H + 2 + SEC_PAD;
    }

    /** 섹션 헤더 스킵 (클릭 처리용) */
    private static int skipSectionHeader(int y) {
        return y + SEC_H + 2 + SEC_PAD;
    }

    /** 단일 버튼 렌더 */
    private static void drawButton(DrawContext ctx, TextRenderer tr,
                                   int x, int y, int w, int h,
                                   String label, boolean selected, boolean hovered, boolean danger) {
        int bg;
        if (selected)     bg = colBtnSel();
        else if (hovered) bg = colBtnHov();
        else              bg = colBtnNorm();
        if (danger && !selected) bg = hovered ? 0xFFCC4444 : colDanger();
        ctx.fill(x, y, x + w, y + h, bg);
        ctx.fill(x,   y,   x + w, y + 1,   colBorder());
        ctx.fill(x,   y + h - 1, x + w, y + h, colBorder());
        ctx.fill(x,   y,   x + 1, y + h,   colBorder());
        ctx.fill(x + w - 1, y, x + w, y + h, colBorder());
        int textColor = selected || danger ? 0xFFFFFFFF : colText();
        int textW = tr.getWidth(label);
        int tx = x + Math.max(2, (w - textW) / 2);
        int ty = y + (h - 8) / 2;
        ctx.drawTextWithShadow(tr, label, tx, ty, textColor);
    }

    /** 전체 너비 버튼 (row 소비 후 다음 y 반환) */
    private static int drawFullBtn(DrawContext ctx, TextRenderer tr,
                                   int mouseX, int mouseY,
                                   int x, int y, int w, String label, boolean selected) {
        boolean hov = isOver(mouseX, mouseY, x, y, w, BTN_H);
        drawButton(ctx, tr, x, y, w, BTN_H, label, selected, hov, false);
        return y + BTN_H + ROW_GAP;
    }

    /** [-] value [+] stepper 렌더 (다음 y 반환) */
    private static int drawStepper(DrawContext ctx, TextRenderer tr,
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

        // value bar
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

    /** stepper 클릭 처리 (out: {minClicked, maxClicked}) — 다음 y 반환 */
    public static int handleStepperClick(double mx, double my,
                                          int x, int y, int w,
                                          boolean[] hit) {
        TextRenderer tr = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        int arrowW = 22;
        // 라벨 너비는 알 수 없으므로 고정 추정치 사용
        int labelW = 50;
        int dispX = x + labelW + 4;
        int remaining = w - labelW - 4;
        int btnW = Math.min(arrowW, remaining / 4);
        int verW = remaining - btnW * 2 - ROW_GAP * 2;

        hit[0] = isOver(mx, my, dispX, y, btnW, BTN_H);
        hit[1] = isOver(mx, my, dispX + btnW + ROW_GAP + verW + ROW_GAP, y, btnW, BTN_H);
        return y + BTN_H + ROW_GAP;
    }

    /** 인풋 필드 디스플레이 */
    private static void drawInputField(DrawContext ctx, TextRenderer tr,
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

        // 선택 영역 하이라이트 (단일 라인 입력필드)
        if (focused && selectionStart >= 0 && selectionEnd >= 0 && selectionStart != selectionEnd && !safeText.isEmpty()) {
            int selStart = Math.max(0, Math.min(selectionStart, selectionEnd));
            int selEnd = Math.min(safeText.length(), Math.max(selectionStart, selectionEnd));
            int charW = 6; // 기존 입력 필드 렌더와 동일한 폭 추정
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
        if (display.isEmpty()) display = "§8(비어 있음)";
        ctx.drawTextWithShadow(tr, display, padX, textY, safeText.isEmpty() ? colMuted() : colText());
    }

    private static String withCaretPreview(String text, boolean focused, int cursorPos, boolean placeholder, int maxChars) {
        if (placeholder) return text;
        String safe = text == null ? "" : text;
        int cursor = Math.max(0, Math.min(cursorPos, safe.length()));
        boolean blink = (System.currentTimeMillis() / 350L) % 2L == 0L;
        String withCaret = focused && blink ? safe.substring(0, cursor) + "|" + safe.substring(cursor) : safe;
        if (withCaret.length() <= Math.max(4, maxChars)) return withCaret;
        return withCaret.substring(0, Math.max(4, maxChars) - 3) + "...";
    }

    private static String injectCaret(String text, boolean focused, int cursorPos) {
        String safe = text == null ? "" : text;
        if (!focused) return safe;
        boolean blink = (System.currentTimeMillis() / 350L) % 2L == 0L;
        if (!blink) return safe;
        int cursor = Math.max(0, Math.min(cursorPos, safe.length()));
        return safe.substring(0, cursor) + "|" + safe.substring(cursor);
    }

    /** 토글 스위치 */
    private static void drawToggle(DrawContext ctx, TextRenderer tr,
                                   int x, int y, int w, int h, boolean on) {
        int trackBg = on ? colBtnSel() : colBtnNorm();
        ctx.fill(x, y + 3, x + w, y + h - 3, trackBg);
        ctx.fill(x, y + 3, x + w, y + 4, colBorder());
        ctx.fill(x, y + h - 4, x + w, y + h - 3, colBorder());
        int thumbX = on ? x + w - h + 2 : x + 2;
        ctx.fill(thumbX, y + 2, thumbX + h - 4, y + h - 2, 0xFFFFFFFF);
        ctx.drawTextWithShadow(tr, on ? "§aON" : "§7OFF", x + (on ? 2 : h - 2), y + (h - 8) / 2 - 1, 0xFFFFFFFF);
    }

    // ══════════════════════════════════════════════════
    //  히트 테스트 헬퍼
    // ══════════════════════════════════════════════════

    public static boolean isOver(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static boolean isInGrid(double mx, double my,
                                    int gx, int gy, int gw,
                                    int cols, int totalItems, int totalRows,
                                    int cellH, int gap,
                                    int col, int row) {
        int cellW = (gw - (cols - 1) * gap) / cols;
        int bx = gx + col * (cellW + gap);
        int by = gy + row * (cellH + gap);
        return isOver(mx, my, bx, by, cellW, cellH);
    }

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

        // ─ Fill ──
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

        // ─ Replace ──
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

        // ─ Structure ──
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

        // ─ Stack / Move ──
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

        // ─ Deform ──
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

        // Fill section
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

        // Replace section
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

        // Structure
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

        // Stack/Move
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

        // Deform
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

        // 블록 (구형/원통 브러시용)
        ctx.drawTextWithShadow(tr, "블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30, BTN_H,
            s.brushBlock, s.brushBlockFocused, s.brushBlockCursor, -1, -1);
        sy += BTN_H + ROW_GAP;

        // 평탄화 높이
        if (s.brushTypeIndex == 2) { // flatten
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

        // ─ 나무 생성 ──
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

        // ─ 광석 생성 ──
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

        // ─ 노이즈 지형 ──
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

        // ─ 높이맵 / 동굴 ──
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

        // ─ 파일 기반 높이맵 ──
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

        // ─ 미로 생성 ──
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 미로 생성");
        ctx.drawTextWithShadow(tr, "벽 블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 44, sy, cw - 44, BTN_H,
            s.genMazeWallBlock, s.genMazeWallFocused, s.genMazeWallCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "방 크기", s.genMazeRoomSize, 1, 20, 1);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "벽 두께", s.genMazeWallThickness, 1, 5, 1);
        // 알고리즘 선택 버튼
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

        // ─ 레이어 생성 ──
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

        // ─ 파일 기반 높이맵 ──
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

        // ─ 미로 생성 ──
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

        // ─ 레이어 생성 ──
        sy = skipSectionHeader(sy);
        sy += LABEL_H; // 안내문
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
        // 상태 표시
        String maskState = s.maskEnabled ? "§a● 활성" : "§c○ 비활성";
        ctx.drawTextWithShadow(tr, "마스크: " + maskState, cx, sy + 2, colText());
        sy += LABEL_H + SEC_PAD;

        // 프리셋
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

        // 커스텀 표현식
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 커스텀 표현식");
        drawInputField(ctx, tr, cx, sy, cw, BTN_H,
            s.maskCustomExpr, s.maskCustomFocused, s.maskCustomCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        boolean hApply = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hClear = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "✔ 마스크 적용", false, hApply, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "✖ 마스크 해제", false, hClear, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // 전역 마스크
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

        // 9개 슬롯 렌더링 (3x3 그리드)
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

        // 선택된 슬롯 편집
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 슬롯 편집 [" + (s.patternSelected + 1) + "]");
        ctx.drawTextWithShadow(tr, "블록:", cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 30, sy, cw - 30, BTN_H,
            s.patternSlots[s.patternSelected] != null ? s.patternSlots[s.patternSelected] : "",
            s.patternFocused, s.patternCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "가중치",
            s.patternWeights[s.patternSelected], 0, 100, 5);
        sy += SEC_PAD;

        // 빠른 블록 선택 그리드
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

        // 패턴 미리보기 + 적용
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
        String biomeId = s.biomeSelectedIndex >= 0 ? WorldEditorPanelState.BIOME_IDS[s.biomeSelectedIndex] : "";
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

            // 간단한 바 차트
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
