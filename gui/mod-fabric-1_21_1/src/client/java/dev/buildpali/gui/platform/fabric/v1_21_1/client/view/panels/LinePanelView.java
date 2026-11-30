package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.integration.CommandContextHelper;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

public class LinePanelView {

    /** Shared 5-mode switcher (Line / Catenary / Gradient / Sweep / Path) for the Line tool group. */
    public static void buildLineModeSwitcher(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        String cur = ("left_brush".equals(st.activeTool) && "sweep".equals(st.brushType)) ? "sweep" : st.activeTool;
        LeftToolGlobalActionsView.rememberLineMode(cur);
        FlowLayout modeRow = iconGrid(3);
        modeRow.child(w(squareToggleBtn(GuiIconResources.icon16("line"), 22, "panel.line.mode.line",
            Text.translatable("gui.panel.tools.line"), () -> "line".equals(st.activeTool), b -> {
                st.deactivateActiveTool();
                st.activateLineTool();
                LeftToolGlobalActionsView.rememberLineMode("line");
                if (onRebuild != null) onRebuild.run();
            })));
        modeRow.child(w(squareToggleBtn(GuiIconResources.icon16("catenary"), 22, "panel.line.mode.catenary",
            Text.translatable("gui.panel.tools.cat"), () -> "catenary".equals(st.activeTool), b -> {
                st.deactivateActiveTool();
                st.activateCatenaryTool();
                LeftToolGlobalActionsView.rememberLineMode("catenary");
                if (onRebuild != null) onRebuild.run();
            })));
        modeRow.child(w(squareToggleBtn(GuiIconResources.icon16("gradient"), 22, "panel.line.mode.gradient",
            Text.translatable("gui.panel.tools.gradient"), () -> "gradient".equals(st.activeTool), b -> {
                st.deactivateActiveTool();
                st.activateGradientTool();
                LeftToolGlobalActionsView.rememberLineMode("gradient");
                if (onRebuild != null) onRebuild.run();
            })));
        modeRow.child(w(squareToggleBtn(GuiIconResources.icon16("sweep"), 22, "panel.line.mode.sweep",
            Text.translatable("gui.panel.brush.mode.sweep"),
            () -> "left_brush".equals(st.activeTool) && "sweep".equals(st.brushType), b -> {
                st.deactivateActiveTool();
                BrushPanelView.pickBrush("sweep", onRebuild);
                LeftToolGlobalActionsView.rememberLineMode("sweep");
            })));
        modeRow.child(w(squareToggleBtn(GuiIconResources.icon16("path"), 22, "panel.line.mode.path",
            Text.translatable("gui.panel.path.header"), () -> "path".equals(st.activeTool), b -> {
                st.deactivateActiveTool();
                st.activatePathTool();
                LeftToolGlobalActionsView.rememberLineMode("path");
                if (onRebuild != null) onRebuild.run();
            })));
        content.child(modeRow);
    }

    public static void buildLineView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        buildLineModeSwitcher(content, onRebuild);
        content.child(sectionHeader(Text.translatable("gui.panel.line.header").getString()));
        content.child(new LiveLineVectorCanvas(false));
        if (st.lineStart == null) {
            content.child(infoLabel(Text.translatable("gui.panel.line.hint_start").getString()));
        } else {
            FlowLayout startRow = iconRow(2);
            startRow.child(w(squareIconBtn(GuiIconResources.REFRESH, 18, "panel.line.reset",
                Text.translatable("gui.panel.line.reset"), b -> {
                    st.lineStart = null;
                    if (onRebuild != null) onRebuild.run();
                })));
            startRow.child(infoLabel(GuiText.tr("gui.panel.line.hint_end",
                    st.lineStart.getX(), st.lineStart.getY(), st.lineStart.getZ()).getString()));
            content.child(startRow);
        }
        content.child(MaterialFieldView.createBound(
            Text.translatable("gui.panel.line.pattern").getString(),
            "line.pattern",
            () -> st.linePattern != null && !st.linePattern.isBlank() ? st.linePattern : "stone",
            val -> st.linePattern = val));
    }

    public static void buildCatenaryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        buildLineModeSwitcher(content, onRebuild);
        content.child(sectionHeader(Text.translatable("gui.panel.catenary.header").getString()));
        content.child(new LiveLineVectorCanvas(true));
        if (st.catenaryStart == null) {
            content.child(infoLabel(Text.translatable("gui.panel.catenary.hint_start").getString()));
        } else {
            FlowLayout catRow = iconRow(2);
            catRow.child(w(squareIconBtn(GuiIconResources.REFRESH, 18, "panel.catenary.reset",
                Text.translatable("gui.panel.catenary.reset"), b -> {
                    st.catenaryStart = null;
                    if (onRebuild != null) onRebuild.run();
                })));
            catRow.child(infoLabel(GuiText.tr("gui.panel.catenary.hint_end",
                    st.catenaryStart.getX(), st.catenaryStart.getY(), st.catenaryStart.getZ()).getString()));
            content.child(catRow);
        }
        content.child(MaterialFieldView.createBound(
            Text.translatable("gui.panel.catenary.pattern").getString(),
            "catenary.pattern",
            () -> st.catenaryPattern != null && !st.catenaryPattern.isBlank() ? st.catenaryPattern : "chain",
            val -> st.catenaryPattern = val));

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
    private static final class LiveLineVectorCanvas extends BaseComponent {
        private final boolean catenary;

        LiveLineVectorCanvas(boolean catenary) {
            this.catenary = catenary;
            this.sizing(Sizing.fill(100), Sizing.fixed(42));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, EditorStyle.get(EditorStyle.Token.BORDER));

            EditorState st = EditorState.get();
            BlockPos a = catenary ? st.catenaryStart : st.lineStart;
            BlockPos b = CommandContextHelper.getCrosshairTarget();

            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            int warnCol = EditorStyle.semanticWarningText();
            int errCol = EditorStyle.semanticDangerText();
            // Left 44x34 mini diagram box
            int dx = bx + 4, dy = by + 4, dw = 44, dh = 34;
            ctx.fill(dx, dy, dx + dw, dy + dh, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
            ctx.drawBorder(dx, dy, dw, dh, EditorStyle.get(EditorStyle.Token.BORDER));

            int x0 = dx + 6, y0 = dy + 8, x1 = dx + dw - 7, y1 = dy + 10;
            if (catenary) {
                int sagPx = (int) Math.round(Math.clamp((st.catenarySlack - 1.0) / 4.0, 0.05, 1.0) * 18);
                int thick = Math.max(1, Math.min(3, st.catenaryThickness + 1));
                for (int px = x0; px <= x1; px++) {
                    double t = (px - x0) / (double) Math.max(1, x1 - x0) * 2.0 - 1.0; // -1..1
                    int cy = (int) Math.round(y0 + (1.0 - t * t) * sagPx);
                    ctx.fill(px, cy, px + 1, cy + thick, warnCol);
                }
            } else {
                int steps = Math.max(1, x1 - x0);
                for (int s = 0; s <= steps; s++) {
                    int px = x0 + s;
                    int py = y0 + (s * (dh - 16)) / steps;
                    ctx.fill(px, py, px + 2, py + 2, accent);
                }
                y1 = y0 + dh - 16;
            }
            // Start (accent) and End (danger) anchor dots
            ctx.fill(x0 - 2, y0 - 2, x0 + 2, y0 + 2, a != null ? accent : mutedCol);
            ctx.fill(x1 - 2, y1 - 2, x1 + 2, y1 + 2, b != null ? errCol : mutedCol);

            // Right telemetry text
            int rx = dx + dw + 6;
            int rw = Math.max(20, bw - (rx - bx) - 4);
            if (a != null && b != null) {
                double dist = Math.sqrt(a.getSquaredDistance(b));
                String span = String.format(Locale.ROOT, "Span: %.1fb", dist);
                ctx.drawText(font, font.trimToWidth(span, rw), rx, by + 6, EditorStyle.semanticSuccessText(), false);
                String deltaStr = "↔ " + Math.abs(b.getX() - a.getX()) + "," + Math.abs(b.getY() - a.getY()) + "," + Math.abs(b.getZ() - a.getZ());
                ctx.drawText(font, font.trimToWidth(deltaStr, rw), rx, by + 18, accent, false);
            } else {
                ctx.drawText(font, font.trimToWidth(a == null ? "1st: Click Start" : "2nd: Click End", rw), rx, by + 6, warnCol, false);
                String aim = b != null ? ("Aim: " + b.getX() + "," + b.getY() + "," + b.getZ()) : "Aim: —";
                ctx.drawText(font, font.trimToWidth(aim, rw), rx, by + 18, mutedCol, false);
            }
            String sub = catenary
                    ? String.format(Locale.ROOT, "Slack %.1f · T:%d", st.catenarySlack, st.catenaryThickness)
                    : ("Pat: " + (st.linePattern == null || st.linePattern.isEmpty() ? "stone" : st.linePattern));
            ctx.drawText(font, font.trimToWidth(sub, rw), rx, by + 29, mutedCol, false);
        }
    }
}
