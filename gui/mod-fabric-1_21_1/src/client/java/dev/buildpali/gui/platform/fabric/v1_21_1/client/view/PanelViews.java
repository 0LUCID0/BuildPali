package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import java.util.function.IntConsumer;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;
import io.wispforest.owo.ui.component.ButtonComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternDistributionBarComponent;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * AXIOM 스타일 통합 순수 패널 뷰 레지스트리 (PanelViews)
 *
 * <p>왼쪽 도구 도크는 AXIOM과 동일한 모델로 동작한다:
 * <b>도구(Tools)</b>는 도구의 종류만 고르고, <b>도구 옵션(Options)</b>은 선택된
 * 그 도구의 세부 파라미터만 결정한다. 모든 명령어를 버튼으로 나열하지 않는다.</p>
 */
public class PanelViews {

    public static BPPanelView getPanelView(DockablePanel.PanelType type) {
        if (type == null) return (c, m, r) -> c.child(infoLabel(Text.translatable("gui.panel.no_panel").getString()));
        return switch (type) {
            case AI          -> PanelViews::buildAiView;
            case TERRAIN     -> PanelViews::buildTerrainView;
            case IO          -> PanelViews::buildIoView;
            case SELECTION   -> PanelViews::buildSelectionView;
            case SHAPE       -> PanelViews::buildShapeView;
            case BRUSH       -> PanelViews::buildBrushView;
            case NBT_EDITOR, PROPERTIES -> PanelViews::buildNbtView;
            case HISTORY     -> PanelViews::buildHistoryView;
            case CLIPBOARD   -> PanelViews::buildClipboardView;
            case OPERATIONS  -> PanelViews::buildOperationsView;
            case PATTERN     -> PanelViews::buildPatternView;
            case MASK        -> PanelViews::buildMaskView;
            case REGION_INFO -> PanelViews::buildRegionInfoView;
            case WORLD       -> PanelViews::buildWorldView;
            case BIOME       -> PanelViews::buildBiomeView;
            case CREATIVE, INVENTORY -> PanelViews::buildPaletteView;
            default          -> (c, m, r) -> c.child(infoLabel(Text.translatable("gui.panel.loaded", type.getDisplayName()).getString()));
        };
    }

    /** 왼쪽 도구 도크: '도구 종류 선택 -> 그 도구의 세부 옵션'. (AXIOM 모델) */
    public static void buildLeftToolView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BuildPaliOwoMainScreen.LeftToolMenu menu = mainScreen != null ? mainScreen.getLeftToolMenu() : BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE;

        // AXIOM 스타일: 인터랙티브 도구 원클릭 arm 스트립 (뷰포트에서 클릭·드래그로 즉시 적용)
        content.child(sectionHeader(Text.translatable("gui.panel.quick_tools_header").getString()));
        content.child(quickToolStrip(onRebuild));

        content.child(sectionHeader(Text.translatable("gui.panel.tool_palette_header").getString()));

        // 4x2 정사각형 아이콘 그리드 (AXIOM 스타일 도구 팔레트)
        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        row1.gap(2);
        row1.padding(Insets.of(1, 1, 1, 1));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, Text.translatable("gui.panel.tool.edit").getString(), GuiIconResources.SETBLOCK,
                Text.translatable("gui.panel.tool.edit.tip").getString())));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT, Text.translatable("gui.panel.tool.brush").getString(), GuiIconResources.BRUSH,
                Text.translatable("gui.panel.tool.brush.tip").getString())));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP, Text.translatable("gui.panel.tool.shape").getString(), GuiIconResources.icon("cube"),
                Text.translatable("gui.panel.tool.shape.tip").getString())));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.GENERATE, Text.translatable("gui.panel.tool.generate").getString(), GuiIconResources.icon("action_generated"),
                Text.translatable("gui.panel.tool.generate.tip").getString())));
        content.child(row1);

        FlowLayout row2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        row2.gap(2);
        row2.padding(Insets.of(1, 1, 1, 1));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, Text.translatable("gui.panel.tool.selection").getString(), GuiIconResources.icon("selection_box"),
                Text.translatable("gui.panel.tool.selection.tip").getString())));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.MATERIAL_PAINT, Text.translatable("gui.panel.tool.pattern").getString(), GuiIconResources.MATERIAL,
                Text.translatable("gui.panel.tool.pattern.tip").getString())));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.MASK, Text.translatable("gui.panel.tool.mask").getString(), GuiIconResources.icon("air_mask"),
                Text.translatable("gui.panel.tool.mask.tip").getString())));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.TERRAIN, Text.translatable("gui.panel.tool.terrain").getString(), GuiIconResources.WORLD,
                Text.translatable("gui.panel.tool.terrain.tip").getString())));
        content.child(row2);

        // 현재 활성 도구 설명 바
        content.child(activeToolBadge(menu));

        content.child(sectionHeader(Text.translatable("gui.panel.tool_options_header").getString()));
        switch (menu) {
            case BRUSH_SCULPT -> buildBrushView(content, mainScreen, onRebuild);
            case SHAPE_STAMP -> buildShapeView(content, mainScreen, onRebuild);
            case MATERIAL_PAINT -> buildPatternView(content, mainScreen, onRebuild);
            case GENERATE -> buildGenerateView(content, mainScreen, onRebuild);
            case SELECTION -> buildSelectionView(content, mainScreen, onRebuild);
            case MASK -> buildMaskView(content, mainScreen, onRebuild);
            case TERRAIN -> buildTerrainView(content, mainScreen, onRebuild);
            case EDIT_CORE -> buildOperationsView(content, mainScreen, onRebuild);
            default -> buildOperationsView(content, mainScreen, onRebuild);
        }
    }

    private static FlowLayout activeToolBadge(BuildPaliOwoMainScreen.LeftToolMenu menu) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(2, 4, 3, 4));
        Text text = switch (menu) {
            case EDIT_CORE -> Text.translatable("gui.panel.badge.edit");
            case BRUSH_SCULPT -> Text.translatable("gui.panel.badge.brush");
            case SHAPE_STAMP -> Text.translatable("gui.panel.badge.shape");
            case GENERATE -> Text.translatable("gui.panel.badge.generate");
            case SELECTION -> Text.translatable("gui.panel.badge.selection");
            case MATERIAL_PAINT -> Text.translatable("gui.panel.badge.pattern");
            case MASK -> Text.translatable("gui.panel.badge.mask");
            case TERRAIN -> Text.translatable("gui.panel.badge.terrain");
        };
        var label = Components.label(text);
        label.shadow(false);
        row.child(w(label));
        return row;
    }

    private static ButtonComponent squareToolButton(
            BuildPaliOwoMainScreen mainScreen,
            BuildPaliOwoMainScreen.LeftToolMenu active, Runnable onRebuild,
            BuildPaliOwoMainScreen.LeftToolMenu menu, String label,
            Identifier icon, String tooltipText) {
        boolean sel = menu == active;
        var btn = Components.button(Text.empty(), b -> {
            if (mainScreen != null) mainScreen.selectLeftToolMenu(menu);
            if (onRebuild != null) onRebuild.run();
        });
        size(btn, Sizing.fixed(26), Sizing.fixed(26));

        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg = sel ? 0xFF1D4ED8 : (button.isHovered() ? 0xFF35353C : 0xFF222226);
            int border = sel ? 0xFF60A5FA : (button.isHovered() ? 0xFF4B4B55 : 0xFF2E2E34);

            // 외곽 테두리 및 내부 배경
            context.fill(x, y, x + w, y + h, border);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            // 선택 상태 하단 액센트 바
            if (sel) {
                context.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0xFF93C5FD);
            }

            // 14x14 아이콘 중앙 정렬 렌더링
            if (icon != null) {
                int iconX = x + (w - 14) / 2;
                int iconY = y + (h - 14) / 2 - (sel ? 1 : 0);
                context.drawTexture(icon, iconX, iconY, 0, 0, 14, 14, 16, 16);
            }
        });

        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, Text.literal(tooltipText != null ? tooltipText : label));
        return btn;
    }

    /** AXIOM 스타일 인터랙티브 도구 원클릭 arm 스트립 (2줄). */
    private static FlowLayout quickToolStrip(Runnable onRebuild) {
        EditorState st = EditorState.get();
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(3);
        // chip rows wrap: in a narrow dock a plain row ran its last chips off the edge
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        FlowLayout row2 = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row2.gap(3);
        col.child(row);
        col.child(row2);
        row.child(w(armChip(Text.translatable("gui.panel.quick.shape").getString(), "shape".equals(st.activeTool), b -> {
            if ("shape".equals(st.activeTool)) st.deactivateShapeTool();
            else st.activateShapeTool(
                    st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType,
                    st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial,
                    Math.max(1, st.shapePreviewRadius), st.shapePreviewHeight);
            GhostPreviewRenderer.invalidateCache();
            if (onRebuild != null) onRebuild.run();
        })));
        row.child(w(armChip(Text.translatable("gui.panel.quick.brush").getString(), "left_brush".equals(st.activeTool), b -> {
            if ("left_brush".equals(st.activeTool)) {
                st.deactivateActiveTool();
            } else {
                if (!INTERACTIVE_BRUSHES.contains(st.brushType)) st.brushType = "sphere";
                armBrushPaint(st);
            }
            GhostPreviewRenderer.invalidateCache();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.select").getString(),
                "box_select".equals(st.activeTool), b -> {
            if ("box_select".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateBoxSelectTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.magic").getString(),
                "magic_select".equals(st.activeTool), b -> {
            if ("magic_select".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateMagicSelectTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.freehand").getString(),
                "freehand_select".equals(st.activeTool), b -> {
            if ("freehand_select".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateFreehandSelectTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.lasso").getString(),
                "lasso_select".equals(st.activeTool), b -> {
            if ("lasso_select".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateLassoTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.path").getString(),
                "path".equals(st.activeTool), b -> {
            if ("path".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activatePathTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.ruler").getString(),
                "ruler".equals(st.activeTool), b -> {
            if ("ruler".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateRulerTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.biome").getString(),
                "biome_paint".equals(st.activeTool), b -> {
            if ("biome_paint".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateBiomeTool(st.biomeToolId, false);
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.tree").getString(),
                "tree_plant".equals(st.activeTool), b -> {
            if ("tree_plant".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateTreePlantTool(st.treePlantType);
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.clent").getString(),
                "clentaminator".equals(st.activeTool), b -> {
            boolean was = "clentaminator".equals(st.activeTool);
            st.deactivateActiveTool();
            if (!was) st.activateClentaminator(null);
            if (onRebuild != null) onRebuild.run();
        })));
        return col;
    }

    private static final java.util.Set<String> INTERACTIVE_BRUSHES =
        java.util.Set.of("sphere", "pattern", "replace", "smooth", "erosion", "raise", "lower", "flatten", "paint", "scatter",
            "splatter", "fill", "cyl", "snow", "gravity", "noise", "layer", "script", "blend", "weld",
            "melt", "roughen", "fluid", "draw", "feature", "snowsmooth", "dilate", "deform", "heightmap", "structure", "recursive", "surface", "catenary", "surfacespline", "sweep", "image", "shatter");

    /** 현재 브러시 파라미터를 서버에 바인딩 (C2S configure 패킷). */
    private static void reconfigureBrush(EditorState st) {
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
    private static void armBrushPaint(EditorState st) {
        reconfigureBrush(st);
        st.activateBrushPaintTool(st.brushType,
                st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock,
                Math.max(1, st.brushRadius));
    }

    private static ButtonComponent armChip(String label, boolean armed, java.util.function.Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.literal((armed ? "■ " : "□ ") + label), onPress::accept);
        size(btn, Sizing.content(), Sizing.fixed(16));
        btn.renderer(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.chip(armed));   // the style editor's chip colours
        btn.textShadow(false);
        return btn;
    }

    /** 옵션 뷰 공용: 라벨 칩 그룹(세부 종류 선택). */
    private static FlowLayout optionChips(String[] labels, IntConsumer onPick) {
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());   // wraps in a narrow dock
        row.gap(3);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            var btn = Components.button(Text.literal(labels[i]), b -> onPick.accept(idx));
            size(btn, Sizing.content(), Sizing.fixed(16));
            btn.renderer(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.button());
            btn.textShadow(false);
            row.child(w(btn));
        }
        return row;
    }

    public static void buildAiView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        AiChatView.build(content, mainScreen, onRebuild);
    }

    // ── 도구 옵션: 파라미터 중심(세부 옵션만) ──────────────

    public static void buildOperationsView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 편집 도구: 대상 패턴만 정하고 채우기/비우기.
        content.child(infoLabel(Text.translatable("gui.panel.edit.fill_pattern").getString()));
        var state = WorldEditorPanelState.get();
        String initialPat = (state != null) ? state.buildPatternExpr() : "stone";
        var patBox = Components.textBox(Sizing.fill(100), initialPat);
        content.child(w(patBox));
        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.openPatternModal();
        }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_fill").getString(), b -> CommandBuilder.sendSetCommand(patBox.getText()),
            Text.translatable("gui.panel.edit.btn_air").getString(), b -> CommandBuilder.sendSetCommand("air")
        ));
        // Replace / Type Replace (Axiom's two windows): "from" is a mask, "to" a pattern; type
        // replace changes only the block type and keeps each block's states (stairs keep facing)
        content.child(sectionHeader(Text.translatable("gui.panel.edit.replace").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.edit.replace_from").getString()));
        var fromBox = Components.textBox(Sizing.fill(100), "stone");
        content.child(w(fromBox));
        content.child(infoLabel(Text.translatable("gui.panel.edit.replace_to").getString()));
        var toBox = Components.textBox(Sizing.fill(100), "dirt");
        content.child(w(toBox));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_replace").getString(),
                b -> CommandBuilder.sendReplaceCommand(fromBox.getText().trim(), toBox.getText().trim()),
            Text.translatable("gui.panel.edit.btn_type_replace").getString(), b -> {
                String to = toBox.getText().trim();
                CommandBuilder.sendReplaceCommand(fromBox.getText().trim(), to.startsWith("^") ? to : "^" + to);
            }));
        // Palette Replace (Axiom's): several from>to pairs in one step
        content.child(sectionHeader(Text.translatable("gui.panel.edit.palette_replace").getString()));
        var pairsBox = Components.textBox(Sizing.fill(100), "stone>andesite; dirt>coarse_dirt");
        pairsBox.setMaxLength(380);
        content.child(w(pairsBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.palette_replace.apply").getString(),
            b -> GuiEditorPackets.paletteReplace(pairsBox.getText())));
        // Distort Selection (Axiom's): wobble the selection with smooth noise
        content.child(sectionHeader(Text.translatable("gui.panel.edit.distort").getString()));
        final int[] distort = {2, 8};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.distort.strength").getString(), 1, 8, 2, v -> distort[0] = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.distort.scale").getString(), 2, 64, 8, v -> distort[1] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.distort.apply").getString(),
            b -> GuiEditorPackets.distort(distort[0], distort[1])));
        // Shatter (Axiom's): break the selection into fragments with cracks between them
        content.child(sectionHeader(Text.translatable("gui.panel.edit.shatter").getString()));
        final int[] shatter = {12, 1};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.shatter.pieces").getString(), 2, 64, 12, v -> shatter[0] = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.shatter.crack").getString(), 1, 4, 1, v -> shatter[1] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.shatter.apply").getString(),
            b -> GuiEditorPackets.shatter(shatter[0], shatter[1])));
        // Autoshade (Axiom's): the selection's surface shaded by how it faces the light
        content.child(sectionHeader(Text.translatable("gui.panel.edit.autoshade").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.edit.autoshade.palette").getString()));
        var shadeBox = Components.textBox(Sizing.fill(100), "deepslate,cobblestone,stone,andesite,diorite");
        shadeBox.setMaxLength(240);
        content.child(w(shadeBox));
        String[] lights = { "up", "north", "east", "south", "west" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.edit.autoshade.up").getString(),
            Text.translatable("gui.panel.edit.autoshade.north").getString(),
            Text.translatable("gui.panel.edit.autoshade.east").getString(),
            Text.translatable("gui.panel.edit.autoshade.south").getString(),
            Text.translatable("gui.panel.edit.autoshade.west").getString()
        }, i -> GuiEditorPackets.autoshade(shadeBox.getText().trim(), lights[Math.min(i, lights.length - 1)])));
        // Physics for this player's edits (/bp util physics): off = sand stays, water still.
        var es = EditorState.get();
        content.child(fullWidthBtn(Text.translatable(es.physicsEnabled
                ? "gui.panel.edit.physics_on" : "gui.panel.edit.physics_off").getString(), b -> {
            es.physicsEnabled = !es.physicsEnabled;
            GuiEditorPackets.op("physics", "", 1, es.physicsEnabled ? "on" : "off", "");
            if (onRebuild != null) onRebuild.run();
        }));
        // The same, one side effect at a time (WorldEdit's //perf): the server answers in chat,
        // each state there clickable, so this never shows a stale copy of the settings.
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.side_effects").getString(),
            b -> GuiEditorPackets.bpCommand("util perf")));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    public static void buildBrushView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 브러시 도구: 종류 + 반경 + 재료. 구/원기둥은 AXIOM 스타일 뷰포트 드래그 페인트.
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
        content.child(optionChips(modeLabels, i -> {
            st.brushType = modeKeys[Math.min(i, modeKeys.length - 1)];
            // the catenary's amount is its slack in %: below 100 the rope is a straight line
            if ("catenary".equals(st.brushType) && st.brushAmount < 100) st.brushAmount = 120;
            if ("left_brush".equals(st.activeTool)) st.deactivateActiveTool();
            EditorState.get().showToast(Text.translatable("gui.panel.brush.toast", st.brushType).getString(), false);
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(buildSliderRow(Text.translatable("gui.panel.brush.radius").getString(), 1, 20,
                Math.max(1, st.brushRadius), v -> st.brushRadius = v));

        // raise/lower 는 층 수, flatten 은 평탄화 허용 깊이 — 둘 다 amount 를 쓴다.
        java.util.Set<String> AMOUNT_BRUSHES =
                java.util.Set.of("raise", "lower", "flatten", "scatter", "splatter", "fill", "cyl", "feature", "snowsmooth", "heightmap", "shatter");
        boolean usesAmount = AMOUNT_BRUSHES.contains(st.brushType);
        if ("catenary".equals(st.brushType)) {
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.slack").getString(),
                    100, 300, Math.clamp(st.brushAmount, 100, 300), v -> st.brushAmount = v));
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
                    1, amountMax, Math.max(1, st.brushAmount), v -> st.brushAmount = v));
        }

        boolean isReplace = "replace".equals(st.brushType);
        var matBox = Components.textBox(Sizing.fill(100),
                st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock);
        matBox.onChanged().subscribe(v -> {
            st.brushBlock = (v == null || v.isBlank()) ? "stone" : v.trim();
            if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
        });
        var maskBox = Components.textBox(Sizing.fill(100), st.brushMask == null ? "" : st.brushMask);
        maskBox.setPlaceholder(Text.translatable("gui.panel.brush.mask.hint"));
        maskBox.onChanged().subscribe(v -> {
            st.brushMask = v == null ? "" : v.trim();
            if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
        });

        if (isReplace) {
            // 교체 브러시 = sphere + mask: from 인 블록만 to 로 칠함
            content.child(infoLabel(Text.translatable("gui.panel.brush.replace_from").getString()));
            var fromBox = Components.textBox(Sizing.fill(100),
                    st.brushMask == null || st.brushMask.isBlank() ? "grass_block" : st.brushMask);
            fromBox.onChanged().subscribe(v -> {
                st.brushMask = (v == null || v.isBlank()) ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(fromBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.replace_to").getString()));
            content.child(w(matBox));
        } else if ("pattern".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            matBox.setPlaceholder(Text.translatable("gui.panel.brush.pattern.hint"));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("sphere".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.material").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("script".equals(st.brushType)) {
            // Script brush (Axiom's): the pattern goes wherever the expression of x, y, z
            // (the offset from the clicked block) is true, within the radius
            content.child(infoLabel(Text.translatable("gui.panel.brush.script").getString()));
            var exprBox = Components.textBox(Sizing.fill(100), st.brushScript);
            exprBox.setMaxLength(200);
            exprBox.onChanged().subscribe(v -> {
                st.brushScript = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(exprBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.script.hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("melt".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.melt.hint").getString()));
        } else if ("roughen".equals(st.brushType)) {
            // Axiom's roughen: take away exposed blocks, or fill in nearly enclosed air
            content.child(optionChips(new String[]{
                (st.roughenAdd ? "□ " : "■ ") + Text.translatable("gui.panel.brush.roughen.remove").getString(),
                (st.roughenAdd ? "■ " : "□ ") + Text.translatable("gui.panel.brush.roughen.add").getString()
            }, i -> {
                st.roughenAdd = i == 1;
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.roughen.min_faces").getString(), 1, 6,
                Math.clamp(st.roughenMinFaces, 1, 6), v -> {
                    st.roughenMinFaces = v;
                    if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                }));
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.roughen.ratio").getString(), 1, 100,
                Math.clamp(st.roughenRatio, 1, 100), v -> {
                    st.roughenRatio = v;
                    if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                }));
        } else if ("fluid".equals(st.brushType)) {
            String[] kinds = {"water", "lava", "drain"};
            String[] kindLabels = new String[kinds.length];
            for (int i = 0; i < kinds.length; i++) {
                kindLabels[i] = (kinds[i].equals(st.fluidKind) ? "■ " : "□ ")
                    + Text.translatable("gui.panel.brush.fluid." + kinds[i]).getString();
            }
            content.child(optionChips(kindLabels, i -> {
                st.fluidKind = kinds[Math.min(i, kinds.length - 1)];
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
        } else if ("image".equals(st.brushType)) {
            // FastAsyncWorldEdit's image brush: a picture from buildpali/heightmaps painted on the ground
            content.child(infoLabel(Text.translatable("gui.panel.brush.image.file").getString()));
            var pictureBox = Components.textBox(Sizing.fill(100), st.heightmapImage == null ? "" : st.heightmapImage);
            pictureBox.onChanged().subscribe(v -> {
                st.heightmapImage = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(pictureBox));
        } else if ("sweep".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.sweep.hint").getString()));
        } else if ("structure".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.structure.id").getString()));
            var structureBox = Components.textBox(Sizing.fill(100), st.structureId == null ? "minecraft:igloo" : st.structureId);
            structureBox.onChanged().subscribe(v -> {
                st.structureId = v == null || v.isBlank() ? "minecraft:igloo" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(structureBox));
        } else if ("recursive".equals(st.brushType) || "surface".equals(st.brushType) || "catenary".equals(st.brushType)
                || "surfacespline".equals(st.brushType) || "shatter".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush." + st.brushType + ".hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("heightmap".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.heightmap.image").getString()));
            var imageBox = Components.textBox(Sizing.fill(100), st.heightmapImage == null ? "" : st.heightmapImage);
            imageBox.onChanged().subscribe(v -> {
                st.heightmapImage = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(imageBox));
            String[] hmModes = {"raise", "erase", "flatten"};
            String[] hmLabels = new String[hmModes.length + 1];
            for (int i = 0; i < hmModes.length; i++) {
                hmLabels[i] = (hmModes[i].equals(st.heightmapMode) ? "■ " : "□ ") + Text.translatable("gui.panel.brush.heightmap." + hmModes[i]).getString();
            }
            hmLabels[hmModes.length] = (st.heightmapRotate ? "■ " : "□ ") + Text.translatable("gui.panel.brush.heightmap.rotate").getString();
            content.child(optionChips(hmLabels, i -> {
                if (i < hmModes.length) st.heightmapMode = hmModes[i]; else st.heightmapRotate = !st.heightmapRotate;
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
        } else if ("deform".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.deform.expr").getString()));
            var deformBox = Components.textBox(Sizing.fill(100), st.deformExpression == null ? "y-=0.2" : st.deformExpression);
            deformBox.onChanged().subscribe(v -> {
                st.deformExpression = v == null || v.isBlank() ? "y-=0.2" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(deformBox));
        } else if ("feature".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.feature.id").getString()));
            var featureBox = Components.textBox(Sizing.fill(100), st.featureId == null ? "minecraft:oak" : st.featureId);
            featureBox.onChanged().subscribe(v -> {
                st.featureId = v == null || v.isBlank() ? "minecraft:oak" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(featureBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("draw".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.draw.hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
        }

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
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    /**
     * Text tool (Axiom's): the text in blocks of the shape material, centred on the aimed block
     * and facing you, standing or lying on the floor. '|' starts a new line.
     */
    private static void textSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.text.header").getString()));
        var textBox = Components.textBox(Sizing.fill(100), st.textToolText);
        textBox.setMaxLength(120);
        textBox.onChanged().subscribe(v -> st.textToolText = v == null ? "" : v);
        content.child(w(textBox));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.scale").getString(), 1, 6,
            Math.clamp(st.textToolScale, 1, 6), v -> st.textToolScale = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.depth").getString(), 1, 8,
            Math.clamp(st.textToolDepth, 1, 8), v -> st.textToolDepth = v));
        content.child(halfBtnRow(
            (st.textToolFloor ? "§7" : "§e▸ ") + Text.translatable("gui.panel.text.wall").getString(), b -> {
                st.textToolFloor = false;
                if (onRebuild != null) onRebuild.run();
            },
            (st.textToolFloor ? "§e▸ " : "§7") + Text.translatable("gui.panel.text.floor").getString(), b -> {
                st.textToolFloor = true;
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.text.place").getString(), b -> {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            if (mc.player == null) return;
            net.minecraft.util.math.BlockPos anchor;
            if (mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult bhr
                    && bhr.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
                anchor = bhr.getBlockPos().offset(bhr.getSide());   // in front of the face you aim at
            } else {
                anchor = mc.player.getBlockPos();
            }
            float yaw = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.isActive()
                ? dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.getYaw(1f) : mc.player.getYaw();
            String facing = net.minecraft.util.math.Direction.fromRotation(yaw).asString();
            String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
            GuiEditorPackets.text(st.textToolText.replace('|', '\n'), material, st.textToolScale, st.textToolDepth,
                st.textToolFloor, facing, anchor);
        }));
    }

    /**
     * Path tool (Axiom's): click points with the Path tool, then build a smooth path through
     * them in the shape material. Thickness 0 is a one-block line.
     */
    private static void pathSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.path.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.path.points", st.pathPoints.size()).getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.path.thickness").getString(), 0, 8,
            Math.clamp(st.pathThickness, 0, 8), v -> st.pathThickness = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.path.tension").getString(), 0, 10,
            (int) Math.round(st.pathTension * 10), v -> st.pathTension = v / 10.0));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.path.build").getString(), b -> {
                if (st.pathPoints.size() < 2) {
                    st.showToast(Text.translatable("gui.panel.path.need2").getString(), true);
                    return;
                }
                String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
                GuiEditorPackets.path(st.pathPoints, material, st.pathThickness, st.pathTension);
                st.pathPoints.clear();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.path.clear").getString(), b -> {
                st.pathPoints.clear();
                if (onRebuild != null) onRebuild.run();
            }));
        // Modelling (Axiom's): a surface through the same points instead of a line
        content.child(infoLabel(Text.translatable("gui.panel.modelling.header").getString()));
        String[] types = {"smart", "flat", "bezier", "catmull"};
        String[] typeLabels = new String[types.length];
        for (int i = 0; i < types.length; i++) {
            typeLabels[i] = (types[i].equals(st.surfaceType) ? "■ " : "□ ") + Text.translatable("gui.panel.modelling." + types[i]).getString();
        }
        content.child(optionChips(typeLabels, i -> {
            st.surfaceType = types[Math.min(i, types.length - 1)];
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.modelling.build").getString(), b -> {
            if (st.pathPoints.size() < 3) {
                st.showToast(Text.translatable("gui.panel.modelling.need3").getString(), true);
                return;
            }
            String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
            GuiEditorPackets.surface(st.pathPoints, material, Math.max(1, st.pathThickness), st.surfaceType);
            st.pathPoints.clear();
            if (onRebuild != null) onRebuild.run();
        }));
    }

    /**
     * Symmetry (Axiom's mirror): brush dabs and shape placements repeat mirrored across the
     * axes turned on here, through the origin block. The X/Y/Z keys toggle the same axes.
     */
    private static void symmetrySection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.sym.header").getString()));
        String on = Text.translatable("gui.panel.sym.on").getString(), off = Text.translatable("gui.panel.sym.off").getString();
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sym.axis", "X", st.mirrorX ? on : off).getString(), b -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager.toggleX();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.sym.axis", "Z", st.mirrorZ ? on : off).getString(), b -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager.toggleZ();
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sym.axis", "Y", st.mirrorY ? on : off).getString(), b -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager.toggleY();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.sym.rotation", st.symmetryRotation == 1
                    ? Text.translatable("gui.panel.sym.off").getString() : "×" + st.symmetryRotation).getString(), b -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager.cycleRotation();
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(fullWidthBtn(
            Text.translatable("gui.panel.sym.origin_here").getString(), b -> {
                net.minecraft.util.math.BlockPos aimed = CommandBuilder.getCrosshairTarget();
                var mc = net.minecraft.client.MinecraftClient.getInstance();
                net.minecraft.util.math.BlockPos at = aimed != null ? aimed : (mc.player != null ? mc.player.getBlockPos() : null);
                if (at == null) return;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager.setOrigin(at);
                st.showToast(Text.translatable("gui.panel.sym.origin_set", at.getX(), at.getY(), at.getZ()).getString(), false);
            }));
    }

    public static void buildShapeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 도형 도구: 종류 + 반경 + 재료 + 뷰포트 드래그 페인트(AXIOM 스타일) + 선택영역 솔리드/할로우.
        EditorState st = EditorState.get();

        content.child(infoLabel(Text.translatable("gui.panel.shape.type").getString()));
        String[] names1 = {
            Text.translatable("gui.panel.shape.sphere").getString(),
            Text.translatable("gui.panel.shape.dome").getString(),
            Text.translatable("gui.panel.shape.cylinder").getString()
        };
        String[] keys1 = { "sphere", "dome", "cylinder" };
        content.child(optionChips(names1, i -> {
            st.shapePreviewType = keys1[i];
            GhostPreviewRenderer.invalidateCache();
        }));
        String[] names2 = {
            Text.translatable("gui.panel.shape.cone").getString(),
            Text.translatable("gui.panel.shape.pyramid").getString(),
            Text.translatable("gui.panel.shape.ellipsoid").getString()
        };
        String[] keys2 = { "cone", "pyramid", "ellipsoid" };
        content.child(optionChips(names2, i -> {
            st.shapePreviewType = keys2[i];
            GhostPreviewRenderer.invalidateCache();
        }));
        String[] names3 = {
            Text.translatable("gui.panel.shape.torus").getString(),
            Text.translatable("gui.panel.shape.cuboid").getString(),
            Text.translatable("gui.panel.shape.circle").getString()
        };
        String[] keys3 = { "torus", "cuboid", "circle" };
        content.child(optionChips(names3, i -> {
            st.shapePreviewType = keys3[i];
            GhostPreviewRenderer.invalidateCache();
        }));
        // 속 빈 변형: 현재 도형 앞에 "h" 를 붙였다 뗐다 한다 (서버가 hsphere 등을 해석).
        content.child(fullWidthBtn(Text.translatable("gui.panel.shape.hollow_toggle").getString(), b -> {
            String t = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
            st.shapePreviewType = t.startsWith("h") ? t.substring(1) : "h" + t;
            GhostPreviewRenderer.invalidateCache();
            st.showToast(Text.translatable("gui.panel.shape.hollow_toast", st.shapePreviewType).getString(), false);
        }));
        content.child(buildSliderRow(Text.translatable("gui.panel.shape.radius").getString(), 1, 50,
                Math.max(1, st.shapePreviewRadius), v -> {
            st.shapePreviewRadius = v;
            GhostPreviewRenderer.invalidateCache();
        }));

        content.child(infoLabel(Text.translatable("gui.panel.brush.material").getString()));
        var matBox = Components.textBox(Sizing.fill(100),
                st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial);
        matBox.onChanged().subscribe(v -> st.shapePreviewMaterial = (v == null || v.isBlank()) ? "stone" : v.trim());
        content.child(w(matBox));

        // AXIOM 스타일: 도구를 arm 하면 중앙 뷰포트에서 좌클릭·드래그로 도형을 연속 배치
        boolean armed = "shape".equals(st.activeTool);
        content.child(fullWidthBtn(
                Text.translatable(armed ? "gui.panel.shape.paint_on" : "gui.panel.shape.paint_off").getString(),
                b -> {
                    if ("shape".equals(st.activeTool)) {
                        st.deactivateShapeTool();
                    } else {
                        st.activateShapeTool(st.shapePreviewType, st.shapePreviewMaterial,
                                st.shapePreviewRadius, st.shapePreviewHeight);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                }));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.shape.solid").getString(),
                b -> CommandBuilder.sendShapeCommand(st.shapePreviewType, st.shapePreviewMaterial, st.shapePreviewRadius, 0),
            Text.translatable("gui.panel.shape.hollow").getString(),
                b -> CommandBuilder.sendHollowShapeCommand(st.shapePreviewType, st.shapePreviewMaterial, st.shapePreviewRadius, 1)
        ));
        textSection(content, onRebuild);
        pathSection(content, onRebuild);
        symmetrySection(content, onRebuild);
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    /** "gen feature|structure <id> x y z" — on top of the block looked at, else at the player's feet. */
    static String vanillaGenCommand(String kind, String id) {
        String cmd = "gen " + kind + " " + dev.buildpali.gui.integration.CommandContextHelper.sanitizeCommandToken(id.isBlank() ? "minecraft:fancy_oak" : id.trim());
        var target = dev.buildpali.gui.integration.CommandContextHelper.getCrosshairTarget();
        if (target != null) cmd += " " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ();
        return cmd;
    }

    public static void buildGenerateView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 생성 도구: 생성 종류만 고르면 즉시 실행.
        content.child(infoLabel(Text.translatable("gui.panel.gen.type").getString()));
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.gen.tree").getString(),
            Text.translatable("gui.panel.gen.ore").getString(),
            Text.translatable("gui.panel.gen.noise").getString(),
            Text.translatable("gui.panel.gen.caves").getString(),
            Text.translatable("gui.panel.gen.maze").getString()
        }, i -> {
            switch (i) {
                case 0 -> CommandBuilder.sendGenTreeCommand("oak");
                case 1 -> CommandBuilder.sendGenOreCommand("iron_ore", 8, 16);
                case 2 -> CommandBuilder.sendGenNoiseCommand("perlin", 0.05);
                case 3 -> CommandBuilder.sendGenCavesCommand(0.5);
                default -> CommandBuilder.sendGenMazeCommand("stone", 3, 1, "backtracker");
            }
        }));
        // WorldEdit's /feature and /structure: any vanilla feature or structure, on the block looked at
        content.child(sectionHeader(Text.translatable("gui.panel.gen.vanilla").getString()));
        var vanillaBox = Components.textBox(Sizing.fill(100), "minecraft:fancy_oak");
        content.child(w(vanillaBox));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.gen.vanilla.feature").getString(),
                b -> GuiEditorPackets.bpCommand(vanillaGenCommand("feature", vanillaBox.getText())),
            Text.translatable("gui.panel.gen.vanilla.structure").getString(),
                b -> GuiEditorPackets.bpCommand(vanillaGenCommand("structure", vanillaBox.getText()))));
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(4)));
    }

    public static void buildSelectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 선택 도구: GUI는 플레이어 좌표/시선이 아니라 3D 기즈모·선택 영역이 기준이다.
        content.child(infoLabel(Text.translatable("gui.panel.sel.gizmo_hint").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.sel.mode").getString()));
        // the modes the server has ("extend" and "poly" were offered and answered "unknown mode")
        String[] selModes = { "cuboid", "sphere", "cylinder", "ellipsoid" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.sel.mode.cuboid").getString(),
            Text.translatable("gui.panel.shape.sphere").getString(),
            Text.translatable("gui.panel.shape.cylinder").getString(),
            Text.translatable("gui.panel.shape.ellipsoid").getString()
        }, i -> CommandBuilder.sendSelModeCommand(selModes[Math.min(i, selModes.length - 1)])));
        // the amount the two buttons below move the faces by (the slider used to be ignored)
        var selState = WorldEditorPanelState.get();
        content.child(buildSliderRow(Text.translatable("gui.panel.sel.amount").getString(), 1, 16,
            selState != null ? Math.clamp(selState.selShiftAmount, 1, 16) : 1,
            v -> { if (selState != null) selState.selShiftAmount = v; }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sel.expand").getString(),
                b -> CommandBuilder.sendExpandCommand(selState != null ? selState.selShiftAmount : 1),
            Text.translatable("gui.panel.sel.contract").getString(),
                b -> CommandBuilder.sendContractCommand(selState != null ? selState.selShiftAmount : 1)
        ));

        // 빌더 툴: 선택 영역 축 화살표 핸들을 드래그해 블록을 이동/복제 (AXIOM Builder Tools)
        EditorState est = EditorState.get();
        content.child(infoLabel(Text.translatable("gui.panel.sel.builder").getString()));
        String[] btKeys = { "", "move", "clone", "stack", "rotate", "flip", "extrude" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.sel.builder.off").getString(),
            Text.translatable("gui.panel.sel.builder.move").getString(),
            Text.translatable("gui.panel.sel.builder.clone").getString(),
            Text.translatable("gui.panel.sel.builder.stack").getString(),
            Text.translatable("gui.panel.sel.builder.rotate").getString(),
            Text.translatable("gui.panel.sel.builder.flip").getString(),
            Text.translatable("gui.panel.sel.builder.extrude").getString()
        }, i -> {
            est.builderTool = btKeys[Math.min(i, btKeys.length - 1)];
            est.showToast(Text.translatable("gui.panel.sel.builder.toast",
                    est.builderTool.isEmpty() ? "off" : est.builderTool).getString(), false);
        }));

        // Lasso (Axiom's lasso select, on the ground plane): click corners with the lasso tool,
        // then finish — the polygon, from the lowest corner up "height" blocks, is the selection
        content.child(sectionHeader(Text.translatable("gui.panel.sel.lasso").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.sel.lasso.points", est.lassoPoints.size()).getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.sel.lasso.height").getString(), 1, 64,
            Math.clamp(est.lassoHeight, 1, 64), v -> est.lassoHeight = v));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sel.lasso.finish").getString(), b -> {
                if (est.lassoPoints.size() < 3) {
                    est.showToast(Text.translatable("gui.panel.sel.lasso.need3").getString(), true);
                    return;
                }
                int lo = Integer.MAX_VALUE;
                for (var p : est.lassoPoints) lo = Math.min(lo, p.getY());
                GuiEditorPackets.lasso(est.lassoPoints, lo, lo + est.lassoHeight - 1);
                est.lassoPoints.clear();
                if ("lasso_select".equals(est.activeTool)) est.deactivateActiveTool();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.sel.lasso.clear").getString(), b -> {
                est.lassoPoints.clear();
                if (onRebuild != null) onRebuild.run();
            }));
        // Freehand select (Axiom's): drag the selection brush over blocks to select them
        content.child(buildSliderRow(Text.translatable("gui.panel.sel.freehand_radius").getString(), 1, 16,
            Math.clamp(est.freehandRadius, 1, 16), v -> est.freehandRadius = v));
        // Filter (Axiom's Filter Selection): keep only the selected blocks matching a mask
        content.child(sectionHeader(Text.translatable("gui.panel.sel.filter").getString()));
        var filterBox = Components.textBox(Sizing.fill(100), "#solid");
        content.child(w(filterBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.filter.apply").getString(),
            b -> GuiEditorPackets.selFilter(filterBox.getText())));
        // WorldEdit's //trim: shrink the selection to the blocks matching the same mask
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.trim").getString(),
            b -> GuiEditorPackets.bpCommand("sel trim " + (filterBox.getText().isBlank() ? "#existing" : filterBox.getText().trim()))));
        // WorldEdit's //update: connect what edits placed quietly; physics also wakes it
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sel.update.shapes").getString(), b -> GuiEditorPackets.bpCommand("edit update shapes"),
            Text.translatable("gui.panel.sel.update.physics").getString(), b -> GuiEditorPackets.bpCommand("edit update physics")));
        // WorldEdit's //snowsmooth over the selection
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.snowsmooth").getString(),
            b -> GuiEditorPackets.bpCommand("edit snowsmooth 1")));

        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.clear").getString(), b -> CommandBuilder.sendClearSelectionCommand()));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }
    public static void buildPatternView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(infoLabel(Text.translatable("gui.pattern.panel_header").getString()));

        var model = new BlockPatternModel();
        var state = WorldEditorPanelState.get();
        if (state != null) {
            String expr = state.buildPatternExpr();
            if (expr != null && !expr.isBlank()) {
                model.loadFromPatternString(expr);
            }
        }

        // 미니 시각적 가중치 분포 바
        content.child(PatternDistributionBarComponent.create(model, 14));

        // 전체 화면 BE 에디터 모달 열기 버튼
        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.openPatternModal();
        }));

        var patBox = Components.textBox(Sizing.fill(100), model.toPatternString());
        content.child(w(patBox));

        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.set_pattern").getString(), b -> CommandBuilder.sendPatternSetCommand(patBox.getText())));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    public static void buildMaskView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 마스크 도구: 필터 식만 정함.
        content.child(infoLabel(Text.translatable("gui.panel.mask.expr").getString()));
        var maskBox = Components.textBox(Sizing.fill(100), "#solid");
        content.child(w(maskBox));
        // the global mask (WorldEdit's //gmask): every edit only touches blocks it matches —
        // what a mask panel promises. The plain mask only reaches the generators.
        content.child(halfBtnRow(
            Text.translatable("gui.panel.mask.btn_set").getString(), b -> CommandBuilder.sendGlobalMaskCommand(maskBox.getText()),
            Text.translatable("gui.panel.mask.btn_clear").getString(), b -> CommandBuilder.sendGlobalMaskCommand("")
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    public static void buildTerrainView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 지형 도구: 모드 + 반경/강도.
        content.child(infoLabel(Text.translatable("gui.panel.terrain.mode").getString()));
        final String[] mode = { "smooth" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.terrain.mode.smooth").getString(),
            Text.translatable("gui.panel.terrain.mode.raise").getString(),
            Text.translatable("gui.panel.terrain.mode.lower").getString(),
            Text.translatable("gui.panel.terrain.mode.flatten").getString()
        }, i -> {
            mode[0] = switch (i) { case 1 -> "raise"; case 2 -> "lower"; case 3 -> "flatten"; default -> "smooth"; };
            EditorState.get().showToast(Text.translatable("gui.panel.terrain.toast", mode[0]).getString(), false);
        }));
        // the sliders feed the brush (they used to be ignored: always radius 8 / 16); the
        // terrain brushes go up to radius 20
        var ts = WorldEditorPanelState.get();
        content.child(buildSliderRow(Text.translatable("gui.panel.terrain.radius").getString(), 1, 20,
            ts != null ? Math.clamp(Math.round(ts.terrainSize), 1, 20) : 8,
            v -> { if (ts != null) ts.terrainSize = v; }));
        content.child(buildSliderRow(Text.translatable("gui.panel.terrain.strength").getString(), 1, 10,
            ts != null ? Math.clamp(Math.round(ts.terrainStrength * 5), 1, 10) : 5,
            v -> { if (ts != null) ts.terrainStrength = v / 5.0; }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.apply").getString(), b -> {
            int radius = ts != null ? (int) Math.round(ts.terrainSize) : 8;
            if ("flatten".equals(mode[0])) CommandBuilder.sendTerrainGenerateCommand("flat", radius);
            else CommandBuilder.sendTerrainBrushCommand(mode[0], radius, ts != null ? ts.terrainStrength : 1.0);
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(4)));
    }

    // ── 우측 도크 패널(정보/보조 뷰) ──────────────────────

    /**
     * 블루프린트 브라우저 (AXIOM 스타일). 이름을 외워서 타이핑하는 대신 서버가 보내준
     * 스키매틱 목록을 그대로 보여주고, 한 줄을 고르면 클립보드로 불러와 뷰포트에
     * 실블록 고스트로 미리보기가 뜬다. 배치는 기존 붙여넣기 흐름을 그대로 쓴다.
     */
    /** The share code last installed or set aside: the install section doesn't offer it again. */
    private static String clipboardCodeSeen = "";

    /**
     * Axiom's Clipboard Installation: a BuildPali blueprint code ({@code /bp schem code}) on the OS
     * clipboard is offered for install into the library's installed/ folder, and becomes the clipboard.
     */
    private static void clipboardInstallSection(FlowLayout content, Runnable onRebuild) {
        String text;
        try {
            text = net.minecraft.client.MinecraftClient.getInstance().keyboard.getClipboard();
        } catch (Throwable t) {
            return;
        }
        if (text == null) return;
        String code = text.trim();
        int colon = code.indexOf(':', "bpschem1:".length());
        if (!code.startsWith("bpschem1:") || colon < 0 || code.equals(clipboardCodeSeen)
                || code.length() > GuiEditorPackets.MAX_BLUEPRINT_CODE) return;
        String name = code.substring("bpschem1:".length(), colon);
        content.child(sectionHeader(Text.translatable("gui.panel.install.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.install.found", name, Math.max(1, code.length() / 1024)).getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.install.install").getString(), b -> {
                GuiEditorPackets.installBlueprint(code);
                clipboardCodeSeen = code;
                GuiEditorPackets.schemList();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.install.ignore").getString(), b -> {
                clipboardCodeSeen = code;
                if (onRebuild != null) onRebuild.run();
            }));
    }

    public static void buildIoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.io.header").getString()));
        clipboardInstallSection(content, onRebuild);

        // 패널을 열 때마다 목록을 새로 요청한다 (응답은 비동기 → 새로고침으로 다시 그림).
        GuiEditorPackets.schemList();

        var entries = SchematicListStore.getEntries();
        String selected = SchematicListStore.getSelected();

        content.child(fullWidthBtn(Text.translatable("gui.panel.io.refresh").getString(), b -> {
            GuiEditorPackets.schemList();
            if (onRebuild != null) onRebuild.run();
        }));

        // The picked blueprint first — its picture and actions — then the list below
        // (after a long list, the picture sat below the fold).
        if (selected != null && !selected.isEmpty()) {
            // isometric picture; the texture fills in place when the server's thumbnail
            // arrives, so no rebuild is needed
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture.ensureRegistered();
            content.child(w(Components.texture(
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture.ID,
                    0, 0, 32, 32, 32, 32).sizing(Sizing.fixed(96), Sizing.fixed(96))));
            content.child(halfBtnRow(
                Text.translatable("gui.panel.io.place").getString(), b -> CommandBuilder.sendPasteCommand(),
                Text.translatable("gui.panel.io.delete").getString(), b -> {
                    GuiEditorPackets.schemDelete(selected);
                    SchematicListStore.setSelected("");
                    EditorState.get().deactivateActiveTool();
                    GuiEditorPackets.schemList();
                    if (onRebuild != null) onRebuild.run();
                }
            ));
        }

        if (entries.isEmpty()) {
            content.child(infoLabel(Text.translatable("gui.panel.io.empty").getString()));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.io.count", entries.size()).getString()));
            // search every folder as you type; only the list below is refilled, so the box
            // keeps its focus
            String placeholder = Text.translatable("gui.panel.io.search").getString();
            var search = Components.textBox(Sizing.fill(100), SchematicListStore.getQuery());
            search.setSuggestion(SchematicListStore.getQuery().isEmpty() ? placeholder : null);
            content.child(w(search));
            FlowLayout list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            list.gap(3);
            content.child(list);
            fillBlueprintList(list, entries, selected, onRebuild);
            search.onChanged().subscribe(text -> {
                SchematicListStore.setQuery(text);
                search.setSuggestion(text == null || text.isEmpty() ? placeholder : null);
                fillBlueprintList(list, entries, selected, onRebuild);
            });
        }

        // Stamp (Axiom's): each click with the picked blueprint places one; optionally the next
        // comes at a random quarter turn
        var stampState = EditorState.get();
        content.child(fullWidthBtn(Text.translatable(stampState.stampRandomRotate
                ? "gui.panel.io.stamp_random_on" : "gui.panel.io.stamp_random_off").getString(), b -> {
            stampState.stampRandomRotate = !stampState.stampRandomRotate;
            if (onRebuild != null) onRebuild.run();
        }));

        // 현재 선택영역을 새 블루프린트로 저장 (이름은 여기서만 직접 입력) — 열린 폴더 안에
        content.child(infoLabel(Text.translatable("gui.panel.io.save_header").getString()));
        var nameBox = Components.textBox(Sizing.fill(100), "my_structure");
        content.child(w(nameBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.io.save").getString(), b -> {
            // 서버가 선택영역을 읽어 곧바로 저장한다 (copy 후 save 를 따로 보내면
            // copy 가 작업 큐에서 늦게 돌아 이전 클립보드가 저장되는 경쟁이 있었다).
            GuiEditorPackets.schemSaveSelection(SchematicListStore.getFolder() + nameBox.getText());
            GuiEditorPackets.schemList();
            if (onRebuild != null) onRebuild.run();
        }));

        content.child(fullWidthBtn(Text.translatable("gui.panel.io.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(5)));
    }

    /**
     * The browser's rows: the open folder (its path and a way up), its subfolders, then its
     * blueprints — or, while the search box has text, the matching blueprints of every folder.
     */
    private static void fillBlueprintList(FlowLayout list, java.util.List<SchematicListStore.Entry> entries,
                                          String selected, Runnable onRebuild) {
        list.clearChildren();
        String folder = SchematicListStore.getFolder();
        String query = SchematicListStore.getQuery();
        Runnable refill = () -> fillBlueprintList(list, entries, selected, onRebuild);
        if (query.isBlank() && !folder.isEmpty()) {
            list.child(infoLabel("§6/" + folder));
            list.child(fullWidthBtn(Text.translatable("gui.panel.io.up").getString(), b -> {
                SchematicListStore.setFolder(SchematicListStore.parentOf(folder));
                refill.run();
            }));
        }
        var rows = SchematicListStore.rows(entries, folder, query);
        if (rows.isEmpty()) {
            list.child(infoLabel(Text.translatable(query.isBlank() ? "gui.panel.io.folder_empty" : "gui.panel.io.no_match").getString()));
        }
        for (var row : rows) {
            if (row.folder()) {
                // long names scroll inside the button (vanilla); the tooltip has the full path
                var folderBtn = fullWidthBtn("§6▸ " + row.label(), b -> {
                    SchematicListStore.setFolder(row.path());
                    refill.run();
                });
                folderBtn.tooltip(Text.literal(row.path()));
                list.child(folderBtn);
                continue;
            }
            final String name = row.path();
            boolean isSel = name.equals(selected);
            String label = (isSel ? "§e▸ " : "§7• ") + row.label()
                    + (row.size() == null || row.size().isEmpty() ? "" : " §8(" + row.size() + ")");
            var fileBtn = fullWidthBtn(label, b -> {
                SchematicListStore.setSelected(name);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture.clear();
                GuiEditorPackets.schemLoad(name);   // the server answers with its picture
                // Axiom-style: the picked blueprint follows the cursor; click to place it
                EditorState.get().armPastePlacement();
                if (onRebuild != null) onRebuild.run();
            });
            fileBtn.tooltip(Text.literal(name + (row.size() == null || row.size().isEmpty() ? "" : "  (" + row.size() + ")")));
            list.child(fileBtn);
        }
        UIButtonStyler.apply(list);   // the dock styles buttons once, at build time
    }

    /**
     * World properties (Axiom's panel): time of day, weather, and the rules builders freeze so
     * the scene holds still — the sun, the rain, fire spreading, mobs spawning, leaves decaying
     * and crops growing — and block drops, block gravity, trampling and player invulnerability.
     * Runs the /gamerule commands as the player, so their permission applies.
     */
    public static void buildWorldView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.world.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.world.time").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.world.sunrise").getString(), b -> GuiEditorPackets.world("time", "0"),
            Text.translatable("gui.panel.world.noon").getString(), b -> GuiEditorPackets.world("time", "6000")));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.world.sunset").getString(), b -> GuiEditorPackets.world("time", "12000"),
            Text.translatable("gui.panel.world.midnight").getString(), b -> GuiEditorPackets.world("time", "18000")));
        content.child(infoLabel(Text.translatable("gui.panel.world.weather").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.world.clear").getString(), b -> GuiEditorPackets.world("weather", "clear"),
            Text.translatable("gui.panel.world.rain").getString(), b -> GuiEditorPackets.world("weather", "rain")));
        content.child(fullWidthBtn(Text.translatable("gui.panel.world.thunder").getString(),
            b -> GuiEditorPackets.world("weather", "thunder")));
        content.child(infoLabel(Text.translatable("gui.panel.world.freeze").getString()));
        String[][] rules = {
            {"doDaylightCycle", "gui.panel.world.rule.sun"},
            {"doWeatherCycle", "gui.panel.world.rule.weather"},
            {"doFireTick", "gui.panel.world.rule.fire"},
            {"doMobSpawning", "gui.panel.world.rule.mobs"},
        };
        for (String[] rule : rules) {
            String label = Text.translatable(rule[1]).getString();
            content.child(halfBtnRow(
                Text.translatable("gui.panel.world.stop", label).getString(), b -> GuiEditorPackets.world("rule", rule[0] + "=false"),
                Text.translatable("gui.panel.world.run", label).getString(), b -> GuiEditorPackets.world("rule", rule[0] + "=true")));
        }
        String ticks = Text.translatable("gui.panel.world.rule.ticks").getString();
        content.child(halfBtnRow(
            Text.translatable("gui.panel.world.stop", ticks).getString(), b -> GuiEditorPackets.world("rule", "randomTickSpeed=0"),
            Text.translatable("gui.panel.world.run", ticks).getString(), b -> GuiEditorPackets.world("rule", "randomTickSpeed=3")));
        // blocks and player (Axiom's Block Drops / Block Gravity / Trample Farmland / Player Invulnerability)
        content.child(infoLabel(Text.translatable("gui.panel.world.blocks").getString()));
        String[][] toggles = {
            {"doTileDrops", "gui.panel.world.rule.drops"},
            {"buildpaliDoBlockGravity", "gui.panel.world.rule.gravity"},
            {"buildpaliDoTrampleFarmland", "gui.panel.world.rule.trample"},
            {"buildpaliPlayerInvulnerability", "gui.panel.world.rule.invulnerable"},
        };
        for (String[] rule : toggles) {
            String label = Text.translatable(rule[1]).getString();
            content.child(halfBtnRow(
                Text.translatable("gui.panel.world.off", label).getString(), b -> GuiEditorPackets.world("rule", rule[0] + "=false"),
                Text.translatable("gui.panel.world.on", label).getString(), b -> GuiEditorPackets.world("rule", rule[0] + "=true")));
        }

        // Animated rebuild (Axiom's window): the selection builds itself on screen, for recording
        content.child(sectionHeader(Text.translatable("gui.panel.rebuild.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.rebuild.hint").getString()));
        EditorState rst = EditorState.get();
        content.child(buildSliderRow(Text.translatable("gui.panel.rebuild.speed").getString(), 1, 200,
            Math.clamp(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild.speed, 1, 200),
            v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild.speed = v));
        String[] orderKeys = {"bottom_up", "center_out", "random"};
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.rebuild.order.bottom_up").getString(),
            Text.translatable("gui.panel.rebuild.order.center_out").getString(),
            Text.translatable("gui.panel.rebuild.order.random").getString()
        }, i -> {
            var order = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild.Order.values()[Math.min(i, orderKeys.length - 1)];
            if (rst.selectionPos1 == null || rst.selectionPos2 == null) {
                rst.showToast(Text.translatable("gui.panel.rebuild.no_selection").getString(), true);
                return;
            }
            int n = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild.start(
                rst.selectionPos1, rst.selectionPos2, order, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild.speed);
            rst.showToast(n < 0
                ? Text.translatable("gui.panel.rebuild.too_big", dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild.MAX_BLOCKS).getString()
                : Text.translatable("gui.panel.rebuild.started", n).getString(), n < 0);
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.rebuild.stop").getString(),
            b -> dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild.stop()));

        // Capabilities (Axiom's building aids, for playing in the world, not only the editor)
        content.child(sectionHeader(Text.translatable("gui.panel.cap.header").getString()));
        String capOn = Text.translatable("gui.panel.sym.on").getString(), capOff = Text.translatable("gui.panel.sym.off").getString();
        java.util.function.BiFunction<String, Boolean, String> capLabel =
            (key, on) -> Text.translatable(key, on ? capOn : capOff).getString();
        content.child(halfBtnRow(
            capLabel.apply("gui.panel.cap.reach", CapabilityState.infiniteReach), b -> {
                CapabilityState.setInfiniteReach(!CapabilityState.infiniteReach);
                if (onRebuild != null) onRebuild.run();
            },
            capLabel.apply("gui.panel.cap.bulldozer", CapabilityState.bulldozer), b -> {
                CapabilityState.bulldozer = !CapabilityState.bulldozer;
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(halfBtnRow(
            capLabel.apply("gui.panel.cap.fast_place", CapabilityState.fastPlace), b -> {
                CapabilityState.fastPlace = !CapabilityState.fastPlace;
                if (onRebuild != null) onRebuild.run();
            },
            capLabel.apply("gui.panel.cap.angel", CapabilityState.angelPlacement), b -> {
                CapabilityState.angelPlacement = !CapabilityState.angelPlacement;
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(halfBtnRow(
            capLabel.apply("gui.panel.cap.replace", CapabilityState.replaceMode), b -> {
                CapabilityState.replaceMode = !CapabilityState.replaceMode;
                if (onRebuild != null) onRebuild.run();
            },
            capLabel.apply("gui.panel.cap.tinker", CapabilityState.tinker), b -> {
                CapabilityState.tinker = !CapabilityState.tinker;
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(fullWidthBtn(capLabel.apply("gui.panel.cap.force", CapabilityState.forcePlace), b -> {
            CapabilityState.forcePlace = !CapabilityState.forcePlace;
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(capLabel.apply("gui.panel.cap.no_clip", CapabilityState.noClip), b -> {
            CapabilityState.setNoClip(!CapabilityState.noClip);
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(capLabel.apply("gui.panel.cap.phantom", CapabilityState.phantom), b -> {
            CapabilityState.setPhantom(!CapabilityState.phantom);
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(capLabel.apply("gui.panel.cap.no_updates", CapabilityState.noUpdates), b -> {
            CapabilityState.setNoUpdates(!CapabilityState.noUpdates);
            if (onRebuild != null) onRebuild.run();
        }));

        // Annotations (Axiom's): notes pinned to blocks, floating in the world while you build
        content.child(sectionHeader(Text.translatable("gui.panel.notes.header").getString()));
        var noteBox = Components.textBox(Sizing.fill(100), "");
        noteBox.setMaxLength(64);
        noteBox.setSuggestion(Text.translatable("gui.panel.notes.hint").getString());
        noteBox.onChanged().subscribe(v -> noteBox.setSuggestion(v == null || v.isEmpty()
            ? Text.translatable("gui.panel.notes.hint").getString() : null));
        content.child(w(noteBox));
        boolean shown = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore.isVisible();
        content.child(halfBtnRow(
            Text.translatable("gui.panel.notes.add").getString(), b -> {
                var mc = net.minecraft.client.MinecraftClient.getInstance();
                net.minecraft.util.math.BlockPos at = mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult bhr
                        && bhr.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK
                    ? bhr.getBlockPos() : (mc.player != null ? mc.player.getBlockPos() : null);
                if (dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore.add(noteBox.getText(), at)
                        && onRebuild != null) onRebuild.run();
            },
            Text.translatable(shown ? "gui.panel.notes.hide" : "gui.panel.notes.show").getString(), b -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore.setVisible(!shown);
                if (onRebuild != null) onRebuild.run();
            }));
        for (var note : dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore.list()) {
            content.child(halfBtnRow(
                "✎ " + note.text(), b -> { },
                Text.translatable("gui.panel.views.delete").getString(), b -> {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore.remove(note);
                    if (onRebuild != null) onRebuild.run();
                }));
        }

        // Saved views (Axiom's Views): camera spots to come back to
        content.child(sectionHeader(Text.translatable("gui.panel.views.header").getString()));
        var viewName = Components.textBox(Sizing.fill(100), "view_1");
        content.child(w(viewName));
        content.child(fullWidthBtn(Text.translatable("gui.panel.views.save").getString(), b -> {
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore.save(viewName.getText())) {
                EditorState.get().showToast(Text.translatable("gui.panel.views.saved", viewName.getText().trim()).getString(), false);
            }
            if (onRebuild != null) onRebuild.run();
        }));
        var views = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore.list();
        if (views.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.views.none").getString()));
        for (var v : views) {
            content.child(halfBtnRow(
                "▶ " + v.name(), b -> {
                    if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore.go(v.name())) {
                        EditorState.get().showToast(Text.translatable("gui.panel.views.elsewhere").getString(), true);
                    }
                },
                Text.translatable("gui.panel.views.delete").getString(), b -> {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore.delete(v.name());
                    if (onRebuild != null) onRebuild.run();
                }));
        }
    }

    /**
     * Biome paint and tree planting (Axiom's biome tool): pick a biome from the world's own
     * registry (modded ones too), then click or drag in the viewport. Both tools used to arm
     * with a fixed plains / oak, and nothing in the editor could change them.
     */
    public static void buildBiomeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.biome.header").getString()));
        boolean painting = "biome_paint".equals(st.activeTool);
        content.child(infoLabel(Text.translatable(painting ? "gui.panel.biome.painting" : "gui.panel.biome.current",
            biomeName(st.biomeToolId)).getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.biome.radius").getString(), 0, 16,
            Math.clamp(st.biomeToolRadius, 0, 16), v -> st.biomeToolRadius = v));
        // only the list is refilled as you type, so the box keeps its focus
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

        // Clentaminator (Axiom's): terrain dressing sprayed around the clicked block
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

    /** The biomes whose id or name contains {@code query}; picking one arms the biome tool with it. */
    private static void fillBiomeList(FlowLayout list, String query, Runnable onRebuild) {
        list.clearChildren();
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.world == null) return;
        EditorState st = EditorState.get();
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        var ids = mc.world.getRegistryManager().get(net.minecraft.registry.RegistryKeys.BIOME).getIds().stream()
            .map(Identifier::toString).sorted().toList();
        int shown = 0;
        for (String id : ids) {
            String name = biomeName(id);
            if (!q.isEmpty() && !id.contains(q) && !name.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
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

    private static String biomeName(String id) {
        Identifier i = Identifier.tryParse(id == null ? "" : id);
        if (i == null) return String.valueOf(id);
        String key = "biome." + i.getNamespace() + "." + i.getPath();
        return net.minecraft.client.resource.language.I18n.hasTranslation(key)
            ? net.minecraft.client.resource.language.I18n.translate(key) : i.getPath();
    }

    /**
     * Display entities (Axiom's): place a block, item or text display at the aimed block, then
     * pick one nearby to change its size, turn or content, or remove it. All undoable.
     */
    private static void displaySection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.display.header").getString()));
        String[] kinds = { "block", "item", "text" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.display.block").getString(),
            Text.translatable("gui.panel.display.item").getString(),
            Text.translatable("gui.panel.display.text").getString()
        }, i -> {
            st.displayKind = kinds[Math.min(i, kinds.length - 1)];
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(infoLabel(Text.translatable("gui.panel.display.content." + st.displayKind).getString()));
        var box = Components.textBox(Sizing.fill(100), st.displayContent);
        box.setMaxLength(200);
        box.onChanged().subscribe(v -> st.displayContent = v == null ? "" : v);
        content.child(w(box));
        content.child(buildSliderRow(Text.translatable("gui.panel.display.scale").getString(), 1, 40,
            Math.clamp(st.displayScaleTenths, 1, 40), v -> st.displayScaleTenths = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.display.yaw").getString(), 0, 23,
            Math.clamp(st.displayYaw / 15, 0, 23), v -> st.displayYaw = v * 15));
        content.child(fullWidthBtn(Text.translatable("gui.panel.display.place").getString(), b -> {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            if (mc.player == null) return;
            net.minecraft.util.math.BlockPos at = mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult bhr
                    && bhr.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK
                ? bhr.getBlockPos().offset(bhr.getSide()) : mc.player.getBlockPos();
            GuiEditorPackets.displaySpawn(at, st.displayKind, st.displayContent, st.displayScaleTenths / 10f, st.displayYaw);
        }));
        // the displays near you: pick one to change or remove it
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        var near = mc.world.getEntitiesByClass(net.minecraft.entity.decoration.DisplayEntity.class,
            mc.player.getBoundingBox().expand(24), e -> true);
        near.sort(java.util.Comparator.comparingDouble(e -> e.squaredDistanceTo(mc.player)));
        if (near.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.display.none").getString()));
        for (int i = 0; i < Math.min(8, near.size()); i++) {
            var e = near.get(i);
            boolean sel = e.getUuid().equals(st.displaySelected);
            String label = (sel ? "§e▸ " : "§7• ") + e.getType().getName().getString()
                + " §8" + String.format(java.util.Locale.ROOT, "%.0fm", Math.sqrt(e.squaredDistanceTo(mc.player)));
            content.child(fullWidthBtn(label, b -> {
                st.displaySelected = e.getUuid();
                if (onRebuild != null) onRebuild.run();
            }));
        }
        if (st.displaySelected != null) {
            content.child(halfBtnRow(
                Text.translatable("gui.panel.display.apply").getString(),
                    b -> GuiEditorPackets.displayEdit(st.displaySelected, st.displayContent, st.displayScaleTenths / 10f, st.displayYaw),
                Text.translatable("gui.panel.display.delete").getString(), b -> {
                    GuiEditorPackets.displayDelete(st.displaySelected);
                    st.displaySelected = null;
                    if (onRebuild != null) onRebuild.run();
                }));
        }
    }

    public static void buildNbtView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.nbt.flip_half").getString(), b -> CommandBuilder.sendQuickStateFlipCommand("half"),
            Text.translatable("gui.panel.nbt.rotate_facing").getString(), b -> CommandBuilder.sendQuickStateFlipCommand("facing")
        ));
        content.child(infoLabel(Text.translatable("gui.panel.nbt.sign_editor").getString()));
        var l1 = Components.textBox(Sizing.fill(100), "BuildPali");
        var l2 = Components.textBox(Sizing.fill(100), "Studio 2.0");
        content.child(w(l1));
        content.child(w(l2));
        content.child(fullWidthBtn(Text.translatable("gui.panel.nbt.apply_sign").getString(), b -> CommandBuilder.sendSignTextUpdateCommand(l1.getText(), l2.getText(), "", "")));
        displaySection(content, onRebuild);
    }

    public static void buildHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.hist.header").getString()));
        historyTimeline(content, onRebuild);
        content.child(halfBtnRow(
            Text.translatable("gui.panel.hist.undo").getString(), b -> CommandBuilder.sendUndoCommand(),
            Text.translatable("gui.panel.hist.redo").getString(), b -> CommandBuilder.sendRedoCommand()
        ));
        var snapBox = Components.textBox(Sizing.fill(100), "snapshot1");
        content.child(w(snapBox));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.hist.snapshot").getString(), b -> CommandBuilder.sendSnapshotCommand(snapBox.getText()),
            Text.translatable("gui.panel.hist.restore").getString(), b -> CommandBuilder.sendRestoreCommand(snapBox.getText())
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    /**
     * The history view (Axiom's History window): what undo and redo would do, newest nearest
     * "now". Clicking a past row goes back to just before it; a future row, forward through it.
     */
    private static void historyTimeline(FlowLayout content, Runnable onRebuild) {
        GuiEditorPackets.historyList();   // answered asynchronously: Refresh redraws with it
        content.child(fullWidthBtn(Text.translatable("gui.panel.hist.refresh").getString(), b -> {
            GuiEditorPackets.historyList();
            if (onRebuild != null) onRebuild.run();
        }));
        var redo = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore.redoRows();
        var undo = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore.undoRows();
        // the future at the top (furthest first), then now, then the past (newest first)
        for (int i = redo.size() - 1; i >= 0; i--) {
            final int steps = i + 1;
            content.child(fullWidthBtn("§8↷ " + historyRow(redo.get(i)), b -> {
                GuiEditorPackets.op("redo_to", steps);
                GuiEditorPackets.historyList();
            }));
        }
        content.child(infoLabel(Text.translatable("gui.panel.hist.now").getString()));
        if (undo.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.hist.empty").getString()));
        for (int i = 0; i < undo.size(); i++) {
            final int steps = i + 1;
            content.child(fullWidthBtn("§7↶ " + historyRow(undo.get(i)), b -> {
                GuiEditorPackets.op("undo_to", steps);
                GuiEditorPackets.historyList();
            }));
        }
    }

    private static String historyRow(String row) {
        int tab = row.indexOf('\t');
        return tab < 0 ? row : row.substring(tab + 1) + " §8" + row.substring(0, tab);
    }

    public static void buildClipboardView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.clip.header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.copy").getString(), b -> CommandBuilder.sendCopyCommand(),
            Text.translatable("gui.panel.clip.cut").getString(), b -> CommandBuilder.sendCommand("cut")
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.rotate").getString(), b -> CommandBuilder.sendRotateCommand(90),
            Text.translatable("gui.panel.clip.flip").getString(), b -> CommandBuilder.sendFlipCommand("x")
        ));
        // scale (Axiom's Rotate/Scale Placement): nearest block, the preview follows
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.scale_up").getString(), b -> GuiEditorPackets.op("clip_scale", 200),
            Text.translatable("gui.panel.clip.scale_down").getString(), b -> GuiEditorPackets.op("clip_scale", 50)));
        content.child(fullWidthBtn(Text.translatable("gui.panel.clip.paste").getString(), b -> CommandBuilder.sendPasteCommand()));
        // the clipboard as a share code (click the chat line to copy); in someone's editor it offers to install
        content.child(fullWidthBtn(Text.translatable("gui.panel.clip.share_code").getString(), b -> GuiEditorPackets.bpCommand("schem code")));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
        clipboardInstallSection(content, onRebuild);
    }

    public static void buildRegionInfoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.region.header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.region.size").getString(), b -> CommandBuilder.sendRegionSizeCommand(),
            Text.translatable("gui.panel.region.center").getString(), b -> CommandBuilder.sendRegionCenterCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.region.distr").getString(), b -> CommandBuilder.sendRegionDistrCommand(),
            Text.translatable("gui.panel.region.distr_detail").getString(), b -> CommandBuilder.sendRegionDistrDetailedCommand()
        ));
    }

    /** The palette's search text (kept while the panel is rebuilt). */
    private static String paletteQuery = "";

    /** Presets the palette's search (the editor test harness). */
    public static void setPaletteQuery(String q) {
        paletteQuery = q == null ? "" : q;
    }

    /**
     * Block palette (Axiom's Inventory / Active Block): every block that has an item, as its
     * icon; clicking one makes it the material the brush, the shape and text tools use —
     * no typing block ids.
     */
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

    private static void fillPalette(FlowLayout grid, io.wispforest.owo.ui.component.LabelComponent active) {
        grid.clearChildren();
        String q = paletteQuery.trim().toLowerCase(java.util.Locale.ROOT);
        int shown = 0;
        for (var block : net.minecraft.registry.Registries.BLOCK) {
            var item = block.asItem();
            if (item == net.minecraft.item.Items.AIR) continue;
            Identifier id = net.minecraft.registry.Registries.BLOCK.getId(block);
            String name = block.getName().getString();
            if (!q.isEmpty() && !id.getPath().contains(q) && !name.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            if (++shown > 160) {
                grid.child(Components.label(Text.translatable("gui.panel.palette.more")));
                break;
            }
            String blockId = "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
            var icon = Components.item(new net.minecraft.item.ItemStack(item));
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

    /** The picked block becomes the material of the brush and of the shape and text tools. */
    public static void pickBlock(String blockId) {
        EditorState st = EditorState.get();
        st.brushBlock = blockId;
        st.shapePreviewMaterial = blockId;
        if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
        GhostPreviewRenderer.invalidateCache();
        st.showToast(Text.translatable("gui.panel.palette.picked", blockId).getString(), false);
    }

    public static void buildCreativeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.creative.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.creative.desc").getString()));
    }
}