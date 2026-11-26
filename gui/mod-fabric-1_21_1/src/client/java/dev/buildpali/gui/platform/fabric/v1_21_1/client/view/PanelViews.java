package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.*;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;

/**
 * AXIOM 스타일 통합 순수 패널 뷰 레지스트리 (PanelViews)
 *
 * <p>각 도메인별 단일 책임(SRP) 패널 뷰 빌더를 관리하고 디스패치하는 중앙 라우터입니다.</p>
 */
public class PanelViews {

    public static BPPanelView getPanelView(DockablePanel.PanelType type) {
        if (type == null) return (c, m, r) -> c.child(infoLabel(Text.translatable("gui.panel.no_panel").getString()));
        return switch (type) {
            case TERRAIN, BRUSH         -> (c, m, r) -> { BrushPanelView.brushChoiceRow(c, r); BrushPanelView.buildBrushOptions(c, r, false); };
            case IO                     -> IoPanelView::buildIoView;
            case AI                     -> AiChatView::build;
            case SELECTION              -> SelectionPanelView::buildSelectionView;
            case SHAPE                  -> (c, m, r) -> { ShapePanelView.shapeChoice(c, r); ShapePanelView.buildShapeOptions(c, r); };
            case PROPERTIES             -> NbtPanelView::buildNbtView;
            case BLOCK_STATE_INSPECTOR  -> BlockStateInspectorPanelView::buildBlockStateInspectorView;
            case NBT_EDITOR             -> NbtPanelView::buildNbtEditorView;
            case HISTORY                -> HistoryClipboardPanelView::buildHistoryView;
            case CLIPBOARD              -> ClipboardPanelView::buildClipboardView;
            case OPERATIONS             -> OperationsPanelView::buildOperationsView;
            case PATTERN                -> SelectionPanelView::buildPatternView;
            case MASK                   -> SelectionPanelView::buildMaskView;
            case REGION_INFO            -> RegionInfoPanelView::buildRegionInfoView;
            case WORLD                  -> WorldPanelView::buildWorldView;
            case BIOME                  -> (c, m, r) -> BiomePanelView.buildBiomeOptions(c, r);
            case CREATIVE, INVENTORY    -> PalettePanelView::buildPaletteView;
            case MONITORING             -> MonitoringPanelView::buildJobsAndSystemView;
            case OBJECT                 -> ShapePanelView::buildObjectView;
            case GENERATE               -> (c, m, r) -> FeatureToolView.buildOptions(c, r);
            case SETTINGS               -> (c, m, r) -> { if (m != null) m.modals().openSettingsModal(); };
            case ENTITY_MANAGER         -> EntityManagerPanelView::buildEntityManagerView;
            case GRADIENT_BUILDER       -> GradientPanelView::buildGradientView;
            case COLOR_FILTER           -> ColorFilterPanelView::buildColorFilterView;
            case PROPERTY_FILTER        -> PropertyFilterPanelView::buildPropertyFilterView;
            case CUSTOM_COLLECTION      -> CustomCollectionPanelView::buildCustomCollectionView;
            case PALETTE_MANAGER        -> PalettePresetsPanelView::buildPaletteManagerView;
            case BLOCK_HISTORY          -> BlockHistoryPanelView::buildBlockHistoryView;
            case BLOCK_VIEWPORT_3D      -> BlockViewportPanelView::buildBlockViewport3dView;
            case RECIPE_VIEWER          -> RecipeViewportPanelView::buildRecipeViewerView;
            default                     -> (c, m, r) -> c.child(infoLabel(Text.translatable("gui.panel.loaded", type.getDisplayName()).getString()));
        };
    }
}