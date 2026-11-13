package dev.buildpali.gui.platform.fabric.v1_21_1.client.hud;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.VerificationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Canvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.List;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.text.MutableText;

/**
 * HUD overlay showing schematic verification progress (top-right corner).
 *
 * @author BuildPali
 * @since 0.9.0
 */
public final class SchematicProgressHud {

    private SchematicProgressHud() {}

    private static boolean visible = true;

    public static void register()              { HudRenderCallback.EVENT.register(SchematicProgressHud::render); }
    public static void setVisible(boolean v)   { visible = v; }
    public static boolean isVisible()          { return visible; }

    private static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        if (!visible || !VerificationStore.isActive()) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.currentScreen != null) return;

        TextRenderer tr                     = mc.textRenderer;
        SchematicProgressTracker.Progress p = SchematicProgressTracker.getProgress();
        EditorState f                       = EditorState.get();

        int screenW = mc.getWindow().getScaledWidth();
        int panelW  = 160;
        int panelX  = screenW - panelW - 6;
        int panelY  = 6;
        int lineH   = 10;
        int pad     = 5;
        int y       = panelY + pad;

        int panelH = pad * 2 + lineH * (5 + Math.min(5, p.topMissing.size())) + 12;
        ctx.fill(panelX - 2, panelY - 2, panelX + panelW + 2, panelY + panelH, Canvas.HUD_BACKDROP);
        ctx.fill(panelX - 2, panelY - 2, panelX + panelW + 2, panelY - 1, EditorStyle.get(EditorStyle.Token.ACCENT));

        // Title + %
        String title = "" + (f.verifyFileName.isBlank() ? Text.translatable("gui.schematic_hud.verifying").getString() : f.verifyFileName);
        if (tr.getWidth(title) > panelW - 30) title = title.substring(0, panelW / 6) + "…";
        String pct = String.format("%.0f%%", p.completionPercent());
        ctx.drawText(tr, title, panelX + pad, y, Semantic.ICON_WHITE, true);
        ctx.drawText(tr, pct, panelX + panelW - tr.getWidth(pct), y,
            p.isComplete() ? Semantic.SUCCESS_TEXT_BRIGHT : Canvas.GAUGE_AMBER, true);
        y += lineH + 2;

        // Progress bar
        int barW   = panelW - pad * 2;
        int filled = p.total > 0 ? (int)(barW * p.completionPercent() / 100f) : 0;
        ctx.fill(panelX + pad, y, panelX + pad + barW, y + 6, Canvas.TRACK_BG);
        if (filled > 0) {
            int color = p.isComplete() ? Semantic.SUCCESS_TEXT_BRIGHT
                : (p.completionPercent() > 66 ? Canvas.GAUGE_GREEN
                : (p.completionPercent() > 33 ? Canvas.GAUGE_AMBER : Semantic.DANGER));
            ctx.fill(panelX + pad, y, panelX + pad + filled, y + 6, color);
        }
        y += 10;

        // Stats
        MutableText statsText = Text.literal("✓ " + p.correct).styled(s -> s.withColor(Semantic.SUCCESS_TEXT_BRIGHT))
                .append(Text.literal("  ✗ " + p.wrong).styled(s -> s.withColor(Semantic.DANGER)))
                .append(Text.literal("  ○ " + p.missing).styled(s -> s.withColor(Canvas.GAUGE_AMBER)));
        ctx.drawText(tr, statsText, panelX + pad, y, Semantic.ICON_WHITE, true);
        y += lineH + 4;

        if (p.topMissing.isEmpty()) {
            ctx.drawText(tr, p.isComplete() ? Text.translatable("gui.schematic_hud.complete").getString() : Text.translatable("gui.schematic_hud.collecting").getString(),
                panelX + pad, y, Semantic.ICON_WHITE, true);
            return;
        }

        // Missing materials
        ctx.fill(panelX - 2, y - 2, panelX + panelW + 2, y - 1, EditorStyle.get(EditorStyle.Token.SEPARATOR));
        ctx.drawText(tr, Text.translatable("gui.schematic_hud.missing_materials").getString(), panelX + pad, y, EditorStyle.get(EditorStyle.Token.TEXT), true);
        y += lineH;

        List<String[]> top = p.topMissing;
        int shown = Math.min(5, top.size());
        for (int i = 0; i < shown; i++) {
            String[] e = top.get(i);
            ctx.drawText(tr, e[0], panelX + pad + 4, y, EditorStyle.get(EditorStyle.Token.TEXT), true);
            ctx.drawText(tr, "×" + e[1], panelX + panelW - tr.getWidth(e[1]) - 10, y,
                Semantic.DANGER, true);
            y += lineH;
        }
        if (top.size() > 5)
            ctx.drawText(tr, GuiText.tr("gui.schematic_hud.more_types", (top.size() - 5)).getString(),
                panelX + pad + 4, y, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), true);
    }
}
