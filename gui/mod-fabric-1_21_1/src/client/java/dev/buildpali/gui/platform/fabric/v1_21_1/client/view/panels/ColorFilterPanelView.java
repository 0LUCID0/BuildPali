package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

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

        for (int row = 0; row < 4; row++) {
            FlowLayout swatchRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
            swatchRow.gap(2);
            for (int col = 0; col < 4; col++) {
                final int idx = row * 4 + col;
                boolean selected = (idx == selectedColorIndex);
                var btn = Components.button(Text.literal(selected ? "✔" : ""), b -> {
                    selectedColorIndex = idx;
                    if (onRebuild != null) onRebuild.run();
                });
                size(btn, Sizing.expand(25), Sizing.fixed(20));
                btn.renderer((context, button, delta) -> {
                    int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
                    int border = selected ? 0xFFFFFFFF : 0xFF3A3A3A;
                    context.fill(x, y, x + w, y + h, border);
                    context.fill(x + 1, y + 1, x + w - 1, y + h - 1, COLOR_ARGB[idx]);
                    if (selected) {
                        int trColor = (idx == 0 || idx == 4) ? 0xFF000000 : 0xFFFFFFFF;
                        context.drawText(MinecraftClient.getInstance().textRenderer, "✔", x + (w - 8) / 2, y + (h - 8) / 2, trColor, false);
                    }
                });
                UIButtonStyler.markCustomRenderer(btn);
                tooltip(btn, Text.literal(COLOR_NAMES[idx]));
                swatchRow.child(w(btn));
            }
            content.child(swatchRow);
        }

        String curColor = COLOR_NAMES[selectedColorIndex];
        FlowLayout selCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        selCard.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
        selCard.padding(Insets.of(4));
        selCard.gap(2);
        selCard.child(Components.label(Text.literal("§6" + Text.translatable("gui.panel.color.active_label", curColor).getString())));
        content.child(selCard);

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.color.actions_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.color.mask_color").getString(), b -> {
                CommandBuilder.sendGlobalMaskCommand("*_" + curColor + "_*");
                EditorState.get().showToast(Text.translatable("gui.toast.mask_set", "*_" + curColor + "_*").getString(), false);
            },
            Text.translatable("gui.panel.color.clear_mask").getString(), b -> CommandBuilder.sendGlobalMaskCommand("")
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.color.fill_concrete").getString(), b -> EditCommandHelper.sendSetCommand("minecraft:" + curColor + "_concrete"),
            Text.translatable("gui.panel.color.fill_wool").getString(), b -> EditCommandHelper.sendSetCommand("minecraft:" + curColor + "_wool")
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.color.fill_glass").getString(), b -> EditCommandHelper.sendSetCommand("minecraft:" + curColor + "_stained_glass"),
            Text.translatable("gui.panel.color.fill_terracotta").getString(), b -> EditCommandHelper.sendSetCommand("minecraft:" + curColor + "_terracotta")
        ));
    }
}
