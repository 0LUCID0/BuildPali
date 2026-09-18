package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/**
 * SHAPE 섹션 렌더러.
 *
 * <p>SRP: 도형/재질/크기 선택 UI와 AXIOM 스타일 도구 활성화만 담당.
 * 낮은 수준의 위젯 그리기는 {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit}
 * 에 위임한다.</p>
 */
public final class ShapeSectionRenderer implements WorldEditorSectionRenderer {

    /** 스크롤 계산용 콘텐츠 높이. */
    public static final int CONTENT_H = 360;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        // ── 타겟 좌표 ────────────────────────────────
        BlockPos crosshair = CommandBuilder.getCrosshairTarget();
        String targetStr = crosshair != null
            ? "§6§f" + crosshair.getX() + ", " + crosshair.getY() + ", " + crosshair.getZ()
            : Text.translatable("gui.renderer.no_target").getString();
        ctx.drawTextWithShadow(tr, targetStr, cx, sy + 2, 0xFFFFFF);
        sy += LABEL_H + SEC_PAD;

        // ── 도형 선택 ────────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.renderer.section.shape_select").getString());
        int cols3 = 3;
        String[] shapeLabels = WorldEditorPanelState.getShapeTypeLabels();
        for (int i = 0; i < shapeLabels.length; i++) {
            int row = i / cols3, col = i % cols3;
            boolean sel = s.shapeTypeIndex == i;
            boolean hov = !sel && isInGrid(mouseX, mouseY, cx, sy, cw, cols3, cols3, 2, BTN_H, ROW_GAP, col, row);
            int bx = cx + col * ((cw + ROW_GAP) / cols3);
            int bw = (cw - (cols3 - 1) * ROW_GAP) / cols3;
            int by = sy + row * (BTN_H + ROW_GAP);
            drawButton(ctx, tr, bx, by, bw, BTN_H, shapeLabels[i], sel, hov, false);
        }
        int shapeRows = (int) Math.ceil(shapeLabels.length / (double) cols3);
        sy += shapeRows * (BTN_H + ROW_GAP) + SEC_PAD;

        // ── 재질 선택 ────────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.renderer.section.block_mat").getString());
        int cols5 = 5;
        String[] matLabels = WorldEditorPanelState.getMaterialLabels();
        for (int i = 0; i < matLabels.length; i++) {
            int row = i / cols5, col = i % cols5;
            boolean sel = s.shapeMaterialIndex == i;
            boolean hov = !sel && isInGrid(mouseX, mouseY, cx, sy, cw, cols5, cols5, 2, BTN_H, ROW_GAP, col, row);
            int bx = cx + col * ((cw + ROW_GAP) / cols5);
            int bw = (cw - (cols5 - 1) * ROW_GAP) / cols5;
            int by = sy + row * (BTN_H + ROW_GAP);
            drawButton(ctx, tr, bx, by, bw, BTN_H, matLabels[i], sel, hov, false);
        }
        int matRows = (int) Math.ceil(matLabels.length / (double) cols5);
        sy += matRows * (BTN_H + ROW_GAP) + SEC_PAD;

        // ── 반경 / 높이 ──────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.renderer.section.size_settings").getString());
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.renderer.stepper.radius").getString(), s.shapeRadius, 1.0, 100.0, 1.0);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.renderer.stepper.height").getString(), s.shapeHeight, 1.0, 100.0, 1.0);
        sy += ROW_GAP;

        // ── AXIOM 스타일 도구 활성화 ────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.renderer.section.tool_axiom").getString());
        EditorState edState = EditorState.get();
        boolean toolActive = edState.shapePreviewActive && "shape".equals(edState.activeTool);
        String statusTxt = toolActive ? Text.translatable("gui.renderer.tool.active_hint").getString() : Text.translatable("gui.renderer.tool.inactive").getString();
        ctx.drawTextWithShadow(tr, statusTxt, cx + 4, sy, colText());
        sy += LABEL_H + ROW_GAP;

        int halfW = (cw - ROW_GAP) / 2;
        boolean hovAct = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hovDe  = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, Text.translatable("gui.renderer.tool.activate").getString(), toolActive, hovAct, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, Text.translatable("gui.renderer.tool.deactivate").getString(), false, hovDe, false);
    }

    @Override
    public boolean handleClick(double mx, double my,
                                int px, int py, int pw,
                                WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        // 도형 선택
        sy = skipSectionHeader(sy);
        int cols3 = 3;
        String[] shapeLabels = WorldEditorPanelState.getShapeTypeLabels();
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
        String[] matLabels = WorldEditorPanelState.getMaterialLabels();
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

        // 실행 버튼 — AXIOM 스타일
        sy = skipSectionHeader(sy);
        int halfW = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            EditorState.get().activateShapeTool(
                WorldEditorPanelState.SHAPE_TYPE_IDS[s.shapeTypeIndex],
                WorldEditorPanelState.MATERIAL_IDS[s.shapeMaterialIndex],
                s.shapeRadius, s.shapeHeight);
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            EditorState.get().deactivateShapeTool();
            return true;
        }
        return false;
    }
}



