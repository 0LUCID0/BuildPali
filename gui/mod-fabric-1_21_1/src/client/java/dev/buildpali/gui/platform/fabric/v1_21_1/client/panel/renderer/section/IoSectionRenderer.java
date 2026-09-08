package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VerificationRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressHud;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressTracker;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/** IO 섹션: 파일 형식/파일 리스트/파일 이름/작업 버튼/검증 HUD. */
public final class IoSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 400;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.io.section.format").getString());
        String[] fmts = WorldEditorPanelState.FORMAT_LABELS;
        int fw = (cw - ROW_GAP * (fmts.length - 1)) / fmts.length;
        for (int i = 0; i < fmts.length; i++) {
            int bx = cx + i * (fw + ROW_GAP);
            boolean sel = s.ioFormatIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, sy, fw, BTN_H);
            drawButton(ctx, tr, bx, sy, fw, BTN_H, fmts[i], sel, hov, false);
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.io.section.saved_files").getString());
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
            ctx.drawTextWithShadow(tr, Text.translatable("gui.io.no_files").getString(), cx + 4, sy + 3, colMuted());
            sy += listItemH;
        }
        sy += SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.io.section.file_name").getString());
        drawInputField(ctx, tr, cx, sy, cw, BTN_H, s.ioFileName, s.ioFileNameFocused,
            s.ioCursorPos, s.ioSelectionStart, s.ioSelectionEnd);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.io.section.actions").getString());
        int bw4 = (cw - ROW_GAP * 3) / 4;
        String[] btnLabels = {
            Text.translatable("gui.io.btn.refresh").getString(),
            Text.translatable("gui.io.btn.load").getString(),
            Text.translatable("gui.io.btn.export").getString(),
            Text.translatable("gui.io.btn.delete").getString()
        };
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
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // ── Verify 섹션 ──────────────────────────────────────────────────────
        boolean verifyOn = EditorState.get().verifyActive;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw,
            Text.translatable("gui.io.section.verify").getString() + (verifyOn ? " §a●" : ""));
        ctx.drawTextWithShadow(tr, Text.translatable("gui.io.label.filename").getString(), cx, sy + 5, colText());
        int halfWv = (cw - ROW_GAP) / 2;
        drawInputField(ctx, tr, cx + 42, sy, cw - 42, BTN_H,
            s.ioVerifyFile, s.ioVerifyFocused, s.ioVerifyCursor, -1, -1);
        sy += BTN_H + ROW_GAP;
        boolean hVStart = isOver(mouseX, mouseY, cx, sy, halfWv, BTN_H);
        boolean hVStop  = isOver(mouseX, mouseY, cx + halfWv + ROW_GAP, sy, halfWv, BTN_H);
        drawButton(ctx, tr, cx, sy, halfWv, BTN_H, Text.translatable("gui.io.btn.verify_start").getString(), verifyOn, hVStart, false);
        drawButton(ctx, tr, cx + halfWv + ROW_GAP, sy, halfWv, BTN_H, Text.translatable("gui.io.btn.verify_stop").getString(), !verifyOn, hVStop, false);
        if (verifyOn) {
            sy += BTN_H + ROW_GAP;
            String stats = VerificationRenderer.getStatsSummary();
            if (!stats.isEmpty()) ctx.drawTextWithShadow(tr, stats, cx + 4, sy + 2, colText());
            sy += LABEL_H + ROW_GAP;

            boolean hudOn = SchematicProgressHud.isVisible();
            boolean hHud  = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
            drawButton(ctx, tr, cx, sy, cw, BTN_H,
                hudOn ? Text.translatable("gui.io.hud_on").getString() : Text.translatable("gui.io.hud_off").getString(),
                hudOn, hHud, false);
        }
    }

    @Override
    public boolean handleClick(double mx, double my,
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

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            s.ioFileNameFocused = true;
            s.aiPromptFocused = false;
            int clickOffset = (int) mx - (cx + 4);
            int estimated = Math.max(0, clickOffset / 6);
            s.ioCursorPos = Math.min(estimated, s.ioFileName.length());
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
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx + 42, sy, cw - 42, BTN_H)) {
            s.ioVerifyFocused = true;
            s.ioFileNameFocused = false;
            return true;
        }
        s.ioVerifyFocused = false;
        sy += BTN_H + ROW_GAP;
        int halfWv = (cw - ROW_GAP) / 2;
        if (isOver(mx, my, cx, sy, halfWv, BTN_H)) {
            CommandBuilder.sendVerifyStartCommand(s.ioVerifyFile);
            SchematicProgressTracker.invalidate();
            return true;
        }
        if (isOver(mx, my, cx + halfWv + ROW_GAP, sy, halfWv, BTN_H)) {
            CommandBuilder.sendVerifyStopCommand();
            return true;
        }
        sy += BTN_H + ROW_GAP;
        if (EditorState.get().verifyActive) {
            if (isOver(mx, my, cx, sy, cw, BTN_H)) {
                SchematicProgressHud.setVisible(!SchematicProgressHud.isVisible());
                return true;
            }
        }
        return false;
    }
}
