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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 독 탭 관리자 (Dock Tab & Panel Manager)
 * 독 탭 분할, 탭바 생성, 패널 콘텐츠 임베딩을 전담하여 MainScreen의 복잡도를 분산한다.
 */
public class BuildPaliDockManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-dock-manager");

    private final BuildPaliOwoMainScreen mainScreen;

    public BuildPaliDockManager(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public void rebuildAllDockTabs(TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (tabStateManager == null || leftDockContainer == null || rightDockContainer == null) return;

        TabManager left = tabStateManager.getTabManager("left");
        TabManager right = tabStateManager.getTabManager("right");

        // left dock
        leftDockContainer.clearChildren();
        FlowLayout leftContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        leftContentArea.surface(Surface.BLANK);
        leftContentArea.padding(Insets.of(4));
        leftContentArea.gap(3);
        leftDockContainer.child(leftContentArea);
        embedDockContent("left", leftContentArea, left, tabStateManager, leftDockContainer, rightDockContainer);

        // right dock
        rightDockContainer.clearChildren();
        FlowLayout rightContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        rightContentArea.surface(Surface.BLANK);
        rightContentArea.padding(Insets.of(4));
        rightContentArea.gap(3);
        rightDockContainer.child(rightContentArea);
        embedDockContent("right", rightContentArea, right, tabStateManager, leftDockContainer, rightDockContainer);
    }

    private void embedDockContent(String dockName, FlowLayout contentArea, TabManager manager, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (contentArea == null || manager == null) return;
        contentArea.clearChildren();

        int idx = manager.getActiveTabIndex();
        if (idx < 0 || idx >= manager.getTabs().size()) return;
        TabManager.Tab tab = manager.getTabs().get(idx);
        if (tab == null || tab.panel == null || tab.disabled) {
            int fallbackIndex = findFirstEnabledTab(manager);
            if (fallbackIndex < 0) return;
            manager.setActiveTab(fallbackIndex);
            tab = manager.getTabs().get(fallbackIndex);
            if (tab == null || tab.panel == null) return;
        }

        BaseOwoEditorPanel owoPanel;
        if ("left".equals(dockName)) {
            owoPanel = createLeftToolDockPanel();
        } else {
            owoPanel = createOwoPanelFor("right", tab.panel.panelType);
        }
        if (owoPanel == null) return;
        tab.panel.skipWorldEditorContent = true;
        try {
            owoPanel.buildContentEmbedded(contentArea, () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer));
        } catch (Exception e) {
            LOGGER.error("Failed to render {} dock context", dockName, e);
        }
    }

    private int findFirstEnabledTab(TabManager manager) {
        if (manager == null) return -1;
        for (int i = 0; i < manager.getTabs().size(); i++) {
            TabManager.Tab tab = manager.getTabs().get(i);
            if (tab != null && tab.panel != null && !tab.disabled) {
                return i;
            }
        }
        return -1;
    }

    private BaseOwoEditorPanel createOwoPanelFor(String dockName, DockablePanel.PanelType type) {
        if (type == null) return null;
        if ("left".equals(dockName) && isLeftToolDockType(type)) {
            return createLeftToolDockPanel();
        }
        return switch (type) {
            case INVENTORY   -> new OwoDockPlaceholderScreen(mainScreen, "인벤토리", "인벤토리는 창 메뉴에서 독립 화면으로 사용하세요.");
            case PROPERTIES  -> new OwoNbtEditorScreen(mainScreen);
            case NBT_EDITOR  -> new OwoNbtEditorScreen(mainScreen);
            case RECIPE_VIEWER -> new OwoDockPlaceholderScreen(mainScreen, "레시피 뷰어", "이 패널은 IDE 독 UI로 마이그레이션 중입니다.");
            case ENTITY_MANAGER -> new OwoDockPlaceholderScreen(mainScreen, "엔티티 관리", "이 패널은 IDE 독 UI로 마이그레이션 중입니다.");
            case MONITORING  -> new OwoDockPlaceholderScreen(mainScreen, "모니터링", "이 패널은 IDE 독 UI로 마이그레이션 중입니다.");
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
