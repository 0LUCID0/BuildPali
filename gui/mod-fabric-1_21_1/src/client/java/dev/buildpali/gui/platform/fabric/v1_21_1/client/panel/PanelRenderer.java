package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * 패널 렌더링 전담 모듈 - UIThemeManager 통합
 * Axiom 스타일의 세련된 패널 렌더링
 */
public class PanelRenderer {

    /**
     * 모든 탭과 패널 렌더링
     */
    public static void renderAllPanels(DrawContext context, int mouseX, int mouseY, float delta,
                                      TextRenderer textRenderer, int width, int height,
                                      TabManager leftTabManager, TabManager rightTabManager,
                                      TabManager leftTopTabManager, TabManager leftBottomTabManager,
                                      TabManager rightTopTabManager, TabManager rightBottomTabManager,
                                      int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                      int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT) {

        // 좌측 탭 바 렌더링
        renderLeftTabs(context, textRenderer, mouseX, mouseY,
            leftTabManager, leftTopTabManager, leftBottomTabManager,
            LEFT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height);

        // 우측 탭 바 렌더링
        renderRightTabs(context, textRenderer, mouseX, mouseY,
            rightTabManager, rightTopTabManager, rightBottomTabManager,
            width, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, height);

        // 좌측 패널 렌더링
        renderLeftPanels(context, mouseX, mouseY, textRenderer,
            leftTabManager, leftTopTabManager, leftBottomTabManager,
            width, height, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT);

        // 우측 패널 렌더링
        renderRightPanels(context, mouseX, mouseY, textRenderer,
            rightTabManager, rightTopTabManager, rightBottomTabManager,
            width, height, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT);
    }

    private static void renderLeftTabs(DrawContext context, TextRenderer textRenderer,
                                      double mouseX, double mouseY,
                                      TabManager leftTabManager, TabManager leftTopTabManager,
                                      TabManager leftBottomTabManager,
                                      int LEFT_PANEL_WIDTH, int TOOLBAR_HEIGHT,
                                      int TAB_BAR_HEIGHT, int height) {
        boolean hasLeftSplit = !leftTopTabManager.getTabs().isEmpty() || !leftBottomTabManager.getTabs().isEmpty();

        if (!hasLeftSplit && leftTabManager != null && !leftTabManager.getTabs().isEmpty()) {
            leftTabManager.renderTabs(context, 0, TOOLBAR_HEIGHT, LEFT_PANEL_WIDTH, textRenderer, mouseX, mouseY);
        } else {
            if (!leftTopTabManager.getTabs().isEmpty()) {
                leftTopTabManager.renderTabs(context, 0, TOOLBAR_HEIGHT, LEFT_PANEL_WIDTH, textRenderer, mouseX, mouseY);
            }
            if (!leftBottomTabManager.getTabs().isEmpty()) {
                int panelStartY = TOOLBAR_HEIGHT + TAB_BAR_HEIGHT;
                int availableHeight = height - panelStartY - 1;
                DockablePanel anyTopPanel = leftTopTabManager.getActivePanel();
                float splitRatio = (anyTopPanel != null) ? anyTopPanel.splitRatio : 0.5f;
                int topHeight = (int)(availableHeight * splitRatio);
                int bottomTabY = panelStartY + topHeight;

                boolean isLeftBottomFocused = leftBottomTabManager.isFocused();
                int dividerColor = isLeftBottomFocused ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("border");
                int dividerThickness = isLeftBottomFocused ? 2 : 1;
                context.fill(0, bottomTabY - dividerThickness, LEFT_PANEL_WIDTH, bottomTabY, dividerColor);

                leftBottomTabManager.renderTabs(context, 0, bottomTabY, LEFT_PANEL_WIDTH, textRenderer, mouseX, mouseY);

                int gapStartY = bottomTabY + TAB_BAR_HEIGHT;
                int gapColor = UIThemeManager.getColor("surface");
                context.fill(0, gapStartY, LEFT_PANEL_WIDTH, gapStartY + 5, gapColor);
            }
        }
    }

    private static void renderRightTabs(DrawContext context, TextRenderer textRenderer,
                                       double mouseX, double mouseY,
                                       TabManager rightTabManager, TabManager rightTopTabManager,
                                       TabManager rightBottomTabManager,
                                       int width, int LEFT_PANEL_WIDTH, int RIGHT_PANEL_WIDTH,
                                       int TOOLBAR_HEIGHT, int TAB_BAR_HEIGHT, int height) {
        boolean hasRightSplit = !rightTopTabManager.getTabs().isEmpty() || !rightBottomTabManager.getTabs().isEmpty();

        if (!hasRightSplit && rightTabManager != null && !rightTabManager.getTabs().isEmpty()) {
            rightTabManager.renderTabs(context, width - RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, RIGHT_PANEL_WIDTH, textRenderer, mouseX, mouseY);
        } else {
            if (!rightTopTabManager.getTabs().isEmpty()) {
                rightTopTabManager.renderTabs(context, width - RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, RIGHT_PANEL_WIDTH, textRenderer, mouseX, mouseY);
            } else if (rightTabManager != null && !rightTabManager.getTabs().isEmpty()) {
                rightTabManager.renderTabs(context, width - RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, RIGHT_PANEL_WIDTH, textRenderer, mouseX, mouseY);
            }
            if (!rightBottomTabManager.getTabs().isEmpty()) {
                int panelStartY = TOOLBAR_HEIGHT + TAB_BAR_HEIGHT;
                int availableHeight = height - panelStartY - 1;
                DockablePanel anyTopPanel = !rightTopTabManager.getTabs().isEmpty()
                    ? rightTopTabManager.getActivePanel()
                    : (rightTabManager != null ? rightTabManager.getActivePanel() : null);
                float splitRatio = (anyTopPanel != null) ? anyTopPanel.splitRatio : 0.5f;
                int topHeight = (int)(availableHeight * splitRatio);
                int bottomTabY = panelStartY + topHeight;

                boolean isRightBottomFocused = rightBottomTabManager.isFocused();
                int dividerColor = isRightBottomFocused ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("border");
                int dividerThickness = isRightBottomFocused ? 2 : 1;
                context.fill(width - RIGHT_PANEL_WIDTH, bottomTabY - dividerThickness,
                    width, bottomTabY, dividerColor);

                rightBottomTabManager.renderTabs(context, width - RIGHT_PANEL_WIDTH, bottomTabY, RIGHT_PANEL_WIDTH, textRenderer, mouseX, mouseY);

                int gapStartY = bottomTabY + TAB_BAR_HEIGHT;
                int gapColor = UIThemeManager.getColor("surface");
                context.fill(width - RIGHT_PANEL_WIDTH, gapStartY, width, gapStartY + 5, gapColor);
            }
        }
    }


    private static void renderLeftPanels(DrawContext context, double mouseX, double mouseY,
                                        TextRenderer textRenderer,
                                        TabManager leftTabManager, TabManager leftTopTabManager,
                                        TabManager leftBottomTabManager,
                                        int width, int height, int LEFT_PANEL_WIDTH,
                                        int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT) {
        boolean hasLeftSplit = !leftTopTabManager.getTabs().isEmpty() || !leftBottomTabManager.getTabs().isEmpty();

        if (!hasLeftSplit && leftTabManager != null) {
            DockablePanel activePanel = leftTabManager.getActivePanel();
            if (activePanel != null) {
                activePanel.render(context, (int)mouseX, (int)mouseY, textRenderer,
                    width, height, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT);
            }
        } else {
            DockablePanel topPanel = leftTopTabManager.getActivePanel();
            if (topPanel != null) {
                topPanel.render(context, (int)mouseX, (int)mouseY, textRenderer,
                    width, height, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT);
            }
            DockablePanel bottomPanel = leftBottomTabManager.getActivePanel();
            if (bottomPanel != null) {
                bottomPanel.render(context, (int)mouseX, (int)mouseY, textRenderer,
                    width, height, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT);
            }
        }
    }

    private static void renderRightPanels(DrawContext context, double mouseX, double mouseY,
                                         TextRenderer textRenderer,
                                         TabManager rightTabManager, TabManager rightTopTabManager,
                                         TabManager rightBottomTabManager,
                                         int width, int height, int LEFT_PANEL_WIDTH,
                                         int RIGHT_PANEL_WIDTH, int TOOLBAR_HEIGHT) {
        boolean hasRightSplit = !rightTopTabManager.getTabs().isEmpty() || !rightBottomTabManager.getTabs().isEmpty();

        if (!hasRightSplit && rightTabManager != null) {
            DockablePanel activePanel = rightTabManager.getActivePanel();
            if (activePanel != null) {
                activePanel.render(context, (int)mouseX, (int)mouseY, textRenderer,
                    width, height, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT);
            }
        } else {
            DockablePanel topPanel = !rightTopTabManager.getTabs().isEmpty()
                ? rightTopTabManager.getActivePanel()
                : (rightTabManager != null ? rightTabManager.getActivePanel() : null);
            if (topPanel != null) {
                topPanel.render(context, (int)mouseX, (int)mouseY, textRenderer,
                    width, height, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT);
            }
            DockablePanel bottomPanel = rightBottomTabManager.getActivePanel();
            if (bottomPanel != null) {
                bottomPanel.render(context, (int)mouseX, (int)mouseY, textRenderer,
                    width, height, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT);
            }
        }
    }
}
