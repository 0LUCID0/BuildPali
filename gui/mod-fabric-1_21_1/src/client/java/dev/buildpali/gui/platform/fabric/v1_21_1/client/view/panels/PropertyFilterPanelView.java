package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Block property filter panel view providing block state filter configuration and presets.
 */
public class PropertyFilterPanelView {

    private static String activePropertyFilter = "waterlogged=true";

    public static void buildPropertyFilterView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.prop_filter.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.prop_filter.desc").getString()));

        var propBox = Components.textBox(Sizing.fill(100), activePropertyFilter);
        propBox.onChanged().subscribe(s -> activePropertyFilter = s.trim());
        content.child(w(propBox));

        content.child(infoLabel(Text.translatable("gui.panel.prop_filter.presets_label").getString()));
        String[] propPresets = {
            "waterlogged=true", "waterlogged=false",
            "facing=north", "facing=up",
            "axis=y", "lit=true",
            "open=true", "half=top"
        };
        Identifier[] propIcons = {
            GuiIconResources.WATERLOG, GuiIconResources.DRAIN,
            GuiIconResources.FACING_DIR, GuiIconResources.ARROW_UP,
            GuiIconResources.AXIS_Y, GuiIconResources.LIGHT_BULB,
            GuiIconResources.UNLOCK, GuiIconResources.HALF_SLAB
        };
        FlowLayout presetGrid = iconGrid(3, 2);   // the presets come in pairs (true / false, north / up)
        for (int i = 0; i < propPresets.length; i++) {
            final String p = propPresets[i];
            presetGrid.child(w(squareToggleBtn(propIcons[i], 22, "prop_filter.preset." + p,
                    Text.literal(p), () -> p.equals(activePropertyFilter), b -> {
                        propBox.setText(p);
                        activePropertyFilter = p;
                        if (onRebuild != null) onRebuild.run();
                    })));
        }
        content.child(presetGrid);

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.prop_filter.actions_header").getString()));
        FlowLayout actionRow = iconRow(3);
        actionRow.child(w(squarePrimaryBtn(GuiIconResources.FILTER, 22, "prop_filter.apply",
                Text.translatable("gui.panel.prop_filter.apply_mask"), b -> {
                    EditCommandHelper.sendGlobalMaskCommand("[" + activePropertyFilter + "]");
                    EditorState.get().showToast(Text.translatable("gui.toast.mask_set", "[" + activePropertyFilter + "]").getString(), false);
                })));
        actionRow.child(w(squareIconBtn(GuiIconResources.SWAP, 22, "prop_filter.invert",
                Text.translatable("gui.panel.prop_filter.invert_mask"), b -> {
                    EditCommandHelper.sendGlobalMaskCommand("![" + activePropertyFilter + "]");
                    EditorState.get().showToast(Text.translatable("gui.toast.mask_set", "![" + activePropertyFilter + "]").getString(), false);
                })));
        actionRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "prop_filter.clear",
                Text.translatable("gui.panel.prop_filter.clear_mask"), b -> {
                    EditCommandHelper.sendGlobalMaskCommand("");
                    EditorState.get().showToast(Text.translatable("gui.toast.mask_cleared").getString(), false);
                })));
        content.child(actionRow);
    }
}
