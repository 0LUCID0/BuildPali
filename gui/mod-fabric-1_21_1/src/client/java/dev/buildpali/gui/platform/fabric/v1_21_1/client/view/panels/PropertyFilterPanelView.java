package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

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
        for (int i = 0; i < propPresets.length; i += 2) {
            final String p1 = propPresets[i];
            final String p2 = (i + 1 < propPresets.length) ? propPresets[i + 1] : null;
            if (p2 != null) {
                content.child(halfBtnRow(
                    p1, b -> { propBox.setText(p1); activePropertyFilter = p1; },
                    p2, b -> { propBox.setText(p2); activePropertyFilter = p2; }
                ));
            } else {
                content.child(fullWidthBtn(p1, b -> { propBox.setText(p1); activePropertyFilter = p1; }));
            }
        }

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.prop_filter.actions_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.prop_filter.apply_mask").getString(), b -> {
                EditCommandHelper.sendGlobalMaskCommand("[" + activePropertyFilter + "]");
                EditorState.get().showToast(Text.translatable("gui.toast.mask_set", "[" + activePropertyFilter + "]").getString(), false);
            },
            Text.translatable("gui.panel.prop_filter.invert_mask").getString(), b -> {
                EditCommandHelper.sendGlobalMaskCommand("![" + activePropertyFilter + "]");
                EditorState.get().showToast(Text.translatable("gui.toast.mask_set", "![" + activePropertyFilter + "]").getString(), false);
            }
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.prop_filter.clear_mask").getString(), b -> {
            EditCommandHelper.sendGlobalMaskCommand("");
            EditorState.get().showToast(Text.translatable("gui.toast.mask_cleared").getString(), false);
        }));
    }
}
