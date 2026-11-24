package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.iconRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn;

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
        FlowLayout flipRow = iconRow(4);
        flipRow.child(w(squareIconBtn(GuiIconResources.HALF_SLAB, 22, "panel.nbt.flip_half",
            Text.translatable("gui.panel.nbt.flip_half"), b -> EditCommandHelper.sendQuickStateFlipCommand("half"))));
        flipRow.child(w(squareIconBtn(GuiIconResources.FACING_DIR, 22, "panel.nbt.rotate_facing",
            Text.translatable("gui.panel.nbt.rotate_facing"), b -> EditCommandHelper.sendQuickStateFlipCommand("facing"))));
        flipRow.child(w(squareIconBtn(GuiIconResources.AXIS_Y, 22, "panel.nbt.flip_axis",
            Text.translatable("gui.panel.nbt.flip_axis"), b -> EditCommandHelper.sendQuickStateFlipCommand("axis"))));
        flipRow.child(w(squareIconBtn(GuiIconResources.WATERLOG, 22, "panel.nbt.flip_waterlogged",
            Text.translatable("gui.panel.nbt.flip_waterlogged"), b -> EditCommandHelper.sendQuickStateFlipCommand("waterlogged"))));
        content.child(flipRow);

        content.child(separator());
        BlockViewportPanelView.buildBlockViewport3dView(content, mainScreen, onRebuild);
    }
}
