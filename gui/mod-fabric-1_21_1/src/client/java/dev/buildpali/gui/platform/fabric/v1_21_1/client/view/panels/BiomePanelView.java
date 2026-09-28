package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Panel view for biomes, vegetation scatter studio, trees, and clentaminator tools.
 */
public final class BiomePanelView {

    private static String[] scatterPalette = {"short_grass", "poppy", "dandelion", "cornflower", "oxeye_daisy"};
    private static int[] scatterWeights = {50, 20, 15, 10, 5};
    private static String scatterSurfaceMask = "grass_block,dirt,moss_block";
    private static int scatterDensity = 40;

    private BiomePanelView() {}

    public static void buildBiomeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.biome.header").getString()));
        content.child(fullWidthBtn("🌲 " + Text.translatable("gui.scatter_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openScatterStudioModal();
        }));
        boolean painting = "biome_paint".equals(st.activeTool);
        content.child(infoLabel(Text.translatable(painting ? "gui.panel.biome.painting" : "gui.panel.biome.current",
            biomeName(st.biomeToolId)).getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.biome.radius").getString(), 0, 16,
            Math.clamp(st.biomeToolRadius, 0, 16), v -> st.biomeToolRadius = v));
        String placeholder = Text.translatable("gui.panel.biome.search").getString();
        var search = Components.textBox(Sizing.fill(100), "");
        search.setSuggestion(placeholder);
        content.child(w(search));
        FlowLayout list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        list.gap(2);
        content.child(list);
        fillBiomeList(list, "", onRebuild);
        search.onChanged().subscribe(text -> {
            search.setSuggestion(text == null || text.isEmpty() ? placeholder : null);
            fillBiomeList(list, text == null ? "" : text, onRebuild);
        });

        content.child(sectionHeader(Text.translatable("gui.panel.biome.trees").getString()));
        FlowLayout chips = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        chips.gap(3);
        for (String t : new String[]{"oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "cherry",
                "mangrove", "azalea", "big_oak", "mega_spruce", "mega_jungle"}) {
            boolean on = "tree_plant".equals(st.activeTool) && t.equals(st.treePlantType);
            chips.child(w(armChip(t.replace('_', ' '), on, b -> {
                st.activateTreePlantTool(t);
                if (onRebuild != null) onRebuild.run();
            })));
        }
        content.child(chips);
        content.child(fullWidthBtn(Text.translatable("gui.panel.biome.reroll").getString(), b -> st.rerollTreeSalt()));

        // ── 절차적 식생 & 디테일 스캐터 (Inline Scatter Studio) ──
        content.child(separator());
        content.child(sectionHeader("🌲 " + Text.translatable("gui.scatter_modal.title").getString()));

        content.child(infoLabel(Text.translatable("gui.panel.world.surface_mask_label").getString()));
        var maskBox = Components.textBox(Sizing.fill(100), scatterSurfaceMask);
        maskBox.onChanged().subscribe(s -> scatterSurfaceMask = s.trim());
        content.child(w(maskBox));

        content.child(buildSliderRow(Text.translatable("gui.panel.world.scatter_density_label").getString(), 5, 100, scatterDensity, "%", v -> scatterDensity = v));

        content.child(infoLabel(Text.translatable("gui.panel.world.scatter_palette_label").getString()));
        for (int i = 0; i < scatterPalette.length; i++) {
            final int idx = i;
            FlowLayout itemRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            itemRow.gap(4);
            itemRow.verticalAlignment(VerticalAlignment.CENTER);
            itemRow.child(Components.label(Text.literal("#" + (idx + 1) + ":")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            var itemBox = Components.textBox(Sizing.expand(), scatterPalette[idx]);
            itemBox.onChanged().subscribe(s -> scatterPalette[idx] = s.trim());
            itemRow.child(w(itemBox));
            var weightBox = Components.textBox(Sizing.fixed(36), String.valueOf(scatterWeights[idx]));
            weightBox.onChanged().subscribe(s -> {
                try { scatterWeights[idx] = Integer.parseInt(s.trim()); } catch (Exception ignored) {}
            });
            itemRow.child(w(weightBox));
            itemRow.child(Components.label(Text.literal("%")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            content.child(itemRow);
        }

        // 스캐터 프리셋
        content.child(halfBtnRow(
            "🌸 " + Text.translatable("gui.panel.world.preset.meadow").getString(), b -> {
                scatterPalette = new String[]{"short_grass", "poppy", "dandelion", "cornflower", "oxeye_daisy"};
                scatterWeights = new int[]{50, 20, 15, 10, 5};
                maskBox.setText("grass_block,dirt,moss_block");
                scatterSurfaceMask = "grass_block,dirt,moss_block";
                if (onRebuild != null) onRebuild.run();
            },
            "🍂 " + Text.translatable("gui.panel.world.preset.forest_floor").getString(), b -> {
                scatterPalette = new String[]{"fern", "large_fern", "red_mushroom", "brown_mushroom", "sweet_berry_bush"};
                scatterWeights = new int[]{40, 20, 15, 15, 10};
                maskBox.setText("podzol,coarse_dirt,dirt");
                scatterSurfaceMask = "podzol,coarse_dirt,dirt";
                if (onRebuild != null) onRebuild.run();
            }
        ));
        content.child(halfBtnRow(
            "🪨 " + Text.translatable("gui.panel.world.preset.rocky").getString(), b -> {
                scatterPalette = new String[]{"stone_button", "cobblestone", "andesite", "gravel", "stone"};
                scatterWeights = new int[]{40, 30, 20, 10, 5};
                maskBox.setText("stone,cobblestone,gravel");
                scatterSurfaceMask = "stone,cobblestone,gravel";
                if (onRebuild != null) onRebuild.run();
            },
            "🏜️ " + Text.translatable("gui.panel.world.preset.desert").getString(), b -> {
                scatterPalette = new String[]{"dead_bush", "cactus", "sandstone_slab", "sand", "smooth_sandstone"};
                scatterWeights = new int[]{50, 25, 15, 5, 5};
                maskBox.setText("sand,red_sand");
                scatterSurfaceMask = "sand,red_sand";
                if (onRebuild != null) onRebuild.run();
            }
        ));

        // 스캐터 실행 버튼
        content.child(fullWidthBtn("🌱 " + Text.translatable("gui.panel.world.btn_scatter_execute").getString(), b -> {
            if (scatterPalette.length == 0) return;
            List<Integer> weights = new ArrayList<>();
            for (int w : scatterWeights) weights.add(w);
            EditCommandHelper.sendScatterCommand(Arrays.asList(scatterPalette), weights, scatterSurfaceMask);
        }));

        // Clentaminator
        content.child(sectionHeader(Text.translatable("gui.panel.clent.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.clent.hint").getString()));
        boolean spraying = "clentaminator".equals(st.activeTool);
        FlowLayout modes = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        modes.gap(3);
        for (String m : new String[]{"terrain", "decorations", "crops", "clear"}) {
            modes.child(w(armChip(Text.translatable("gui.panel.clent.mode." + m).getString(), spraying && m.equals(st.clentMode), b -> {
                boolean same = "clentaminator".equals(st.activeTool) && m.equals(st.clentMode);
                st.deactivateActiveTool();
                if (!same) st.activateClentaminator(m);
                if (onRebuild != null) onRebuild.run();
            })));
        }
        content.child(modes);
        String on = Text.translatable("gui.panel.sym.on").getString(), off = Text.translatable("gui.panel.sym.off").getString();
        switch (st.clentMode) {
            case "terrain" -> {
                FlowLayout grounds = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
                grounds.gap(3);
                for (String g : new String[]{"grass_block", "dirt", "stone", "sand", "gravel", "ocean_floor"}) {
                    grounds.child(w(armChip(Text.translatable("gui.panel.clent.ground." + g).getString(), g.equals(st.clentGround), b -> {
                        st.clentGround = g;
                        if (onRebuild != null) onRebuild.run();
                    })));
                }
                content.child(grounds);
            }
            case "decorations" -> content.child(fullWidthBtn(
                Text.translatable("gui.panel.clent.tall", st.clentTall ? on : off).getString(), b -> {
                    st.clentTall = !st.clentTall;
                    if (onRebuild != null) onRebuild.run();
                }));
            case "crops" -> {
                FlowLayout crops = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
                crops.gap(3);
                for (String c : new String[]{"wheat", "carrots", "potatoes", "beetroots"}) {
                    crops.child(w(armChip(Text.translatable("gui.panel.clent.crop." + c).getString(), c.equals(st.clentCrop), b -> {
                        st.clentCrop = c;
                        if (onRebuild != null) onRebuild.run();
                    })));
                }
                content.child(crops);
                content.child(fullWidthBtn(Text.translatable("gui.panel.clent.grown", st.clentGrown ? on : off).getString(), b -> {
                    st.clentGrown = !st.clentGrown;
                    if (onRebuild != null) onRebuild.run();
                }));
            }
            default -> { }
        }
        content.child(buildSliderRow(Text.translatable("gui.panel.clent.radius").getString(), 1, 16,
            Math.clamp(st.clentRadius, 1, 16), v -> st.clentRadius = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.clent.density").getString(), 5, 100,
            Math.clamp(st.clentDensity, 5, 100), v -> st.clentDensity = v));
    }

    public static void fillBiomeList(FlowLayout list, String query, Runnable onRebuild) {
        list.clearChildren();
        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        EditorState st = EditorState.get();
        String q = query.trim().toLowerCase(Locale.ROOT);
        var ids = mc.world.getRegistryManager().get(RegistryKeys.BIOME).getIds().stream()
            .map(Identifier::toString).sorted().toList();
        int shown = 0;
        for (String id : ids) {
            String name = biomeName(id);
            if (!q.isEmpty() && !id.contains(q) && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
            if (++shown > 80) {
                list.child(infoLabel(Text.translatable("gui.panel.biome.more").getString()));
                break;
            }
            boolean sel = id.equals(st.biomeToolId);
            var btn = fullWidthBtn((sel ? "§e▸ " : "§7• ") + name, b -> {
                st.activateBiomeTool(id, false);
                if (onRebuild != null) onRebuild.run();
            });
            btn.tooltip(Text.literal(id));
            list.child(btn);
        }
        if (shown == 0) list.child(infoLabel(Text.translatable("gui.panel.biome.no_match").getString()));
    }

    public static String biomeName(String id) {
        Identifier i = Identifier.tryParse(id == null ? "" : id);
        if (i == null) return String.valueOf(id);
        String key = "biome." + i.getNamespace() + "." + i.getPath();
        return I18n.hasTranslation(key)
            ? I18n.translate(key) : i.getPath();
    }
}
