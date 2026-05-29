package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabPanelManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 속성 패널 관리 모듈
 */
public class PropertiesPanelManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-properties-manager");

    /**
     * 슬롯의 아이템 정보로 속성 패널 업데이트
     */
    public static void updatePropertiesPanel(int slotIndex, MinecraftClient client,
                                            TabManager rightBottomTabManager,
                                            TabManager rightTabManager,
                                            TabManager rightTopTabManager) {
        if (client == null || client.player == null) {
            return;
        }

        ItemStack itemStack = client.player.getInventory().getStack(slotIndex);

        // 모든 탭 매니저에서 속성 패널 찾아서 업데이트
        updateTabManagerProperties(rightBottomTabManager, itemStack, slotIndex);
        updateTabManagerProperties(rightTabManager, itemStack, slotIndex);
        updateTabManagerProperties(rightTopTabManager, itemStack, slotIndex);
    }

    private static void updateTabManagerProperties(TabManager manager, ItemStack itemStack, int slotIndex) {
        if (manager == null) {
            return;
        }

        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab.panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                tab.panel.setPropertiesItem(itemStack, slotIndex);
                LOGGER.info("Updated properties panel for slot {}", slotIndex);
            }
        }
    }

    /**
     * 속성 탭 열기
     */
    public static void openPropertiesTab(ItemStack itemStack, int slotIndex, MinecraftClient client,
                                        TabManager rightBottomTabManager,
                                        TabManager rightTabManager,
                                        TabManager rightTopTabManager,
                                        int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                        int DOCK_RIGHT_TOP, int DOCK_RIGHT_BOTTOM, int height, int width) {
        // TabPanelManager를 사용하여 통일된 탭/패널 생성
        TabPanelManager.activateOrCreateItemPropertiesTab(rightBottomTabManager,
            itemStack, slotIndex, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
    }
}

