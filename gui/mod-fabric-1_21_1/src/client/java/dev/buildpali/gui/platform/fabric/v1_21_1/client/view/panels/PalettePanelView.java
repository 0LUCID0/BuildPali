package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.core.logic.texture.TextureSimilarity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.SimilarBlocks;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;

public class PalettePanelView {

    private static String paletteQuery = "";

    public static void setPaletteQuery(String q) {
        paletteQuery = q == null ? "" : q;
    }

    public static String getPaletteQuery() {
        return paletteQuery;
    }

    public static void buildPaletteView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.palette.header").getString()));
        var active = Components.label(Text.translatable("gui.panel.palette.active",
            st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock));
        FlowLayout activeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        activeRow.padding(Insets.of(1, 0, 3, 2));
        activeRow.child(active);
        content.child(activeRow);

        FlowLayout similar = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        content.child(similar);
        fillSimilar(similar, active, st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock);
        String placeholder = Text.translatable("gui.panel.palette.search").getString();
        var search = Components.textBox(Sizing.fill(100), paletteQuery);
        search.setSuggestion(paletteQuery.isEmpty() ? placeholder : null);
        content.child(w(search));
        FlowLayout grid = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        grid.gap(2);
        content.child(grid);
        fillPalette(grid, active, similar);
        search.onChanged().subscribe(t -> {
            paletteQuery = t == null ? "" : t;
            search.setSuggestion(paletteQuery.isEmpty() ? placeholder : null);
            fillPalette(grid, active, similar);
        });
    }

    /** The two rows of blocks like {@code blockId} (look, then surface); a click picks one and moves the rows to it. */
    private static void fillSimilar(FlowLayout box, LabelComponent active, String blockId) {
        box.clearChildren();
        Identifier key = Identifier.tryParse(blockId.contains(":") ? blockId : "minecraft:" + blockId);
        if (key == null || !Registries.BLOCK.containsId(key)) return;
        var block = Registries.BLOCK.get(key);
        String[][] rows = {{"gui.panel.palette.similar_look", "LOOK"}, {"gui.panel.palette.similar_texture", "TEXTURE"}};
        for (String[] r : rows) {
            var list = SimilarBlocks.of(block, TextureSimilarity.Mode.valueOf(r[1]), 10);
            if (list.isEmpty()) continue;
            box.child(infoLabel(Text.translatable(r[0]).getString()));
            FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
            row.gap(2);
            for (var b : list) {
                var item = b.asItem();
                if (item == Items.AIR) continue;
                Identifier id = Registries.BLOCK.getId(b);
                String pick = "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
                var icon = Components.item(new ItemStack(item));
                icon.tooltip(Text.literal(b.getName().getString())
                        .append(Text.literal(" " + id).styled(s -> s.withColor(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.TEXT_MUTED)))));
                icon.mouseDown().subscribe((mx, my, btn) -> {
                    pickBlock(pick);
                    active.text(Text.translatable("gui.panel.palette.active", pick));
                    fillSimilar(box, active, pick);
                    return true;
                });
                row.child(icon);
            }
            box.child(row);
        }
    }

    private static void fillPalette(FlowLayout grid, LabelComponent active, FlowLayout similar) {
        grid.clearChildren();
        String q = paletteQuery.trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (var block : Registries.BLOCK) {
            var item = block.asItem();
            if (item == Items.AIR) continue;
            Identifier id = Registries.BLOCK.getId(block);
            String name = block.getName().getString();
            if (!q.isEmpty() && !id.getPath().contains(q) && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
            if (++shown > 160) {
                grid.child(Components.label(Text.translatable("gui.panel.palette.more")));
                break;
            }
            String blockId = "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
            var icon = Components.item(new ItemStack(item));
            icon.tooltip(Text.literal(name)
                    .append(Text.literal(" " + id).styled(s -> s.withColor(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.TEXT_MUTED)))));
            icon.mouseDown().subscribe((mx, my, btn) -> {
                pickBlock(blockId);
                active.text(Text.translatable("gui.panel.palette.active", blockId));
                fillSimilar(similar, active, blockId);
                return true;
            });
            grid.child(icon);
        }
        if (shown == 0) grid.child(Components.label(Text.translatable("gui.panel.palette.no_match")));
    }

    public static void pickBlock(String blockId) {
        EditorState st = EditorState.get();
        CurrentMaterial.set(blockId);
        st.showToast(Text.translatable("gui.panel.palette.active", blockId).getString(), false);
    }

    /**
     * Backward-compatible PalettePreset record alias.
     */
    public record PalettePreset(String name, String formula, String desc) {}
}
