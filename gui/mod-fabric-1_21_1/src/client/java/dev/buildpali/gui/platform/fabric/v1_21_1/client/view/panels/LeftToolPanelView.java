package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.MicroIconButton;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class LeftToolPanelView {

    private static final ItemStack ICON_BOOK = new ItemStack(Items.WRITABLE_BOOK);
    private static final ItemStack ICON_BARRIER = new ItemStack(Items.BARRIER);
    private static final ItemStack ICON_NETHER_STAR = new ItemStack(Items.NETHER_STAR);
    private static final ItemStack ICON_OAK_SAPLING = new ItemStack(Items.OAK_SAPLING);

    /** 왼쪽 도구 도크: '도구 종류 선택 -> 그 도구의 세부 옵션'. (AXIOM 모델) */
    public static void buildLeftToolView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BuildPaliOwoMainScreen.LeftToolMenu menu = mainScreen != null ? mainScreen.getLeftToolMenu() : BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE;

        EditorState st = EditorState.get();

        // ══════════════════════════════════════════════════════
        // [1] GLOBAL ACTIONS (글로벌 고정 액션 바 - 2줄)
        // ══════════════════════════════════════════════════════
        content.child(sectionHeader(Text.translatable("gui.panel.actions.header").getString()));

        FlowLayout aRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        aRow1.gap(2);
        aRow1.padding(Insets.of(1, 0, 1, 0));
        // 1. 실행 취소 (Undo)
        aRow1.child(w(MicroIconButton.symbol("↶", Text.translatable("gui.panel.actions.undo").getString(), Text.translatable("gui.panel.actions.undo.tip").getString(), false, b -> {
            CommandBuilder.sendUndoCommand();
        })));
        // 2. 다시 실행 (Redo)
        aRow1.child(w(MicroIconButton.symbol("↷", Text.translatable("gui.panel.actions.redo").getString(), Text.translatable("gui.panel.actions.redo.tip").getString(), false, b -> {
            CommandBuilder.sendRedoCommand();
        })));
        // 3. 잘라내기 (Cut)
        aRow1.child(w(MicroIconButton.symbol("✂", Text.translatable("gui.panel.actions.cut").getString(), Text.translatable("gui.panel.actions.cut.tip").getString(), false, b -> {
            CommandBuilder.sendCommand("clip cut");
            st.showToast(Text.translatable("gui.toast.clip_cut").getString(), false);
        })));
        // 4. 붙여넣기 (Paste)
        aRow1.child(w(MicroIconButton.symbol("📋", Text.translatable("gui.panel.actions.paste").getString(), Text.translatable("gui.panel.actions.paste.tip").getString(), false, b -> {
            CommandBuilder.sendPasteCommand();
        })));
        content.child(aRow1);

        FlowLayout aRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        aRow2.gap(2);
        aRow2.padding(Insets.of(1, 0, 1, 0));
        // 5. 복사 (Copy)
        aRow2.child(w(MicroIconButton.item(ICON_BOOK, Text.translatable("gui.panel.actions.copy").getString(), Text.translatable("gui.panel.actions.copy.tip").getString(), false, b -> {
            CommandBuilder.sendCopyCommandWithTracking();
        })));
        // 6. 채우기 (Fill)
        aRow2.child(w(MicroIconButton.symbol("⬚", Text.translatable("gui.panel.actions.fill").getString(), Text.translatable("gui.panel.actions.fill.tip").getString(), false, b -> {
            var state = WorldEditorPanelState.get();
            String pat = (state != null) ? state.buildPatternExpr() : "stone";
            CommandBuilder.sendSetCommand(pat);
        })));
        // 7. 비우기 (Air)
        aRow2.child(w(MicroIconButton.symbol("∅", Text.translatable("gui.panel.actions.air").getString(), Text.translatable("gui.panel.actions.air.tip").getString(), false, b -> {
            CommandBuilder.sendSetCommand("air");
        })));
        // 8. 선택 해제 (Clr)
        aRow2.child(w(MicroIconButton.item(ICON_BARRIER, Text.translatable("gui.panel.actions.clear").getString(), Text.translatable("gui.panel.actions.clear.tip").getString(), false, b -> {
            CommandBuilder.sendClearSelectionCommand();
        })));
        content.child(aRow2);

        // ══════════════════════════════════════════════════════
        // [2] VIEWPORT TOOLS (3D 활성 도구 팔레트 - 4줄)
        // ══════════════════════════════════════════════════════
        content.child(sectionHeader(Text.translatable("gui.panel.tools.header").getString()));

        // Row 1: 선택 계열
        FlowLayout tRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow1.gap(2);
        tRow1.padding(Insets.of(1, 0, 1, 0));
        // 1. Box Select
        tRow1.child(w(MicroIconButton.icon(GuiIconResources.icon("selection_box"), Text.translatable("gui.panel.tools.box").getString(), Text.translatable("gui.panel.tools.box.tip").getString(),
                "box_select".equals(st.activeTool), b -> {
                    if ("box_select".equals(st.activeTool)) st.deactivateActiveTool();
                    else {
                        st.activateBoxSelectTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        // 2. Magic Select
        tRow1.child(w(MicroIconButton.item(ICON_NETHER_STAR, Text.translatable("gui.panel.tools.magic").getString(), Text.translatable("gui.panel.tools.magic.tip").getString(),
                "magic_select".equals(st.activeTool), b -> {
                    if ("magic_select".equals(st.activeTool)) st.deactivateActiveTool();
                    else {
                        st.activateMagicSelectTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        // 3. Freehand / Lasso Select
        boolean isFree = "freehand_select".equals(st.activeTool) || "lasso_select".equals(st.activeTool);
        tRow1.child(w(MicroIconButton.symbol("✎", Text.translatable("gui.panel.tools.free").getString(), Text.translatable("gui.panel.tools.free.tip").getString(),
                isFree, b -> {
                    if (isFree) st.deactivateActiveTool();
                    else {
                        st.activateFreehandSelectTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        // 4. 3D 계측자 (Ruler)
        boolean isRuler = "ruler".equals(st.activeTool);
        tRow1.child(w(MicroIconButton.symbol("📐", Text.translatable("gui.panel.tools.ruler").getString(), Text.translatable("gui.panel.tools.ruler.tip").getString(),
                isRuler, b -> {
                    if (isRuler) st.deactivateActiveTool();
                    else {
                        st.activateRulerTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(tRow1);

        // Row 2: 공간 변형 & 기즈모 빌더 계열 (Extrude, Rotate, Move, Stack)
        FlowLayout tRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow2.gap(2);
        tRow2.padding(Insets.of(1, 0, 1, 0));
        // 5. Extrude (면 돌출 / 푸시풀)
        boolean isExtrude = "extrude".equals(st.builderTool);
        tRow2.child(w(MicroIconButton.symbol("⇪", Text.translatable("gui.panel.tools.ext").getString(), Text.translatable("gui.panel.tools.ext.tip").getString(),
                isExtrude, b -> {
                    st.builderTool = isExtrude ? "" : "extrude";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Extrude", Text.translatable(isExtrude ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        // 6. Rotate (3축 회전 링 기즈모)
        boolean isRotate = "rotate".equals(st.builderTool);
        tRow2.child(w(MicroIconButton.symbol("↻", Text.translatable("gui.panel.tools.rot").getString(), Text.translatable("gui.panel.tools.rot.tip").getString(),
                isRotate, b -> {
                    st.builderTool = isRotate ? "" : "rotate";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Rotate", Text.translatable(isRotate ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        // 7. Move (3축 이동 기즈모)
        boolean isMove = "move".equals(st.builderTool);
        tRow2.child(w(MicroIconButton.symbol("⇸", Text.translatable("gui.panel.tools.move").getString(), Text.translatable("gui.panel.tools.move.tip").getString(),
                isMove, b -> {
                    st.builderTool = isMove ? "" : "move";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Move", Text.translatable(isMove ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        // 8. Flip (대칭 반전)
        boolean isFlip = "flip".equals(st.builderTool);
        tRow2.child(w(MicroIconButton.symbol("⇋", Text.translatable("gui.panel.tools.flip").getString(), Text.translatable("gui.panel.tools.flip.tip").getString(),
                isFlip, b -> {
                    st.builderTool = isFlip ? "" : "flip";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Flip", Text.translatable(isFlip ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(tRow2);

        // Row 3: 조각 & 지형 브러시 계열
        FlowLayout tRow3 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow3.gap(2);
        tRow3.padding(Insets.of(1, 0, 1, 0));
        // 9. 구형 브러시 (Sph)
        boolean isSph = "left_brush".equals(st.activeTool) && "sphere".equals(st.brushType);
        tRow3.child(w(MicroIconButton.icon(GuiIconResources.icon("sphere"), Text.translatable("gui.panel.tools.sph").getString(), Text.translatable("gui.panel.tools.sph.tip").getString(),
                isSph, b -> {
                    if (isSph) st.deactivateActiveTool();
                    else {
                        st.brushType = "sphere";
                        BrushPanelView.armBrushPaint(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        // 10. 스무딩 브러시 (Smooth)
        boolean isSmooth = "left_brush".equals(st.activeTool) && "smooth".equals(st.brushType);
        tRow3.child(w(MicroIconButton.symbol("〰", Text.translatable("gui.panel.tools.smooth").getString(), Text.translatable("gui.panel.tools.smooth.tip").getString(),
                isSmooth, b -> {
                    if (isSmooth) st.deactivateActiveTool();
                    else {
                        st.brushType = "smooth";
                        BrushPanelView.armBrushPaint(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        // 11. 노이즈 브러시 (Noise)
        boolean isNoise = "left_brush".equals(st.activeTool) && "noise".equals(st.brushType);
        tRow3.child(w(MicroIconButton.symbol("▨", Text.translatable("gui.panel.tools.noise").getString(), Text.translatable("gui.panel.tools.noise.tip").getString(),
                isNoise, b -> {
                    if (isNoise) st.deactivateActiveTool();
                    else {
                        st.brushType = "noise";
                        BrushPanelView.armBrushPaint(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        // 12. 지형 브러시 (Terra)
        boolean isTerra = "left_brush".equals(st.activeTool) && ("erosion".equals(st.brushType) || "flatten".equals(st.brushType));
        tRow3.child(w(MicroIconButton.icon(GuiIconResources.WORLD, Text.translatable("gui.panel.tools.terra").getString(), Text.translatable("gui.panel.tools.terra.tip").getString(),
                isTerra, b -> {
                    if (isTerra) st.deactivateActiveTool();
                    else {
                        st.brushType = "erosion";
                        BrushPanelView.armBrushPaint(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.TERRAIN);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(tRow3);

        // Row 4: 도형 & 식생 스탬프 계열
        FlowLayout tRow4 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow4.gap(2);
        tRow4.padding(Insets.of(1, 0, 1, 0));
        // 13. 큐브 스탬프 (Cube)
        boolean isCube = "shape".equals(st.activeTool) && "cube".equals(st.shapePreviewType);
        tRow4.child(w(MicroIconButton.icon(GuiIconResources.icon("cube"), Text.translatable("gui.panel.tools.cube").getString(), Text.translatable("gui.panel.tools.cube.tip").getString(),
                isCube, b -> {
                    if (isCube) st.deactivateShapeTool();
                    else {
                        st.activateShapeTool("cube", st.shapePreviewMaterial != null ? st.shapePreviewMaterial : "stone", Math.max(1, st.shapePreviewRadius), st.shapePreviewHeight);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        // 14. 원기둥 스탬프 (Cyl)
        boolean isCyl = "shape".equals(st.activeTool) && "cylinder".equals(st.shapePreviewType);
        tRow4.child(w(MicroIconButton.symbol("⚪", Text.translatable("gui.panel.tools.cyl").getString(), Text.translatable("gui.panel.tools.cyl.tip").getString(),
                isCyl, b -> {
                    if (isCyl) st.deactivateShapeTool();
                    else {
                        st.activateShapeTool("cylinder", st.shapePreviewMaterial != null ? st.shapePreviewMaterial : "stone", Math.max(1, st.shapePreviewRadius), st.shapePreviewHeight);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        // 15. 구형 스탬프 (SphS)
        boolean isSphShape = "shape".equals(st.activeTool) && "sphere".equals(st.shapePreviewType);
        tRow4.child(w(MicroIconButton.symbol("⬤", Text.translatable("gui.panel.tools.sphs").getString(), Text.translatable("gui.panel.tools.sphs.tip").getString(),
                isSphShape, b -> {
                    if (isSphShape) st.deactivateShapeTool();
                    else {
                        st.activateShapeTool("sphere", st.shapePreviewMaterial != null ? st.shapePreviewMaterial : "stone", Math.max(1, st.shapePreviewRadius), st.shapePreviewHeight);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        // 16. 식생/나무 스탬프 (Tree)
        boolean isTree = "tree_plant".equals(st.activeTool);
        tRow4.child(w(MicroIconButton.item(ICON_OAK_SAPLING, Text.translatable("gui.panel.tools.tree").getString(), Text.translatable("gui.panel.tools.tree.tip").getString(),
                isTree, b -> {
                    if (isTree) st.deactivateActiveTool();
                    else {
                        st.activateTreePlantTool(st.treePlantType != null ? st.treePlantType : "oak");
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.GENERATE);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(tRow4);

        // Row 5: 3D 선/곡선/복제 계열 (Line, Catenary, Path, Stack)
        FlowLayout tRow5 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow5.gap(2);
        tRow5.padding(Insets.of(1, 0, 1, 0));
        // 17. 3D 직선 (Line)
        boolean isLine = "line".equals(st.activeTool);
        tRow5.child(w(MicroIconButton.symbol("📏", Text.translatable("gui.panel.tools.line").getString(), Text.translatable("gui.panel.tools.line.tip").getString(),
                isLine, b -> {
                    if (isLine) st.deactivateActiveTool();
                    else {
                        st.activateLineTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        // 18. 3D 현수선 (Cat)
        boolean isCatenary = "catenary".equals(st.activeTool);
        tRow5.child(w(MicroIconButton.symbol("〰", Text.translatable("gui.panel.tools.cat").getString(), Text.translatable("gui.panel.tools.cat.tip").getString(),
                isCatenary, b -> {
                    if (isCatenary) st.deactivateActiveTool();
                    else {
                        st.activateCatenaryTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        // 19. 3D 곡선 경로 (Path)
        boolean isPath = "path".equals(st.activeTool);
        tRow5.child(w(MicroIconButton.symbol("⤳", Text.translatable("gui.panel.tools.path").getString(), Text.translatable("gui.panel.tools.path.tip").getString(),
                isPath, b -> {
                    if (isPath) st.deactivateActiveTool();
                    else {
                        st.activatePathTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        // 20. 빌더 스택 복제 (Stack)
        boolean isStack = "stack".equals(st.builderTool);
        tRow5.child(w(MicroIconButton.symbol("⧉", Text.translatable("gui.panel.tools.stack").getString(), Text.translatable("gui.panel.tools.stack.tip").getString(),
                isStack, b -> {
                    st.builderTool = isStack ? "" : "stack";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Stack", Text.translatable(isStack ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(tRow5);

        // ══════════════════════════════════════════════════════
        // [3] CONTEXTUAL INSPECTOR (상황별 동적 옵션)
        // ══════════════════════════════════════════════════════
        boolean hasActiveTool = (st.activeTool != null && !st.activeTool.isBlank())
                || (st.builderTool != null && !st.builderTool.isBlank());

        if (!hasActiveTool && menu == BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE) {
            FlowLayout emptyPrompt = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            emptyPrompt.padding(Insets.of(12, 6, 12, 6));
            emptyPrompt.gap(4);
            emptyPrompt.child(w(Components.label(Text.translatable("gui.panel.empty_prompt"))));
            content.child(emptyPrompt);
        } else {
            content.child(activeToolBadge(menu));
            content.child(sectionHeader(Text.translatable("gui.panel.tool_options_header").getString()));
            if ("line".equals(st.activeTool)) {
                LinePanelView.buildLineView(content, mainScreen, onRebuild);
            } else if ("catenary".equals(st.activeTool)) {
                LinePanelView.buildCatenaryView(content, mainScreen, onRebuild);
            } else if ("path".equals(st.activeTool)) {
                BrushPanelView.pathSection(content, onRebuild);
            } else {
                switch (menu) {
                    case BRUSH_SCULPT -> BrushPanelView.buildBrushView(content, mainScreen, onRebuild);
                    case SHAPE_STAMP -> ShapePanelView.buildShapeView(content, mainScreen, onRebuild);
                    case MATERIAL_PAINT -> SelectionPanelView.buildPatternView(content, mainScreen, onRebuild);
                    case GENERATE -> ShapePanelView.buildGenerateView(content, mainScreen, onRebuild);
                    case SELECTION -> SelectionPanelView.buildSelectionView(content, mainScreen, onRebuild);
                    case MASK -> SelectionPanelView.buildMaskView(content, mainScreen, onRebuild);
                    case TERRAIN -> TerrainPanelView.buildTerrainView(content, mainScreen, onRebuild);
                    case EDIT_CORE -> OperationsPanelView.buildOperationsView(content, mainScreen, onRebuild);
                    default -> OperationsPanelView.buildOperationsView(content, mainScreen, onRebuild);
                }
            }
        }
    }

    private static FlowLayout activeToolBadge(BuildPaliOwoMainScreen.LeftToolMenu menu) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(2, 4, 3, 4));
        EditorState st = EditorState.get();
        Text text;
        if ("line".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.line");
        } else if ("catenary".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.catenary");
        } else if ("path".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.path");
        } else if (st.builderTool != null && !st.builderTool.isBlank()) {
            text = Text.translatable("gui.panel.badge.gizmo", st.builderTool.toUpperCase());
        } else {
            text = switch (menu) {
                case EDIT_CORE -> Text.translatable("gui.panel.badge.edit");
                case BRUSH_SCULPT -> Text.translatable("gui.panel.badge.brush");
                case SHAPE_STAMP -> Text.translatable("gui.panel.badge.shape");
                case GENERATE -> Text.translatable("gui.panel.badge.generate");
                case SELECTION -> Text.translatable("gui.panel.badge.selection");
                case MATERIAL_PAINT -> Text.translatable("gui.panel.badge.pattern");
                case MASK -> Text.translatable("gui.panel.badge.mask");
                case TERRAIN -> Text.translatable("gui.panel.badge.terrain");
            };
        }
        var label = Components.label(text);
        label.shadow(false);
        row.child(w(label));
        return row;
    }

    public static ButtonComponent squareToolButton(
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

            context.fill(x, y, x + w, y + h, border);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            if (sel) {
                context.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0xFF93C5FD);
            }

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

    public static ButtonComponent iconCompareButton(Identifier icon, String label) {
        var btn = Components.button(Text.empty(), b -> {});
        size(btn, Sizing.fixed(26), Sizing.fixed(26));

        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg = button.isHovered() ? 0xFF35353C : 0xFF202024;
            int border = button.isHovered() ? 0xFF555566 : 0xFF2E2E34;

            context.fill(x, y, x + w, y + h, border);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            if (icon != null) {
                int iconX = x + (w - 16) / 2;
                int iconY = y + (h - 16) / 2;
                context.drawTexture(icon, iconX, iconY, 0, 0, 16, 16, 32, 32);
            }
        });

        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, Text.literal(label));
        return btn;
    }

    /** AXIOM 스타일 인터랙티브 도구 원클릭 arm 스트립 (2줄). */
    public static FlowLayout quickToolStrip(Runnable onRebuild) {
        EditorState st = EditorState.get();
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(3);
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
                if (!BrushPanelView.INTERACTIVE_BRUSHES.contains(st.brushType)) st.brushType = "sphere";
                BrushPanelView.armBrushPaint(st);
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
}
