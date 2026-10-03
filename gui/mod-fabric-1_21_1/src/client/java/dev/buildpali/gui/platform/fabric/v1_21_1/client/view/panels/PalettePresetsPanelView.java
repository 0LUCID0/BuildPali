package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;

/**
 * Palette preset manager panel view offering standard architectural and biome blend presets.
 */
public class PalettePresetsPanelView {

    /** A ready-made pattern: its lang key (gui.palette_preset.KEY), the pattern, a note. */
    public record PalettePreset(String key, String formula, String desc) {
        public String name() {
            return Text.translatable("gui.palette_preset." + key).getString();
        }
    }

    public static final List<PalettePreset> PALETTE_PRESETS = List.of(
        new PalettePreset("stone_walls", "50%stone_bricks,30%cobblestone,20%mossy_stone_bricks", "Castles & ruins"),
        new PalettePreset("white_concrete", "60%white_concrete,25%light_gray_concrete,15%gray_concrete", "Clean architecture"),
        new PalettePreset("blackstone", "50%blackstone,30%polished_blackstone,20%crimson_planks", "Dark fortresses"),
        new PalettePreset("moss", "40%moss_block,30%mossy_cobblestone,30%rooted_dirt", "Ancient overgrown temples"),
        new PalettePreset("sandstone", "50%sandstone,30%smooth_sandstone,20%cut_sandstone", "Desert shrines"),
        new PalettePreset("neon", "40%black_concrete,25%cyan_terracotta,20%sea_lantern,15%magenta_concrete", "Neon cities")
    );

    public static void buildPaletteManagerView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.palettes.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.palettes.desc").getString()));

        for (PalettePreset p : PALETTE_PRESETS) {
            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);

            // as wide as the card, so they wrap (the formulas are longer than any dock)
            card.child(Components.label(Text.literal("§6" + p.name() + " §8- " + p.desc())).horizontalSizing(Sizing.fill(100)));
            card.child(Components.label(Text.literal("§7" + p.formula())).horizontalSizing(Sizing.fill(100)));

            FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            btnRow.gap(2);
            var fillBtn = Components.button(Text.translatable("gui.panel.palettes.fill"), b -> {
                EditCommandHelper.sendSetCommand(p.formula());
                EditorState.get().showToast(Text.translatable("gui.toast.palette_applied", p.name()).getString(), false);
            });
            size(fillBtn, Sizing.expand(50), Sizing.fixed(18));
            var brushBtn = Components.button(Text.translatable("gui.panel.palettes.brush"), b -> {
                PalettePanelView.pickBlock(p.formula());
                EditorState.get().showToast(Text.translatable("gui.toast.palette_brush_set", p.name()).getString(), false);
            });
            size(brushBtn, Sizing.expand(50), Sizing.fixed(18));
            btnRow.child(w(fillBtn));
            btnRow.child(w(brushBtn));
            card.child(btnRow);

            content.child(card);
        }
    }
}
