package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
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
        FlowLayout turns = iconRow(3);
        turns.child(w(squareToggleBtn(GuiIconResources.CLOSE, 22, "panel.sym.rot.1",
            Text.translatable("gui.panel.sym.off"), () -> st.symmetryRotation == 1, b -> {
                MirrorModeManager.setRotation(1);
                if (onRebuild != null) onRebuild.run();
            })));
        for (int fold : new int[]{2, 4}) {
            var rotBtn = Components.button(Text.literal("\u00d7" + fold), b -> {
                MirrorModeManager.setRotation(fold);
                if (onRebuild != null) onRebuild.run();
            });
            size(rotBtn, Sizing.fixed(22), Sizing.fixed(22));
            rotBtn.renderer(EditorStyle.chip(st.symmetryRotation == fold));
            rotBtn.textShadow(false);
            w(rotBtn).id("panel.sym.rot." + fold);
            tooltip(rotBtn, Text.literal("\u00d7" + fold));
            turns.child(w(rotBtn));
        }
        turns.child(w(squareIconBtn(GuiIconResources.CENTER, 22, "panel.sym.origin_here",
            Text.translatable("gui.panel.sym.origin_here"), b -> {
                BlockPos at = CommandContextHelper.getCrosshairTarget();
                if (at == null) {
                    st.showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                    return;
                }
                MirrorModeManager.setOrigin(at);
                st.showToast(Text.translatable("gui.panel.sym.origin_set", at.getX(), at.getY(), at.getZ()).getString(), false);
            })));
        content.child(turns);
    }
}
