package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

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
        String placeholder = Text.translatable("gui.panel.palette.search").getString();
        var search = Components.textBox(Sizing.fill(100), paletteQuery);
        search.setSuggestion(paletteQuery.isEmpty() ? placeholder : null);
        content.child(w(search));
        FlowLayout grid = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        grid.gap(2);
        content.child(grid);
        fillPalette(grid, active);
        search.onChanged().subscribe(t -> {
            paletteQuery = t == null ? "" : t;
            search.setSuggestion(paletteQuery.isEmpty() ? placeholder : null);
            fillPalette(grid, active);
        });
    }

    private static void fillPalette(FlowLayout grid, LabelComponent active) {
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
            icon.tooltip(Text.literal(name + " §8" + id));
            icon.mouseDown().subscribe((mx, my, btn) -> {
                pickBlock(blockId);
                active.text(Text.translatable("gui.panel.palette.active", blockId));
                return true;
            });
            grid.child(icon);
        }
        if (shown == 0) grid.child(Components.label(Text.translatable("gui.panel.palette.no_match")));
    }

    public static void pickBlock(String blockId) {
        EditorState st = EditorState.get();
        st.brushBlock = blockId;
        st.shapePreviewMaterial = blockId;
        if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
        GhostPreviewRenderer.invalidateCache();
        st.showToast(Text.translatable("gui.panel.palette.picked", blockId).getString(), false);
    }

    public static void buildCreativeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.creative.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.creative.desc").getString()));
    }

    // ── Gradient Builder ──
    private static String gradientStartBlock = "minecraft:stone";
    private static String gradientEndBlock = "minecraft:deepslate";
    private static String gradientAxis = "y";
    private static int gradientSteps = 5;
    private static String[] multiStops = {"deepslate_tiles", "deepslate", "tuff", "stone", "smooth_stone"};
    private static boolean multiGradientDither = true;

    /**
     * The builder's blocks from start to end, the steps between picked by texture colour (as Axiom's
     * Gradient Helper does); ids that aren't blocks go as typed and the server says what's wrong.
     */
    private static List<String> builderStops() {
        net.minecraft.block.Block a = blockOf(gradientStartBlock), b = blockOf(gradientEndBlock);
        List<String> out = new ArrayList<>();
        if (a == null || b == null) {
            out.add(gradientStartBlock);
            out.add(gradientEndBlock);
            return out;
        }
        for (net.minecraft.block.Block blk : GradientBuilder.buildGradient(a, b, gradientSteps, null).blocks) {
            out.add(Registries.BLOCK.getId(blk).toString());
        }
        return out;
    }

    private static net.minecraft.block.Block blockOf(String id) {
        Identifier key = Identifier.tryParse(id == null ? "" : id.trim());
        return key != null && Registries.BLOCK.containsId(key) ? Registries.BLOCK.get(key) : null;
    }

    public static void buildGradientView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.gradient.header").getString()));
        content.child(fullWidthBtn("🌈 " + Text.translatable("gui.multi_gradient_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openMultiGradientModal();
        }));
        content.child(infoLabel(Text.translatable("gui.panel.gradient.desc").getString()));

        FlowLayout startRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        startRow.gap(4);
        startRow.verticalAlignment(VerticalAlignment.CENTER);
        startRow.child(Components.label(Text.translatable("gui.panel.gradient.start_label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var startBox = Components.textBox(Sizing.expand(), gradientStartBlock);
        startBox.onChanged().subscribe(s -> gradientStartBlock = s.trim());
        startRow.child(w(startBox));
        content.child(startRow);

        FlowLayout endRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        endRow.gap(4);
        endRow.verticalAlignment(VerticalAlignment.CENTER);
        endRow.child(Components.label(Text.translatable("gui.panel.gradient.end_label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var endBox = Components.textBox(Sizing.expand(), gradientEndBlock);
        endBox.onChanged().subscribe(s -> gradientEndBlock = s.trim());
        endRow.child(w(endBox));
        content.child(endRow);

        content.child(infoLabel(Text.translatable("gui.panel.gradient.axis_label").getString()));
        String[] axes = {
            Text.translatable("gui.multi_gradient.axis.y").getString(),
            Text.translatable("gui.multi_gradient.axis.x").getString(),
            Text.translatable("gui.multi_gradient.axis.z").getString()};
        content.child(optionChips(axes, idx -> {
            gradientAxis = switch (idx) { case 1 -> "x"; case 2 -> "z"; default -> "y"; };
        }));

        content.child(buildSliderRow(Text.translatable("gui.panel.gradient.steps").getString(), 2, 16, gradientSteps, v -> gradientSteps = v));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.gradient.presets_header").getString()));
        content.child(halfBtnRow(
            "Stone ➔ Deepslate", b -> {
                startBox.setText("minecraft:stone");
                endBox.setText("minecraft:deepslate");
                gradientStartBlock = "minecraft:stone";
                gradientEndBlock = "minecraft:deepslate";
            },
            "Sand ➔ Terracotta", b -> {
                startBox.setText("minecraft:sand");
                endBox.setText("minecraft:orange_terracotta");
                gradientStartBlock = "minecraft:sand";
                gradientEndBlock = "minecraft:orange_terracotta";
            }
        ));
        content.child(halfBtnRow(
            "Dirt ➔ Moss", b -> {
                startBox.setText("minecraft:dirt");
                endBox.setText("minecraft:moss_block");
                gradientStartBlock = "minecraft:dirt";
                gradientEndBlock = "minecraft:moss_block";
            },
            "Prismarine ➔ Dark", b -> {
                startBox.setText("minecraft:prismarine");
                endBox.setText("minecraft:dark_prismarine");
                gradientStartBlock = "minecraft:prismarine";
                gradientEndBlock = "minecraft:dark_prismarine";
            }
        ));

        content.child(separator());
        content.child(halfBtnRow(
            Text.translatable("gui.panel.gradient.apply_btn").getString(),
                b -> EditCommandHelper.sendGradientCommand(gradientAxis, builderStops(), false, false),
            Text.translatable("gui.panel.gradient.set_pattern_btn").getString(),
                b -> EditCommandHelper.sendGradientCommand(gradientAxis, builderStops(), false, true)
        ));

        // Inline Multi-Stop Ramp
        content.child(separator());
        content.child(sectionHeader("🌈 " + Text.translatable("gui.multi_gradient_modal.title").getString()));

        FlowLayout previewBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        previewBar.surface((context, component) -> {
            int x = component.x(), y = component.y(), w = component.width(), h = component.height();
            int segW = Math.max(1, w / 5);
            for (int i = 0; i < 5; i++) {
                int startX = x + i * segW;
                int endX = (i == 4) ? x + w : startX + segW;
                context.fill(startX, y, endX, y + h, BlockColorHelper.getColor(multiStops[i]));
            }
            context.fill(x, y, x + w, y + 1, 0xFF555566);
            context.fill(x, y + h - 1, x + w, y + h, 0xFF555566);
        });
        content.child(previewBar);

        for (int i = 0; i < 5; i++) {
            final int stopIdx = i;
            FlowLayout stopRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            stopRow.gap(4);
            stopRow.verticalAlignment(VerticalAlignment.CENTER);
            stopRow.child(Components.label(GuiText.tr("gui.panel.palette.stop_n", stopIdx + 1)).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            var stopBox = Components.textBox(Sizing.expand(), multiStops[stopIdx]);
            stopBox.onChanged().subscribe(s -> multiStops[stopIdx] = s.trim());
            stopRow.child(w(stopBox));
            content.child(stopRow);
        }

        content.child(halfBtnRow(
            "🏰 " + Text.translatable("gui.panel.palette.preset.castle").getString(), b -> {
                multiStops[0] = "deepslate_tiles"; multiStops[1] = "deepslate";
                multiStops[2] = "tuff"; multiStops[3] = "stone"; multiStops[4] = "smooth_stone";
                if (onRebuild != null) onRebuild.run();
            },
            "🔥 " + Text.translatable("gui.panel.palette.preset.nether").getString(), b -> {
                multiStops[0] = "blackstone"; multiStops[1] = "polished_blackstone";
                multiStops[2] = "basalt"; multiStops[3] = "netherrack"; multiStops[4] = "magma_block";
                if (onRebuild != null) onRebuild.run();
            }
        ));
        content.child(halfBtnRow(
            "🏜️ " + Text.translatable("gui.panel.palette.preset.desert").getString(), b -> {
                multiStops[0] = "terracotta"; multiStops[1] = "red_sandstone";
                multiStops[2] = "sandstone"; multiStops[3] = "smooth_sandstone"; multiStops[4] = "sand";
                if (onRebuild != null) onRebuild.run();
            },
            "🌲 " + Text.translatable("gui.panel.palette.preset.cliff").getString(), b -> {
                multiStops[0] = "rooted_dirt"; multiStops[1] = "coarse_dirt";
                multiStops[2] = "dirt"; multiStops[3] = "moss_block"; multiStops[4] = "grass_block";
                if (onRebuild != null) onRebuild.run();
            }
        ));

        content.child(halfBtnRow(
            (multiGradientDither ? "■ " : "□ ") + Text.translatable("gui.panel.palette.dither").getString(), b -> {
                multiGradientDither = !multiGradientDither;
                if (onRebuild != null) onRebuild.run();
            },
            "🚀 " + Text.translatable("gui.panel.palette.apply_gradient").getString(), b -> {
                EditCommandHelper.sendGradientCommand(gradientAxis, java.util.Arrays.asList(multiStops), multiGradientDither, false);
            }
        ));
    }

    // ── Color Filter ──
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

    // ── Property Filter ──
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
                CommandBuilder.sendGlobalMaskCommand("[" + activePropertyFilter + "]");
                EditorState.get().showToast(Text.translatable("gui.toast.mask_set", "[" + activePropertyFilter + "]").getString(), false);
            },
            Text.translatable("gui.panel.prop_filter.invert_mask").getString(), b -> {
                CommandBuilder.sendGlobalMaskCommand("![" + activePropertyFilter + "]");
                EditorState.get().showToast(Text.translatable("gui.toast.mask_set", "![" + activePropertyFilter + "]").getString(), false);
            }
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.prop_filter.clear_mask").getString(), b -> {
            CommandBuilder.sendGlobalMaskCommand("");
            EditorState.get().showToast(Text.translatable("gui.toast.mask_cleared").getString(), false);
        }));
    }

    // ── Custom Collection ──
    private static final List<String> FAVORITE_BLOCKS = new ArrayList<>(List.of(
        "minecraft:stone", "minecraft:stone_bricks", "minecraft:deepslate_tiles", "minecraft:smooth_quartz",
        "minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:cherry_planks", "minecraft:dark_oak_stairs",
        "minecraft:glass", "minecraft:iron_bars", "minecraft:lantern", "minecraft:sea_lantern",
        "minecraft:moss_block", "minecraft:glowstone", "minecraft:terracotta", "minecraft:obsidian"
    ));

    public static void buildCustomCollectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.fav.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.fav.desc").getString()));

        content.child(fullWidthBtn(Text.translatable("gui.panel.fav.add_target").getString(), b -> {
            BlockPos target = CommandContextHelper.getCrosshairTarget();
            var mc = MinecraftClient.getInstance();
            if (mc.world != null && target != null) {
                var state = mc.world.getBlockState(target);
                String id = Registries.BLOCK.getId(state.getBlock()).toString();
                if (!FAVORITE_BLOCKS.contains(id)) {
                    FAVORITE_BLOCKS.add(0, id);
                    if (FAVORITE_BLOCKS.size() > 32) FAVORITE_BLOCKS.remove(FAVORITE_BLOCKS.size() - 1);
                    EditorState.get().showToast(Text.translatable("gui.toast.fav_added", id).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                }
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.fav.grid_header").getString()));

        for (int i = 0; i < FAVORITE_BLOCKS.size(); i += 2) {
            final String b1 = FAVORITE_BLOCKS.get(i);
            final String b2 = (i + 1 < FAVORITE_BLOCKS.size()) ? FAVORITE_BLOCKS.get(i + 1) : null;
            String name1 = b1.replace("minecraft:", "");
            if (b2 != null) {
                String name2 = b2.replace("minecraft:", "");
                content.child(halfBtnRow(
                    name1, btn -> {
                        pickBlock(b1);
                    },
                    name2, btn -> {
                        pickBlock(b2);
                    }
                ));
            } else {
                content.child(fullWidthBtn(name1, btn -> {
                    pickBlock(b1);
                }));
            }
        }
    }

    // ── Palette Manager ──
    public record PalettePreset(String name, String formula, String desc) {}
    private static final List<PalettePreset> PALETTE_PRESETS = List.of(
        new PalettePreset("🏰 Medieval", "50%stone_bricks,30%cobblestone,20%mossy_stone_bricks", "Castles & ruins"),
        new PalettePreset("🏢 Modern", "60%white_concrete,25%light_gray_concrete,15%gray_concrete", "Clean architecture"),
        new PalettePreset("🌋 Nether", "50%blackstone,30%polished_blackstone,20%crimson_planks", "Dark fortresses"),
        new PalettePreset("🌿 Overgrowth", "40%moss_block,30%mossy_cobblestone,30%rooted_dirt", "Ancient overgrown temples"),
        new PalettePreset("🏜 Desert", "50%sandstone,30%smooth_sandstone,20%cut_sandstone", "Desert shrines"),
        new PalettePreset("🌆 Cyberpunk", "40%black_concrete,25%cyan_terracotta,20%sea_lantern,15%magenta_concrete", "Neon cities")
    );

    public static void buildPaletteManagerView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.palettes.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.palettes.desc").getString()));

        for (PalettePreset p : PALETTE_PRESETS) {
            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);

            card.child(Components.label(Text.literal("§6" + p.name() + " §8- " + p.desc())));
            card.child(Components.label(Text.literal("§7" + p.formula())));

            FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            btnRow.gap(2);
            var fillBtn = Components.button(Text.translatable("gui.panel.palettes.fill"), b -> {
                EditCommandHelper.sendSetCommand(p.formula());
                EditorState.get().showToast(Text.translatable("gui.toast.palette_applied", p.name()).getString(), false);
            });
            size(fillBtn, Sizing.expand(50), Sizing.fixed(18));
            var brushBtn = Components.button(Text.translatable("gui.panel.palettes.brush"), b -> {
                pickBlock(p.formula());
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
