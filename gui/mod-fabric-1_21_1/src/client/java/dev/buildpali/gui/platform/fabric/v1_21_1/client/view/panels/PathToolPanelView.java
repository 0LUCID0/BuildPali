package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;

/**
 * UI panel for spline path creation and surface modelling (smart, flat, bezier, catmull).
 */
public final class PathToolPanelView {

    private PathToolPanelView() {}

    public static void buildPathSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.path.header").getString()));
        content.child(new LiveSplineSurfaceCanvas());
        content.child(infoLabel(Text.translatable("gui.panel.path.points", st.pathPoints.size()).getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.path.thickness").getString(), 0, 8,
                Math.clamp(st.pathThickness, 0, 8), v -> st.pathThickness = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.path.tension").getString(), 0, 10,
                (int) Math.round(st.pathTension * 10), v -> st.pathTension = v / 10.0));
        FlowLayout pathActions = iconRow(3);
        pathActions.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.path.build",
                Text.translatable("gui.panel.path.build"), b -> {
                    if (st.pathPoints.size() < 2) {
                        st.showToast(Text.translatable("gui.panel.path.need2").getString(), true);
                        return;
                    }
                    String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
                    GuiEditorPackets.path(st.pathPoints, material, st.pathThickness, st.pathTension);
                    st.pathPoints.clear();
                    if (onRebuild != null) onRebuild.run();
                })));
        pathActions.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "panel.path.clear",
                Text.translatable("gui.panel.path.clear"), b -> {
                    st.pathPoints.clear();
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(pathActions);

        // Modelling (Axiom's): a surface through the same points instead of a line
        content.child(infoLabel(Text.translatable("gui.panel.modeling.header").getString()));
        String[] types = {"smart", "flat", "bezier", "catmull"};
        Identifier[] typeIcons = {GuiIconResources.MAGIC, GuiIconResources.FACES, GuiIconResources.LINE, GuiIconResources.PATH};
        FlowLayout modRow = iconRow(3);
        for (int i = 0; i < types.length; i++) {
            final String tp = types[i];
            modRow.child(w(squareToggleBtn(typeIcons[i], 22, "panel.modeling." + tp,
                    Text.translatable("gui.panel.modeling." + tp), () -> tp.equals(st.surfaceType), b -> {
                        st.surfaceType = tp;
                        if (onRebuild != null) onRebuild.run();
                    })));
        }
        modRow.child(w(squareIconBtn(GuiIconResources.CUBE, 22, "panel.modeling.build",
                Text.translatable("gui.panel.modeling.build"), b -> {
                    if (st.pathPoints.size() < 3) {
                        st.showToast(Text.translatable("gui.panel.modeling.need3").getString(), true);
                        return;
                    }
                    String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
                    GuiEditorPackets.surface(st.pathPoints, material, Math.max(1, st.pathThickness), st.surfaceType);
                    st.pathPoints.clear();
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(modRow);
    }

    /**
     * 60fps Spline Path & Surface Control Points Preview Canvas:
     * Plots control points, spline tension curve, and active surface modelling mode.
     */
    private static final class LiveSplineSurfaceCanvas extends BaseComponent {
        LiveSplineSurfaceCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(40));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            int sep = EditorStyle.get(EditorStyle.Token.SEPARATOR);
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, EditorStyle.get(EditorStyle.Token.BORDER));

            EditorState st = EditorState.get();
            int pts = st.pathPoints.size();

            // Left 42x32 spline curve diagram
            int dx = bx + 4, dy = by + 4, dw = 42, dh = 32;
            ctx.fill(dx, dy, dx + dw, dy + dh, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
            ctx.drawBorder(dx, dy, dw, dh, sep);

            double amp = 4.0 + st.pathTension * 6.0;
            for (int px = 4; px < dw - 4; px++) {
                double t = (px - 4) / (double) (dw - 8) * Math.PI * 2.0;
                int py = (int) Math.round(dy + dh / 2.0 - Math.sin(t) * amp);
                ctx.fill(dx + px, py, dx + px + 1, py + Math.max(1, Math.min(3, st.pathThickness + 1)), accent);
            }
            ctx.fill(dx + 4, dy + dh / 2 - 1, dx + 7, dy + dh / 2 + 2, pts >= 1 ? EditorStyle.semanticWarningText() : sep);
            ctx.fill(dx + dw / 2 - 1, dy + 6, dx + dw / 2 + 2, dy + 9, pts >= 2 ? EditorStyle.semanticSuccessText() : sep);
            ctx.fill(dx + dw - 7, dy + dh / 2 - 1, dx + dw - 4, dy + dh / 2 + 2, pts >= 3 ? EditorStyle.semanticDangerText() : sep);

            int rx = dx + dw + 6;
            int rw = Math.max(20, bw - (rx - bx) - 4);
            String hdr = "Pts: " + pts + (pts >= 3 ? " (Path+Surf)" : pts == 2 ? " (Path Ready)" : " (Need 2+)");
            ctx.drawText(font, font.trimToWidth(hdr, rw), rx, by + 6, pts >= 2 ? EditorStyle.semanticSuccessText() : EditorStyle.semanticWarningText(), false);

            String sub = String.format(Locale.ROOT, "T:%d · Tens:%.1f · %s",
                    st.pathThickness, st.pathTension, st.surfaceType == null ? "smart" : st.surfaceType);
            ctx.drawText(font, font.trimToWidth(sub, rw), rx, by + 20, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
        }
    }
}
