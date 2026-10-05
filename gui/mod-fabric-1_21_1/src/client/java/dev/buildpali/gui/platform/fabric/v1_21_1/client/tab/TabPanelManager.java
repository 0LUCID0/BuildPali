package dev.buildpali.gui.platform.fabric.v1_21_1.client.tab;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 탭/패널 통합 관리 모듈
 * 메뉴, 컨트롤 클릭, 버튼 등 모든 경로에서 동일한 탭/패널을 생성/관리
 */
public class TabPanelManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-tab-panel");

    private static final int DOCK_LEFT = 0;
    private static final int DOCK_RIGHT = 1;

    /**
     * 인벤토리 탭/패널 활성화 또는 생성
     * 항상 우측 (rightTabManager)에 배치
     */
    public static void activateOrCreateInventoryTab(TabManager rightTabManager,
                                                    int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT,
                                                    int TAB_BAR_HEIGHT, int width, int height) {
        if (rightTabManager == null) {
            return;
        }

        // 기존 인벤토리 탭 찾기
        for (int i = 0; i < rightTabManager.getTabs().size(); i++) {
            if (rightTabManager.getTabs().get(i).panel != null && rightTabManager.getTabs().get(i).panel.panelType == DockablePanel.PanelType.INVENTORY) {
                rightTabManager.setActiveTab(i);
                LOGGER.debug("Activated existing Inventory tab in rightTabManager");
                return;
            }
        }

        // 인벤토리 탭이 없으면 생성 (우측)
        DockablePanel inventoryPanel = new DockablePanel(RIGHT_PANEL_WIDTH,
            height - TOOLBAR_HEIGHT - TAB_BAR_HEIGHT, width - RIGHT_PANEL_WIDTH,
            TOOLBAR_HEIGHT + TAB_BAR_HEIGHT, DOCK_RIGHT, DockablePanel.PanelType.INVENTORY);
        rightTabManager.addTab(DockablePanel.PanelType.INVENTORY.getDisplayName(), inventoryPanel, true);
        rightTabManager.setActiveTab(rightTabManager.getTabs().size() - 1);
        LOGGER.debug("Created new Inventory tab in rightTabManager");
    }

    /**
     * 속성 패널 활성화 또는 생성
     * 우측 독(rightTabManager)에 배치
     */
    public static void activateOrCreatePropertiesTab(TabManager rightTabManager,
                                                     int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT,
                                                     int TAB_BAR_HEIGHT, int height, int width) {
        if (rightTabManager == null) {
            return;
        }

        // 기존 속성 탭 찾기
        for (int i = 0; i < rightTabManager.getTabs().size(); i++) {
            if (rightTabManager.getTabs().get(i).panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                rightTabManager.setActiveTab(i);
                LOGGER.debug("Activated existing Properties tab in rightTabManager");
                return;
            }
        }

        // 속성 탭이 없으면 생성 (우측)
        DockablePanel propertiesPanel = new DockablePanel(RIGHT_PANEL_WIDTH,
            height - TOOLBAR_HEIGHT - TAB_BAR_HEIGHT, width - RIGHT_PANEL_WIDTH,
            TOOLBAR_HEIGHT + TAB_BAR_HEIGHT, DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES);
        rightTabManager.addTab(DockablePanel.PanelType.PROPERTIES.getDisplayName(), propertiesPanel, true);
        rightTabManager.setActiveTab(rightTabManager.getTabs().size() - 1);
        LOGGER.debug("Created new Properties tab in rightTabManager");
    }

    /**
     * 크리에이티브 탭/패널 활성화 또는 생성
     * 탭과 패널이 모두 좌측 (leftTabManager)에 배치
     */
    public static void activateOrCreateCreativeTab(TabManager leftTabManager,
                                                   int LEFT_PANEL_WIDTH, int TOOLBAR_HEIGHT,
                                                   int TAB_BAR_HEIGHT, int width, int height) {
        if (leftTabManager == null) {
            return;
        }

        // 기존 크리에이티브 탭 찾기
        for (int i = 0; i < leftTabManager.getTabs().size(); i++) {
            if (leftTabManager.getTabs().get(i).panel != null && leftTabManager.getTabs().get(i).panel.panelType == DockablePanel.PanelType.CREATIVE) {
                leftTabManager.setActiveTab(i);
                LOGGER.debug("Activated existing Creative tab in leftTabManager");
                return;
            }
        }

        // 크리에이티브 탭이 없으면 생성 (좌측)
        DockablePanel creativePanel = new DockablePanel(LEFT_PANEL_WIDTH,
            height - TOOLBAR_HEIGHT - TAB_BAR_HEIGHT, 0,
            TOOLBAR_HEIGHT + TAB_BAR_HEIGHT, DOCK_LEFT, DockablePanel.PanelType.CREATIVE);
        leftTabManager.addTab(DockablePanel.PanelType.CREATIVE.getDisplayName(), creativePanel, true);
        leftTabManager.setActiveTab(leftTabManager.getTabs().size() - 1);
        LOGGER.debug("Created new Creative tab in leftTabManager");
    }

    /**
     * 아이템 속성 탭 활성화 또는 생성
     * 우측 독(rightTabManager)에 배치되며, 속성 탭과 같은 위치
     */
    public static void activateOrCreateItemPropertiesTab(TabManager rightTabManager,
                                                        ItemStack itemStack, int slotIndex,
                                                        int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT,
                                                        int TAB_BAR_HEIGHT, int height, int width) {
        if (rightTabManager == null) {
            return;
        }

        // 기존 속성 탭 찾기 (아이템 속성도 PROPERTIES 타입)
        for (int i = 0; i < rightTabManager.getTabs().size(); i++) {
            if (rightTabManager.getTabs().get(i).panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                rightTabManager.setActiveTab(i);
                // 아이템 정보 업데이트
                rightTabManager.getTabs().get(i).panel.setPropertiesItem(itemStack, slotIndex);
                LOGGER.debug("Activated existing item properties tab for slot {}", slotIndex);
                return;
            }
        }

        // 속성 탭이 없으면 생성 (우측, 속성 탭과 동일 위치)
        DockablePanel itemPropertiesPanel = new DockablePanel(RIGHT_PANEL_WIDTH,
            height - TOOLBAR_HEIGHT - TAB_BAR_HEIGHT, width - RIGHT_PANEL_WIDTH,
            TOOLBAR_HEIGHT + TAB_BAR_HEIGHT, DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES);
        itemPropertiesPanel.setPropertiesItem(itemStack, slotIndex);
        rightTabManager.addTab(DockablePanel.PanelType.PROPERTIES.getDisplayName(), itemPropertiesPanel, true);
        rightTabManager.setActiveTab(rightTabManager.getTabs().size() - 1);
        LOGGER.debug("Created new item properties tab for slot {}", slotIndex);
    }

    /**
     * 도구 패널 탭/패널 활성화 또는 생성
     * 기본적으로 우측 독(rightTabManager)에 배치
     */
    public static void activateOrCreateToolTab(TabManager rightTabManager,
                                               DockablePanel.PanelType panelType,
                                               String title,
                                               int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT,
                                               int TAB_BAR_HEIGHT, int height, int width) {
        if (rightTabManager == null) {
            return;
        }

        for (int i = 0; i < rightTabManager.getTabs().size(); i++) {
            TabManager.Tab tab = rightTabManager.getTabs().get(i);
            if (tab.panel != null && tab.panel.panelType == panelType) {
                rightTabManager.setActiveTab(i);
                LOGGER.debug("Activated existing {} tab in rightTabManager", title);
                return;
            }
        }

        DockablePanel panel = new DockablePanel(RIGHT_PANEL_WIDTH,
            height - TOOLBAR_HEIGHT - TAB_BAR_HEIGHT, width - RIGHT_PANEL_WIDTH,
            TOOLBAR_HEIGHT + TAB_BAR_HEIGHT, DOCK_RIGHT, panelType);
        rightTabManager.addTab(title, panel, true);
        rightTabManager.setActiveTab(rightTabManager.getTabs().size() - 1);
        LOGGER.debug("Created new {} tab in rightTabManager", title);
    }

    /**
     * 인벤토리 탭이 존재하는지 확인
     */
    public static boolean hasInventoryTab(TabManager rightTabManager) {
        if (rightTabManager == null) {
            return false;
        }

        for (TabManager.Tab tab : rightTabManager.getTabs()) {
            if (tab.panel != null && tab.panel.panelType == DockablePanel.PanelType.INVENTORY) {
                return true;
            }
        }
        return false;
    }

    /**
     * 크리에이티브 탭이 존재하는지 확인
     */
    public static boolean hasCreativeTab(TabManager rightTabManager) {
        if (rightTabManager == null) {
            return false;
        }

        for (TabManager.Tab tab : rightTabManager.getTabs()) {
            if (tab.panel != null && tab.panel.panelType == DockablePanel.PanelType.CREATIVE) {
                return true;
            }
        }
        return false;
    }

    /**
     * 속성 탭이 존재하는지 확인
     */
    public static boolean hasPropertiesTab(TabManager rightTabManager) {
        if (rightTabManager == null) {
            return false;
        }

        for (TabManager.Tab tab : rightTabManager.getTabs()) {
            if (tab.panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                return true;
            }
        }
        return false;
    }

    /**
     * 탭/패널 배치 검증 (디버그용)
     */
    public static void validateTabPanelPlacement(TabManager rightTabManager) {
        LOGGER.info("=== Tab/Panel Placement Validation ===");
        LOGGER.info("Right TabManager:");
        if (rightTabManager != null) {
            for (TabManager.Tab tab : rightTabManager.getTabs()) {
                LOGGER.info("  - {}: {}", tab.name, tab.panel.panelType);
            }
        }
    }
}
