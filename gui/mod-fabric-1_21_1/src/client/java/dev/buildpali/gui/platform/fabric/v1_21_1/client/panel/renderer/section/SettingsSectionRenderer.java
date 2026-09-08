package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/**
 * SETTINGS 섹션: 테마 / 옵션 / 속도 / 인터랙션 모드 / 성능.
 *
 * <p>참고: 원본 파일에는 {@code halfW}가 두 번 선언되는 컴파일 에러가 있었으며,
 * 리팩터링 과정에서 두 번째 중복 선언을 제거해 수정했다.</p>
 */
public final class SettingsSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 260;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.section.theme.header").getString());
        String themeLabel = UIThemeManager.isLightMode()
            ? Text.translatable("gui.section.theme.light").getString()
            : Text.translatable("gui.section.theme.dark").getString();
        boolean hT = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H, themeLabel, false, hT, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.section.options.header").getString());
        int toggleW = 45;
        int labelW = cw - toggleW - ROW_GAP;
        ctx.drawTextWithShadow(tr, Text.translatable("gui.section.options.realtime_preview").getString(), cx, sy + 5, colText());
        drawToggle(ctx, tr, cx + labelW + ROW_GAP, sy, toggleW, BTN_H, s.settingsPreviewEnabled);
        sy += BTN_H + ROW_GAP;
        ctx.drawTextWithShadow(tr, Text.translatable("gui.section.options.autosave").getString(), cx, sy + 5, colText());
        drawToggle(ctx, tr, cx + labelW + ROW_GAP, sy, toggleW, BTN_H, s.settingsAutoSave);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.section.speed.header").getString());
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.section.speed.label").getString(), s.settingsSpeed, 0.1, 3.0, 0.1);

        sy += SEC_PAD;
        boolean hReset = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hSave  = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H, Text.translatable("gui.section.btn.reset").getString(), false, hReset, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H, Text.translatable("gui.section.btn.save").getString(), false, hSave, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // ── 인터랙션 모드 (스포이드 + 클릭 교체) ───────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.section.interaction.header").getString());
        boolean eyeOn = EditorState.get().eyedropperActive;
        boolean repOn = EditorState.get().clickReplaceActive;
        boolean hEye = isOver(mouseX, mouseY, cx, sy, halfW, BTN_H);
        boolean hRep = isOver(mouseX, mouseY, cx + halfW + ROW_GAP, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx, sy, halfW, BTN_H,
            eyeOn ? Text.translatable("gui.section.interaction.eyedropper_on").getString() : Text.translatable("gui.section.interaction.eyedropper_off").getString(), eyeOn, hEye, false);
        drawButton(ctx, tr, cx + halfW + ROW_GAP, sy, halfW, BTN_H,
            repOn ? Text.translatable("gui.section.interaction.replace_on").getString() : Text.translatable("gui.section.interaction.replace_off").getString(), repOn, hRep, false);
        sy += BTN_H + ROW_GAP;
        String repMat = EditorState.get().clickReplaceMaterial;
        ctx.drawTextWithShadow(tr, Text.translatable("gui.section.interaction.replace_material", repMat).getString(), cx + 4, sy + 2, colMuted());
        sy += LABEL_H + ROW_GAP + SEC_PAD;

        // ── Fast 모드 ──────────────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.section.performance.header").getString());
        boolean fastOn = EditorState.get().fastMode;
        boolean hFast  = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        String fastLabel = fastOn ? Text.translatable("gui.section.performance.fast_on").getString() : Text.translatable("gui.section.performance.fast_off").getString();
        drawButton(ctx, tr, cx, sy, cw, BTN_H, fastLabel, fastOn, hFast, false);
        sy += BTN_H + ROW_GAP;

        ctx.drawTextWithShadow(tr, Text.translatable("gui.section.performance.block_limit").getString(), cx, sy + 5, colText());
        int limitInputW = cw - 60 - halfW - ROW_GAP;
        drawInputField(ctx, tr, cx + 60, sy, limitInputW, BTN_H,
            s.settingsLimitStr, s.settingsLimitFocused, s.settingsLimitCursor, -1, -1);
        boolean hLimitApply = isOver(mouseX, mouseY, cx + cw - halfW, sy, halfW, BTN_H);
        drawButton(ctx, tr, cx + cw - halfW, sy, halfW, BTN_H, Text.translatable("gui.section.performance.apply").getString(), false, hLimitApply, false);
    }

    @Override
    public boolean handleClick(double mx, double my,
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
            s.settingsPreviewEnabled = true;
            s.settingsAutoSave = true;
            s.settingsSpeed = 1.0;
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // Fast 모드 클릭
        sy = skipSectionHeader(sy);
        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            CommandBuilder.sendFastModeToggle();
            s.settingsFastMode = EditorState.get().fastMode;
            return true;
        }
        sy += BTN_H + ROW_GAP;

        // Limit 입력 필드
        int limitInputW = cw - 60 - halfW - ROW_GAP;
        if (isOver(mx, my, cx + 60, sy, limitInputW, BTN_H)) {
            s.settingsLimitFocused = true;
            return true;
        }
        s.settingsLimitFocused = false;
        if (isOver(mx, my, cx + cw - halfW, sy, halfW, BTN_H)) {
            try {
                int limit = s.settingsLimitStr.isBlank() ? -1 : Integer.parseInt(s.settingsLimitStr.trim());
                CommandBuilder.sendLimitCommand(limit);
            } catch (NumberFormatException ignored) {}
            return true;
        }
        sy += BTN_H + ROW_GAP;

        // 인터랙션 모드 — 스포이드 + 클릭 교체
        sy = skipSectionHeader(sy);
        EditorState ef = EditorState.get();
        if (isOver(mx, my, cx, sy, halfW, BTN_H)) {
            ef.eyedropperActive = !ef.eyedropperActive;
            if (ef.eyedropperActive) ef.clickReplaceActive = false;
            return true;
        }
        if (isOver(mx, my, cx + halfW + ROW_GAP, sy, halfW, BTN_H)) {
            ef.clickReplaceActive = !ef.clickReplaceActive;
            if (ef.clickReplaceActive) ef.eyedropperActive = false;
            return true;
        }
        return false;
    }
}

