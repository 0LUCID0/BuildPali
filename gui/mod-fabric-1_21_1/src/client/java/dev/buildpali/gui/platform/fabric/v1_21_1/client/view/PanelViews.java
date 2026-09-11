package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import java.util.function.IntConsumer;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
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
            case CREATIVE, INVENTORY -> PanelViews::buildCreativeView;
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
        return col;
    }

    private static final java.util.Set<String> INTERACTIVE_BRUSHES =
        java.util.Set.of("sphere", "pattern", "replace", "smooth", "erosion", "raise", "lower", "flatten", "paint", "scatter",
            "splatter", "fill", "cyl", "snow", "gravity", "noise", "layer");

    /** 현재 브러시 파라미터를 서버에 바인딩 (C2S configure 패킷). */
    private static void reconfigureBrush(EditorState st) {
        int r = Math.max(1, st.brushRadius);
        int amt = Math.max(1, st.brushAmount);
        String block = st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock;
        String mask = st.brushMask == null ? "" : st.brushMask.trim();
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
        btn.renderer(armed
                ? ButtonComponent.Renderer.flat(0xFF1D4ED8, 0xFF2563EB, 0xFF1E3A8A)
                : ButtonComponent.Renderer.flat(0xFF2A2A2E, 0xFF3D3D44, 0xFF1A1A1C));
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
            btn.renderer(ButtonComponent.Renderer.flat(0xFF2A2A2E, 0xFF3D3D44, 0xFF1A1A1C));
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
        // Physics for this player's edits (/bp util physics): off = sand stays, water still.
        var es = EditorState.get();
        content.child(fullWidthBtn(Text.translatable(es.physicsEnabled
                ? "gui.panel.edit.physics_on" : "gui.panel.edit.physics_off").getString(), b -> {
            es.physicsEnabled = !es.physicsEnabled;
            GuiEditorPackets.op("physics", "", 1, es.physicsEnabled ? "on" : "off", "");
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    public static void buildBrushView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 브러시 도구: 종류 + 반경 + 재료. 구/원기둥은 AXIOM 스타일 뷰포트 드래그 페인트.
        EditorState st = EditorState.get();
        if (st.brushType == null || st.brushType.isBlank()) st.brushType = "sphere";

        content.child(infoLabel(Text.translatable("gui.panel.brush.type").getString()));
        String[] modeKeys = { "sphere", "pattern", "replace", "smooth", "erosion", "raise", "lower",
                              "flatten", "paint", "scatter", "splatter", "fill", "cyl", "snow", "gravity", "noise", "layer" };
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
            Text.translatable("gui.panel.brush.mode.layer").getString()
        };
        content.child(optionChips(modeLabels, i -> {
            st.brushType = modeKeys[Math.min(i, modeKeys.length - 1)];
            if ("left_brush".equals(st.activeTool)) st.deactivateActiveTool();
            EditorState.get().showToast(Text.translatable("gui.panel.brush.toast", st.brushType).getString(), false);
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(buildSliderRow(Text.translatable("gui.panel.brush.radius").getString(), 1, 20,
                Math.max(1, st.brushRadius), v -> st.brushRadius = v));

        // raise/lower 는 층 수, flatten 은 평탄화 허용 깊이 — 둘 다 amount 를 쓴다.
        java.util.Set<String> AMOUNT_BRUSHES =
                java.util.Set.of("raise", "lower", "flatten", "scatter", "splatter", "fill", "cyl");
        boolean usesAmount = AMOUNT_BRUSHES.contains(st.brushType);
        if (usesAmount) {
            boolean isDensity = "scatter".equals(st.brushType) || "splatter".equals(st.brushType);
            String amountKey = isDensity ? "gui.panel.brush.density"
                    : "flatten".equals(st.brushType) || "fill".equals(st.brushType) ? "gui.panel.brush.depth"
                    : "cyl".equals(st.brushType) ? "gui.panel.brush.height"
                    : "gui.panel.brush.amount";
            int amountMax = isDensity ? 100 : "cyl".equals(st.brushType) ? 64 : 20;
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
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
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
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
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
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(4)));
    }

    public static void buildSelectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 선택 도구: GUI는 플레이어 좌표/시선이 아니라 3D 기즈모·선택 영역이 기준이다.
        content.child(infoLabel(Text.translatable("gui.panel.sel.gizmo_hint").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.sel.mode").getString()));
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.sel.mode.cuboid").getString(),
            Text.translatable("gui.panel.sel.mode.extend").getString(),
            Text.translatable("gui.panel.sel.mode.poly").getString()
        }, i -> {
            String m = switch (i) { case 1 -> "extend"; case 2 -> "poly"; default -> "cuboid"; };
            CommandBuilder.sendSelModeCommand(m);
        }));
        content.child(buildSliderRow(Text.translatable("gui.panel.sel.amount").getString(), 1, 16, 1, v -> {}));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sel.expand").getString(), b -> CommandBuilder.sendExpandCommand(1),
            Text.translatable("gui.panel.sel.contract").getString(), b -> CommandBuilder.sendContractCommand(1)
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
        content.child(halfBtnRow(
            Text.translatable("gui.panel.mask.btn_set").getString(), b -> CommandBuilder.sendMaskCommand(maskBox.getText()),
            Text.translatable("gui.panel.mask.btn_clear").getString(), b -> CommandBuilder.sendMaskClearCommand()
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
        content.child(buildSliderRow(Text.translatable("gui.panel.terrain.radius").getString(), 1, 50, 8, v -> {}));
        content.child(buildSliderRow(Text.translatable("gui.panel.terrain.strength").getString(), 1, 10, 5, v -> {}));
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.apply").getString(), b -> {
            if ("flatten".equals(mode[0])) CommandBuilder.sendTerrainGenerateCommand("flat", 16);
            else CommandBuilder.sendTerrainBrushCommand(mode[0], 8, 0.5);
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(4)));
    }

    // ── 우측 도크 패널(정보/보조 뷰) ──────────────────────

    /**
     * 블루프린트 브라우저 (AXIOM 스타일). 이름을 외워서 타이핑하는 대신 서버가 보내준
     * 스키매틱 목록을 그대로 보여주고, 한 줄을 고르면 클립보드로 불러와 뷰포트에
     * 실블록 고스트로 미리보기가 뜬다. 배치는 기존 붙여넣기 흐름을 그대로 쓴다.
     */
    public static void buildIoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.io.header").getString()));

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
     * and crops growing. Runs the vanilla commands as the player, so their permission applies.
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
    }

    public static void buildHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.hist.header").getString()));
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
        content.child(fullWidthBtn(Text.translatable("gui.panel.clip.paste").getString(), b -> CommandBuilder.sendPasteCommand()));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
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

    public static void buildCreativeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.creative.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.creative.desc").getString()));
    }
}