package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * 좌/우 단일 독 패널 렌더링 헬퍼
 */
public class PanelRenderer {

    public static void renderAllPanels(DrawContext context, int mouseX, int mouseY, float delta,
                                       TextRenderer textRenderer, int width, int height,
                                       TabManager leftTabManager, TabManager rightTabManager,
                                       int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                       int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT) {
        renderDock(context, textRenderer, mouseX, mouseY, width, height,
            leftTabManager, 0, 0, LEFT_PANEL_WIDTH, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT);
        renderDock(context, textRenderer, mouseX, mouseY, width, height,
            rightTabManager, width - RIGHT_PANEL_WIDTH, 1, RIGHT_PANEL_WIDTH,
            LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT);
    }

    private static void renderDock(DrawContext context, TextRenderer textRenderer, int mouseX, int mouseY,
                                   int screenWidth, int screenHeight, TabManager manager, int x, int dockMode,
                                   int dockWidth, int leftWidth, int rightWidth, int toolbarHeight, int tabBarHeight) {
        if (manager == null || manager.getTabs().isEmpty()) {
            return;
        }

        manager.renderTabs(context, x, toolbarHeight, dockWidth, textRenderer, mouseX, mouseY);
        DockablePanel activePanel = manager.getActivePanel();
        if (activePanel == null) {
            return;
        }

        activePanel.dockMode = dockMode;
        activePanel.x = x;
        activePanel.y = toolbarHeight + tabBarHeight;
        activePanel.width = dockWidth;
        activePanel.height = screenHeight - activePanel.y;
        activePanel.render(context, mouseX, mouseY, textRenderer, screenWidth, screenHeight, leftWidth, rightWidth, toolbarHeight);
    }
}
