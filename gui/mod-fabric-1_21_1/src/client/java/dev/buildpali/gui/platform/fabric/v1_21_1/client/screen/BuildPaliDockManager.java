package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;

import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;

/**
 * 독 탭 관리자 (Dock Tab & Panel Manager)
 * 독 탭 분할, 탭바 생성, 패널 콘텐츠 임베딩을 전담하여 MainScreen의 복잡도를 분산한다.
 */
public class BuildPaliDockManager {

    private final BuildPaliOwoMainScreen mainScreen;

    public BuildPaliDockManager(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public void rebuildAllDockTabs(TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (tabStateManager == null || leftDockContainer == null || rightDockContainer == null) return;

        TabManager right = tabStateManager.getTabManager("right");

        // left side는 탭 선택 전용: 도크 영역은 비움
        leftDockContainer.clearChildren();

        // single dock panel: 우측 패널에서 컨텍스트만 교체
        rightDockContainer.clearChildren();
        FlowLayout rightContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        rightContentArea.surface(Surface.BLANK);
        rightContentArea.padding(Insets.of(4));
        rightContentArea.gap(3);
        rightDockContainer.child(rightContentArea);
        embedSingleDockContent(rightContentArea, right, tabStateManager, leftDockContainer, rightDockContainer);
    }

    private void embedSingleDockContent(FlowLayout contentArea, TabManager rightManager, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (contentArea == null) return;
        contentArea.clearChildren();

        BaseOwoEditorPanel owoPanel;
        if (mainScreen.getActiveDockContext() == BuildPaliOwoMainScreen.DockContext.LEFT_TOOL) {
            owoPanel = createLeftToolDockPanel();
        } else {
            DockablePanel.PanelType panelType = resolveRightPanelType(rightManager);
            owoPanel = createOwoPanelFor("right", panelType);
        }

        if (owoPanel == null) {
            return;
        }
        owoPanel.buildContentEmbedded(contentArea, () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer));
    }

    private DockablePanel.PanelType resolveRightPanelType(TabManager rightManager) {
        if (rightManager != null) {
            int idx = rightManager.getActiveTabIndex();
            if (idx >= 0 && idx < rightManager.getTabs().size()) {
                TabManager.Tab tab = rightManager.getTabs().get(idx);
                if (tab != null && tab.panel != null && !tab.disabled) {
                    return tab.panel.panelType;
                }
            }
        }
        return mainScreen.getActiveRightPanelType();
    }

    private BaseOwoEditorPanel createOwoPanelFor(String dockName, DockablePanel.PanelType type) {
        if (type == null) return null;
        if ("left".equals(dockName) && isLeftToolDockType(type)) {
            return createLeftToolDockPanel();
        }
        return switch (type) {
            case SHAPE       -> new OwoShapeScreen(mainScreen);
            case SELECTION   -> new OwoSelectionScreen(mainScreen);
            case CLIPBOARD   -> new OwoClipboardScreen(mainScreen);
            case HISTORY     -> new OwoHistoryScreen(mainScreen);
            case TERRAIN     -> new OwoTerrainScreen(mainScreen);
            case AI          -> new OwoAiScreen(mainScreen);
            case IO          -> new OwoIoScreen(mainScreen);
            case SETTINGS    -> null;
            case OPERATIONS  -> new OwoOperationsScreen(mainScreen);
            case BRUSH       -> new OwoBrushScreen(mainScreen);
            case MASK        -> new OwoMaskScreen(mainScreen);
            case PATTERN     -> new OwoPatternScreen(mainScreen);
            case REGION_INFO -> new OwoRegionInfoScreen(mainScreen);
            case GENERATE    -> new OwoGenerateScreen(mainScreen);
            case BIOME       -> new OwoBiomeScreen(mainScreen);
            default          -> null;
        };
    }

    private boolean isLeftToolDockType(DockablePanel.PanelType type) {
        return type == DockablePanel.PanelType.OPERATIONS
            || type == DockablePanel.PanelType.BRUSH
            || type == DockablePanel.PanelType.SHAPE
            || type == DockablePanel.PanelType.PATTERN
            || type == DockablePanel.PanelType.TERRAIN;
    }

    private BaseOwoEditorPanel createLeftToolDockPanel() {
        return switch (mainScreen.getLeftToolMenu()) {
            case EDIT_CORE -> new OwoOperationsScreen(mainScreen);
            case BRUSH_SCULPT -> new OwoBrushScreen(mainScreen);
            case SHAPE_STAMP -> new OwoShapeScreen(mainScreen);
            case MATERIAL_PAINT -> new OwoPatternScreen(mainScreen);
        };
    }
}
