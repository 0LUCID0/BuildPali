package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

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

        // left dock: 단일 패널 컨텍스트 전환
        leftDockContainer.clearChildren();
        FlowLayout leftContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        leftContentArea.surface(Surface.BLANK);
        leftContentArea.padding(Insets.of(4));
        leftContentArea.gap(3);
        leftDockContainer.child(leftContentArea);
        embedLeftContextContent(leftContentArea, left, tabStateManager, leftDockContainer, rightDockContainer);

        // right dock: 기존 우측 패널 역할 유지
        rightDockContainer.clearChildren();
        FlowLayout rightContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        rightContentArea.surface(Surface.BLANK);
        rightContentArea.padding(Insets.of(4));
        rightContentArea.gap(3);
        rightDockContainer.child(rightContentArea);
        embedRightPanelContent(rightContentArea, right, tabStateManager, leftDockContainer, rightDockContainer);
    }

    private void embedLeftContextContent(FlowLayout contentArea, TabManager leftManager, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (contentArea == null) return;
        contentArea.clearChildren();

        BaseOwoEditorPanel owoPanel = createLeftToolDockPanel();
        if (leftManager != null) {
            int idx = leftManager.getActiveTabIndex();
            if (idx >= 0 && idx < leftManager.getTabs().size()) {
                TabManager.Tab tab = leftManager.getTabs().get(idx);
                if (tab != null && tab.panel != null) {
                    tab.panel.skipWorldEditorContent = true;
                }
            }
        }
        if (owoPanel == null) return;
        owoPanel.buildContentEmbedded(contentArea, () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer));
    }

    private void embedRightPanelContent(FlowLayout contentArea, TabManager rightManager, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (contentArea == null) return;
        contentArea.clearChildren();

        if (rightManager == null || rightManager.getTabs().isEmpty()) {
            renderDockPlaceholder(contentArea, "우측 패널", "표시할 패널이 없습니다.", tabStateManager, leftDockContainer, rightDockContainer);
            return;
        }

        int idx = rightManager.getActiveTabIndex();
        if (idx < 0 || idx >= rightManager.getTabs().size()) {
            renderDockPlaceholder(contentArea, "우측 패널", "활성 탭이 없습니다.", tabStateManager, leftDockContainer, rightDockContainer);
            return;
        }
        TabManager.Tab tab = rightManager.getTabs().get(idx);
        if (tab == null || tab.panel == null) {
            renderDockPlaceholder(contentArea, "우측 패널", "패널을 불러올 수 없습니다.", tabStateManager, leftDockContainer, rightDockContainer);
            return;
        }
        if (tab.disabled) {
            String req = tab.requiredModule != null ? tab.requiredModule : "필수 모듈";
            renderDockPlaceholder(contentArea, tab.name, req + " 모듈이 필요합니다.", tabStateManager, leftDockContainer, rightDockContainer);
            return;
        }

        BaseOwoEditorPanel owoPanel = createOwoPanelFor("right", tab.panel.panelType);
        if (owoPanel != null) {
            tab.panel.skipWorldEditorContent = true;
            owoPanel.buildContentEmbedded(contentArea, () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer));
        } else {
            tab.panel.skipWorldEditorContent = true;
            renderDockPlaceholder(contentArea, tab.name, "이 패널은 IDE 독 전용 UI로 이전 중입니다.", tabStateManager, leftDockContainer, rightDockContainer);
        }
    }

    private void renderDockPlaceholder(FlowLayout contentArea, String title, String message, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        BaseOwoEditorPanel fallback = new OwoDockPlaceholderScreen(mainScreen, title, message);
        fallback.buildContentEmbedded(contentArea, () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer));
    }

    private BaseOwoEditorPanel createOwoPanelFor(String dockName, DockablePanel.PanelType type) {
        if (type == null) return null;
        if ("left".equals(dockName) && isLeftToolDockType(type)) {
            return createLeftToolDockPanel();
        }
        return switch (type) {
            case PROPERTIES  -> new OwoNbtEditorScreen(mainScreen);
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
