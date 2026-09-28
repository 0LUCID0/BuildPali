package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * UI panel for mirror and symmetry tools (X, Y, Z axes, rotation, origin).
 */
public final class SymmetryToolPanelView {

    private SymmetryToolPanelView() {}

    public static void buildSymmetrySection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.sym.header").getString()));
        String on = Text.translatable("gui.panel.sym.on").getString(), off = Text.translatable("gui.panel.sym.off").getString();
        content.child(halfBtnRow(
                Text.translatable("gui.panel.sym.axis", "X", st.mirrorX ? on : off).getString(), b -> {
                    MirrorModeManager.toggleX();
                    if (onRebuild != null) onRebuild.run();
                },
                Text.translatable("gui.panel.sym.axis", "Z", st.mirrorZ ? on : off).getString(), b -> {
                    MirrorModeManager.toggleZ();
                    if (onRebuild != null) onRebuild.run();
                }));
        content.child(halfBtnRow(
                Text.translatable("gui.panel.sym.axis", "Y", st.mirrorY ? on : off).getString(), b -> {
                    MirrorModeManager.toggleY();
                    if (onRebuild != null) onRebuild.run();
                },
                Text.translatable("gui.panel.sym.rotation", st.symmetryRotation == 1
                        ? Text.translatable("gui.panel.sym.off").getString() : "×" + st.symmetryRotation).getString(), b -> {
                    MirrorModeManager.cycleRotation();
                    if (onRebuild != null) onRebuild.run();
                }));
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
