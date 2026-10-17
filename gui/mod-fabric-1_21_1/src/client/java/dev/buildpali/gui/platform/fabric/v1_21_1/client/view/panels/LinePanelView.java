package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

public class LinePanelView {

    public static void buildLineView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.line.header").getString()));
        content.child(new LiveLineVectorCanvas(false));
        if (st.lineStart == null) {
            content.child(infoLabel(Text.translatable("gui.panel.line.hint_start").getString()));
        } else {
            content.child(infoLabel(GuiText.tr("gui.panel.line.hint_end",
                    st.lineStart.getX(), st.lineStart.getY(), st.lineStart.getZ()).getString()));
            content.child(fullWidthBtn(Text.translatable("gui.panel.line.reset").getString(), b -> {
                st.lineStart = null;
                if (onRebuild != null) onRebuild.run();
            }));
        }
        content.child(infoLabel(Text.translatable("gui.panel.line.pattern").getString()));
        var patBox = Components.textBox(Sizing.fill(100), st.linePattern != null ? st.linePattern : "stone");
        patBox.onChanged().subscribe(val -> st.linePattern = val.trim());
        content.child(w(patBox));
        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openPatternModal();
        }));
    }

    public static void buildCatenaryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.catenary.header").getString()));
        content.child(new LiveLineVectorCanvas(true));
        if (st.catenaryStart == null) {
            content.child(infoLabel(Text.translatable("gui.panel.catenary.hint_start").getString()));
        } else {
            content.child(infoLabel(GuiText.tr("gui.panel.catenary.hint_end",
                    st.catenaryStart.getX(), st.catenaryStart.getY(), st.catenaryStart.getZ()).getString()));
            content.child(fullWidthBtn(Text.translatable("gui.panel.catenary.reset").getString(), b -> {
                st.catenaryStart = null;
                if (onRebuild != null) onRebuild.run();
            }));
        }
        content.child(infoLabel(Text.translatable("gui.panel.catenary.pattern").getString()));
        var patBox = Components.textBox(Sizing.fill(100), st.catenaryPattern != null ? st.catenaryPattern : "chain");
        patBox.onChanged().subscribe(val -> st.catenaryPattern = val.trim());
        content.child(w(patBox));

        // 처짐 (Slack): 1.0 ~ 5.0 (슬라이더 및 휠 연동)
        content.child(buildSliderRow(Text.translatable("gui.panel.catenary.slack").getString(), 10, 50, (int) Math.round(st.catenarySlack * 10), v -> {
            st.catenarySlack = v / 10.0;
        }));
        // 두께 (Thickness): 0 ~ 5
        content.child(buildSliderRow(Text.translatable("gui.panel.catenary.thickness").getString(), 0, 5, st.catenaryThickness, v -> {
            st.catenaryThickness = v;
        }));
    }

    /**
     * 60fps Live Vector & Catenary Curve Preview Canvas:
     * Plots the start anchor and live crosshair endpoint, Euclidean span distance, and (for Catenary)
     * a real-time sagging curve responding to catenarySlack and catenaryThickness.
     */
    private static final class LiveLineVectorCanvas extends io.wispforest.owo.ui.base.BaseComponent {
        private final boolean catenary;

        LiveLineVectorCanvas(boolean catenary) {
            this.catenary = catenary;
            this.sizing(Sizing.fill(100), Sizing.fixed(42));
            this.margins(io.wispforest.owo.ui.core.Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(io.wispforest.owo.ui.core.OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            ctx.fill(bx, by, bx + bw, by + bh, 0xFF131722);
            ctx.drawBorder(bx, by, bw, bh, 0xFF283246);

            EditorState st = EditorState.get();
            net.minecraft.util.math.BlockPos a = catenary ? st.catenaryStart : st.lineStart;
            net.minecraft.util.math.BlockPos b = dev.buildpali.gui.integration.CommandContextHelper.getCrosshairTarget();

            // Left 44x34 mini diagram box
            int dx = bx + 4, dy = by + 4, dw = 44, dh = 34;
            ctx.fill(dx, dy, dx + dw, dy + dh, 0xFF0B0E14);
            ctx.drawBorder(dx, dy, dw, dh, 0xFF334155);

            int x0 = dx + 6, y0 = dy + 8, x1 = dx + dw - 7, y1 = dy + 10;
            if (catenary) {
                int sagPx = (int) Math.round(Math.clamp((st.catenarySlack - 1.0) / 4.0, 0.05, 1.0) * 18);
                int thick = Math.max(1, Math.min(3, st.catenaryThickness + 1));
                for (int px = x0; px <= x1; px++) {
                    double t = (px - x0) / (double) Math.max(1, x1 - x0) * 2.0 - 1.0; // -1..1
                    int cy = (int) Math.round(y0 + (1.0 - t * t) * sagPx);
                    ctx.fill(px, cy, px + 1, cy + thick, 0xFFFACC15);
                }
            } else {
                int steps = Math.max(1, x1 - x0);
                for (int s = 0; s <= steps; s++) {
                    int px = x0 + s;
                    int py = y0 + (s * (dh - 16)) / steps;
                    ctx.fill(px, py, px + 2, py + 2, 0xFF38BDF8);
                }
                y1 = y0 + dh - 16;
            }
            // Start (cyan) and End (rose) anchor dots
            ctx.fill(x0 - 2, y0 - 2, x0 + 2, y0 + 2, a != null ? 0xFF38BDF8 : 0xFF475569);
            ctx.fill(x1 - 2, y1 - 2, x1 + 2, y1 + 2, b != null ? 0xFFFB7185 : 0xFF475569);

            // Right telemetry text
            int rx = dx + dw + 6;
            int rw = Math.max(20, bw - (rx - bx) - 4);
            if (a != null && b != null) {
                double dist = Math.sqrt(a.getSquaredDistance(b));
                String span = String.format(java.util.Locale.ROOT, "Span: %.1fb", dist);
                ctx.drawText(font, font.trimToWidth(span, rw), rx, by + 6, 0xFF4ADE80, false);
                String deltaStr = "Δ " + Math.abs(b.getX() - a.getX()) + "," + Math.abs(b.getY() - a.getY()) + "," + Math.abs(b.getZ() - a.getZ());
                ctx.drawText(font, font.trimToWidth(deltaStr, rw), rx, by + 18, 0xFF93C5FD, false);
            } else {
                ctx.drawText(font, font.trimToWidth(a == null ? "1st: Click Start" : "2nd: Click End", rw), rx, by + 6, 0xFFFACC15, false);
                String aim = b != null ? ("Aim: " + b.getX() + "," + b.getY() + "," + b.getZ()) : "Aim: —";
                ctx.drawText(font, font.trimToWidth(aim, rw), rx, by + 18, 0xFF64748B, false);
            }
            String sub = catenary
                    ? String.format(java.util.Locale.ROOT, "Slack %.1f · T:%d", st.catenarySlack, st.catenaryThickness)
                    : ("Pat: " + (st.linePattern == null || st.linePattern.isEmpty() ? "stone" : st.linePattern));
            ctx.drawText(font, font.trimToWidth(sub, rw), rx, by + 29, 0xFF94A3B8, false);
        }
    }
}
