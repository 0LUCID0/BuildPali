package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.container.Containers;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * UI panel for mirror and symmetry tools (X, Y, Z axes, rotation, origin).
 */

public final class SymmetryToolPanelView {

    private SymmetryToolPanelView() {}

    public static void buildSymmetrySection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.sym.header").getString()));
        // mirrors: on/off each; the managers toggle, so a lever flips only when it differs
        content.child(leverRow(Text.translatable("gui.panel.sym.mirror", "X").getString(),
            () -> st.mirrorX, v -> { if (v != st.mirrorX) MirrorModeManager.toggleX(); }));
        content.child(leverRow(Text.translatable("gui.panel.sym.mirror", "Y").getString(),
            () -> st.mirrorY, v -> { if (v != st.mirrorY) MirrorModeManager.toggleY(); }));
        content.child(leverRow(Text.translatable("gui.panel.sym.mirror", "Z").getString(),
            () -> st.mirrorZ, v -> { if (v != st.mirrorZ) MirrorModeManager.toggleZ(); }));
        // rotation: all three choices shown, one click to any (it was a button going round off, x2, x4)
        content.child(infoLabel(Text.translatable("gui.panel.sym.rotation_label").getString()));
        FlowLayout turns = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        turns.gap(3);
        int[] folds = {1, 2, 4};
        for (int fold : folds) {
            String label = fold == 1 ? Text.translatable("gui.panel.sym.off").getString() : "×" + fold;
            turns.child(w(armChip(label, st.symmetryRotation == fold, b -> {
                MirrorModeManager.setRotation(fold);
                if (onRebuild != null) onRebuild.run();
            })));
        }
        content.child(turns);
        content.child(fullWidthBtn(
                Text.translatable("gui.panel.sym.origin_here").getString(), b -> {
                    BlockPos at = CommandContextHelper.getCrosshairTarget();
                    if (at == null) {
                        st.showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                        return;
                    }
                    MirrorModeManager.setOrigin(at);
                    st.showToast(Text.translatable("gui.panel.sym.origin_set", at.getX(), at.getY(), at.getZ()).getString(), false);
                }));
    }
}
