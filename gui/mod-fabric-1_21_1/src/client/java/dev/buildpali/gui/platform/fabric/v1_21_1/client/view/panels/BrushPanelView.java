package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.core.Sizing;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliPickerModal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.text.Text;

import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ModernUiKit;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public class BrushPanelView {

    public static final Set<String> INTERACTIVE_BRUSHES = Set.of(
        "sphere", "pattern", "replace", "smooth", "erosion", "raise", "lower", "flatten", "paint", "scatter",
        "splatter", "fill", "cyl", "snow", "gravity", "noise", "layer", "script", "blend", "weld",
        "melt", "roughen", "fluid", "draw", "feature", "snowsmooth", "dilate", "deform", "heightmap", "structure", "recursive", "surface", "catenary", "surfacespline", "sweep", "image", "shatter"
    );

    /** The brushes by what they do, each with the item that stands for it in the picker. */
    static final String[][][] BRUSH_GROUPS = {
        { { "form" }, { "sphere", "stone" }, { "cyl", "stone_brick_wall" },
            { "fill", "dirt" }, { "fluid", "water_bucket" }, { "layer", "snow" }, { "recursive", "chain" }, { "script", "command_block" } },
        { { "sculpt" }, { "smooth", "smooth_stone" }, { "raise", "piston" }, { "lower", "hopper" }, { "flatten", "smooth_stone_slab" },
            { "erosion", "gravel" }, { "dilate", "slime_ball" }, { "melt", "magma_block" }, { "roughen", "cobblestone" },
            { "blend", "mossy_cobblestone" }, { "weld", "anvil" }, { "deform", "clay_ball" }, { "gravity", "sand" },
            { "snowsmooth", "snowball" }, { "shatter", "amethyst_shard" } },
        { { "terrain" }, { "noise", "rooted_dirt" }, { "heightmap", "map" }, { "image", "painting" }, { "surface", "grass_block" },
            { "snow", "snow_block" } },
        { { "paint" }, { "paint", "brush" }, { "replace", "shears" }, { "draw", "feather" } },
        { { "scatter" }, { "scatter", "wheat_seeds" }, { "splatter", "ink_sac" } },
        { { "line" }, { "catenary", "lead" }, { "surfacespline", "rail" }, { "sweep", "string" } },
    };

    private static ItemStack itemIcon(String id) {
        return new ItemStack(Registries.ITEM.get(Identifier.ofVanilla(id)));
    }

    public static Text brushName(String type) {
        return Text.translatable("gui.panel.brush.mode." + (type == null || type.isBlank() ? "sphere" : type));
    }

    /** Opens the brush picker; a pick becomes the brush and arms it. */
    public static void openBrushPicker(Runnable onRebuild) {
        if (!(MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
        List<BuildPaliPickerModal.Group> groups = new ArrayList<>();
        List<BuildPaliPickerModal.Entry> entries = new ArrayList<>();
        for (String[][] g : BRUSH_GROUPS) {
            groups.add(new BuildPaliPickerModal.Group(g[0][0], Text.translatable("gui.picker.brush.group." + g[0][0])));
            // a brush is an action: its line icon (the one the panel shows), not a block that does not say what it does
            for (int i = 1; i < g.length; i++) entries.add(new BuildPaliPickerModal.Entry(g[i][0], brushName(g[i][0]), g[0][0], itemIcon(g[i][1]),
                GuiIconResources.icon16(LeftToolGlobalActionsView.brushIcon(g[i][0]))));
        }
        scr.modals().openPicker("brush", Text.translatable("gui.picker.brush.title"), groups, entries, EditorState.get().brushType,
            id -> pickBrush(id, onRebuild));
    }

    /** {@code type} becomes the brush, armed; it goes first in the recent ones. */
    public static void pickBrush(String type, Runnable onRebuild) {
        EditorState st = EditorState.get();
        st.brushType = type;
        if ("catenary".equals(type) && st.brushAmount < 100) st.brushAmount = 120;
        LeftToolGlobalActionsView.rememberBrushSelection(type);
        BuildPaliPickerModal.remember("brush", type);
        armBrushPaint(st);
        GhostPreviewRenderer.invalidateCache();
        if (onRebuild != null) onRebuild.run();
        // picked from the picker (the palette, a panel): the tools dock shows the brush now on
        else if (MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr) scr.rebuildAllDockTabs();
    }

    /** The brush in use as a dropdown button that opens the picker, then the last few picked as chips. */
    public static void brushChoiceRow(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        var pick = ModernUiKit.dropdownTrigger(
                GuiIconResources.icon16(
                        LeftToolGlobalActionsView.brushIcon(st.brushType)),
                brushName(st.brushType).getString(),
                "brush.picker_open",
                Text.translatable("gui.picker.brush.open_tip"),
                () -> openBrushPicker(onRebuild));
        content.child(w(pick));
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        for (String id : BuildPaliPickerModal.recent("brush")) {
            if (id.equals(st.brushType)) continue;
            var chip = Components.button(brushName(id), b -> pickBrush(id, onRebuild));
            size(chip, Sizing.content(3), Sizing.fixed(18));
            row.child(w(chip));
        }
        if (!row.children().isEmpty()) {
            content.child(row);
        }
    }

    /** 현재 브러시 파라미터를 서버에 바인딩 (C2S configure 패킷). */
    public static void reconfigureBrush(EditorState st) {
        int r = Math.max(1, st.brushRadius);
        int amt = Math.max(1, st.brushAmount);
        String mask = st.brushMask == null ? "" : st.brushMask.trim();
        GuiEditorPackets.configureBrush(st.brushType, brushBlockSpec(st), r, amt, mask);
    }

    /** What the server is sent as the brush's block: the material, or what only that brush takes in its place. */
    public static String brushBlockSpec(EditorState st) {
        String block = st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock;
        // the script brush carries its expression after the pattern: "pattern|expression"
        if ("script".equals(st.brushType)) block = block + "|" + (st.brushScript == null ? "" : st.brushScript);
        // roughen: "add:3:50" (mode, min faces, ratio %); fluid ball: water / lava / drain
        if ("roughen".equals(st.brushType)) block = (st.roughenAdd ? "add" : "remove") + ":" + st.roughenMinFaces + ":" + st.roughenRatio;
        if ("fluid".equals(st.brushType)) block = st.fluidKind == null ? "water" : st.fluidKind;
        // feature brush: the feature id; amount is the density %
        if ("feature".equals(st.brushType)) block = st.featureId == null || st.featureId.isBlank() ? "minecraft:oak" : st.featureId;
        if ("deform".equals(st.brushType)) block = st.deformExpression == null || st.deformExpression.isBlank() ? "y-=0.2" : st.deformExpression;
        if ("structure".equals(st.brushType)) block = st.structureId == null || st.structureId.isBlank() ? "minecraft:igloo" : st.structureId;
        if ("image".equals(st.brushType)) block = st.heightmapImage == null ? "" : st.heightmapImage;
        if ("heightmap".equals(st.brushType)) block = (st.heightmapImage == null ? "" : st.heightmapImage) + "|"
            + (st.heightmapMode == null ? "raise" : st.heightmapMode) + (st.heightmapRotate ? "|rotate" : "");
        return block;
    }

    /** 브러시를 바인딩하고 뷰포트 드래그 페인트 도구를 arm 한다. */
    public static void armBrushPaint(EditorState st) {
        reconfigureBrush(st);
        st.activateBrushPaintTool(st.brushType,
                st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock,
                Math.max(1, st.brushRadius));
    }

    /**
     * The current brush's own options - radius, its amount (depth, density, height...) and what only that brush takes -
     * without choosing a brush. The quick tools show just this under the brush you picked; the studio's brush panel
     * puts the brush choice above it. A change re-binds the brush when it's armed (the server keeps its settings).
     */
    private static String[] familyPresets(String family) {
        return switch (family == null ? "" : family) {
            case "form" -> new String[]{"sphere", "cyl", "pattern", "fill", "fluid"};
            case "sculpt" -> new String[]{"smooth", "raise", "lower", "flatten", "erosion"};
            case "terrain" -> new String[]{"noise", "heightmap", "surface", "snow", "image"};
            case "paint" -> new String[]{"paint", "replace", "draw"};
            case "scatter" -> new String[]{"scatter", "splatter"};
            default -> new String[0];
        };
    }

    public static void buildBrushOptions(FlowLayout content, Runnable onRebuild) {
        buildBrushOptions(content, onRebuild, true);
    }

    public static void buildBrushOptions(FlowLayout content, Runnable onRebuild, boolean includePickerTrigger) {
        EditorState st = EditorState.get();
        if (st.brushType == null || st.brushType.isBlank()) st.brushType = "sphere";
        if (!"sweep".equals(st.brushType)) {
            String family = LeftToolGlobalActionsView.brushFamily(st.brushType);
            String[] presets = familyPresets(family);
            if (presets.length > 0) {
                FlowLayout pRow = iconRow(2);
                for (String p : presets) {
                    pRow.child(w(squareToggleBtn(
                            GuiIconResources.icon16(
                                    LeftToolGlobalActionsView.brushIcon(p)),
                            18, "panel.brush.preset." + p, brushName(p),
                            () -> p.equals(st.brushType),
                            b -> pickBrush(p, onRebuild))));
                }
                content.child(pRow);
            }
            if (includePickerTrigger) {
                var pick = ModernUiKit.dropdownTrigger(
                        GuiIconResources.icon16(
                                LeftToolGlobalActionsView.brushIcon(st.brushType)),
                        brushName(st.brushType).getString(),
                        "brush.picker_open",
                        Text.translatable("gui.picker.brush.open_tip"),
                        () -> openBrushPicker(onRebuild));
                content.child(w(pick));
            }
        }
        content.child(buildSliderRow(Text.translatable("gui.panel.brush.radius").getString(), 1, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.brushRadius(),
                Math.max(1, st.brushRadius), v -> {
                    st.brushRadius = v;
                    if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                }));

        Set<String> amountBrushes = Set.of("raise", "lower", "flatten", "scatter", "splatter", "fill", "cyl", "feature", "snowsmooth", "heightmap", "shatter", "noise");
        boolean usesAmount = amountBrushes.contains(st.brushType);
        if ("catenary".equals(st.brushType)) {
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.slack").getString(),
                    100, 300, Math.clamp(st.brushAmount, 100, 300), v -> {
                        st.brushAmount = v;
                        if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                    }));
        }
        if (usesAmount) {
            boolean isDensity = "scatter".equals(st.brushType) || "splatter".equals(st.brushType) || "feature".equals(st.brushType);
            String amountKey = isDensity ? "gui.panel.brush.density"
                    : "flatten".equals(st.brushType) || "fill".equals(st.brushType) ? "gui.panel.brush.depth"
                    : "cyl".equals(st.brushType) || "heightmap".equals(st.brushType) || "noise".equals(st.brushType) ? "gui.panel.brush.height"
                    : "snowsmooth".equals(st.brushType) ? "gui.panel.brush.iterations"
                    : "shatter".equals(st.brushType) ? "gui.panel.brush.pieces"
                    : "gui.panel.brush.amount";
            // the server's ranges (EditorBrushActionDispatcher.makeBrush): shatter 2-64 pieces, cylinder height 64
            boolean shatter = "shatter".equals(st.brushType);
            int amountMin = shatter ? 2 : 1;
            int amountMax = isDensity ? 100 : "cyl".equals(st.brushType) || shatter ? 64 : "snowsmooth".equals(st.brushType) ? 10 : 20;
            content.child(buildSliderRow(Text.translatable(amountKey).getString(),
                    amountMin, amountMax, Math.max(amountMin, st.brushAmount), v -> {
                        st.brushAmount = v;
                        if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                    }));
        }

        ModeSpecificBrushParamView.buildModeSpecificParams(content, st, onRebuild);
        SymmetryToolPanelView.buildSymmetrySection(content, onRebuild);
    }
}
