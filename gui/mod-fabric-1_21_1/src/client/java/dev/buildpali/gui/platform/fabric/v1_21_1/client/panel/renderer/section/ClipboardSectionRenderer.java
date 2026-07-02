package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/** CLIPBOARD 섹션: 복사/붙여넣기/변형(회전/뒤집기) UI. */
public final class ClipboardSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 260;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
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
        drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, "오프셋", 0, 0, 64, 1);
    }

    @Override
    public boolean handleClick(double mx, double my,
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
}

