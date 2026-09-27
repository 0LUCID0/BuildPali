package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * UI panel for spline path creation and surface modelling (smart, flat, bezier, catmull).
 */
public final class PathToolPanelView {

    private PathToolPanelView() {}

    public static void buildPathSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.path.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.path.points", st.pathPoints.size()).getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.path.thickness").getString(), 0, 8,
                Math.clamp(st.pathThickness, 0, 8), v -> st.pathThickness = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.path.tension").getString(), 0, 10,
                (int) Math.round(st.pathTension * 10), v -> st.pathTension = v / 10.0));
        content.child(halfBtnRow(
                Text.translatable("gui.panel.path.build").getString(), b -> {
                    if (st.pathPoints.size() < 2) {
                        st.showToast(Text.translatable("gui.panel.path.need2").getString(), true);
                        return;
                    }
                    String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
                    GuiEditorPackets.path(st.pathPoints, material, st.pathThickness, st.pathTension);
                    st.pathPoints.clear();
                    if (onRebuild != null) onRebuild.run();
                },
                Text.translatable("gui.panel.path.clear").getString(), b -> {
                    st.pathPoints.clear();
                    if (onRebuild != null) onRebuild.run();
                }));

        // Modelling (Axiom's): a surface through the same points instead of a line
        content.child(infoLabel(Text.translatable("gui.panel.modelling.header").getString()));
        String[] types = {"smart", "flat", "bezier", "catmull"};
        String[] typeLabels = new String[types.length];
        for (int i = 0; i < types.length; i++) {
            typeLabels[i] = (types[i].equals(st.surfaceType) ? "■ " : "□ ") + Text.translatable("gui.panel.modelling." + types[i]).getString();
        }
        content.child(optionChips(typeLabels, i -> {
            st.surfaceType = types[Math.min(i, types.length - 1)];
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.modelling.build").getString(), b -> {
            if (st.pathPoints.size() < 3) {
                st.showToast(Text.translatable("gui.panel.modelling.need3").getString(), true);
                return;
            }
            String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
            GuiEditorPackets.surface(st.pathPoints, material, Math.max(1, st.pathThickness), st.surfaceType);
            st.pathPoints.clear();
            if (onRebuild != null) onRebuild.run();
        }));
    }
}
