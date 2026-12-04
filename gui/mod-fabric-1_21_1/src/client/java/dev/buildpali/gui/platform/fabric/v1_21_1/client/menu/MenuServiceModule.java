package dev.buildpali.gui.platform.fabric.v1_21_1.client.menu;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.FunctionalBlocksPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabPanelManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIFeedbackRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 메뉴 아이템 클릭 처리 모듈
 */
public class MenuServiceModule {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-menu-service");
    private static final String DEV_MONITORING_PROPERTY = "buildpali.gui.debugConsole";

    /**
     * 메뉴 아이템 클릭 처리
     */
    public static void handleMenuItemClick(int menuIndex, int itemIndex,
                                          TabManager leftTabManager, TabManager rightTabManager,
                                          int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                          int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                          int width, int height,
                                          MinecraftClient client) {
        switch (menuIndex) {
            case 0: // 도구
                handleToolsMenu(itemIndex, rightTabManager,
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 1: // 크리에이티브 도구
                handleCreativeToolsMenu(itemIndex, leftTabManager, rightTabManager,
                    LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 2: // 창
                handleWindowMenu(itemIndex, leftTabManager, rightTabManager, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH,
                    TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 3: // 설정
                handleSettingsMenu(itemIndex, client);
                break;
        }
    }

    private static void handleToolsMenu(int itemIndex,
                                       TabManager rightTabManager,
                                       int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                       int width, int height) {
        switch (itemIndex) {
            case 0: // 속성 편집기
                TabPanelManager.activateOrCreatePropertiesTab(rightTabManager,
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
                break;
            case 1: // NBT 편집기
                TabPanelManager.activateOrCreateToolTab(rightTabManager,
                    DockablePanel.PanelType.NBT_EDITOR,
                    DockablePanel.PanelType.NBT_EDITOR.getDisplayName(),
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
                break;
            case 2: // 레시피 뷰어
                TabPanelManager.activateOrCreateToolTab(rightTabManager,
                    DockablePanel.PanelType.RECIPE_VIEWER,
                    DockablePanel.PanelType.RECIPE_VIEWER.getDisplayName(),
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
                break;
            case 3: // 엔티티 관리
                TabPanelManager.activateOrCreateToolTab(rightTabManager,
                    DockablePanel.PanelType.ENTITY_MANAGER,
                    DockablePanel.PanelType.ENTITY_MANAGER.getDisplayName(),
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
                break;
            case 4: // 모니터링
                if (!isDebugConsoleEnabled()) {
                    return;
                }
                TabPanelManager.activateOrCreateToolTab(rightTabManager,
                    DockablePanel.PanelType.MONITORING,
                    DockablePanel.PanelType.MONITORING.getDisplayName(),
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
                break;
        }
    }

    private static void handleCreativeToolsMenu(int itemIndex,
                                               TabManager leftTabManager, TabManager rightTabManager,
                                               int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                               int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                               int width, int height) {
        DockablePanel.PanelType[] types = {
            DockablePanel.PanelType.BLOCK_HISTORY,
            DockablePanel.PanelType.BLOCK_STATE_INSPECTOR,
            DockablePanel.PanelType.BLOCK_VIEWPORT_3D,
            DockablePanel.PanelType.GRADIENT_BUILDER,
            DockablePanel.PanelType.PALETTE_MANAGER,
            DockablePanel.PanelType.COLOR_FILTER,
            DockablePanel.PanelType.CUSTOM_COLLECTION,
            DockablePanel.PanelType.PROPERTY_FILTER
        };
        if (itemIndex >= 0 && itemIndex < types.length) {
            // 히스토리, 그라디언트, 팔레트, 컬렉션은 좌측, 나머지는 우측 하단
            boolean usedLeft = (itemIndex == 0 || itemIndex == 3 || itemIndex == 4 || itemIndex == 6);
            String panelTitle = types[itemIndex].getDisplayName();
            if (usedLeft) {
                TabPanelManager.activateOrCreateToolTab(leftTabManager,
                    types[itemIndex], panelTitle,
                    LEFT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
            } else {
                TabPanelManager.activateOrCreateToolTab(rightTabManager,
                    types[itemIndex], panelTitle,
                    RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height, width);
            }
            LOGGER.debug("Opened creative tool panel: {}", types[itemIndex].name());
        }
    }

    private static void handleWindowMenu(int itemIndex, TabManager leftTabManager, TabManager rightTabManager,
                                        int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                        int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT,
                                        int width, int height) {
        switch (itemIndex) {
            case 0: // 인벤토리
                TabPanelManager.activateOrCreateInventoryTab(rightTabManager, RIGHT_PANEL_WIDTH,
                    TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 1: // 크리에이티브
                TabPanelManager.activateOrCreateCreativeTab(leftTabManager, LEFT_PANEL_WIDTH,
                    TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, width, height);
                break;
            case 2: // 기능 블록
                FunctionalBlocksPanel.show(width / 2 - 125, height / 2 - 200);
                break;
        }
    }

    private static void handleSettingsMenu(int itemIndex, MinecraftClient client) {
        switch (itemIndex) {
            case 0: // GUI 설정
            case 1: // 키 바인딩
                if (client == null) {
                    return;
                }
                if (client.currentScreen instanceof EditorUiSurface surface) {
                    surface.openScreen(EditorScreenId.SETTINGS.id);
                } else {
                    BuildPaliEditorScreen.openWithSettingsModal(client);
                }
                break;
            case 2: // 테마 전환
                EditorStyle.setPreset(EditorStyle.isLightTheme() ? EditorStyle.DARK : EditorStyle.LIGHT);
                String newTheme = !EditorStyle.isLightTheme()
                    ? Text.translatable("gui.section.theme.dark").getString()
                    : Text.translatable("gui.section.theme.light").getString();
                UIFeedbackRenderer.showToast(Text.translatable("gui.settings.theme_changed", newTheme).getString(), "success");
                LOGGER.debug("Theme changed to: {}", newTheme);
                break;
        }
    }

    private static boolean isDebugConsoleEnabled() {
        return Boolean.getBoolean(DEV_MONITORING_PROPERTY);
    }
}
