package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 메뉴 아이템 클릭 처리 모듈
 */
public class MenuServiceModule {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-menu-service");

    private static final int DOCK_LEFT = 0;
    private static final int DOCK_LEFT_TOP = 3;
    private static final int DOCK_LEFT_BOTTOM = 4;
    private static final int DOCK_RIGHT = 1;

    /**
     * 메뉴 아이템 클릭 처리
     */
    public static void handleMenuItemClick(int menuIndex, int itemIndex,
                                          TabManager leftTabManager, TabManager leftTopTabManager,
                                          TabManager leftBottomTabManager, TabManager rightTabManager,
                                          TabManager rightBottomTabManager,
                                          int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                          int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                          int width, int height,
                                          MinecraftClient client) {
        switch (menuIndex) {
            case 0: // 도구
                handleToolsMenu(itemIndex, rightBottomTabManager,
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 1: // 창
                handleWindowMenu(itemIndex, rightTabManager, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH,
                    TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 2: // 설정
                handleSettingsMenu(itemIndex);
                break;
        }
    }

    private static void handleToolsMenu(int itemIndex,
                                       TabManager rightBottomTabManager,
                                       int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                       int width, int height) {
        switch (itemIndex) {
            case 0: // 속성 편집기
                TabPanelManager.activateOrCreatePropertiesTab(rightBottomTabManager,
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
                break;
            case 1: // NBT 편집기
                LOGGER.info("NBT Editor - Not implemented yet");
                break;
            case 2: // 레시피 뷰어
                LOGGER.info("Recipe Viewer - Not implemented yet");
                break;
            case 3: // 엔티티 관리
                LOGGER.info("Entity Manager - Not implemented yet");
                break;
        }
    }

    private static void handleWindowMenu(int itemIndex, TabManager rightTabManager,
                                        int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                        int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                        int width, int height) {
        switch (itemIndex) {
            case 0: // 인벤토리
                TabPanelManager.activateOrCreateInventoryTab(rightTabManager, RIGHT_PANEL_WIDTH,
                    TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 1: // 크리에이티브
                TabPanelManager.activateOrCreateCreativeTab(rightTabManager, RIGHT_PANEL_WIDTH,
                    TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 2: // 기능 블록
                LOGGER.info("Functional Blocks opened via button, not menu");
                break;
        }
    }

    private static void handleSettingsMenu(int itemIndex) {
        switch (itemIndex) {
            case 0: // GUI 설정
                LOGGER.info("GUI Settings - Not implemented yet");
                break;
            case 1: // 키 바인딩
                LOGGER.info("Key Bindings - Not implemented yet");
                break;
            case 2: // 테마 전환
                UIThemeManager.toggleThemeWithNotification();
                String newTheme = UIThemeManager.isDarkMode() ? "다크 모드" : "라이트 모드";
                RenderingModule.showToast("테마가 " + newTheme + "로 변경되었습니다", "success");
                LOGGER.info("Theme changed to: {}", newTheme);
                break;
        }
    }
}

