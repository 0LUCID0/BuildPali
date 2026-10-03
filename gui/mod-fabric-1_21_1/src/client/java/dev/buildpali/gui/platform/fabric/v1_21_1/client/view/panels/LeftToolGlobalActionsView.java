package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.MicroIconButton;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;

/**
 * 퀵 액션 바 및 3D 뷰포트 활성 도구 팔레트 렌더러 (Global Actions & Viewport Tools).
 */
public final class LeftToolGlobalActionsView {


    private LeftToolGlobalActionsView() {}

    public static void buildGlobalActions(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild, EditorState st) {
        // ══════════════════════════════════════════════════════
        // [1] GLOBAL ACTIONS (글로벌 고정 액션 바 - 2줄)
        // ══════════════════════════════════════════════════════
        content.child(sectionHeader(Text.translatable("gui.panel.actions.header").getString()));

        FlowLayout aRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        aRow1.gap(2);
        aRow1.padding(Insets.of(1, 0, 1, 0));
        // 1. 실행 취소 (Undo)
        aRow1.child(w(MicroIconButton.icon(GuiIconResources.icon16("undo"), Text.translatable("gui.panel.actions.undo").getString(), Text.translatable("gui.panel.actions.undo.tip").getString(), false, b -> {
            ClipboardCommandHelper.sendUndoCommand();
        })));
        // 2. 다시 실행 (Redo)
        aRow1.child(w(MicroIconButton.icon(GuiIconResources.icon16("redo"), Text.translatable("gui.panel.actions.redo").getString(), Text.translatable("gui.panel.actions.redo.tip").getString(), false, b -> {
            ClipboardCommandHelper.sendRedoCommand();
        })));
        // 3. 잘라내기 (Cut)
        aRow1.child(w(MicroIconButton.icon(GuiIconResources.icon16("cut"), Text.translatable("gui.panel.actions.cut").getString(), Text.translatable("gui.panel.actions.cut.tip").getString(), false, b -> {
            CommandContextHelper.sendCommand("clip cut");
            st.showToast(Text.translatable("gui.toast.clip_cut").getString(), false);
        })));
        // 4. 붙여넣기 (Paste)
        aRow1.child(w(MicroIconButton.icon(GuiIconResources.icon16("paste"), Text.translatable("gui.panel.actions.paste").getString(), Text.translatable("gui.panel.actions.paste.tip").getString(), false, b -> {
            ClipboardCommandHelper.sendPasteCommand();
        })));
        content.child(aRow1);

        FlowLayout aRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        aRow2.gap(2);
        aRow2.padding(Insets.of(1, 0, 1, 0));
        // 5. 복사 (Copy)
        aRow2.child(w(MicroIconButton.icon(GuiIconResources.icon16("copy"), Text.translatable("gui.panel.actions.copy").getString(), Text.translatable("gui.panel.actions.copy.tip").getString(), false, b -> {
            ClipboardCommandHelper.sendCopyCommandWithTracking();
        })));
        // 6. 채우기 (Fill)
        aRow2.child(w(MicroIconButton.icon(GuiIconResources.icon16("fill"), Text.translatable("gui.panel.actions.fill").getString(), Text.translatable("gui.panel.actions.fill.tip").getString(), false, b -> {
            var state = WorldEditorPanelState.get();
            String pat = (state != null) ? state.buildPatternExpr() : "stone";
            EditCommandHelper.sendSetCommand(pat);
        })));
        // 7. 비우기 (Air)
        aRow2.child(w(MicroIconButton.icon(GuiIconResources.icon16("air"), Text.translatable("gui.panel.actions.air").getString(), Text.translatable("gui.panel.actions.air.tip").getString(), false, b -> {
            EditCommandHelper.sendSetCommand("air");
        })));
        // 8. 선택 해제 (Clr)
        aRow2.child(w(MicroIconButton.icon(GuiIconResources.icon16("deselect"), Text.translatable("gui.panel.actions.clear").getString(), Text.translatable("gui.panel.actions.clear.tip").getString(), false, b -> {
            SelectionCommandHelper.sendClearSelectionCommand();
        })));
        content.child(aRow2);

        // ══════════════════════════════════════════════════════
        // [2] VIEWPORT TOOLS (3D 활성 도구 팔레트 - 5줄)
        // ══════════════════════════════════════════════════════
        content.child(sectionHeader(Text.translatable("gui.panel.tools.header").getString()));

        // Row 1: 선택 계열
        FlowLayout tRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow1.gap(2);
        tRow1.padding(Insets.of(1, 0, 1, 0));
        tRow1.child(w(MicroIconButton.icon(GuiIconResources.icon16("selection"), Text.translatable("gui.panel.tools.box").getString(), Text.translatable("gui.panel.tools.box.tip").getString(),
                "box_select".equals(st.activeTool), b -> {
                    if ("box_select".equals(st.activeTool)) st.deactivateActiveTool();
                    else {
                        st.activateBoxSelectTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        tRow1.child(w(MicroIconButton.icon(GuiIconResources.icon16("magic"), Text.translatable("gui.panel.tools.magic").getString(), Text.translatable("gui.panel.tools.magic.tip").getString(),
                "magic_select".equals(st.activeTool), b -> {
                    if ("magic_select".equals(st.activeTool)) st.deactivateActiveTool();
                    else {
                        st.activateMagicSelectTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isFree = "freehand_select".equals(st.activeTool) || "lasso_select".equals(st.activeTool);
        tRow1.child(w(MicroIconButton.icon(GuiIconResources.icon16("lasso"), Text.translatable("gui.panel.tools.free").getString(), Text.translatable("gui.panel.tools.free.tip").getString(),
                isFree, b -> {
                    if (isFree) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.activateFreehandSelectTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isRuler = "ruler".equals(st.activeTool);
        tRow1.child(w(MicroIconButton.icon(GuiIconResources.icon16("ruler"), Text.translatable("gui.panel.tools.ruler").getString(), Text.translatable("gui.panel.tools.ruler.tip").getString(),
                isRuler, b -> {
                    if (isRuler) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.activateRulerTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        String[] tRow1Ids = { "box", "magic", "free", "ruler" };
        for (int i = 0; i < tRow1.children().size() && i < tRow1Ids.length; i++) tRow1.children().get(i).id("quick.tool." + tRow1Ids[i]);
        content.child(tRow1);

        // Row 2: 공간 변형 & 기즈모 빌더 계열 (Extrude, Rotate, Move, Stack)
        FlowLayout tRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow2.gap(2);
        tRow2.padding(Insets.of(1, 0, 1, 0));
        boolean isExtrude = "extrude".equals(st.builderTool);
        tRow2.child(w(MicroIconButton.icon(GuiIconResources.icon16("extrude"), Text.translatable("gui.panel.tools.ext").getString(), Text.translatable("gui.panel.tools.ext.tip").getString(),
                isExtrude, b -> {
                    st.builderTool = isExtrude ? "" : "extrude";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Extrude", Text.translatable(isExtrude ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isRotate = "rotate".equals(st.builderTool);
        tRow2.child(w(MicroIconButton.icon(GuiIconResources.icon16("rotate"), Text.translatable("gui.panel.tools.rot").getString(), Text.translatable("gui.panel.tools.rot.tip").getString(),
                isRotate, b -> {
                    st.builderTool = isRotate ? "" : "rotate";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Rotate", Text.translatable(isRotate ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isMove = "move".equals(st.builderTool);
        tRow2.child(w(MicroIconButton.icon(GuiIconResources.icon16("move"), Text.translatable("gui.panel.tools.move").getString(), Text.translatable("gui.panel.tools.move.tip").getString(),
                isMove, b -> {
                    st.builderTool = isMove ? "" : "move";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Move", Text.translatable(isMove ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isFlip = "flip".equals(st.builderTool);
        tRow2.child(w(MicroIconButton.icon(GuiIconResources.icon16("flip"), Text.translatable("gui.panel.tools.flip").getString(), Text.translatable("gui.panel.tools.flip.tip").getString(),
                isFlip, b -> {
                    st.builderTool = isFlip ? "" : "flip";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Flip", Text.translatable(isFlip ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        String[] tRow2Ids = { "extrude", "rotate", "move", "flip" };
        for (int i = 0; i < tRow2.children().size() && i < tRow2Ids.length; i++) tRow2.children().get(i).id("quick.tool." + tRow2Ids[i]);
        content.child(tRow2);

        // Row 3: 조각 & 지형 브러시 계열
        FlowLayout tRow3 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow3.gap(2);
        tRow3.padding(Insets.of(1, 0, 1, 0));
        boolean isSph = "left_brush".equals(st.activeTool) && "sphere".equals(st.brushType);
        tRow3.child(w(MicroIconButton.icon(GuiIconResources.icon16("sphere"), Text.translatable("gui.panel.tools.sph").getString(), Text.translatable("gui.panel.tools.sph.tip").getString(),
                isSph, b -> {
                    if (isSph) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.brushType = "sphere";
                        BrushPanelView.armBrushPaint(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isSmooth = "left_brush".equals(st.activeTool) && "smooth".equals(st.brushType);
        tRow3.child(w(MicroIconButton.icon(GuiIconResources.icon16("smooth"), Text.translatable("gui.panel.tools.smooth").getString(), Text.translatable("gui.panel.tools.smooth.tip").getString(),
                isSmooth, b -> {
                    if (isSmooth) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.brushType = "smooth";
                        BrushPanelView.armBrushPaint(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isNoise = "left_brush".equals(st.activeTool) && "noise".equals(st.brushType);
        tRow3.child(w(MicroIconButton.icon(GuiIconResources.icon16("noise"), Text.translatable("gui.panel.tools.noise").getString(), Text.translatable("gui.panel.tools.noise.tip").getString(),
                isNoise, b -> {
                    if (isNoise) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.brushType = "noise";
                        BrushPanelView.armBrushPaint(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isTerra = "left_brush".equals(st.activeTool) && ("erosion".equals(st.brushType) || "flatten".equals(st.brushType));
        tRow3.child(w(MicroIconButton.icon(GuiIconResources.icon16("world"), Text.translatable("gui.panel.tools.terra").getString(), Text.translatable("gui.panel.tools.terra.tip").getString(),
                isTerra, b -> {
                    if (isTerra) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.brushType = "erosion";
                        BrushPanelView.armBrushPaint(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.TERRAIN);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        // ids for the harness (the buttons carry only a tooltip)
        String[] brushIds = { "sphere", "smooth", "noise", "terra" };
        for (int i = 0; i < tRow3.children().size() && i < brushIds.length; i++) tRow3.children().get(i).id("quick.brush." + brushIds[i]);
        content.child(tRow3);

        // Row 4: what you put down - a shape, a feature, a structure, text (each picks its kind in its options)
        FlowLayout tRow4 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow4.gap(2);
        tRow4.padding(Insets.of(1, 0, 1, 0));
        boolean isShape = "shape".equals(st.activeTool);
        tRow4.child(w(MicroIconButton.icon(GuiIconResources.icon16("shape"), Text.translatable("gui.panel.tools.shape").getString(), Text.translatable("gui.panel.tools.shape.tip").getString(),
                isShape, b -> {
                    if (isShape) { st.deactivateShapeTool(); toWork(mainScreen); }
                    else {
                        st.deactivateActiveTool();
                        ShapePanelView.armShapeTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isTree = FeatureToolView.isActive(st);
        tRow4.child(w(MicroIconButton.icon(GuiIconResources.icon16("tree"), Text.translatable("gui.panel.tools.tree").getString(), Text.translatable("gui.panel.tools.tree.tip").getString(),
                isTree, b -> {
                    if (isTree) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        FeatureToolView.arm();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.GENERATE);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isStructure = StructureToolView.isActive(st);
        tRow4.child(w(MicroIconButton.icon(GuiIconResources.icon16("package"), Text.translatable("gui.panel.tools.structure").getString(), Text.translatable("gui.panel.tools.structure.tip").getString(),
                isStructure, b -> {
                    if (isStructure) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        StructureToolView.arm();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.GENERATE);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isText = "text_place".equals(st.activeTool);
        tRow4.child(w(MicroIconButton.icon(GuiIconResources.icon16("tag"), Text.translatable("gui.panel.tools.text").getString(), Text.translatable("gui.panel.tools.text.tip").getString(),
                isText, b -> {
                    if (isText) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.deactivateActiveTool();
                        st.activateTextPlaceTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        String[] tRow4Ids = { "shape", "feature", "structure", "text" };
        for (int i = 0; i < tRow4.children().size() && i < tRow4Ids.length; i++) tRow4.children().get(i).id("quick.tool." + tRow4Ids[i]);
        content.child(tRow4);

        // Row 5: 3D 선/곡선/복제 계열 (Line, Catenary, Path, Stack)
        FlowLayout tRow5 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow5.gap(2);
        tRow5.padding(Insets.of(1, 0, 1, 0));
        boolean isLine = "line".equals(st.activeTool);
        tRow5.child(w(MicroIconButton.icon(GuiIconResources.icon16("line"), Text.translatable("gui.panel.tools.line").getString(), Text.translatable("gui.panel.tools.line.tip").getString(),
                isLine, b -> {
                    if (isLine) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.activateLineTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isCatenary = "catenary".equals(st.activeTool);
        tRow5.child(w(MicroIconButton.icon(GuiIconResources.icon16("catenary"), Text.translatable("gui.panel.tools.cat").getString(), Text.translatable("gui.panel.tools.cat.tip").getString(),
                isCatenary, b -> {
                    if (isCatenary) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.activateCatenaryTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isPath = "path".equals(st.activeTool);
        tRow5.child(w(MicroIconButton.icon(GuiIconResources.icon16("path"), Text.translatable("gui.panel.tools.path").getString(), Text.translatable("gui.panel.tools.path.tip").getString(),
                isPath, b -> {
                    if (isPath) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.activatePathTool();
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isStack = "stack".equals(st.builderTool);
        tRow5.child(w(MicroIconButton.icon(GuiIconResources.icon16("stack"), Text.translatable("gui.panel.tools.stack").getString(), Text.translatable("gui.panel.tools.stack.tip").getString(),
                isStack, b -> {
                    st.builderTool = isStack ? "" : "stack";
                    if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                    st.showToast(Text.translatable("gui.toast.builder_tool", "Stack", Text.translatable(isStack ? "gui.toast.deactivated" : "gui.toast.activated").getString()).getString(), false);
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(tRow5);

        // Row 6: painting the world itself - a biome, the clentaminator's spray
        FlowLayout tRow6 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(30));
        tRow6.gap(2);
        tRow6.padding(Insets.of(1, 0, 1, 0));
        boolean isBiome = "biome_paint".equals(st.activeTool);
        tRow6.child(w(MicroIconButton.icon(GuiIconResources.icon16("world"), Text.translatable("gui.panel.tools.biome").getString(), Text.translatable("gui.panel.tools.biome.tip").getString(),
                isBiome, b -> {
                    if (isBiome) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.deactivateActiveTool();
                        st.activateBiomeTool(st.biomeToolId, false);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.BIOME);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        boolean isClent = "clentaminator".equals(st.activeTool);
        tRow6.child(w(MicroIconButton.icon(GuiIconResources.icon16("magic"), Text.translatable("gui.panel.tools.clent").getString(), Text.translatable("gui.panel.tools.clent.tip").getString(),
                isClent, b -> {
                    if (isClent) { st.deactivateActiveTool(); toWork(mainScreen); }
                    else {
                        st.deactivateActiveTool();
                        st.activateClentaminator(null);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.CLENT);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        String[] tRow6Ids = { "biome", "clent" };
        for (int i = 0; i < tRow6.children().size() && i < tRow6Ids.length; i++) tRow6.children().get(i).id("quick.tool." + tRow6Ids[i]);
        content.child(tRow6);
    }

    /** A tool turned off here: the quick tools go back to the selection work. */
    private static void toWork(BuildPaliOwoMainScreen mainScreen) {
        if (mainScreen != null) mainScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
    }
}
