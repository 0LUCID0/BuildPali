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
    public static final int SHAPE_CONTENT_H     = 360;
    public static final int SELECTION_CONTENT_H = 230;
    public static final int CLIPBOARD_CONTENT_H = 260;
    public static final int HISTORY_CONTENT_H   = 500;
    public static final int TERRAIN_CONTENT_H   = 300;
    public static final int IO_CONTENT_H        = 400;
    public static final int AI_CONTENT_H        = 350;
    public static final int SETTINGS_CONTENT_H  = 260;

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
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "높이",  s.shapeHeight, 1.0, 100.0, 1.0);

        sy += ROW_GAP;

        // ── 실행 버튼 ─────────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, "▶ 실행");
        int halfW = (cw - ROW_GAP) / 2;
        boolean hovPrev = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hovApply = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, "미리보기", false, hovPrev, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, "적용하기", false, hovApply, false);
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

        // 실행 버튼
        sy = skipSectionHeader(sy);
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            // 미리보기 = 동일한 커맨드 전송 (서버 측이 미리보기 지원 시)
            CommandBuilder.sendShapeCommand(
                WorldEditorPanelState.SHAPE_TYPE_IDS[s.shapeTypeIndex],
                WorldEditorPanelState.MATERIAL_IDS[s.shapeMaterialIndex],
                s.shapeRadius, 0);
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            CommandBuilder.sendShapeCommand(
                WorldEditorPanelState.SHAPE_TYPE_IDS[s.shapeTypeIndex],
                WorldEditorPanelState.MATERIAL_IDS[s.shapeMaterialIndex],
                s.shapeRadius, s.shapeHeight);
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
        return false;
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
        sy = drawFullBtn(ctx, tr, mouseX, mouseY, cx, sy, cw, "🤖  AI 실행", false);
        int qW = (cw - ROW_GAP) / 2;
        boolean hH = isOver(mouseX, mouseY, cx, sy, qW, BTN_H);
        boolean hC = isOver(mouseX, mouseY, cx + qW + ROW_GAP, sy, qW, BTN_H);
        drawButton(ctx, tr, cx, sy, qW, BTN_H, "📖 실행 내역", false, hH, false);
        drawButton(ctx, tr, cx + qW + ROW_GAP, sy, qW, BTN_H, "📊 샘플 수집", false, hC, false);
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
        int qW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, qW, BTN_H)) {
            s.aiPromptFocused = false;
            CommandBuilder.sendCommand("ai history list"); return true;
        }
        if (isOver(mx, my, cx + qW + ROW_GAP, sy, qW, BTN_H)) {
            s.aiPromptFocused = false;
            CommandBuilder.sendCommand("ai collect"); return true;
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
}

