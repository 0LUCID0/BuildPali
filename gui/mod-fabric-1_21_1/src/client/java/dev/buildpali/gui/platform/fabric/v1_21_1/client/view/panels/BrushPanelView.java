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

public class BrushPanelView {

    public static final Set<String> INTERACTIVE_BRUSHES = Set.of(
        "sphere", "pattern", "replace", "smooth", "erosion", "raise", "lower", "flatten", "paint", "scatter",
        "splatter", "fill", "cyl", "snow", "gravity", "noise", "layer", "script", "blend", "weld",
        "melt", "roughen", "fluid", "draw", "feature", "snowsmooth", "dilate", "deform", "heightmap", "structure", "recursive", "surface", "catenary", "surfacespline", "sweep", "image", "shatter"
    );

    /** The brushes by what they do, each with the item that stands for it in the picker. */
    private static final String[][][] BRUSH_GROUPS = {
        { { "form" }, { "sphere", "stone" }, { "cyl", "stone_brick_wall" }, { "pattern", "white_glazed_terracotta" },
            { "fill", "dirt" }, { "fluid", "water_bucket" }, { "layer", "snow" }, { "recursive", "chain" }, { "script", "command_block" } },
        { { "sculpt" }, { "smooth", "smooth_stone" }, { "raise", "piston" }, { "lower", "hopper" }, { "flatten", "smooth_stone_slab" },
            { "erosion", "gravel" }, { "dilate", "slime_ball" }, { "melt", "magma_block" }, { "roughen", "cobblestone" },
            { "blend", "mossy_cobblestone" }, { "weld", "anvil" }, { "deform", "clay_ball" }, { "gravity", "sand" },
            { "snowsmooth", "snowball" }, { "shatter", "amethyst_shard" } },
        { { "terrain" }, { "noise", "rooted_dirt" }, { "heightmap", "map" }, { "image", "painting" }, { "surface", "grass_block" },
            { "snow", "snow_block" } },
        { { "paint" }, { "paint", "brush" }, { "replace", "shears" }, { "draw", "feather" } },
        { { "scatter" }, { "scatter", "wheat_seeds" }, { "splatter", "ink_sac" }, { "feature", "oak_sapling" },
            { "structure", "structure_block" } },
        { { "line" }, { "catenary", "lead" }, { "surfacespline", "rail" }, { "sweep", "string" } },
    };

    private static net.minecraft.item.ItemStack itemIcon(String id) {
        return new net.minecraft.item.ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.ofVanilla(id)));
    }

    public static Text brushName(String type) {
        return Text.translatable("gui.panel.brush.mode." + (type == null || type.isBlank() ? "sphere" : type));
    }

    /** Opens the brush picker; a pick becomes the brush and arms it. */
    public static void openBrushPicker(Runnable onRebuild) {
        if (!(net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
        List<BuildPaliPickerModal.Group> groups = new ArrayList<>();
        List<BuildPaliPickerModal.Entry> entries = new ArrayList<>();
        for (String[][] g : BRUSH_GROUPS) {
            groups.add(new BuildPaliPickerModal.Group(g[0][0], Text.translatable("gui.picker.brush.group." + g[0][0])));
            for (int i = 1; i < g.length; i++) entries.add(new BuildPaliPickerModal.Entry(g[i][0], brushName(g[i][0]), g[0][0], itemIcon(g[i][1])));
        }
        scr.modals().openPicker("brush", Text.translatable("gui.picker.brush.title"), groups, entries, EditorState.get().brushType,
            id -> pickBrush(id, onRebuild));
    }

    /** {@code type} becomes the brush, armed; it goes first in the recent ones. */
    public static void pickBrush(String type, Runnable onRebuild) {
        EditorState st = EditorState.get();
        st.brushType = type;
        if ("catenary".equals(type) && st.brushAmount < 100) st.brushAmount = 120;
        BuildPaliPickerModal.remember("brush", type);
        armBrushPaint(st);
        GhostPreviewRenderer.invalidateCache();
        if (onRebuild != null) onRebuild.run();
    }

    /** The brush in use as a button that opens the picker ("Sphere v"), then the last few picked as chips. */
    public static void brushChoiceRow(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        var pick = Components.button(Text.literal(brushName(st.brushType).getString() + " \u25BE"), b -> openBrushPicker(onRebuild));
        w(pick).id("brush.picker_open");
        size(pick, Sizing.content(4), Sizing.fixed(18));
        tooltip(pick, Text.translatable("gui.picker.brush.open_tip"));
        row.child(w(pick));
        for (String id : BuildPaliPickerModal.recent("brush")) {
            if (id.equals(st.brushType)) continue;
            var chip = Components.button(brushName(id), b -> pickBrush(id, onRebuild));
            size(chip, Sizing.content(3), Sizing.fixed(18));
            row.child(w(chip));
        }
        content.child(row);
    }

    /** 현재 브러시 파라미터를 서버에 바인딩 (C2S configure 패킷). */
    public static void reconfigureBrush(EditorState st) {
        int r = Math.max(1, st.brushRadius);
        int amt = Math.max(1, st.brushAmount);
        String block = st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock;
        String mask = st.brushMask == null ? "" : st.brushMask.trim();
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
        GuiEditorPackets.configureBrush(st.brushType, block, r, amt, mask);
    }

    /** 브러시를 바인딩하고 뷰포트 드래그 페인트 도구를 arm 한다. */
    public static void armBrushPaint(EditorState st) {
        reconfigureBrush(st);
        st.activateBrushPaintTool(st.brushType,
                st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock,
                Math.max(1, st.brushRadius));
    }

    public static void buildBrushView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        if (st.brushType == null || st.brushType.isBlank()) st.brushType = "sphere";

        content.child(infoLabel(Text.translatable("gui.panel.brush.type").getString()));
        String[] modeKeys = { "sphere", "pattern", "replace", "smooth", "erosion", "raise", "lower",
                              "flatten", "paint", "scatter", "splatter", "fill", "cyl", "snow", "gravity", "noise", "layer", "script", "blend", "weld",
                              "melt", "roughen", "fluid", "draw", "feature", "snowsmooth", "dilate", "deform", "heightmap", "structure", "recursive", "surface", "catenary", "surfacespline", "sweep", "image", "shatter" };
        String[] modeLabels = {
            Text.translatable("gui.panel.brush.mode.sphere").getString(),
            Text.translatable("gui.panel.brush.mode.pattern").getString(),
            Text.translatable("gui.panel.brush.mode.replace").getString(),
            Text.translatable("gui.panel.brush.mode.smooth").getString(),
            Text.translatable("gui.panel.brush.mode.erosion").getString(),
            Text.translatable("gui.panel.brush.mode.raise").getString(),
            Text.translatable("gui.panel.brush.mode.lower").getString(),
            Text.translatable("gui.panel.brush.mode.flatten").getString(),
            Text.translatable("gui.panel.brush.mode.paint").getString(),
            Text.translatable("gui.panel.brush.mode.scatter").getString(),
            Text.translatable("gui.panel.brush.mode.splatter").getString(),
            Text.translatable("gui.panel.brush.mode.fill").getString(),
            Text.translatable("gui.panel.brush.mode.cyl").getString(),
            Text.translatable("gui.panel.brush.mode.snow").getString(),
            Text.translatable("gui.panel.brush.mode.gravity").getString(),
            Text.translatable("gui.panel.brush.mode.noise").getString(),
            Text.translatable("gui.panel.brush.mode.layer").getString(),
            Text.translatable("gui.panel.brush.mode.script").getString(),
            Text.translatable("gui.panel.brush.mode.blend").getString(),
            Text.translatable("gui.panel.brush.mode.weld").getString(),
            Text.translatable("gui.panel.brush.mode.melt").getString(),
            Text.translatable("gui.panel.brush.mode.roughen").getString(),
            Text.translatable("gui.panel.brush.mode.fluid").getString(),
            Text.translatable("gui.panel.brush.mode.draw").getString(),
            Text.translatable("gui.panel.brush.mode.feature").getString(),
            Text.translatable("gui.panel.brush.mode.snowsmooth").getString(),
            Text.translatable("gui.panel.brush.mode.dilate").getString(),
            Text.translatable("gui.panel.brush.mode.deform").getString(),
            Text.translatable("gui.panel.brush.mode.heightmap").getString(),
            Text.translatable("gui.panel.brush.mode.structure").getString(),
            Text.translatable("gui.panel.brush.mode.recursive").getString(),
            Text.translatable("gui.panel.brush.mode.surface").getString(),
            Text.translatable("gui.panel.brush.mode.catenary").getString(),
            Text.translatable("gui.panel.brush.mode.surfacespline").getString(),
            Text.translatable("gui.panel.brush.mode.sweep").getString(),
            Text.translatable("gui.panel.brush.mode.image").getString(),
            Text.translatable("gui.panel.brush.mode.shatter").getString()
        };
        // 주요 5대 브러시 퀵 칩
        String[] quickKeys = { "sphere", "smooth", "noise", "erosion", "replace" };
        String[] quickLabels = {
            Text.translatable("gui.panel.brush.mode.sphere").getString(),
            Text.translatable("gui.panel.brush.mode.smooth").getString(),
            Text.translatable("gui.panel.brush.mode.noise").getString(),
            Text.translatable("gui.panel.brush.mode.erosion").getString(),
            Text.translatable("gui.panel.brush.mode.replace").getString()
        };
        content.child(optionChips(quickLabels, i -> {
            st.brushType = quickKeys[i];
            if ("left_brush".equals(st.activeTool)) st.deactivateActiveTool();
            EditorState.get().showToast(Text.translatable("gui.panel.brush.toast", st.brushType).getString(), false);
            if (onRebuild != null) onRebuild.run();
        }));

        // 전체 37종 모드 드롭다운 셀렉터
        int currentModeIdx = 0;
        for (int i = 0; i < modeKeys.length; i++) {
            if (modeKeys[i].equals(st.brushType)) {
                currentModeIdx = i;
                break;
            }
        }
        content.child(buildDropdown(modeLabels, currentModeIdx, i -> {
            st.brushType = modeKeys[Math.min(i, modeKeys.length - 1)];
            if ("catenary".equals(st.brushType) && st.brushAmount < 100) st.brushAmount = 120;
            if ("left_brush".equals(st.activeTool)) st.deactivateActiveTool();
            EditorState.get().showToast(Text.translatable("gui.panel.brush.toast", st.brushType).getString(), false);
            if (onRebuild != null) onRebuild.run();
        }));
        buildBrushOptions(content, onRebuild);

        boolean armed = "left_brush".equals(st.activeTool);
        content.child(fullWidthBtn(
                Text.translatable(armed ? "gui.panel.shape.paint_on" : "gui.panel.shape.paint_off").getString(),
                b -> {
                    if ("left_brush".equals(st.activeTool)) st.deactivateActiveTool();
                    else armBrushPaint(st);
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                }));
        symmetrySection(content, onRebuild);
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD)));
    }

    /**
     * The current brush's own options - radius, its amount (depth, density, height...) and what only that brush takes -
     * without choosing a brush. The quick tools show just this under the brush you picked; the studio's brush panel
     * puts the brush choice above it. A change re-binds the brush when it's armed (the server keeps its settings).
     */
    public static void buildBrushOptions(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        if (st.brushType == null || st.brushType.isBlank()) st.brushType = "sphere";
        content.child(buildSliderRow(Text.translatable("gui.panel.brush.radius").getString(), 1, 20,
                Math.max(1, st.brushRadius), v -> {
                    st.brushRadius = v;
                    if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                }));

        Set<String> amountBrushes = Set.of("raise", "lower", "flatten", "scatter", "splatter", "fill", "cyl", "feature", "snowsmooth", "heightmap", "shatter");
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
                    : "cyl".equals(st.brushType) || "heightmap".equals(st.brushType) ? "gui.panel.brush.height"
                    : "snowsmooth".equals(st.brushType) ? "gui.panel.brush.iterations"
                    : "shatter".equals(st.brushType) ? "gui.panel.brush.pieces"
                    : "gui.panel.brush.amount";
            int amountMax = isDensity ? 100 : "cyl".equals(st.brushType) ? 64 : "snowsmooth".equals(st.brushType) ? 10 : 20;
            content.child(buildSliderRow(Text.translatable(amountKey).getString(),
                    1, amountMax, Math.max(1, st.brushAmount), v -> {
                        st.brushAmount = v;
                        if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                    }));
        }

        ModeSpecificBrushParamView.buildModeSpecificParams(content, st, onRebuild);
    }

    public static void textSection(FlowLayout content, Runnable onRebuild) {
        TextToolPanelView.buildTextSection(content, onRebuild);
    }

    public static void pathSection(FlowLayout content, Runnable onRebuild) {
        PathToolPanelView.buildPathSection(content, onRebuild);
    }

    public static void symmetrySection(FlowLayout content, Runnable onRebuild) {
        SymmetryToolPanelView.buildSymmetrySection(content, onRebuild);
    }
}
