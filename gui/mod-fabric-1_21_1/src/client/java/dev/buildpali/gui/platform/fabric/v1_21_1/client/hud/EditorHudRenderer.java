package dev.buildpali.gui.platform.fabric.v1_21_1.client.hud;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Canvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.registry.Registries;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import java.util.List;
import net.minecraft.text.MutableText;

/**
 * 게임 HUD 오버레이 렌더러.
 *
 * <h3>표시 내용</h3>
 * <ul>
 *   <li>선택 영역 크기 / Pos1·Pos2 / 블록 수</li>
 *   <li>미러 모드 활성 표시</li>
 *   <li>스포이드 모드 표시</li>
 *   <li>토스트 알림 (명령 결과 피드백)</li>
 * </ul>
 */
public final class EditorHudRenderer {

    private static final int MARGIN   = 8;
    private static final int PADDING  = 6;
    private static final int LINE_H   = 11;
    private static final int PANEL_W  = 200;

    // 색상 (테마 + 시맨틱 참조)
    private static int cBg()      { return EditorStyle.get(EditorStyle.Token.WINDOW_BG); }
    private static int cBorder()  { return EditorStyle.get(EditorStyle.Token.BORDER); }
    private static int cAccent()  { return EditorStyle.get(EditorStyle.Token.ACCENT); }
    private static int cValue()   { return EditorStyle.get(EditorStyle.Token.TEXT); }
    private static int cMuted()   { return EditorStyle.get(EditorStyle.Token.TEXT_MUTED); }

    private EditorHudRenderer() {}

    public static void render(DrawContext context, int screenW, int screenH) {
        EditorState f = EditorState.get();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen != null) return; // GUI 열려있으면 숨김
        if (client.player == null) return;

        TextRenderer tr = client.textRenderer;
        if (tr == null) return;

        // ── 토스트 알림 (화면 상단 중앙) ──────────────
        if (f.toastActive()) {
            renderToast(context, tr, screenW, screenH, f);
        }

        // ── 히스토리 타임라인 (화면 좌하단) ──────────────
        if (f.showHistoryTimeline && f.hasHistory()) {
            renderHistoryTimeline(context, tr, screenH, f);
        }

        // ── 호버 블록 정보 툴팁 (화면 하단 중앙) ────────
        renderHoverTooltip(context, tr, client, screenW, screenH, f);

        // ── RegionInfo 패널 (우측 중앙) ──────────────
        boolean showInfo = (f.showSelectionHud && (f.hasSelection || f.anyMirror() || f.eyedropperActive));
        if (!showInfo) return;

        // 라인 수 계산
        int lines = 0;
        if (f.hasSelection)            lines += 4;
        if (f.anyMirror())             lines += 1;
        if (f.eyedropperActive)        lines += 1;
        if (f.clipboardPreviewActive)  lines += 1;
        if (f.hasActiveJob())          lines += 1 + Math.min(2, f.getPendingJobs().size());
        if (!f.activeTool.isEmpty())   lines += 1; // 활성 도구
        if (f.brushActive)             lines += 1; // 브러시 상태

        if (lines == 0) return;

        int panelH = PADDING * 2 + LINE_H * lines + 4;
        int px = screenW - PANEL_W - MARGIN;
        int py = screenH / 2 - panelH / 2;

        // 배경
        context.fill(px - 1, py - 1, px + PANEL_W + 1, py + panelH + 1, cBorder());
        context.fill(px, py, px + PANEL_W, py + panelH, cBg());
        // 좌측 액센트 선
        context.fill(px, py, px + 2, py + panelH, cAccent());

        int cx = px + PADDING + 2;
        int cy = py + PADDING;

        // 선택 영역
        if (f.hasSelection) {
            context.drawTextWithShadow(tr, Text.translatable("gui.hud.selection"), cx, cy, cAccent());
            cy += LINE_H;
            context.drawTextWithShadow(tr, f.selectionSize, cx + 4, cy, cValue());
            cy += LINE_H;
            String p1short = f.pos1.isEmpty() ? Text.translatable("gui.hud.unset").getString() : f.pos1;
            String p2short = f.pos2.isEmpty() ? Text.translatable("gui.hud.unset").getString() : f.pos2;
            context.drawTextWithShadow(tr, "P1 " + abbrev(p1short), cx + 4, cy, cMuted());
            cy += LINE_H;
            context.drawTextWithShadow(tr, "P2 " + abbrev(p2short), cx + 4, cy, cMuted());
            cy += LINE_H;
        }

        // 미러 모드
        if (f.anyMirror()) {
            MutableText mx = Text.literal("[X]").styled(s -> s.withColor(f.mirrorX ? Canvas.GAUGE_GREEN : cMuted()));
            MutableText my = Text.literal("[Y]").styled(s -> s.withColor(f.mirrorY ? Canvas.GAUGE_GREEN : cMuted()));
            MutableText mz = Text.literal("[Z]").styled(s -> s.withColor(f.mirrorZ ? Canvas.GAUGE_GREEN : cMuted()));
            context.drawTextWithShadow(tr, Text.translatable("gui.hud.mirror", mx, my, mz), cx, cy, Canvas.GAUGE_GREEN);
            cy += LINE_H;
        }

        // 스포이드
        if (f.eyedropperActive) {
            context.drawTextWithShadow(tr, Text.translatable("gui.hud.eyedropper"), cx, cy, Canvas.GAUGE_YELLOW);
            cy += LINE_H;
        }

        // 활성 도구 상태
        if (!f.activeTool.isEmpty()) {
            context.drawTextWithShadow(tr,
                toolLabel(f), cx, cy, cAccent());
            cy += LINE_H;
        }

        // 브러시 활성 상태
        if (f.brushActive) {
            float[] col = brushColor(f.brushType);
            int bColor = 0xFF000000
                    | ((int)(col[0] * 255) << 16)
                    | ((int)(col[1] * 255) << 8)
                    | (int)(col[2] * 255);
            context.drawTextWithShadow(tr,
                f.brushType + " r=" + f.brushRadius, cx, cy, bColor);
            cy += LINE_H;
        }

        // 클립보드
        if (f.clipboardPreviewActive) {
            context.drawTextWithShadow(tr,
                f.clipboardW + "×" + f.clipboardH + "×" + f.clipboardD, cx, cy, Canvas.GAUGE_GREEN);
            cy += LINE_H;
        }

        // 작업 큐
        if (f.hasActiveJob()) {
            long elapsed = (System.currentTimeMillis() - f.activeJobStartMs) / 1000;
            MutableText jobText = Text.literal(f.activeJob).styled(s -> s.withColor(Semantic.GOLD_LABEL))
                    .append(Text.literal(" (" + elapsed + "s)").styled(s -> s.withColor(cMuted())));
            context.drawTextWithShadow(tr, jobText, cx, cy, Semantic.GOLD_LABEL);
            cy += LINE_H;
            List<String> pending = f.getPendingJobs();
            for (int i = 0; i < Math.min(2, pending.size()); i++) {
                context.drawTextWithShadow(tr, "  └ " + pending.get(i), cx, cy, cMuted());
                cy += LINE_H;
            }
        }
    }

    /** 활성 도구 표시 문자열 */
    private static String toolLabel(EditorState f) {
        return switch (f.activeTool) {
            case "wand"        -> Text.translatable("gui.hud.tool.wand").getString();
            case "brush"       -> Text.translatable("gui.hud.tool.brush").getString();
            case "shape"       -> Text.translatable("gui.hud.tool.shape").getString();
            case "sculpt"      -> Text.translatable("gui.hud.tool.sculpt").getString();
            case "biome_paint" -> "Biome " + f.biomeToolId.replace("minecraft:", "")
                                  + (f.biomeToolFill ? " [Fill]" : " [Set]")
                                  + " (L-Click=Paint)";
            case "tree_plant"  -> Text.translatable("gui.hud.tool.tree_plant", f.treePlantType).getString();
            case "clentaminator" -> Text.translatable("gui.hud.tool.clent",
                                  Text.translatable("gui.panel.clent.mode." + f.clentMode).getString(), f.clentRadius).getString();
            default            -> f.activeTool;
        };
    }

    /** 브러시 타입 → 색상 (BrushCircleRenderer와 동일) */
    private static float[] brushColor(String type) {
        if (type == null) return new float[]{1, 1, 1};
        return switch (type.toLowerCase()) {
            case "sphere", "smooth" -> new float[]{0.28f, 0.62f, 1.0f};
            case "flatten"          -> new float[]{1.0f, 0.85f, 0.1f};
            case "erode"            -> new float[]{1.0f, 0.35f, 0.1f};
            case "raise"            -> new float[]{0.3f, 1.0f, 0.3f};
            case "lower"            -> new float[]{1.0f, 0.3f, 0.3f};
            default                 -> new float[]{1.0f, 1.0f, 1.0f};
        };
    }

    private static void renderToast(DrawContext context, TextRenderer tr, int screenW, int screenH,
                                     EditorState f) {
        ToastNotificationManager.ToastLayout layout = ToastNotificationManager.computeLayout(screenW, screenH);
        int width = layout.cardWidth();
        float scale = layout.scale();
        int maxTextW = Math.max(72, width - 16);
        List<OrderedText> lines = tr.wrapLines(Text.literal(f.toastMessage == null ? "" : f.toastMessage), maxTextW);
        int lineH = 10;
        int height = Math.max(20, Math.max(1, lines.size()) * lineH + 8);
        int scaledW = Math.round(width * scale);
        int tx = (screenW - scaledW) / 2;
        int ty = layout.margin();

        int bgColor = f.toastIsError ? Canvas.HUD_TOAST_ERR_BG : Canvas.HUD_TOAST_OK_BG;
        int bdColor = f.toastIsError ? Canvas.HUD_TOAST_ERR_BORDER : Canvas.HUD_TOAST_OK_BORDER;
        int txtColor = f.toastIsError ? Canvas.HUD_TOAST_ERR_TEXT : Canvas.HUD_TOAST_OK_TEXT;

        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(tx, ty, 0);
        if (scale != 1.0f) {
            matrices.scale(scale, scale, 1.0f);
        }

        context.fill(-1, -1, width + 1, height + 1, bdColor);
        context.fill(0, 0, width, height, bgColor);
        context.fill(0, 0, 3, height, bdColor);

        int totalTextH = lines.size() * lineH - 2;
        int textY = (height - totalTextH) / 2;
        for (int i = 0; i < lines.size(); i++) {
            OrderedText line = lines.get(i);
            int lx = (width - tr.getWidth(line)) / 2;
            context.drawTextWithShadow(tr, line, lx, textY + i * lineH, txtColor);
        }

        matrices.pop();
    }

    // ── HUD 추가: 활성 모드 뱃지 (2026-07-02 데드 스텁 제거) ──────────────────
    // 별도 상단 좌측 뱃지가 필요하면 여기에 renderModeBadges 를 추가한다.
    // 현재는 우측 중앙 패널의 f.eyedropperActive / f.anyMirror() / activeTool
    // 라인이 동일 정보를 제공하므로 별도 뱃지는 생략.

    /**
     * 호버 블록 정보 툴팁 (화면 하단 중앙 또는 크로스헤어 근처).
     * 바라보는 블록의 ID + 좌표를 표시한다.
     */
    private static void renderHoverTooltip(DrawContext ctx, TextRenderer tr,
                                            MinecraftClient mc,
                                            int screenW, int screenH,
                                            EditorState f) {
        if (mc.world == null) return;
        HitResult hit = mc.crosshairTarget;
        if (!(hit instanceof BlockHitResult bhr)
                || bhr.getType() == HitResult.Type.MISS) return;

        BlockPos pos = bhr.getBlockPos();
        String blockId = Registries.BLOCK.getId(
            mc.world.getBlockState(pos).getBlock()).toString();
        String shortId = blockId.replace("minecraft:", "");

        // Show mode hints alongside block info
        String modeHint = "";
        if (f.eyedropperActive) {
            modeHint = Text.translatable("gui.hud.eyedropper_hint").getString();
        } else if (f.clickReplaceActive) {
            String mat = f.clickReplaceMaterial != null
                ? f.clickReplaceMaterial.replace("minecraft:", "") : "stone";
            modeHint = Text.translatable("gui.hud.replace_hint", mat).getString();
        }

        MutableText line1 = Text.literal(shortId).styled(s -> s.withColor(cValue()))
                .append(Text.literal("  (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")").styled(s -> s.withColor(cMuted())));
        if (!modeHint.isEmpty()) {
            line1.append(Text.literal(modeHint).styled(s -> s.withColor(cAccent())));
        }

        int textW  = tr.getWidth(line1) + 10;
        int panelX = screenW / 2 - textW / 2;
        int panelY = screenH - 36;
        int panelH = 14;

        // Background
        ctx.fill(panelX - 2, panelY - 2, panelX + textW + 2, panelY + panelH + 2, Canvas.HUD_BACKDROP);
        ctx.fill(panelX - 2, panelY - 2, panelX + textW + 2, panelY - 1,
            f.eyedropperActive ? Canvas.GAUGE_YELLOW
            : f.clickReplaceActive ? Semantic.DANGER
            : cBorder());
        ctx.drawTextWithShadow(tr, line1, panelX + 5, panelY + 3, cValue());
    }

    private static String abbrev(String s) {
        if (s == null || s.isEmpty()) return "?";
        return s.length() > 20 ? s.substring(0, 18) + "…" : s;
    }

    // ── 히스토리 타임라인 오버레이 (좌하단) ─────────────────────────────────
    /**
     * 최근 실행된 명령 히스토리를 화면 좌하단에 세로 타임라인으로 표시.
     * {@link EditorState#getHistory()} 를 최신 순으로 최대 {@code HIST_MAX_LINES}
     * 개만 렌더링. 각 라인: {@code §7[N초 전]§r §f설명 §8(블록수)}.
     * {@link EditorState#showHistoryTimeline} 이 true 이고 히스토리가 있을 때만 표시.
     */
    private static final int HIST_MAX_LINES = 6;
    private static final int HIST_PANEL_W   = 220;

    private static void renderHistoryTimeline(DrawContext ctx, TextRenderer tr,
                                              int screenH, EditorState f) {
        List<EditorState.HistoryEntry> hist = f.getHistory();
        if (hist.isEmpty()) return;

        int shown  = Math.min(HIST_MAX_LINES, hist.size());
        int panelH = PADDING * 2 + LINE_H * (shown + 1); // +1 for header
        int px = MARGIN;
        int py = screenH - panelH - MARGIN;

        // 배경 + 좌측 액센트
        ctx.fill(px - 1, py - 1, px + HIST_PANEL_W + 1, py + panelH + 1, cBorder());
        ctx.fill(px, py, px + HIST_PANEL_W, py + panelH, cBg());
        ctx.fill(px, py, px + 2, py + panelH, cAccent());

        int cx = px + PADDING + 2;
        int cy = py + PADDING;

        // 헤더
        ctx.drawTextWithShadow(tr, Text.translatable("gui.hud.history_header").getString(), cx, cy, cAccent());
        cy += LINE_H;

        long now = System.currentTimeMillis();
        for (int i = 0; i < shown; i++) {
            EditorState.HistoryEntry e = hist.get(i);
            long ago = Math.max(0, (now - e.timeMs()) / 1000);
            String agoStr = ago < 60
                ? Text.translatable("gui.hud.time.sec", ago).getString()
                : ago < 3600
                    ? Text.translatable("gui.hud.time.min", ago / 60).getString()
                    : Text.translatable("gui.hud.time.hour", ago / 3600).getString();
            String line = Text.translatable("gui.hud.time.ago_format",
                agoStr, abbrev(e.description()), LargeNumberFormatter.format(e.blockCount())).getString();
            ctx.drawTextWithShadow(tr, line, cx, cy, cValue());
            cy += LINE_H;
        }
    }
}
