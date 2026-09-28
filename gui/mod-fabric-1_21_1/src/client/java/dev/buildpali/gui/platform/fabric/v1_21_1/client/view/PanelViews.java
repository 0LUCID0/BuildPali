package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.*;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;

/**
 * AXIOM 스타일 통합 순수 패널 뷰 레지스트리 (PanelViews)
 *
 * <p>왼쪽 도구 도크 및 각 도메인별 패널 뷰 빌더를 관리하고 디스패치하는 중앙 라우터입니다.
 * 세부 패널 UI 구현은 {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels} 패키지의 하위 클래스로 위임됩니다.</p>
 */
public class PanelViews {

    public static BPPanelView getPanelView(DockablePanel.PanelType type) {
        if (type == null) return (c, m, r) -> c.child(infoLabel(Text.translatable("gui.panel.no_panel").getString()));
        return switch (type) {
            case AI                     -> PanelViews::buildAiView;
            case TERRAIN                -> TerrainPanelView::buildTerrainView;
            case IO                     -> IoPanelView::buildIoView;
            case SELECTION              -> SelectionPanelView::buildSelectionView;
            case SHAPE                  -> ShapePanelView::buildShapeView;
            case BRUSH                  -> BrushPanelView::buildBrushView;
            case NBT_EDITOR, PROPERTIES, BLOCK_STATE_INSPECTOR -> NbtPanelView::buildNbtView;
            case HISTORY                -> HistoryClipboardPanelView::buildHistoryView;
            case CLIPBOARD              -> HistoryClipboardPanelView::buildClipboardView;
            case OPERATIONS             -> OperationsPanelView::buildOperationsView;
            case PATTERN                -> SelectionPanelView::buildPatternView;
            case MASK                   -> SelectionPanelView::buildMaskView;
            case REGION_INFO            -> SelectionPanelView::buildRegionInfoView;
            case WORLD                  -> WorldPanelView::buildWorldView;
            case BIOME                  -> WorldPanelView::buildBiomeView;
            case CREATIVE, INVENTORY    -> PalettePanelView::buildPaletteView;
            case MONITORING             -> MonitoringPanelView::buildJobsAndSystemView;
            case OBJECT                 -> ShapePanelView::buildObjectView;
            case GENERATE               -> ShapePanelView::buildGenerateView;
            case SETTINGS               -> (c, m, r) -> { if (m != null) m.modals().openSettingsModal(); };
            case ENTITY_MANAGER         -> EntityManagerPanelView::buildEntityManagerView;
            case GRADIENT_BUILDER       -> PalettePanelView::buildGradientView;
            case COLOR_FILTER           -> PalettePanelView::buildColorFilterView;
            case PROPERTY_FILTER        -> PalettePanelView::buildPropertyFilterView;
            case CUSTOM_COLLECTION      -> PalettePanelView::buildCustomCollectionView;
            case PALETTE_MANAGER        -> PalettePanelView::buildPaletteManagerView;
            case BLOCK_HISTORY          -> HistoryClipboardPanelView::buildBlockHistoryView;
            case BLOCK_VIEWPORT_3D      -> RecipeViewportPanelView::buildBlockViewport3dView;
            case RECIPE_VIEWER          -> RecipeViewportPanelView::buildRecipeViewerView;
            default                     -> (c, m, r) -> c.child(infoLabel(Text.translatable("gui.panel.loaded", type.getDisplayName()).getString()));
        };
    }

    /** 왼쪽 도구 도크: '도구 종류 선택 -> 그 도구의 세부 옵션'. (AXIOM 모델) */
    public static void buildLeftToolView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        LeftToolPanelView.buildLeftToolView(content, mainScreen, onRebuild);
    }

    // ── Forwarding APIs (하위 호환성 제공) ──────────────────

    public static void setPaletteQuery(String q) {
        PalettePanelView.setPaletteQuery(q);
    }

    public static String getPaletteQuery() {
        return PalettePanelView.getPaletteQuery();
    }

    public static void pickBlock(String blockId) {
        PalettePanelView.pickBlock(blockId);
    }

    public static void buildAiView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        AiChatView.build(content, mainScreen, onRebuild);
    }

    public static void buildBrushView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BrushPanelView.buildBrushView(content, mainScreen, onRebuild);
    }

    public static void buildShapeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        ShapePanelView.buildShapeView(content, mainScreen, onRebuild);
    }

    public static void buildOperationsView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        OperationsPanelView.buildOperationsView(content, mainScreen, onRebuild);
    }

    public static void buildSelectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        SelectionPanelView.buildSelectionView(content, mainScreen, onRebuild);
    }

    public static void buildTerrainView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        TerrainPanelView.buildTerrainView(content, mainScreen, onRebuild);
    }

    public static void buildIoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        IoPanelView.buildIoView(content, mainScreen, onRebuild);
    }

    public static void buildWorldView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        WorldPanelView.buildWorldView(content, mainScreen, onRebuild);
    }

    public static void buildBiomeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        WorldPanelView.buildBiomeView(content, mainScreen, onRebuild);
    }

    public static void buildNbtView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        NbtPanelView.buildNbtView(content, mainScreen, onRebuild);
    }

    public static void buildHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        HistoryClipboardPanelView.buildHistoryView(content, mainScreen, onRebuild);
    }

    public static void buildClipboardView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        HistoryClipboardPanelView.buildClipboardView(content, mainScreen, onRebuild);
    }

    public static void buildPaletteView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        PalettePanelView.buildPaletteView(content, mainScreen, onRebuild);
    }

    public static void buildJobsAndSystemView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        MonitoringPanelView.buildJobsAndSystemView(content, mainScreen, onRebuild);
    }
}