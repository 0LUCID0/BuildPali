package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import java.util.function.IntConsumer;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ActionSequenceStore;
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
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;
import io.wispforest.owo.ui.component.ButtonComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.MicroIconButton;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternDistributionBarComponent;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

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
            case AI                     -> PanelViews::buildAiView;
            case TERRAIN                -> PanelViews::buildTerrainView;
            case IO                     -> PanelViews::buildIoView;
            case SELECTION              -> PanelViews::buildSelectionView;
            case SHAPE                  -> PanelViews::buildShapeView;
            case BRUSH                  -> PanelViews::buildBrushView;
            case NBT_EDITOR, PROPERTIES, BLOCK_STATE_INSPECTOR -> PanelViews::buildNbtView;
            case HISTORY                -> PanelViews::buildHistoryView;
            case CLIPBOARD              -> PanelViews::buildClipboardView;
            case OPERATIONS             -> PanelViews::buildOperationsView;
            case PATTERN                -> PanelViews::buildPatternView;
            case MASK                   -> PanelViews::buildMaskView;
            case REGION_INFO            -> PanelViews::buildRegionInfoView;
            case WORLD                  -> PanelViews::buildWorldView;
            case BIOME                  -> PanelViews::buildBiomeView;
            case CREATIVE, INVENTORY    -> PanelViews::buildPaletteView;
            case MONITORING             -> PanelViews::buildJobsAndSystemView;
            case OBJECT                 -> PanelViews::buildObjectView;
            case GENERATE               -> PanelViews::buildGenerateView;
            case SETTINGS               -> (c, m, r) -> { if (m != null) m.openSettingsModal(); };
            case ENTITY_MANAGER         -> PanelViews::buildEntityManagerView;
            case GRADIENT_BUILDER       -> PanelViews::buildGradientView;
            case COLOR_FILTER           -> PanelViews::buildColorFilterView;
            case PROPERTY_FILTER        -> PanelViews::buildPropertyFilterView;
            case CUSTOM_COLLECTION      -> PanelViews::buildCustomCollectionView;
            case PALETTE_MANAGER        -> PanelViews::buildPaletteManagerView;
            case BLOCK_HISTORY          -> PanelViews::buildBlockHistoryView;
            case BLOCK_VIEWPORT_3D      -> PanelViews::buildBlockViewport3dView;
            case RECIPE_VIEWER          -> PanelViews::buildRecipeViewerView;
            default                     -> (c, m, r) -> c.child(infoLabel(Text.translatable("gui.panel.loaded", type.getDisplayName()).getString()));
        };
    }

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
        aRow2.child(w(MicroIconButton.item(new ItemStack(Items.WRITABLE_BOOK), Text.translatable("gui.panel.actions.copy").getString(), Text.translatable("gui.panel.actions.copy.tip").getString(), false, b -> {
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
        aRow2.child(w(MicroIconButton.item(new ItemStack(Items.BARRIER), Text.translatable("gui.panel.actions.clear").getString(), Text.translatable("gui.panel.actions.clear.tip").getString(), false, b -> {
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
        tRow1.child(w(MicroIconButton.item(new ItemStack(Items.NETHER_STAR), Text.translatable("gui.panel.tools.magic").getString(), Text.translatable("gui.panel.tools.magic.tip").getString(),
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
                        armBrushPaint(st);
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
                        armBrushPaint(st);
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
                        armBrushPaint(st);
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
                        armBrushPaint(st);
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
        tRow4.child(w(MicroIconButton.item(new ItemStack(Items.OAK_SAPLING), Text.translatable("gui.panel.tools.tree").getString(), Text.translatable("gui.panel.tools.tree.tip").getString(),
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
            // 아무것도 선택하지 않은 상태: 잡다한 옵션과 슬라이더를 숨긴 클린 Zero-State
            FlowLayout emptyPrompt = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            emptyPrompt.padding(Insets.of(12, 6, 12, 6));
            emptyPrompt.gap(4);
            emptyPrompt.child(w(Components.label(Text.translatable("gui.panel.empty_prompt"))));
            content.child(emptyPrompt);
        } else {
            content.child(activeToolBadge(menu));
            content.child(sectionHeader(Text.translatable("gui.panel.tool_options_header").getString()));
            if ("line".equals(st.activeTool)) {
                buildLineView(content, mainScreen, onRebuild);
            } else if ("catenary".equals(st.activeTool)) {
                buildCatenaryView(content, mainScreen, onRebuild);
            } else if ("path".equals(st.activeTool)) {
                pathSection(content, onRebuild);
            } else {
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

    private static ButtonComponent iconCompareButton(Identifier icon, String label) {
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
        btn.renderer(EditorStyle.chip(armed));   // the style editor's chip colours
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
            btn.renderer(EditorStyle.button());
            btn.textShadow(false);
            row.child(w(btn));
        }
        return row;
    }

    public static void buildAiView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        AiChatView.build(content, mainScreen, onRebuild);
    }

    // ── 도구 옵션: 파라미터 중심(세부 옵션만) ──────────────

    public static void buildLineView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.line.header").getString()));
        if (st.lineStart == null) {
            content.child(infoLabel(Text.translatable("gui.panel.line.hint_start").getString()));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.line.hint_end",
                    st.lineStart.getX(), st.lineStart.getY(), st.lineStart.getZ()).getString()));
            content.child(fullWidthBtn(Text.translatable("gui.panel.line.reset").getString(), b -> {
                st.lineStart = null;
                if (onRebuild != null) onRebuild.run();
            }));
        }
        content.child(infoLabel(Text.translatable("gui.panel.line.pattern").getString()));
        var patBox = Components.textBox(Sizing.fill(100), st.linePattern != null ? st.linePattern : "stone");
        patBox.onChanged().subscribe(val -> st.linePattern = val.trim());
        content.child(w(patBox));
        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.openPatternModal();
        }));
    }

    public static void buildCatenaryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.catenary.header").getString()));
        if (st.catenaryStart == null) {
            content.child(infoLabel(Text.translatable("gui.panel.catenary.hint_start").getString()));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.catenary.hint_end",
                    st.catenaryStart.getX(), st.catenaryStart.getY(), st.catenaryStart.getZ()).getString()));
            content.child(fullWidthBtn(Text.translatable("gui.panel.catenary.reset").getString(), b -> {
                st.catenaryStart = null;
                if (onRebuild != null) onRebuild.run();
            }));
        }
        content.child(infoLabel(Text.translatable("gui.panel.catenary.pattern").getString()));
        var patBox = Components.textBox(Sizing.fill(100), st.catenaryPattern != null ? st.catenaryPattern : "chain");
        patBox.onChanged().subscribe(val -> st.catenaryPattern = val.trim());
        content.child(w(patBox));

        // 처짐 (Slack): 1.0 ~ 5.0 (슬라이더 및 휠 연동)
        content.child(buildSliderRow(Text.translatable("gui.panel.catenary.slack").getString(), 10, 50, (int) Math.round(st.catenarySlack * 10), v -> {
            st.catenarySlack = v / 10.0;
        }));
        // 두께 (Thickness): 0 ~ 5
        content.child(buildSliderRow(Text.translatable("gui.panel.catenary.thickness").getString(), 0, 5, st.catenaryThickness, v -> {
            st.catenaryThickness = v;
        }));
    }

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
        content.child(fullWidthBtn("🔄 " + Text.translatable("gui.replace_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openBlockReplaceModal();
        }));
        content.child(fullWidthBtn("📐 " + Text.translatable("gui.deform_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openDeformStudioModal();
        }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_fill").getString(), b -> CommandBuilder.sendSetCommand(patBox.getText()),
            Text.translatable("gui.panel.edit.btn_air").getString(), b -> CommandBuilder.sendSetCommand("air")
        ));

        // ── 구조 및 프레임 (Structure & Frames) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.structure_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_walls").getString(), b -> CommandBuilder.sendWallsCommand(patBox.getText().trim()),
            Text.translatable("gui.panel.edit.btn_faces").getString(), b -> CommandBuilder.sendFacesCommand(patBox.getText().trim())
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_outline").getString(), b -> CommandBuilder.sendOutlineCommand(patBox.getText().trim()),
            Text.translatable("gui.panel.edit.btn_center").getString(), b -> CommandBuilder.sendCenterCommand(patBox.getText().trim())
        ));
        final int[] hollowThickness = {1};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.hollow_thickness").getString(), 1, 10, 1, v -> hollowThickness[0] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.btn_hollow").getString(), b -> CommandBuilder.sendHollowCommand(hollowThickness[0])));

        // ── 치환 및 리맵 (Replace / Swap / Remap) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.replace").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.edit.replace_from").getString()));
        var fromBox = Components.textBox(Sizing.fill(100), "stone");
        content.child(w(fromBox));
        content.child(infoLabel(Text.translatable("gui.panel.edit.replace_to").getString()));
        var toBox = Components.textBox(Sizing.fill(100), "dirt");
        content.child(w(toBox));

        // Quick Crosshair Pick & Common Presets
        content.child(halfBtnRow(
            "⌖ From: 조준점", b -> {
                BlockPos target = CommandContextHelper.getCrosshairTarget();
                var mc = MinecraftClient.getInstance();
                if (target != null && mc.world != null) {
                    String id = Registries.BLOCK.getId(mc.world.getBlockState(target).getBlock()).toString();
                    fromBox.setText(id);
                }
            },
            "⌖ To: 조준점", b -> {
                BlockPos target = CommandContextHelper.getCrosshairTarget();
                var mc = MinecraftClient.getInstance();
                if (target != null && mc.world != null) {
                    String id = Registries.BLOCK.getId(mc.world.getBlockState(target).getBlock()).toString();
                    toBox.setText(id);
                }
            }
        ));
        content.child(halfBtnRow(
            "Stone ➔ Deepslate", b -> { fromBox.setText("stone"); toBox.setText("deepslate"); },
            "Oak ➔ Spruce", b -> { fromBox.setText("oak_planks"); toBox.setText("spruce_planks"); }
        ));
        content.child(halfBtnRow(
            "Grass ➔ Moss", b -> { fromBox.setText("grass_block"); toBox.setText("moss_block"); },
            "Sand ➔ Terracotta", b -> { fromBox.setText("sand"); toBox.setText("orange_terracotta"); }
        ));

        final int[] replaceRadius = {0}; // 0 = selection, >0 = sphere at crosshair
        content.child(buildSliderRow("치환 반경 (0=선택영역)", 0, 32, 0, v -> replaceRadius[0] = v));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_replace").getString(), b -> {
                String from = fromBox.getText().trim();
                String to = toBox.getText().trim();
                if (replaceRadius[0] > 0) {
                    CommandBuilder.sendCommand("replace " + replaceRadius[0] + " " + from + " " + to);
                } else {
                    CommandBuilder.sendReplaceCommand(from, to);
                }
            },
            Text.translatable("gui.panel.edit.btn_type_replace").getString(), b -> {
                String to = toBox.getText().trim();
                String typeTo = to.startsWith("^") ? to : "^" + to;
                if (replaceRadius[0] > 0) {
                    CommandBuilder.sendCommand("replace " + replaceRadius[0] + " " + fromBox.getText().trim() + " " + typeTo);
                } else {
                    CommandBuilder.sendReplaceCommand(fromBox.getText().trim(), typeTo);
                }
            }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_swap").getString(), b -> CommandBuilder.sendSwapCommand(fromBox.getText().trim(), toBox.getText().trim()),
            Text.translatable("gui.panel.edit.btn_remap").getString(), b -> CommandBuilder.sendRemapCommand(fromBox.getText().trim(), toBox.getText().trim())
        ));

        // Palette Replace
        content.child(sectionHeader(Text.translatable("gui.panel.edit.palette_replace").getString()));
        var pairsBox = Components.textBox(Sizing.fill(100), "stone>andesite; dirt>coarse_dirt");
        pairsBox.setMaxLength(380);
        content.child(w(pairsBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.palette_replace.apply").getString(),
            b -> GuiEditorPackets.paletteReplace(pairsBox.getText())));

        // ── 환경 및 생태계 (Environment & Nature) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.nature_header").getString()));
        final double[] floraDensity = {0.5};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.flora_density").getString(), 10, 100, 50, v -> floraDensity[0] = v / 100.0));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_flora").getString(), b -> CommandBuilder.sendFloraCommand(floraDensity[0]),
            Text.translatable("gui.panel.edit.btn_forest").getString(), b -> CommandBuilder.sendForestCommand("oak", floraDensity[0])
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_green").getString(), b -> CommandBuilder.sendGreenCommand(),
            Text.translatable("gui.panel.edit.btn_snow").getString(), b -> CommandBuilder.sendSnowCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_thaw").getString(), b -> CommandBuilder.sendThawCommand(),
            Text.translatable("gui.panel.edit.btn_lay").getString(), b -> CommandBuilder.sendLayCommand(patBox.getText().trim())
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.btn_fall").getString(), b -> CommandBuilder.sendFallCommand()));

        // ── 지형 및 복구 (Terrain & Fix) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.terrain_header").getString()));
        final int[] smoothIter = {2};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.smooth_iter").getString(), 1, 10, 2, v -> smoothIter[0] = v));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.terrain.mode.smooth").getString(), b -> CommandBuilder.sendSmoothCommand(smoothIter[0]),
            Text.translatable("gui.panel.edit.btn_naturalize").getString(), b -> CommandBuilder.sendNaturalizeCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_regen").getString(), b -> CommandBuilder.sendRegenCommand(),
            Text.translatable("gui.panel.edit.btn_fixblocks").getString(), b -> CommandBuilder.sendFixBlocksCommand()
        ));

        // Distort Selection
        content.child(sectionHeader(Text.translatable("gui.panel.edit.distort").getString()));
        final int[] distort = {2, 8};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.distort.strength").getString(), 1, 8, 2, v -> distort[0] = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.distort.scale").getString(), 2, 64, 8, v -> distort[1] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.distort.apply").getString(),
            b -> GuiEditorPackets.distort(distort[0], distort[1])));

        // Shatter
        content.child(sectionHeader(Text.translatable("gui.panel.edit.shatter").getString()));
        final int[] shatter = {12, 1};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.shatter.pieces").getString(), 2, 64, 12, v -> shatter[0] = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.shatter.crack").getString(), 1, 4, 1, v -> shatter[1] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.shatter.apply").getString(),
            b -> GuiEditorPackets.shatter(shatter[0], shatter[1])));

        // ── 수식 기반 기하 변형 (Parametric Math Deform) ──
        content.child(sectionHeader("📐 " + Text.translatable("gui.deform_modal.title").getString()));
        content.child(infoLabel("X 수식:"));
        var defX = Components.textBox(Sizing.fill(100), "x");
        content.child(w(defX));
        content.child(infoLabel("Y 수식:"));
        var defY = Components.textBox(Sizing.fill(100), "y + sin(x/3.0)*2.0");
        content.child(w(defY));
        content.child(infoLabel("Z 수식:"));
        var defZ = Components.textBox(Sizing.fill(100), "z");
        content.child(w(defZ));

        content.child(optionChips(new String[]{"🌊 파도", "🌪 비틀기", "💧 녹아내림", "🫧 팽창"}, idx -> {
            switch (idx) {
                case 0 -> { defX.setText("x"); defY.setText("y + sin(x/3.0)*2.0"); defZ.setText("z"); }
                case 1 -> { defX.setText("x*cos(y/10.0)-z*sin(y/10.0)"); defY.setText("y"); defZ.setText("x*sin(y/10.0)+z*cos(y/10.0)"); }
                case 2 -> { defX.setText("x"); defY.setText("y - abs(sin(x/4.0 + z/4.0))*2.0"); defZ.setText("z"); }
                case 3 -> { defX.setText("x*(1.0+0.2*cos(y/4.0))"); defY.setText("y"); defZ.setText("z*(1.0+0.2*cos(y/4.0))"); }
            }
        }));
        content.child(fullWidthBtn("🚀 " + Text.translatable("gui.deform_modal.apply_btn").getString(), b -> {
            String expr = defX.getText().trim() + ";" + defY.getText().trim() + ";" + defZ.getText().trim();
            EditCommandHelper.sendDeformCommand(expr);
            EditorState.get().showToast("Deform formula applied: " + expr, false);
        }));

        // Autoshade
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

        // ── 조명 및 월드 유틸리티 (Lighting & Utilities) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.light_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_relight").getString(), b -> CommandBuilder.sendRelightCommand(),
            Text.translatable("gui.panel.edit.btn_removelight").getString(), b -> CommandBuilder.sendRemoveLightingCommand()
        ));
        final int[] butcherRadius = {30};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.butcher_radius").getString(), 5, 100, 30, v -> butcherRadius[0] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.btn_butcher").getString(), b -> CommandBuilder.sendButcherCommand(butcherRadius[0])));

        // Physics & Settings
        var es = EditorState.get();
        content.child(fullWidthBtn(Text.translatable(es.physicsEnabled
                ? "gui.panel.edit.physics_on" : "gui.panel.edit.physics_off").getString(), b -> {
            es.physicsEnabled = !es.physicsEnabled;
            GuiEditorPackets.op("physics", "", 1, es.physicsEnabled ? "on" : "off", "");
            if (onRebuild != null) onRebuild.run();
        }));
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
            BlockPos anchor = CommandContextHelper.getCrosshairTarget();
            if (anchor == null) {
                EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                return;
            }
            float yaw = EditorCameraManager.isActive()
                ? EditorCameraManager.getYaw(1f) : 0f;
            String facing = Direction.fromRotation(yaw).asString();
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
                MirrorModeManager.toggleX();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.sym.axis", "Z", st.mirrorZ ? on : off).getString(), b -> {
                MirrorModeManager.toggleZ();
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sym.axis", "Y", st.mirrorY ? on : off).getString(), b -> {
                MirrorModeManager.toggleY();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.sym.rotation", st.symmetryRotation == 1
                    ? Text.translatable("gui.panel.sym.off").getString() : "×" + st.symmetryRotation).getString(), b -> {
                MirrorModeManager.cycleRotation();
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(fullWidthBtn(
            Text.translatable("gui.panel.sym.origin_here").getString(), b -> {
                BlockPos at = CommandBuilder.getCrosshairTarget();
                if (at == null) {
                    st.showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                    return;
                }
                MirrorModeManager.setOrigin(at);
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
        String cmd = "gen " + kind + " " + CommandContextHelper.sanitizeCommandToken(id.isBlank() ? "minecraft:fancy_oak" : id.trim());
        var target = CommandContextHelper.getCrosshairTarget();
        if (target != null) cmd += " " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ();
        return cmd;
    }

    private static String currentGenType = "tree";
    private static String currentGenTreeSpecies = "oak";
    private static String currentGenOreMaterial = "iron_ore";
    private static int currentGenOreSize = 8;
    private static int currentGenOreCount = 16;
    private static String currentGenNoiseType = "perlin";
    private static double currentGenNoiseScale = 0.05;
    private static double currentGenCavesThreshold = 0.5;
    private static String currentGenMazeMaterial = "stone";
    private static int currentGenMazeCorridor = 3;
    private static int currentGenMazeWallHeight = 1;
    private static String currentGenMazeAlgo = "backtracker";

    public static void buildGenerateView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.gen.header").getString()));

        content.child(infoLabel(Text.translatable("gui.panel.gen.type").getString()));
        String[] genTypes = { "tree", "ore", "noise", "caves", "maze" };
        String[] genLabels = {
            Text.translatable("gui.panel.gen.tree").getString(),
            Text.translatable("gui.panel.gen.ore").getString(),
            Text.translatable("gui.panel.gen.noise").getString(),
            Text.translatable("gui.panel.gen.caves").getString(),
            Text.translatable("gui.panel.gen.maze").getString()
        };
        content.child(optionChips(genLabels, i -> {
            currentGenType = genTypes[Math.min(i, genTypes.length - 1)];
            if (onRebuild != null) onRebuild.run();
        }));

        content.child(separator());
        switch (currentGenType) {
            case "tree" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.tree_species").getString()));
                String[] species = { "oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "cherry", "mangrove" };
                content.child(optionChips(species, spIdx -> currentGenTreeSpecies = species[spIdx]));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_tree").getString(), b -> {
                    CommandBuilder.sendGenTreeCommand(currentGenTreeSpecies);
                }));
            }
            case "ore" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.ore_material").getString()));
                var oreBox = Components.textBox(Sizing.fill(100), currentGenOreMaterial);
                oreBox.onChanged().subscribe(v -> currentGenOreMaterial = (v == null || v.isBlank()) ? "iron_ore" : v.trim());
                content.child(w(oreBox));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.ore_size").getString(), 1, 32, currentGenOreSize, v -> currentGenOreSize = v));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.ore_count").getString(), 1, 64, currentGenOreCount, v -> currentGenOreCount = v));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_ore").getString(), b -> {
                    CommandBuilder.sendGenOreCommand(currentGenOreMaterial, currentGenOreSize, currentGenOreCount);
                }));
            }
            case "noise" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.noise_type").getString()));
                String[] noises = { "perlin", "simplex", "voronoi" };
                content.child(optionChips(noises, nIdx -> currentGenNoiseType = noises[nIdx]));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.noise_scale").getString(), 1, 50, (int)(currentGenNoiseScale * 100), v -> currentGenNoiseScale = v / 100.0));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_noise").getString(), b -> {
                    CommandBuilder.sendGenNoiseCommand(currentGenNoiseType, currentGenNoiseScale);
                }));
            }
            case "caves" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.caves_threshold").getString()));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.caves_threshold").getString(), 1, 10, (int)(currentGenCavesThreshold * 10), v -> currentGenCavesThreshold = v / 10.0));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_caves").getString(), b -> {
                    CommandBuilder.sendGenCavesCommand(currentGenCavesThreshold);
                }));
            }
            case "maze" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.maze_material").getString()));
                var mazeMat = Components.textBox(Sizing.fill(100), currentGenMazeMaterial);
                mazeMat.onChanged().subscribe(v -> currentGenMazeMaterial = (v == null || v.isBlank()) ? "stone" : v.trim());
                content.child(w(mazeMat));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_corridor").getString(), 1, 10, currentGenMazeCorridor, v -> currentGenMazeCorridor = v));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_height").getString(), 1, 10, currentGenMazeWallHeight, v -> currentGenMazeWallHeight = v));
                String[] algos = { "backtracker", "kruskal", "prim" };
                content.child(optionChips(algos, aIdx -> currentGenMazeAlgo = algos[aIdx]));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_maze").getString(), b -> {
                    CommandBuilder.sendGenMazeCommand(currentGenMazeMaterial, currentGenMazeCorridor, currentGenMazeWallHeight, currentGenMazeAlgo);
                }));
            }
        }

        // WorldEdit's /feature and /structure: 3D 뷰포트 레이캐스트 타겟 기준 배치
        content.child(separator());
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

    private static boolean objectCopyMode = false;

    public static void buildObjectView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        WorldEditorPanelState s = WorldEditorPanelState.get();

        // 1. 객체 탐지 및 선택 (Detection & Select)
        content.child(sectionHeader(Text.translatable("gui.panel.object.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.object.select_desc").getString()));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.target").getString(), b -> CommandBuilder.sendObjectTargetCommand(),
            Text.translatable("gui.panel.object.scan").getString(), b -> CommandBuilder.sendObjectScanCommand(15)
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.prev").getString(), b -> CommandBuilder.sendObjectPrevCommand(),
            Text.translatable("gui.panel.object.next").getString(), b -> CommandBuilder.sendObjectNextCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.deselect").getString(), b -> CommandBuilder.sendObjectDeselectCommand(),
            Text.translatable("gui.panel.object.info").getString(), b -> CommandBuilder.sendObjectInfoCommand()
        ));

        // 2. 객체 이동 (Transform Move)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.move_header").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.object.step").getString(), 1, 32,
            s != null ? s.objMoveStep : 1, v -> { if (s != null) s.objMoveStep = v; }));

        content.child(fullWidthBtn(
            objectCopyMode ? Text.translatable("gui.panel.object.copy_on").getString() : Text.translatable("gui.panel.object.copy_off").getString(),
            b -> {
                objectCopyMode = !objectCopyMode;
                if (onRebuild != null) onRebuild.run();
            }
        ));

        int step = s != null ? s.objMoveStep : 1;
        content.child(halfBtnRow(
            "-X " + Text.translatable("gui.panel.object.move").getString(), b -> CommandBuilder.sendObjectMoveCommand(-step, 0, 0, objectCopyMode),
            "+X " + Text.translatable("gui.panel.object.move").getString(), b -> CommandBuilder.sendObjectMoveCommand(step, 0, 0, objectCopyMode)
        ));
        content.child(halfBtnRow(
            "-Y " + Text.translatable("gui.panel.object.move").getString(), b -> CommandBuilder.sendObjectMoveCommand(0, -step, 0, objectCopyMode),
            "+Y " + Text.translatable("gui.panel.object.move").getString(), b -> CommandBuilder.sendObjectMoveCommand(0, step, 0, objectCopyMode)
        ));
        content.child(halfBtnRow(
            "-Z " + Text.translatable("gui.panel.object.move").getString(), b -> CommandBuilder.sendObjectMoveCommand(0, 0, -step, objectCopyMode),
            "+Z " + Text.translatable("gui.panel.object.move").getString(), b -> CommandBuilder.sendObjectMoveCommand(0, 0, step, objectCopyMode)
        ));

        // 3. 회전 및 반전 (Rotate & Flip)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.rot_flip_header").getString()));
        content.child(fullWidthBtn(Text.translatable("gui.panel.object.rotate_90").getString(), b -> CommandBuilder.sendObjectRotateCommand(90)));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.flip_x").getString(), b -> CommandBuilder.sendObjectFlipCommand("x"),
            Text.translatable("gui.panel.object.flip_y").getString(), b -> CommandBuilder.sendObjectFlipCommand("y")
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.object.flip_z").getString(), b -> CommandBuilder.sendObjectFlipCommand("z")));

        // 4. 복제 및 삭제 (Clone & Delete)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.manage_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.clone").getString(), b -> CommandBuilder.sendObjectCloneCommand(),
            Text.translatable("gui.panel.object.delete").getString(), b -> CommandBuilder.sendObjectDeleteCommand()
        ));

        // 5. 재질 치환 (Replace Material)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.replace_header").getString()));
        var fromBox = Components.textBox(Sizing.fill(100), s != null ? s.objReplaceFrom : "stone");
        fromBox.onChanged().subscribe(val -> { if (s != null) s.objReplaceFrom = val.trim(); });
        var toBox = Components.textBox(Sizing.fill(100), s != null ? s.objReplaceTo : "deepslate");
        toBox.onChanged().subscribe(val -> { if (s != null) s.objReplaceTo = val.trim(); });
        content.child(w(fromBox));
        content.child(w(toBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.object.replace_btn").getString(), b -> {
            String from = s != null ? s.objReplaceFrom : fromBox.getText().trim();
            String to = s != null ? s.objReplaceTo : toBox.getText().trim();
            CommandBuilder.sendObjectReplaceCommand(from, to);
        }));

        // 6. 절차적 레시피 반복 (Recipe Repeat)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.repeat_header").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.object.repeat_count").getString(), 1, 16,
            s != null ? s.objRepeatCount : 4, v -> { if (s != null) s.objRepeatCount = v; }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.object.repeat_btn").getString(), b -> {
            int cnt = s != null ? s.objRepeatCount : 4;
            CommandBuilder.sendObjectRecipeRepeatCommand(cnt);
        }));
    }

    public static void buildSelectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState est = EditorState.get();
        if ("ruler".equals(est.activeTool)) {
            content.child(sectionHeader(Text.translatable("gui.panel.ruler.header").getString()));
            String readout = est.rulerReadout();
            content.child(infoLabel(readout.isEmpty() ? Text.translatable("gui.panel.ruler.hint").getString() : "§f" + readout));
            if (est.rulerA != null || est.rulerB != null) {
                content.child(fullWidthBtn(Text.translatable("gui.panel.ruler.reset").getString(), b -> {
                    est.activateRulerTool();
                    if (onRebuild != null) onRebuild.run();
                }));
            }
        } else if (est.selectionPos1 != null && est.selectionPos2 != null) {
            int w = Math.abs(est.selectionPos2.getX() - est.selectionPos1.getX()) + 1;
            int h = Math.abs(est.selectionPos2.getY() - est.selectionPos1.getY()) + 1;
            int d = Math.abs(est.selectionPos2.getZ() - est.selectionPos1.getZ()) + 1;
            long vol = (long) w * h * d;
            content.child(infoLabel(Text.translatable("gui.panel.sel.vol_format", w, h, d, vol).getString()));
        }

        // 불리언 연산 (Axiom 스타일)
        content.child(infoLabel(Text.translatable("gui.panel.sel.boolean_header").getString()));
        FlowLayout boolRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        boolRow.gap(2);
        boolRow.padding(Insets.of(1, 0, 1, 0));
        boolRow.child(w(MicroIconButton.symbol("∪", Text.translatable("gui.panel.sel.union").getString(), Text.translatable("gui.panel.sel.union.tip").getString(), false, b -> CommandBuilder.sendSelUnionCommand())));
        boolRow.child(w(MicroIconButton.symbol("∩", Text.translatable("gui.panel.sel.intersect").getString(), Text.translatable("gui.panel.sel.intersect.tip").getString(), false, b -> CommandBuilder.sendSelIntersectCommand())));
        boolRow.child(w(MicroIconButton.symbol("∖", Text.translatable("gui.panel.sel.subtract").getString(), Text.translatable("gui.panel.sel.subtract.tip").getString(), false, b -> CommandBuilder.sendSelSubtractCommand())));
        boolRow.child(w(MicroIconButton.symbol("⊞", Text.translatable("gui.panel.sel.chunk").getString(), Text.translatable("gui.panel.sel.chunk.tip").getString(), false, b -> CommandBuilder.sendSelChunkExpandCommand())));
        content.child(boolRow);

        // 영역 빠른 조절
        content.child(infoLabel(Text.translatable("gui.panel.sel.adjust_header").getString()));
        FlowLayout adjRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        adjRow.gap(2);
        adjRow.padding(Insets.of(1, 0, 1, 0));
        adjRow.child(w(MicroIconButton.symbol("⤡", "-5", Text.translatable("gui.panel.sel.contract_5").getString(), false, b -> CommandBuilder.sendContractCommand(5))));
        adjRow.child(w(MicroIconButton.symbol("↙", "-1", Text.translatable("gui.panel.sel.contract_1").getString(), false, b -> CommandBuilder.sendContractCommand(1))));
        adjRow.child(w(MicroIconButton.symbol("↗", "+1", Text.translatable("gui.panel.sel.expand_1").getString(), false, b -> CommandBuilder.sendExpandCommand(1))));
        adjRow.child(w(MicroIconButton.symbol("⤢", "+5", Text.translatable("gui.panel.sel.expand_5").getString(), false, b -> CommandBuilder.sendExpandCommand(5))));
        content.child(adjRow);
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.expandvert").getString(), b -> CommandBuilder.sendSelExpandVertCommand()));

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
            Text.translatable("gui.panel.sel.inset_btn").getString(), b -> {
                int amt = selState != null ? Math.clamp(selState.selShiftAmount, 1, 16) : 1;
                CommandBuilder.sendSelInsetCommand(amt);
            },
            Text.translatable("gui.panel.sel.outset_btn").getString(), b -> {
                int amt = selState != null ? Math.clamp(selState.selShiftAmount, 1, 16) : 1;
                CommandBuilder.sendSelOutsetCommand(amt);
            }
        ));

        // 빌더 툴: 선택 영역 축 화살표 핸들을 드래그해 블록을 이동/복제 (AXIOM Builder Tools)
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
            text = MinecraftClient.getInstance().keyboard.getClipboard();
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

        content.child(halfBtnRow(
            Text.translatable("gui.panel.io.refresh").getString(), b -> {
                GuiEditorPackets.schemList();
                if (onRebuild != null) onRebuild.run();
            },
            "📁 " + Text.translatable("gui.schematic_browser.open_studio").getString(), b -> {
                if (mainScreen != null) mainScreen.openSchematicBrowserModal();
            }
        ));
        content.child(fullWidthBtn("📦 " + Text.translatable("gui.export_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openExportModal();
        }));

        // The picked blueprint first — its picture and actions — then the list below
        // (after a long list, the picture sat below the fold).
        if (selected != null && !selected.isEmpty()) {
            // isometric picture; the texture fills in place when the server's thumbnail
            // arrives, so no rebuild is needed
            BlueprintThumbnailTexture.ensureRegistered();
            content.child(w(Components.texture(
                    BlueprintThumbnailTexture.ID,
                    0, 0, 32, 32, 32, 32).sizing(Sizing.fixed(96), Sizing.fixed(96))));
            content.child(halfBtnRow(
                Text.translatable("gui.panel.io.place").getString(), b -> CommandBuilder.sendPasteCommand(),
                Text.translatable("gui.panel.io.delete").getString(), b -> {
                    if (mainScreen != null) {
                        mainScreen.openDecisionModal(
                                Text.translatable("gui.schematic_browser.delete_title").getString(),
                                Text.translatable("gui.schematic_browser.delete_headline", selected).getString(),
                                Text.translatable("gui.schematic_browser.delete_detail1").getString(),
                                Text.translatable("gui.schematic_browser.delete_detail2").getString(),
                                Text.translatable("gui.panel.io.delete").getString(),
                                Text.translatable("gui.modal.cancel").getString(),
                                0xFFE11D48,
                                () -> {
                                    GuiEditorPackets.schemDelete(selected);
                                    SchematicListStore.setSelected("");
                                    EditorState.get().deactivateActiveTool();
                                    GuiEditorPackets.schemList();
                                    if (onRebuild != null) onRebuild.run();
                                },
                                null
                        );
                    } else {
                        GuiEditorPackets.schemDelete(selected);
                        SchematicListStore.setSelected("");
                        EditorState.get().deactivateActiveTool();
                        GuiEditorPackets.schemList();
                        if (onRebuild != null) onRebuild.run();
                    }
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
                BlueprintThumbnailTexture.clear();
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
            Math.clamp(AnimatedRebuild.speed, 1, 200),
            v -> AnimatedRebuild.speed = v));
        String[] orderKeys = {"bottom_up", "center_out", "random"};
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.rebuild.order.bottom_up").getString(),
            Text.translatable("gui.panel.rebuild.order.center_out").getString(),
            Text.translatable("gui.panel.rebuild.order.random").getString()
        }, i -> {
            var order = AnimatedRebuild.Order.values()[Math.min(i, orderKeys.length - 1)];
            if (rst.selectionPos1 == null || rst.selectionPos2 == null) {
                rst.showToast(Text.translatable("gui.panel.rebuild.no_selection").getString(), true);
                return;
            }
            int n = AnimatedRebuild.start(
                rst.selectionPos1, rst.selectionPos2, order, AnimatedRebuild.speed);
            rst.showToast(n < 0
                ? Text.translatable("gui.panel.rebuild.too_big", AnimatedRebuild.MAX_BLOCKS).getString()
                : Text.translatable("gui.panel.rebuild.started", n).getString(), n < 0);
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.rebuild.stop").getString(),
            b -> AnimatedRebuild.stop()));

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
        boolean shown = AnnotationStore.isVisible();
        content.child(halfBtnRow(
            Text.translatable("gui.panel.notes.add").getString(), b -> {
                BlockPos at = CommandContextHelper.getCrosshairTarget();
                if (at == null) {
                    EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                    return;
                }
                if (AnnotationStore.add(noteBox.getText(), at)
                        && onRebuild != null) onRebuild.run();
            },
            Text.translatable(shown ? "gui.panel.notes.hide" : "gui.panel.notes.show").getString(), b -> {
                AnnotationStore.setVisible(!shown);
                if (onRebuild != null) onRebuild.run();
            }));
        for (var note : AnnotationStore.list()) {
            content.child(halfBtnRow(
                "✎ " + note.text(), b -> { },
                Text.translatable("gui.panel.views.delete").getString(), b -> {
                    AnnotationStore.remove(note);
                    if (onRebuild != null) onRebuild.run();
                }));
        }

        // Saved views (Axiom's Views): camera spots to come back to
        content.child(sectionHeader(Text.translatable("gui.panel.views.header").getString()));
        var viewName = Components.textBox(Sizing.fill(100), "view_1");
        content.child(w(viewName));
        content.child(fullWidthBtn(Text.translatable("gui.panel.views.save").getString(), b -> {
            if (SavedViewStore.save(viewName.getText())) {
                EditorState.get().showToast(Text.translatable("gui.panel.views.saved", viewName.getText().trim()).getString(), false);
            }
            if (onRebuild != null) onRebuild.run();
        }));
        var views = SavedViewStore.list();
        if (views.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.views.none").getString()));
        for (var v : views) {
            content.child(halfBtnRow(
                "▶ " + v.name(), b -> {
                    if (!SavedViewStore.go(v.name())) {
                        EditorState.get().showToast(Text.translatable("gui.panel.views.elsewhere").getString(), true);
                    }
                },
                Text.translatable("gui.panel.views.delete").getString(), b -> {
                    SavedViewStore.delete(v.name());
                    if (onRebuild != null) onRebuild.run();
                }));
        }
    }

    private static String[] scatterPalette = {"short_grass", "poppy", "dandelion", "cornflower", "oxeye_daisy"};
    private static int[] scatterWeights = {50, 20, 15, 10, 5};
    private static String scatterSurfaceMask = "grass_block,dirt,moss_block";
    private static int scatterDensity = 40;

    /**
     * Biome paint and tree planting (Axiom's biome tool): pick a biome from the world's own
     * registry (modded ones too), then click or drag in the viewport. Both tools used to arm
     * with a fixed plains / oak, and nothing in the editor could change them.
     */
    public static void buildBiomeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.biome.header").getString()));
        content.child(fullWidthBtn("🌲 " + Text.translatable("gui.scatter_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openScatterStudioModal();
        }));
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

        // ── 절차적 식생 & 디테일 스캐터 (Inline Scatter Studio) ──
        content.child(separator());
        content.child(sectionHeader("🌲 " + Text.translatable("gui.scatter_modal.title").getString()));

        content.child(infoLabel("지면 마스크 필터 (Surface Mask):"));
        var maskBox = Components.textBox(Sizing.fill(100), scatterSurfaceMask);
        maskBox.onChanged().subscribe(s -> scatterSurfaceMask = s.trim());
        content.child(w(maskBox));

        content.child(buildSliderRow("분산 밀도 (Density)", 5, 100, scatterDensity, "%", v -> scatterDensity = v));

        content.child(infoLabel("스캐터 식생 팔레트 (Palette & Weights):"));
        for (int i = 0; i < scatterPalette.length; i++) {
            final int idx = i;
            FlowLayout itemRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            itemRow.gap(4);
            itemRow.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
            itemRow.child(Components.label(Text.literal("#" + (idx + 1) + ":")).color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            var itemBox = Components.textBox(Sizing.expand(), scatterPalette[idx]);
            itemBox.onChanged().subscribe(s -> scatterPalette[idx] = s.trim());
            itemRow.child(w(itemBox));
            var weightBox = Components.textBox(Sizing.fixed(36), String.valueOf(scatterWeights[idx]));
            weightBox.onChanged().subscribe(s -> {
                try { scatterWeights[idx] = Integer.parseInt(s.trim()); } catch (Exception ignored) {}
            });
            itemRow.child(w(weightBox));
            itemRow.child(Components.label(Text.literal("%")).color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            content.child(itemRow);
        }

        // 스캐터 프리셋
        content.child(halfBtnRow(
            "🌸 야생화 초원", b -> {
                scatterPalette = new String[]{"short_grass", "poppy", "dandelion", "cornflower", "oxeye_daisy"};
                scatterWeights = new int[]{50, 20, 15, 10, 5};
                maskBox.setText("grass_block,dirt,moss_block");
                scatterSurfaceMask = "grass_block,dirt,moss_block";
                if (onRebuild != null) onRebuild.run();
            },
            "🍂 숲 바닥", b -> {
                scatterPalette = new String[]{"fern", "large_fern", "red_mushroom", "brown_mushroom", "sweet_berry_bush"};
                scatterWeights = new int[]{40, 20, 15, 15, 10};
                maskBox.setText("podzol,coarse_dirt,dirt");
                scatterSurfaceMask = "podzol,coarse_dirt,dirt";
                if (onRebuild != null) onRebuild.run();
            }
        ));
        content.child(halfBtnRow(
            "🪨 거친 암석", b -> {
                scatterPalette = new String[]{"stone_button", "cobblestone", "andesite", "gravel", "stone"};
                scatterWeights = new int[]{40, 30, 20, 10, 5};
                maskBox.setText("stone,cobblestone,gravel");
                scatterSurfaceMask = "stone,cobblestone,gravel";
                if (onRebuild != null) onRebuild.run();
            },
            "🏜️ 사막 덤불", b -> {
                scatterPalette = new String[]{"dead_bush", "cactus", "sandstone_slab", "sand", "smooth_sandstone"};
                scatterWeights = new int[]{50, 25, 15, 5, 5};
                maskBox.setText("sand,red_sand");
                scatterSurfaceMask = "sand,red_sand";
                if (onRebuild != null) onRebuild.run();
            }
        ));

        // 스캐터 실행 버튼
        content.child(fullWidthBtn("🌱 선택 영역에 절차적 스캐터 배치", b -> {
            if (scatterPalette.length == 0) return;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < scatterPalette.length; i++) {
                if (i > 0) sb.append(",");
                sb.append(scatterWeights[i]).append("%").append(scatterPalette[i]);
            }
            if (!scatterSurfaceMask.isBlank()) {
                CommandBuilder.sendGlobalMaskCommand(scatterSurfaceMask);
            }
            CommandBuilder.sendCommand("overlay " + sb);
            EditorState.get().showToast("Scatter overlay placed: " + scatterPalette.length + " types", false);
        }));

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
        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        EditorState st = EditorState.get();
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        var ids = mc.world.getRegistryManager().get(RegistryKeys.BIOME).getIds().stream()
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
        return I18n.hasTranslation(key)
            ? I18n.translate(key) : i.getPath();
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
            BlockPos at = CommandContextHelper.getCrosshairTarget();
            if (at == null) {
                st.showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                return;
            }
            GuiEditorPackets.displaySpawn(at, st.displayKind, st.displayContent, st.displayScaleTenths / 10f, st.displayYaw);
        }));
        // the displays near targeted block or camera
        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        BlockPos centerPos = CommandContextHelper.getCrosshairTarget();
        if (centerPos == null) return;
        final BlockPos sortCenter = centerPos;
        var searchBox = new net.minecraft.util.math.Box(sortCenter).expand(24);
        var near = mc.world.getEntitiesByClass(DisplayEntity.class, searchBox, e -> true);
        near.sort(java.util.Comparator.comparingDouble(e -> e.squaredDistanceTo(sortCenter.getX(), sortCenter.getY(), sortCenter.getZ())));
        if (near.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.display.none").getString()));
        for (int i = 0; i < Math.min(8, near.size()); i++) {
            var e = near.get(i);
            boolean sel = e.getUuid().equals(st.displaySelected);
            String label = (sel ? "§e▸ " : "§7• ") + e.getType().getName().getString()
                + " §8" + String.format(java.util.Locale.ROOT, "%.0fm", Math.sqrt(e.squaredDistanceTo(sortCenter.getX(), sortCenter.getY(), sortCenter.getZ())));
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
        content.child(fullWidthBtn("🏷 " + Text.translatable("gui.nbt_editor.open_btn").getString(), b -> {
            if (mainScreen != null) {
                mainScreen.openNbtEditorModal("{}", nbt -> {
                    EditorState.get().showToast("Applied NBT changes", false);
                });
            }
        }));

        var mc = MinecraftClient.getInstance();
        BlockPos target = CommandContextHelper.getCrosshairTarget();

        if (mc.world != null && target != null) {
            var state = mc.world.getBlockState(target);
            var block = state.getBlock();
            Identifier id = Registries.BLOCK.getId(block);

            // Block Target Info Card
            FlowLayout infoCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            infoCard.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            infoCard.padding(Insets.of(4));
            infoCard.gap(2);

            infoCard.child(Components.label(Text.literal("§6" + block.getName().getString() + " §8(" + id.getPath() + ")")));
            infoCard.child(Components.label(Text.literal("§7Pos: §f" + target.getX() + ", " + target.getY() + ", " + target.getZ())));
            content.child(infoCard);

            // Properties list
            var props = state.getProperties();
            if (!props.isEmpty()) {
                content.child(infoLabel(Text.translatable("gui.panel.nbt.properties_header").getString()));
                for (var prop : props) {
                    var val = state.get(prop);
                    FlowLayout propRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
                    propRow.gap(4);
                    propRow.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);

                    propRow.child(Components.label(Text.literal("§b" + prop.getName() + ": §f" + val.toString())).sizing(Sizing.expand(), Sizing.content()));

                    var cycleBtn = Components.button(Text.literal("⟳"), b -> {
                        CommandBuilder.sendQuickStateFlipCommand(prop.getName());
                        if (onRebuild != null) onRebuild.run();
                    });
                    size(cycleBtn, Sizing.fixed(24), Sizing.fixed(18));
                    propRow.child(w(cycleBtn));
                    content.child(propRow);
                }
            } else {
                content.child(infoLabel(Text.translatable("gui.panel.nbt.no_properties").getString()));
            }

            // Tile Entity check
            var be = mc.world.getBlockEntity(target);
            if (be != null) {
                Identifier beId = Registries.BLOCK_ENTITY_TYPE.getId(be.getType());
                content.child(separator());
                content.child(sectionHeader(Text.translatable("gui.panel.nbt.block_entity").getString()));
                content.child(infoLabel("§e" + (beId != null ? beId.toString() : "Block Entity")));
            }
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.nbt.no_target_hint").getString()));
        }

        // Quick state flip shortcuts
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.quick_flip_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.nbt.flip_half").getString(), b -> CommandBuilder.sendQuickStateFlipCommand("half"),
            Text.translatable("gui.panel.nbt.rotate_facing").getString(), b -> CommandBuilder.sendQuickStateFlipCommand("facing")
        ));
        content.child(halfBtnRow(
            "Axis ⟳", b -> CommandBuilder.sendQuickStateFlipCommand("axis"),
            "Waterlogged ⟳", b -> CommandBuilder.sendQuickStateFlipCommand("waterlogged")
        ));

        // Sign text editor
        content.child(separator());
        content.child(infoLabel(Text.translatable("gui.panel.nbt.sign_editor").getString()));
        var l1 = Components.textBox(Sizing.fill(100), "BuildPali");
        var l2 = Components.textBox(Sizing.fill(100), "Studio 2.0");
        content.child(w(l1));
        content.child(w(l2));
        content.child(fullWidthBtn(Text.translatable("gui.panel.nbt.apply_sign").getString(), b -> CommandBuilder.sendSignTextUpdateCommand(l1.getText(), l2.getText(), "", "")));

        // Display Entity section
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
        var redo = HistoryListStore.redoRows();
        var undo = HistoryListStore.undoRows();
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
        content.child(fullWidthBtn("📋 " + Text.translatable("gui.clipboard_history.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openClipboardHistoryModal();
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
        clipboardInstallSection(content, onRebuild);
    }

    public static void buildRegionInfoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.region.header").getString()));

        EditorState st = EditorState.get();
        if (st.selectionPos1 != null && st.selectionPos2 != null) {
            int w = Math.abs(st.selectionPos2.getX() - st.selectionPos1.getX()) + 1;
            int h = Math.abs(st.selectionPos2.getY() - st.selectionPos1.getY()) + 1;
            int d = Math.abs(st.selectionPos2.getZ() - st.selectionPos1.getZ()) + 1;
            long vol = (long) w * h * d;

            FlowLayout statsCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            statsCard.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            statsCard.padding(Insets.of(6));
            statsCard.gap(3);

            statsCard.child(Components.label(Text.literal("§6" + Text.translatable("gui.panel.sel.vol_format", w, h, d, vol).getString())));
            statsCard.child(Components.label(Text.literal("§7Pos1: §f" + st.selectionPos1.getX() + ", " + st.selectionPos1.getY() + ", " + st.selectionPos1.getZ())));
            statsCard.child(Components.label(Text.literal("§7Pos2: §f" + st.selectionPos2.getX() + ", " + st.selectionPos2.getY() + ", " + st.selectionPos2.getZ())));
            int cx = (st.selectionPos1.getX() + st.selectionPos2.getX()) / 2;
            int cy = (st.selectionPos1.getY() + st.selectionPos2.getY()) / 2;
            int cz = (st.selectionPos1.getZ() + st.selectionPos2.getZ()) / 2;
            statsCard.child(Components.label(Text.literal("§7Center: §b" + cx + ", " + cy + ", " + cz)));

            content.child(statsCard);
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.region.no_selection").getString()));
        }

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.region.actions").getString()));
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
        for (var block : Registries.BLOCK) {
            var item = block.asItem();
            if (item == Items.AIR) continue;
            Identifier id = Registries.BLOCK.getId(block);
            String name = block.getName().getString();
            if (!q.isEmpty() && !id.getPath().contains(q) && !name.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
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

    /**
     * 작업 관리자 및 시스템 진단 패널 (Jobs & System Monitoring View).
     * 백그라운드 대규모 작업 제어, 서버 성능/스레드 진단, 핫 리로드, 별칭 관리를 통합 제공.
     */
    public static void buildJobsAndSystemView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // [1] 비동기 작업 큐 실시간 모니터 (Job Monitor Dashboard)
        content.child(sectionHeader(Text.translatable("gui.panel.jobs.header").getString()));
        
        // 실시간 성능 카드 (TPS, Memory, Core)
        FlowLayout perfCard = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        perfCard.surface(Surface.flat(0x30000000));
        perfCard.padding(Insets.of(2, 2, 4, 4));
        perfCard.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
        perfCard.gap(8);
        
        var tpsLbl = Components.label(Text.literal("TPS: §a20.0§r"));
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        var memLbl = Components.label(Text.literal("MEM: §b" + usedMb + "MB§r"));
        perfCard.child(w(tpsLbl));
        perfCard.child(w(memLbl));
        content.child(perfCard);

        // 작업 큐 전역 제어 버튼 행
        FlowLayout jobBtnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        jobBtnRow.gap(2);
        var pauseAll = Components.button(Text.literal("⏸ 일시정지"), b -> {
            CommandBuilder.sendCommand("job pause all");
            EditorState.get().showToast("Paused all jobs", false);
        });
        size(pauseAll, Sizing.expand(33), Sizing.fixed(18));
        var resumeAll = Components.button(Text.literal("▶ 재개"), b -> {
            CommandBuilder.sendCommand("job resume all");
            EditorState.get().showToast("Resumed all jobs", false);
        });
        size(resumeAll, Sizing.expand(33), Sizing.fixed(18));
        var cancelAll = Components.button(Text.literal("✕ 취소"), b -> {
            CommandBuilder.sendCommand("job cancel all");
            EditorState.get().showToast("Cancelled all jobs", false);
        });
        size(cancelAll, Sizing.expand(34), Sizing.fixed(18));
        jobBtnRow.child(w(pauseAll));
        jobBtnRow.child(w(resumeAll));
        jobBtnRow.child(w(cancelAll));
        content.child(jobBtnRow);

        content.child(fullWidthBtn("⚡ " + Text.translatable("gui.job_monitor.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openJobMonitorModal();
        }));

        // [2] 시각적 액션 시퀀서 (GUI Action Sequencer)
        content.child(separator());
        content.child(sectionHeader("🎬 " + Text.translatable("gui.action_studio.title").getString()));

        var activeSeq = ActionSequenceStore.getActiveSequence();
        if (activeSeq != null) {
            var seqTitleLbl = Components.label(Text.literal("§e" + activeSeq.getName() + " (" + activeSeq.getActions().size() + "단계)§r"));
            content.child(w(seqTitleLbl));

            // 액션 카드 상위 3개 미리보기
            FlowLayout cardPreview = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            cardPreview.surface(Surface.flat(0x25000000));
            cardPreview.padding(Insets.of(4));
            cardPreview.gap(2);

            var actions = activeSeq.getActions();
            int showCount = Math.min(3, actions.size());
            for (int i = 0; i < showCount; i++) {
                var act = actions.get(i);
                var actLbl = Components.label(Text.literal((i + 1) + ". " + act.getCategory().icon + " " + act.getTitle()));
                actLbl.color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                cardPreview.child(w(actLbl));
            }
            if (actions.size() > 3) {
                var moreLbl = Components.label(Text.literal("§7... 외 " + (actions.size() - 3) + "개 액션 더보기§r"));
                cardPreview.child(w(moreLbl));
            }
            content.child(cardPreview);

            // 액션 컨트롤 바 (1단계 실행, 전체 실행, 녹화 토글)
            FlowLayout actCtrlRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            actCtrlRow.gap(2);
            var stepBtn = Components.button(Text.literal("⏯ 1단계"), b -> {
                ActionSequenceStore.executeStep(activeSeq, 0, mainScreen);
                EditorState.get().showToast("Step 1 executed", false);
            });
            size(stepBtn, Sizing.expand(33), Sizing.fixed(18));
            var runBtn = Components.button(Text.literal("▶ 전체"), b -> {
                int count = ActionSequenceStore.executeAll(activeSeq, mainScreen);
                EditorState.get().showToast("Executed " + count + " actions", false);
            });
            size(runBtn, Sizing.expand(33), Sizing.fixed(18));
            var recBtn = Components.button(Text.literal(ActionSequenceStore.isRecording() ? "⏹ 중지" : "🔴 녹화"), b -> {
                boolean r = !ActionSequenceStore.isRecording();
                ActionSequenceStore.setRecording(r);
                b.setMessage(Text.literal(r ? "⏹ 중지" : "🔴 녹화"));
                EditorState.get().showToast(r ? "Action recording started" : "Action recording stopped", false);
            });
            size(recBtn, Sizing.expand(34), Sizing.fixed(18));
            actCtrlRow.child(w(stepBtn));
            actCtrlRow.child(w(runBtn));
            actCtrlRow.child(w(recBtn));
            content.child(actCtrlRow);
        }

        content.child(fullWidthBtn("🎬 " + Text.translatable("gui.action_studio.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openActionStudioModal();
        }));

        // [2] 서버 런타임 성능 및 진단 (System Diagnostics)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.sys.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.sys.desc").getString()));

        FlowLayout sysRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        sysRow.gap(2);
        var perfBtn = Components.button(Text.translatable("gui.panel.sys.perf"), b -> {
            CommandBuilder.sendSysPerfCommand();
        });
        size(perfBtn, Sizing.expand(33), Sizing.fixed(20));
        var threadsBtn = Components.button(Text.translatable("gui.panel.sys.threads"), b -> {
            CommandBuilder.sendSysThreadsCommand();
        });
        size(threadsBtn, Sizing.expand(33), Sizing.fixed(20));
        var reloadBtn = Components.button(Text.translatable("gui.panel.sys.reload"), b -> {
            CommandBuilder.sendSysReloadCommand();
        });
        size(reloadBtn, Sizing.expand(34), Sizing.fixed(20));
        sysRow.child(w(perfBtn));
        sysRow.child(w(threadsBtn));
        sysRow.child(w(reloadBtn));
        content.child(sysRow);

        // [3] 명령어 별칭 & 매개변수 (Alias & Args)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.alias.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.alias.desc").getString()));

        FlowLayout nameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        nameRow.gap(4);
        nameRow.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
        nameRow.child(Components.label(Text.translatable("gui.panel.alias.name_label")).color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var aliasNameBox = Components.textBox(Sizing.expand(), "");
        aliasNameBox.setPlaceholder(Text.translatable("gui.panel.alias.name_placeholder"));
        nameRow.child(w(aliasNameBox));
        content.child(nameRow);

        FlowLayout cmdRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        cmdRow.gap(4);
        cmdRow.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
        cmdRow.child(Components.label(Text.translatable("gui.panel.alias.cmd_label")).color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var aliasCmdBox = Components.textBox(Sizing.expand(), "");
        aliasCmdBox.setPlaceholder(Text.translatable("gui.panel.alias.cmd_placeholder"));
        cmdRow.child(w(aliasCmdBox));
        content.child(cmdRow);

        FlowLayout aliasBtnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        aliasBtnRow.gap(2);
        var regBtn = Components.button(Text.translatable("gui.panel.alias.register"), b -> {
            CommandBuilder.sendAliasSetCommand(aliasNameBox.getText().trim(), aliasCmdBox.getText().trim());
        });
        size(regBtn, Sizing.expand(50), Sizing.fixed(20));
        var listBtn = Components.button(Text.translatable("gui.panel.alias.list"), b -> {
            CommandBuilder.sendAliasListCommand();
        });
        size(listBtn, Sizing.expand(50), Sizing.fixed(20));
        aliasBtnRow.child(w(regBtn));
        aliasBtnRow.child(w(listBtn));
        content.child(aliasBtnRow);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // [ENTITY_MANAGER] Viewport-Targeted Entity Manager
    // ══════════════════════════════════════════════════════════════════════════
    private static int entityScanRadius = 16;
    private static String entityFilterType = "all";

    private static int standHeadPitch = 0, standHeadYaw = 0, standHeadRoll = 0;
    private static int standBodyPitch = 0, standBodyYaw = 0, standBodyRoll = 0;
    private static int standRArmPitch = -15, standRArmYaw = 0, standRArmRoll = 10;
    private static int standLArmPitch = 0, standLArmYaw = 0, standLArmRoll = -10;
    private static int standRLegPitch = 0, standRLegYaw = 0, standRLegRoll = 0;
    private static int standLLegPitch = 0, standLLegYaw = 0, standLLegRoll = 0;
    private static int selectedJoint = 0; // 0: Head, 1: Body, 2: R Arm, 3: L Arm, 4: R Leg, 5: L Leg
    private static boolean standShowArms = true;
    private static boolean standNoBase = true;
    private static boolean standSmall = false;

    public static void buildEntityManagerView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.entity.header").getString()));
        content.child(fullWidthBtn("🧍 " + Text.translatable("gui.entity_pose_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openEntityPoseModal();
        }));

        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);
            card.child(Components.label(Text.literal("§6" + Text.translatable("gui.panel.entity.target_pos", target.getX(), target.getY(), target.getZ()).getString())));
            content.child(card);
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.common.no_target").getString()));
        }

        content.child(buildSliderRow(Text.translatable("gui.panel.entity.radius").getString(), 2, 64, entityScanRadius, "m", v -> entityScanRadius = v));

        content.child(infoLabel(Text.translatable("gui.panel.entity.filter_label").getString()));
        String[] filters = {"all", "monsters", "animals", "items", "displays"};
        content.child(optionChips(filters, idx -> {
            entityFilterType = filters[idx];
            EditorState.get().showToast(Text.translatable("gui.panel.entity.filter_selected", entityFilterType).getString(), false);
        }));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.entity.actions_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.entity.count_btn").getString(), b -> CommandBuilder.sendCommand("entity count " + entityScanRadius),
            Text.translatable("gui.panel.entity.kill_radius_btn").getString(), b -> CommandBuilder.sendCommand("entity kill " + entityFilterType + " " + entityScanRadius)
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.entity.kill_sel_btn").getString(), b -> CommandBuilder.sendCommand("entity kill sel"),
            Text.translatable("gui.panel.entity.kill_items_btn").getString(), b -> CommandBuilder.sendCommand("kill @e[type=item,distance=.." + entityScanRadius + "]")
        ));

        if (target != null) {
            content.child(separator());
            content.child(sectionHeader(Text.translatable("gui.panel.entity.spawn_header").getString()));
            FlowLayout spawnRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
            spawnRow1.gap(2);
            var villagerBtn = Components.button(Text.literal("Villager"), b -> CommandBuilder.sendCommand("summon villager " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ()));
            size(villagerBtn, Sizing.expand(33), Sizing.fixed(20));
            var zombieBtn = Components.button(Text.literal("Zombie"), b -> CommandBuilder.sendCommand("summon zombie " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ()));
            size(zombieBtn, Sizing.expand(33), Sizing.fixed(20));
            var armorStandBtn = Components.button(Text.literal("Armor Stand"), b -> CommandBuilder.sendCommand("summon armor_stand " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ()));
            size(armorStandBtn, Sizing.expand(34), Sizing.fixed(20));
            spawnRow1.child(w(villagerBtn));
            spawnRow1.child(w(zombieBtn));
            spawnRow1.child(w(armorStandBtn));
            content.child(spawnRow1);

            FlowLayout spawnRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
            spawnRow2.gap(2);
            var displayBtn = Components.button(Text.literal("Block Display"), b -> CommandBuilder.sendCommand("summon block_display " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ()));
            size(displayBtn, Sizing.expand(50), Sizing.fixed(20));
            var textDisplayBtn = Components.button(Text.literal("Text Display"), b -> CommandBuilder.sendCommand("summon text_display " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ()));
            size(textDisplayBtn, Sizing.expand(50), Sizing.fixed(20));
            spawnRow2.child(w(displayBtn));
            spawnRow2.child(w(textDisplayBtn));
            content.child(spawnRow2);
        }

        // ── 아머스탠드 실시간 포징 스튜디오 (Inline ArmorStand Pose) ──
        content.child(separator());
        content.child(sectionHeader("🧍 " + Text.translatable("gui.entity_pose_modal.title").getString()));

        // 부위 선택 칩
        String[] joints = {"머리", "몸통", "오른팔", "왼팔", "오른다리", "왼다리"};
        content.child(optionChips(joints, idx -> {
            selectedJoint = idx;
            if (onRebuild != null) onRebuild.run();
        }));

        int curPitch, curYaw, curRoll;
        switch (selectedJoint) {
            case 1 -> { curPitch = standBodyPitch; curYaw = standBodyYaw; curRoll = standBodyRoll; }
            case 2 -> { curPitch = standRArmPitch; curYaw = standRArmYaw; curRoll = standRArmRoll; }
            case 3 -> { curPitch = standLArmPitch; curYaw = standLArmYaw; curRoll = standLArmRoll; }
            case 4 -> { curPitch = standRLegPitch; curYaw = standRLegYaw; curRoll = standRLegRoll; }
            case 5 -> { curPitch = standLLegPitch; curYaw = standLLegYaw; curRoll = standLLegRoll; }
            default -> { curPitch = standHeadPitch; curYaw = standHeadYaw; curRoll = standHeadRoll; }
        }

        content.child(buildSliderRow("Pitch (X축)", -180, 180, curPitch, "°", v -> {
            switch (selectedJoint) {
                case 1 -> standBodyPitch = v;
                case 2 -> standRArmPitch = v;
                case 3 -> standLArmPitch = v;
                case 4 -> standRLegPitch = v;
                case 5 -> standLLegPitch = v;
                default -> standHeadPitch = v;
            }
        }));
        content.child(buildSliderRow("Yaw (Y축)", -180, 180, curYaw, "°", v -> {
            switch (selectedJoint) {
                case 1 -> standBodyYaw = v;
                case 2 -> standRArmYaw = v;
                case 3 -> standLArmYaw = v;
                case 4 -> standRLegYaw = v;
                case 5 -> standLLegYaw = v;
                default -> standHeadYaw = v;
            }
        }));
        content.child(buildSliderRow("Roll (Z축)", -180, 180, curRoll, "°", v -> {
            switch (selectedJoint) {
                case 1 -> standBodyRoll = v;
                case 2 -> standRArmRoll = v;
                case 3 -> standLArmRoll = v;
                case 4 -> standRLegRoll = v;
                case 5 -> standLLegRoll = v;
                default -> standHeadRoll = v;
            }
        }));

        // 포즈 프리셋
        content.child(halfBtnRow(
            "🫡 경례", b -> {
                standHeadPitch = -5; standHeadYaw = 0; standHeadRoll = 0;
                standBodyPitch = 0; standBodyYaw = 0; standBodyRoll = 0;
                standRArmPitch = -115; standRArmYaw = 45; standRArmRoll = 25;
                standLArmPitch = 0; standLArmYaw = 0; standLArmRoll = -5;
                standRLegPitch = 0; standRLegYaw = 0; standRLegRoll = 0;
                standLLegPitch = 0; standLLegYaw = 0; standLLegRoll = 0;
                if (onRebuild != null) onRebuild.run();
            },
            "🚶 달리기", b -> {
                standHeadPitch = 0; standHeadYaw = 0; standHeadRoll = 0;
                standBodyPitch = 15; standBodyYaw = 0; standBodyRoll = 0;
                standRArmPitch = -45; standRArmYaw = 0; standRArmRoll = 10;
                standLArmPitch = 45; standLArmYaw = 0; standLArmRoll = -10;
                standRLegPitch = 45; standRLegYaw = 0; standRLegRoll = 0;
                standLLegPitch = -45; standLLegYaw = 0; standLLegRoll = 0;
                if (onRebuild != null) onRebuild.run();
            }
        ));
        content.child(halfBtnRow(
            "⚔️ 전투 방어", b -> {
                standHeadPitch = -5; standHeadYaw = -10; standHeadRoll = 0;
                standBodyPitch = 5; standBodyYaw = -15; standBodyRoll = 0;
                standRArmPitch = -75; standRArmYaw = 35; standRArmRoll = 0;
                standLArmPitch = -45; standLArmYaw = -20; standLArmRoll = -15;
                standRLegPitch = 20; standRLegYaw = 0; standRLegRoll = 5;
                standLLegPitch = -20; standLLegYaw = 0; standLLegRoll = -5;
                if (onRebuild != null) onRebuild.run();
            },
            "🪑 앉기", b -> {
                standHeadPitch = 0; standHeadYaw = 0; standHeadRoll = 0;
                standBodyPitch = 0; standBodyYaw = 0; standBodyRoll = 0;
                standRArmPitch = -15; standRArmYaw = 0; standRArmRoll = 10;
                standLArmPitch = -15; standLArmYaw = 0; standLArmRoll = -10;
                standRLegPitch = -90; standRLegYaw = 10; standRLegRoll = 0;
                standLLegPitch = -90; standLLegYaw = -10; standLLegRoll = 0;
                if (onRebuild != null) onRebuild.run();
            }
        ));

        // 옵션 토글
        content.child(halfBtnRow(
            (standShowArms ? "■ 팔 보이기" : "□ 팔 보이기"), b -> { standShowArms = !standShowArms; if (onRebuild != null) onRebuild.run(); },
            (standNoBase ? "■ 밑판 제거" : "□ 밑판 제거"), b -> { standNoBase = !standNoBase; if (onRebuild != null) onRebuild.run(); }
        ));

        // 소환 실행 버튼
        content.child(fullWidthBtn("✨ 조준점에 포즈 아머스탠드 소환", b -> {
            BlockPos targetPos = CommandContextHelper.getCrosshairTarget();
            if (targetPos == null) targetPos = BlockPos.ORIGIN;
            String poseSnbt = String.format(
                java.util.Locale.ROOT,
                "{ShowArms:%db,NoBasePlate:%db,NoGravity:1b,Small:%db,Invisible:0b,Pose:{" +
                    "Head:[%df,%df,%df]," +
                    "Body:[%df,%df,%df]," +
                    "RightArm:[%df,%df,%df]," +
                    "LeftArm:[%df,%df,%df]," +
                    "RightLeg:[%df,%df,%df]," +
                    "LeftLeg:[%df,%df,%df]" +
                    "}}",
                standShowArms ? 1 : 0, standNoBase ? 1 : 0, standSmall ? 1 : 0,
                standHeadPitch, standHeadYaw, standHeadRoll,
                standBodyPitch, standBodyYaw, standBodyRoll,
                standRArmPitch, standRArmYaw, standRArmRoll,
                standLArmPitch, standLArmYaw, standLArmRoll,
                standRLegPitch, standRLegYaw, standRLegRoll,
                standLLegPitch, standLLegYaw, standLLegRoll
            );
            String cmd = String.format(java.util.Locale.ROOT, "summon armor_stand %d %d %d %s", targetPos.getX(), targetPos.getY() + 1, targetPos.getZ(), poseSnbt);
            CommandBuilder.sendCommand(cmd);
            EditorState.get().showToast("Posed armor stand summoned", false);
        }));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // [GRADIENT_BUILDER] Gradient Generator View
    // ══════════════════════════════════════════════════════════════════════════
    private static String gradientStartBlock = "minecraft:stone";
    private static String gradientEndBlock = "minecraft:deepslate";
    private static String gradientAxis = "y";
    private static int gradientSteps = 5;
    private static String[] multiStops = {"deepslate_tiles", "deepslate", "tuff", "stone", "smooth_stone"};
    private static boolean multiGradientDither = true;

    public static void buildGradientView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.gradient.header").getString()));
        content.child(fullWidthBtn("🌈 " + Text.translatable("gui.multi_gradient_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openMultiGradientModal();
        }));
        content.child(infoLabel(Text.translatable("gui.panel.gradient.desc").getString()));

        FlowLayout startRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        startRow.gap(4);
        startRow.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
        startRow.child(Components.label(Text.translatable("gui.panel.gradient.start_label")).color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var startBox = Components.textBox(Sizing.expand(), gradientStartBlock);
        startBox.onChanged().subscribe(s -> gradientStartBlock = s.trim());
        startRow.child(w(startBox));
        content.child(startRow);

        FlowLayout endRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        endRow.gap(4);
        endRow.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
        endRow.child(Components.label(Text.translatable("gui.panel.gradient.end_label")).color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var endBox = Components.textBox(Sizing.expand(), gradientEndBlock);
        endBox.onChanged().subscribe(s -> gradientEndBlock = s.trim());
        endRow.child(w(endBox));
        content.child(endRow);

        content.child(infoLabel(Text.translatable("gui.panel.gradient.axis_label").getString()));
        String[] axes = {"Y (Vertical)", "X (East-West)", "Z (North-South)"};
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
            Text.translatable("gui.panel.gradient.apply_btn").getString(), b -> {
                CommandBuilder.sendCommand("set gradient(#" + gradientAxis + "," + gradientStartBlock + "," + gradientEndBlock + ")");
                EditorState.get().showToast(Text.translatable("gui.toast.gradient_applied").getString(), false);
            },
            Text.translatable("gui.panel.gradient.set_pattern_btn").getString(), b -> {
                CommandBuilder.sendCommand("pat gradient(#" + gradientAxis + "," + gradientStartBlock + "," + gradientEndBlock + ")");
                EditorState.get().showToast(Text.translatable("gui.toast.gradient_pattern_set").getString(), false);
            }
        ));

        // ── 다단계 컬러 램프 그라디언트 믹서 (Inline Multi-Stop Ramp) ──
        content.child(separator());
        content.child(sectionHeader("🌈 " + Text.translatable("gui.multi_gradient_modal.title").getString()));

        // 미니 프리뷰 컬러 바 (5구간 색상 띠)
        FlowLayout previewBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        previewBar.surface((context, component) -> {
            int x = component.x(), y = component.y(), w = component.width(), h = component.height();
            int[] stopColors = {0xFF1E2124, 0xFF353940, 0xFF6D737A, 0xFF8E959E, 0xFFB0B8C1};
            int segW = Math.max(1, w / 5);
            for (int i = 0; i < 5; i++) {
                int startX = x + i * segW;
                int endX = (i == 4) ? x + w : startX + segW;
                context.fill(startX, y, endX, y + h, stopColors[i]);
            }
            context.fill(x, y, x + w, y + 1, 0xFF555566);
            context.fill(x, y + h - 1, x + w, y + h, 0xFF555566);
        });
        content.child(previewBar);

        // 5단계 스탑 입력 필드
        for (int i = 0; i < 5; i++) {
            final int stopIdx = i;
            FlowLayout stopRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            stopRow.gap(4);
            stopRow.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
            stopRow.child(Components.label(Text.literal("Stop #" + (stopIdx + 1) + ":")).color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            var stopBox = Components.textBox(Sizing.expand(), multiStops[stopIdx]);
            stopBox.onChanged().subscribe(s -> multiStops[stopIdx] = s.trim());
            stopRow.child(w(stopBox));
            content.child(stopRow);
        }

        // 다단계 프리셋
        content.child(halfBtnRow(
            "🏰 성벽 (Stone/Tuff)", b -> {
                multiStops[0] = "deepslate_tiles"; multiStops[1] = "deepslate";
                multiStops[2] = "tuff"; multiStops[3] = "stone"; multiStops[4] = "smooth_stone";
                if (onRebuild != null) onRebuild.run();
            },
            "🔥 네더 (Nether)", b -> {
                multiStops[0] = "blackstone"; multiStops[1] = "polished_blackstone";
                multiStops[2] = "basalt"; multiStops[3] = "netherrack"; multiStops[4] = "magma_block";
                if (onRebuild != null) onRebuild.run();
            }
        ));
        content.child(halfBtnRow(
            "🏜️ 사막 (Desert)", b -> {
                multiStops[0] = "terracotta"; multiStops[1] = "red_sandstone";
                multiStops[2] = "sandstone"; multiStops[3] = "smooth_sandstone"; multiStops[4] = "sand";
                if (onRebuild != null) onRebuild.run();
            },
            "🌲 숲 절벽 (Cliff)", b -> {
                multiStops[0] = "rooted_dirt"; multiStops[1] = "coarse_dirt";
                multiStops[2] = "dirt"; multiStops[3] = "moss_block"; multiStops[4] = "grass_block";
                if (onRebuild != null) onRebuild.run();
            }
        ));

        // 디더링 토글 및 실행 버튼
        content.child(halfBtnRow(
            (multiGradientDither ? "■ 디더링 (Dither)" : "□ 디더링 (Dither)"), b -> {
                multiGradientDither = !multiGradientDither;
                if (onRebuild != null) onRebuild.run();
            },
            "🚀 5단계 채우기", b -> {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < 5; i++) {
                    if (i > 0) sb.append(",");
                    sb.append(multiStops[i]);
                }
                String cmd = "/bp edit gradient " + gradientAxis + " " + sb + (multiGradientDither ? " -d" : "");
                CommandBuilder.sendCommand(cmd);
                EditorState.get().showToast("Multi-gradient applied: " + sb, false);
            }
        ));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // [COLOR_FILTER] 16 Minecraft Colors Palette Filter
    // ══════════════════════════════════════════════════════════════════════════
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
            Text.translatable("gui.panel.color.fill_concrete").getString(), b -> CommandBuilder.sendCommand("set minecraft:" + curColor + "_concrete"),
            Text.translatable("gui.panel.color.fill_wool").getString(), b -> CommandBuilder.sendCommand("set minecraft:" + curColor + "_wool")
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.color.fill_glass").getString(), b -> CommandBuilder.sendCommand("set minecraft:" + curColor + "_stained_glass"),
            Text.translatable("gui.panel.color.fill_terracotta").getString(), b -> CommandBuilder.sendCommand("set minecraft:" + curColor + "_terracotta")
        ));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // [PROPERTY_FILTER] BlockState Property Mask & Filter
    // ══════════════════════════════════════════════════════════════════════════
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

    // ══════════════════════════════════════════════════════════════════════════
    // [CUSTOM_COLLECTION] Curated Favorites Collection
    // ══════════════════════════════════════════════════════════════════════════
    private static final java.util.List<String> FAVORITE_BLOCKS = new java.util.ArrayList<>(java.util.List.of(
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
                        CommandBuilder.sendCommand("brush mat " + b1);
                        EditorState.get().showToast(Text.translatable("gui.toast.mat_selected", b1).getString(), false);
                    },
                    name2, btn -> {
                        CommandBuilder.sendCommand("brush mat " + b2);
                        EditorState.get().showToast(Text.translatable("gui.toast.mat_selected", b2).getString(), false);
                    }
                ));
            } else {
                content.child(fullWidthBtn(name1, btn -> {
                    CommandBuilder.sendCommand("brush mat " + b1);
                    EditorState.get().showToast(Text.translatable("gui.toast.mat_selected", b1).getString(), false);
                }));
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // [PALETTE_MANAGER] Thematic Multi-Block Palettes
    // ══════════════════════════════════════════════════════════════════════════
    public record PalettePreset(String name, String formula, String desc) {}
    private static final java.util.List<PalettePreset> PALETTE_PRESETS = java.util.List.of(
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
                CommandBuilder.sendCommand("set " + p.formula());
                EditorState.get().showToast(Text.translatable("gui.toast.palette_applied", p.name()).getString(), false);
            });
            size(fillBtn, Sizing.expand(50), Sizing.fixed(18));
            var brushBtn = Components.button(Text.translatable("gui.panel.palettes.brush"), b -> {
                CommandBuilder.sendCommand("pat " + p.formula());
                EditorState.get().showToast(Text.translatable("gui.toast.palette_brush_set", p.name()).getString(), false);
            });
            size(brushBtn, Sizing.expand(50), Sizing.fixed(18));
            btnRow.child(w(fillBtn));
            btnRow.child(w(brushBtn));
            card.child(btnRow);

            content.child(card);
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // [BLOCK_HISTORY] Viewport Target Block History & Rollback
    // ══════════════════════════════════════════════════════════════════════════
    public static void buildBlockHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.block_hist.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.block_hist.desc").getString()));

        BlockPos target = CommandContextHelper.getCrosshairTarget();
        var mc = MinecraftClient.getInstance();

        if (target != null && mc.world != null) {
            var state = mc.world.getBlockState(target);
            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);

            card.child(Components.label(Text.literal("§6" + state.getBlock().getName().getString())));
            card.child(Components.label(Text.literal("§7Pos: §f" + target.getX() + ", " + target.getY() + ", " + target.getZ())));
            content.child(card);

            content.child(separator());
            content.child(sectionHeader(Text.translatable("gui.panel.block_hist.actions_header").getString()));

            content.child(fullWidthBtn(Text.translatable("gui.panel.block_hist.inspect").getString(), b -> {
                CommandBuilder.sendCommand("hist inspect " + target.getX() + " " + target.getY() + " " + target.getZ());
            }));

            content.child(halfBtnRow(
                Text.translatable("gui.panel.block_hist.rollback_1h").getString(), b -> {
                    CommandBuilder.sendCommand("hist rollback " + target.getX() + " " + target.getY() + " " + target.getZ() + " 1h");
                },
                Text.translatable("gui.panel.block_hist.restore_1h").getString(), b -> {
                    CommandBuilder.sendCommand("hist restore " + target.getX() + " " + target.getY() + " " + target.getZ() + " 1h");
                }
            ));

            content.child(fullWidthBtn(Text.translatable("gui.panel.block_hist.scan_radius").getString(), b -> {
                CommandBuilder.sendCommand("hist scan 5");
            }));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.common.no_target").getString()));
        }

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.block_hist.region_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.block_hist.rollback_sel").getString(), b -> CommandBuilder.sendCommand("hist rollback region 1h"),
            Text.translatable("gui.panel.block_hist.restore_sel").getString(), b -> CommandBuilder.sendCommand("hist restore region 1h")
        ));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // [BLOCK_VIEWPORT_3D] 3D Voxel Target Inspector
    // ══════════════════════════════════════════════════════════════════════════
    public static void buildBlockViewport3dView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.viewport3d.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.viewport3d.desc").getString()));

        BlockPos target = CommandContextHelper.getCrosshairTarget();
        var mc = MinecraftClient.getInstance();

        if (target != null && mc.world != null) {
            var state = mc.world.getBlockState(target);
            var block = state.getBlock();
            Identifier id = Registries.BLOCK.getId(block);

            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);

            card.child(Components.label(Text.literal("§6" + block.getName().getString() + " §8(" + id.getPath() + ")")));
            card.child(Components.label(Text.literal("§7Pos: §f" + target.getX() + ", " + target.getY() + ", " + target.getZ())));
            card.child(Components.label(Text.literal("§7Hardness: §f" + block.getHardness() + " §7| Blast: §f" + block.getBlastResistance())));
            card.child(Components.label(Text.literal("§7Opaque: §f" + state.isOpaque() + " §7| Solid: §f" + state.isSolidBlock(mc.world, target))));
            card.child(Components.label(Text.literal("§7Luminance: §e" + state.getLuminance())));
            content.child(card);

            content.child(separator());
            content.child(sectionHeader(Text.translatable("gui.panel.viewport3d.actions_header").getString()));

            content.child(halfBtnRow(
                Text.translatable("gui.panel.viewport3d.use_material").getString(), b -> {
                    CommandBuilder.sendCommand("brush mat " + id);
                    EditorState.get().showToast(Text.translatable("gui.toast.mat_selected", id.toString()).getString(), false);
                },
                Text.translatable("gui.panel.viewport3d.use_mask").getString(), b -> {
                    CommandBuilder.sendGlobalMaskCommand(id.toString());
                    EditorState.get().showToast(Text.translatable("gui.toast.mask_set", id.toString()).getString(), false);
                }
            ));

            content.child(halfBtnRow(
                Text.translatable("gui.panel.viewport3d.find_sel").getString(), b -> CommandBuilder.sendCommand("sel find " + id),
                Text.translatable("gui.panel.viewport3d.count_sel").getString(), b -> CommandBuilder.sendCommand("sel count " + id)
            ));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.common.no_target").getString()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // [RECIPE_VIEWER] Architectural Recipes & Modules
    // ══════════════════════════════════════════════════════════════════════════
    private static int recipePillarHeight = 8;
    private static int recipeArchSpan = 7;
    private static int recipeSpiralRadius = 3;
    private static int recipeSpiralHeight = 12;
    private static int recipeWallLength = 15;

    public static void buildRecipeViewerView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.recipes.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.recipes.desc").getString()));

        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);
            card.child(Components.label(Text.literal("§6" + Text.translatable("gui.panel.recipes.target_at", target.getX(), target.getY(), target.getZ()).getString())));
            content.child(card);
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.common.no_target").getString()));
        }

        content.child(separator());
        content.child(sectionHeader("🏛 " + Text.translatable("gui.panel.recipes.pillar_title").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.height").getString(), 3, 24, recipePillarHeight, v -> recipePillarHeight = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.recipes.build_pillar").getString(), b -> {
            if (target != null) {
                CommandBuilder.sendCommand("gen cylinder 1 " + recipePillarHeight + " -p " + target.getX() + "," + target.getY() + "," + target.getZ());
                EditorState.get().showToast(Text.translatable("gui.toast.recipe_built", "Pillar").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));

        content.child(separator());
        content.child(sectionHeader("⛩ " + Text.translatable("gui.panel.recipes.arch_title").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.span").getString(), 3, 15, recipeArchSpan, v -> recipeArchSpan = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.recipes.build_arch").getString(), b -> {
            if (target != null) {
                CommandBuilder.sendCommand("gen torus " + (recipeArchSpan / 2) + " 1 -p " + target.getX() + "," + target.getY() + "," + target.getZ());
                EditorState.get().showToast(Text.translatable("gui.toast.recipe_built", "Arch").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));

        content.child(separator());
        content.child(sectionHeader("🌀 " + Text.translatable("gui.panel.recipes.spiral_title").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.radius").getString(), 2, 8, recipeSpiralRadius, v -> recipeSpiralRadius = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.height").getString(), 4, 30, recipeSpiralHeight, v -> recipeSpiralHeight = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.recipes.build_spiral").getString(), b -> {
            if (target != null) {
                CommandBuilder.sendCommand("gen spiral " + recipeSpiralRadius + " " + recipeSpiralHeight + " -p " + target.getX() + "," + target.getY() + "," + target.getZ());
                EditorState.get().showToast(Text.translatable("gui.toast.recipe_built", "Spiral Staircase").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));

        content.child(separator());
        content.child(sectionHeader("🏰 " + Text.translatable("gui.panel.recipes.wall_title").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.length").getString(), 5, 50, recipeWallLength, v -> recipeWallLength = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.recipes.build_wall").getString(), b -> {
            if (target != null) {
                CommandBuilder.sendCommand("gen wall " + recipeWallLength + " -p " + target.getX() + "," + target.getY() + "," + target.getZ());
                EditorState.get().showToast(Text.translatable("gui.toast.recipe_built", "Fortress Wall").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));
    }
}