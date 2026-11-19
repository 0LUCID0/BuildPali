package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors;
import io.wispforest.owo.ui.core.Color;

/**
 * Color filter panel view providing 16 Minecraft dye color filtering and mask actions.
 */
public class ColorFilterPanelView {

    private static int selectedColorIndex = 0;
    private static final String[] COLOR_NAMES = {
        "white", "orange", "magenta", "light_blue",
        "yellow", "lime", "pink", "gray",
        "light_gray", "cyan", "purple", "blue",
        "brown", "green", "red", "black"
    };
    private static final int[] COLOR_ARGB = {
        0xFFF9FFFE, 0xFFF9801D, 0xFFC74EBD, 0xFF3AB3DA,
        0xFFFED83D, 0xFF80C71F, 0xFFF38BAA, 0xFF474F52,
        0xFF9D9D97, 0xFF169C9C, 0xFF8932B8, 0xFF3C44AA,
        0xFF835432, 0xFF5E7C16, 0xFFB02E26, 0xFF1D1D21
    };

    public static void buildColorFilterView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.color.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.color.desc").getString()));

        FlowLayout swatchGrid = iconGrid(3);
        for (int idx = 0; idx < 16; idx++) {
            final int cIdx = idx;
            var btn = Components.button(Text.empty(), b -> {
                selectedColorIndex = cIdx;
                if (onRebuild != null) onRebuild.run();
            });
            size(btn, Sizing.fixed(20), Sizing.fixed(20));
            GuiIconResources.styleColorSwatchButton(btn, COLOR_ARGB[idx], () -> cIdx == selectedColorIndex);
            w(btn).id("panel.color.swatch." + COLOR_NAMES[idx]);
            tooltip(btn, Text.literal(COLOR_NAMES[idx]));
            swatchGrid.child(w(btn));
        }
        content.child(swatchGrid);

        String curColor = COLOR_NAMES[selectedColorIndex];
        FlowLayout selCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        selCard.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
        selCard.padding(Insets.of(4));
        selCard.gap(2);
        var activeLbl = Components.label(Text.translatable("gui.panel.color.active_label", curColor));
        activeLbl.horizontalSizing(Sizing.fill(100));
        activeLbl.color(Color.ofArgb(EditorFixedColors.Canvas.GAUGE_AMBER));
        selCard.child(activeLbl);
        content.child(selCard);

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.color.actions_header").getString()));
        FlowLayout actionRow = iconGrid(3);
        actionRow.child(w(squareIconBtn(GuiIconResources.FILTER_COLOR, 22, "panel.color.mask",
            Text.translatable("gui.panel.color.mask_color"), b -> {
                EditCommandHelper.sendGlobalMaskCommand("*_" + curColor + "_*");
                EditorState.get().showToast(Text.translatable("gui.toast.mask_set", "*_" + curColor + "_*").getString(), false);
            })));
        actionRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "panel.color.clear_mask",
            Text.translatable("gui.panel.color.clear_mask"), b -> EditCommandHelper.sendGlobalMaskCommand(""))));
        String[][] fillSpecs = {
            {"concrete", "gui.panel.color.fill_concrete", curColor + "_concrete"},
            {"wool", "gui.panel.color.fill_wool", curColor + "_wool"},
            {"glass", "gui.panel.color.fill_glass", curColor + "_stained_glass"},
            {"terracotta", "gui.panel.color.fill_terracotta", curColor + "_terracotta"}
        };
        for (String[] sp : fillSpecs) {
            var item = Registries.ITEM.get(Identifier.of("minecraft", sp[2]));
            var fBtn = Components.button(Text.empty(), b -> EditCommandHelper.sendSetCommand("minecraft:" + sp[2]));
            size(fBtn, Sizing.fixed(22), Sizing.fixed(22));
            GuiIconResources.styleItemSquareButton(fBtn, new ItemStack(item));
            w(fBtn).id("panel.color.fill." + sp[0]);
            tooltip(fBtn, Text.translatable(sp[1]));
            actionRow.child(w(fBtn));
        }
        content.child(actionRow);
    }
}
