package dev.buildpali.gui.platform.fabric.v1_21_1.client.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * 도크 탭 레이아웃 영속성 전담 저장소 (Dock Layout Store).
 * <p>TabStateManager와 PanelConfig 간의 탭 상태 직렬화/역직렬화 및 디스크 입출력을 수행합니다.</p>
 */
public final class DockLayoutStore {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-dock-layout-store");
    private static final Set<DockablePanel.PanelType> LEFT_SIDE_PANELS = EnumSet.of(
        DockablePanel.PanelType.BRUSH,
        DockablePanel.PanelType.SHAPE,
        DockablePanel.PanelType.TERRAIN,
        DockablePanel.PanelType.GENERATE,
        DockablePanel.PanelType.BIOME,
        DockablePanel.PanelType.SELECTION,
        DockablePanel.PanelType.MASK,
        DockablePanel.PanelType.OPERATIONS,
        DockablePanel.PanelType.OBJECT,
        DockablePanel.PanelType.GRADIENT_BUILDER,
        DockablePanel.PanelType.COLOR_FILTER,
        DockablePanel.PanelType.PROPERTY_FILTER,
        DockablePanel.PanelType.INVENTORY,
        DockablePanel.PanelType.CREATIVE,
        DockablePanel.PanelType.PALETTE_MANAGER,
        DockablePanel.PanelType.CUSTOM_COLLECTION,
        DockablePanel.PanelType.PATTERN
    );

    private DockLayoutStore() {}

    /**
     * TabStateManager의 좌/우 탭 상태를 PanelConfig.Config 객체에 저장합니다.
     */
    public static void saveLayout(PanelConfig.Config config, TabStateManager stateManager) {
        if (config == null || stateManager == null) return;
        TabManager left = stateManager.getTabManager("left");
        TabManager right = stateManager.getTabManager("right");

        saveTabManagerState(config.leftTabs, left);
        saveTabManagerState(config.rightTabs, right);
    }

    /**
     * 특정 탭 매니저의 탭 목록과 활성 인덱스를 TabManagerData에 기록합니다.
     */
    public static void saveTabManagerState(PanelConfig.TabManagerData target, TabManager manager) {
        if (target == null || manager == null) return;

        target.tabs.clear();
        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab == null || tab.panel == null) continue;
            PanelConfig.PanelData panelData = new PanelConfig.PanelData(
                tab.panel.x, tab.panel.y,
                tab.panel.width, tab.panel.height,
                tab.panel.dockMode, tab.panel.splitRatio
            );
            panelData.panelType = tab.panel.panelType != null ? tab.panel.panelType.name() : "";
            PanelConfig.TabData tabData = new PanelConfig.TabData(
                tab.name,
                panelData.panelType,
                tab.canClose,
                panelData
            );
            target.tabs.add(tabData);
        }
        target.activeTabIndex = manager.getActiveTabIndex();
    }

    /**
     * PanelConfig.Config에서 좌/우 탭 구성을 복원합니다.
     */
    public static boolean restoreLayout(PanelConfig.Config config, TabStateManager stateManager) {
        if (config == null || stateManager == null) return false;

        boolean hasAnyTabs = (config.leftTabs != null && !config.leftTabs.tabs.isEmpty())
                || (config.rightTabs != null && !config.rightTabs.tabs.isEmpty());
        if (!hasAnyTabs) return false;

        TabManager left = stateManager.getTabManager("left");
        TabManager right = stateManager.getTabManager("right");
        if (left == null || right == null) return false;

        left.getTabs().clear();
        right.getTabs().clear();

        restoreTabManagerInto(left, config.leftTabs);
        restoreTabManagerInto(right, config.rightTabs);
        // the studio, selection and palette panels open in the left dock now: a saved right tab of one is dropped,
        // so a layout saved before the split comes back with them on the left (sizes and the rest as they were)
        right.getTabs().removeIf(t -> t != null && t.panel != null
            && LEFT_SIDE_PANELS.contains(t.panel.panelType));

        DockablePanel template = left.getActivePanel();
        if (template == null) {
            for (TabManager.Tab tab : left.getTabs()) {
                if (tab != null && tab.panel != null) {
                    template = tab.panel;
                    break;
                }
            }
        }
        int panelStartY = template != null ? template.y : GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelH = template != null ? template.height : 400;
        int leftW = template != null ? template.width : GuiLayoutConstants.LEFT_PANEL_WIDTH;

        // 좌측 도구 탭은 단일 마운트 규칙 강제
        stateManager.enforceSingleLeftToolTab(panelStartY, panelH, leftW);

        stateManager.normalizeActiveTab(left);
        stateManager.normalizeActiveTab(right);
        return true;
    }

    /**
     * TabManagerData 데이터를 읽어 TabManager에 탭들을 복원합니다.
     */
    public static void restoreTabManagerInto(TabManager manager, PanelConfig.TabManagerData data) {
        if (manager == null || data == null || data.tabs == null) return;

        for (PanelConfig.TabData tabData : data.tabs) {
            if (tabData == null) continue;
            DockablePanel.PanelType panelType = parsePanelType(tabData.panelType);
            PanelConfig.PanelData panelData = tabData.panelData;
            if (panelData == null || panelType == null) continue;

            if (hasPanelType(manager, panelType)) continue;

            int normalizedDock = panelData.dockMode == GuiLayoutConstants.DOCK_LEFT ? GuiLayoutConstants.DOCK_LEFT : GuiLayoutConstants.DOCK_RIGHT;
            DockablePanel panel = new DockablePanel(panelData.width, panelData.height,
                panelData.x, panelData.y, normalizedDock, panelType);
            panel.splitRatio = panelData.splitRatio;
            boolean canClose = tabData.canClose || panelType == DockablePanel.PanelType.PROPERTIES;
            manager.addTab(tabData.name, panel, canClose);
        }

        manager.setActiveTab(data.activeTabIndex);
    }

    /**
     * 문자열로부터 정규화된 PanelType을 안전하게 파싱합니다.
     */
    public static DockablePanel.PanelType parsePanelType(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        String normalized = raw.trim()
            .toUpperCase(Locale.ROOT)
            .replace('-', '_')
            .replace(' ', '_');
        normalized = switch (normalized) {
            case "PROPERTY", "PROPS" -> "PROPERTIES";
            case "REGIONINFO", "REGION_INFORMATION" -> "REGION_INFO";
            case "NBT" -> "NBT_EDITOR";
            case "RECIPE" -> "RECIPE_VIEWER";
            case "ENTITY" -> "ENTITY_MANAGER";
            default -> normalized;
        };
        try {
            return DockablePanel.PanelType.valueOf(normalized);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static boolean hasPanelType(TabManager manager, DockablePanel.PanelType type) {
        if (manager == null || type == null) return false;
        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab != null && tab.panel != null && tab.panel.panelType == type) return true;
        }
        return false;
    }

    /**
     * 현재 탭 상태를 config 파일에 저장합니다.
     */
    public static void saveToFile(TabStateManager stateManager) {
        try {
            PanelConfig.Config config = PanelConfig.load();
            saveLayout(config, stateManager);
            PanelConfig.save(config);
        } catch (Exception e) {
            LOGGER.error("Failed to save dock layout to file", e);
        }
    }

    /**
     * config 파일로부터 탭 상태를 복원합니다.
     */
    public static boolean loadFromFile(TabStateManager stateManager) {
        try {
            PanelConfig.Config config = PanelConfig.load();
            return restoreLayout(config, stateManager);
        } catch (Exception e) {
            LOGGER.error("Failed to load dock layout from file", e);
            return false;
        }
    }
}
