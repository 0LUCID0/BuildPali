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

        TabManager left = tabStateManager.getTabManager("left");
        TabManager right = tabStateManager.getTabManager("right");

        // left dock (탭바 제거: 사이드 액티비티바가 진입점 역할 수행)
        leftDockContainer.clearChildren();
        FlowLayout leftContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        leftContentArea.surface(Surface.BLANK);
        leftContentArea.padding(Insets.of(4));
        leftContentArea.gap(3);
        leftDockContainer.child(leftContentArea);
        embedPanelContent(leftContentArea, left, tabStateManager, leftDockContainer, rightDockContainer);

        // right dock (탭바 제거: 사이드 액티비티바가 진입점 역할 수행)
        rightDockContainer.clearChildren();
        FlowLayout rightContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        rightContentArea.surface(Surface.BLANK);
        rightContentArea.padding(Insets.of(4));
        rightContentArea.gap(3);
        rightDockContainer.child(rightContentArea);
        embedPanelContent(rightContentArea, right, tabStateManager, leftDockContainer, rightDockContainer);
    }

    private void embedPanelContent(FlowLayout contentArea, TabManager manager, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (contentArea == null || manager == null) return;
        contentArea.clearChildren();

        int idx = manager.getActiveTabIndex();
        if (idx < 0 || idx >= manager.getTabs().size()) return;
        TabManager.Tab tab = manager.getTabs().get(idx);
        if (tab == null || tab.disabled || tab.panel == null) return;

        BaseOwoEditorPanel owoPanel = createOwoPanelFor(tab.panel.panelType);
        if (owoPanel != null) {
            tab.panel.skipWorldEditorContent = true;
            owoPanel.buildContentEmbedded(contentArea, () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer));
        } else {
            tab.panel.skipWorldEditorContent = false;
        }
    }

    private BaseOwoEditorPanel createOwoPanelFor(DockablePanel.PanelType type) {
        if (type == null) return null;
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
}
