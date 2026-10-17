package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.halfBtnRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;

/**
 * Single-responsibility panel builder for {@code BLOCK_STATE_INSPECTOR} (Right Inspector Sidebar):
 * live target banner, 3-zone orientation compass/slab/axis diagram, scrollable BlockState property table,
 * and 1-click quick-flip buttons.
 */
public final class BlockStateInspectorPanelView {

    private BlockStateInspectorPanelView() {}

    public static void buildBlockStateInspectorView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.properties_header").getString()));
        content.child(new InspectorCanvases.LiveTargetBanner());
        content.child(new InspectorCanvases.StateOrientationCanvas());
        content.child(new InspectorCanvases.LiveBlockStateGrid(138));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.quick_flip_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.nbt.flip_half").getString(), b -> EditCommandHelper.sendQuickStateFlipCommand("half"),
            Text.translatable("gui.panel.nbt.rotate_facing").getString(), b -> EditCommandHelper.sendQuickStateFlipCommand("facing")
        ));
        content.child(halfBtnRow(
            "Axis ⇄", b -> EditCommandHelper.sendQuickStateFlipCommand("axis"),
            "Waterlogged ⇄", b -> EditCommandHelper.sendQuickStateFlipCommand("waterlogged")
        ));
    }
}
