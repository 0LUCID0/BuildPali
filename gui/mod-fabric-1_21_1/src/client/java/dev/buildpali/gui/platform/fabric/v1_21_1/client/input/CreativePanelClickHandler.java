package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;

import net.minecraft.client.font.TextRenderer;


/**
 * 크리에이티브 패널 클릭 핸들러
 * 책임: 크리에이티브 패널 아이템 클릭 처리
 */
public class CreativePanelClickHandler {

    /**
     * 크리에이티브 아이템 클릭 처리
     */
    public static boolean handleCreativeItemClick(double mouseX, double mouseY, int button,
                                                  TabManager leftTabManager,
                                                  TabManager rightTabManager,
                                                  TextRenderer textRenderer,
                                                  FocusSetter focusSetter) {
        // 좌측 크리에이티브 패널
        if (leftTabManager != null) {
            DockablePanel panel = leftTabManager.getActivePanel();
            if (panel != null && panel.isCreativeBehavior() && panel.isMouseOver(mouseX, mouseY)) {
                focusSetter.setAllFocused(false);
                leftTabManager.setFocused(true);
                int contentX = panel.x + 5, contentY = panel.y + 5;
                
                // 카테고리 클릭 처리
                if (PanelContentRenderer.handleCreativeCategoryClick(mouseX, mouseY, contentX, contentY, panel.width - 10, textRenderer)) {
                    return true;
                }

                // 검색 박스 클릭 처리
                if (PanelContentRenderer.handleCreativeSearchBoxClick(mouseX, mouseY, contentX, contentY + 15, panel.width - 10)) {
                    return true;
                }

                // 아이템 클릭 처리
                if (PanelContentRenderer.handleCreativeItemClick(mouseX, mouseY, contentX, contentY, button)) {
                    return true;
                }
            }
        }

        // 우측 크리에이티브 패널
        if (rightTabManager != null) {
            DockablePanel panel = rightTabManager.getActivePanel();
            if (panel != null && panel.isCreativeBehavior() && panel.isMouseOver(mouseX, mouseY)) {
                focusSetter.setAllFocused(false);
                rightTabManager.setFocused(true);
                int contentX = panel.x + 5, contentY = panel.y + 5;

                // 카테고리 클릭 처리
                if (PanelContentRenderer.handleCreativeCategoryClick(mouseX, mouseY, contentX, contentY, panel.width - 10, textRenderer)) {
                    return true;
                }

                // 검색 박스 클릭 처리
                if (PanelContentRenderer.handleCreativeSearchBoxClick(mouseX, mouseY, contentX, contentY + 15, panel.width - 10)) {
                    return true;
                }

                // 아이템 클릭 처리
                if (PanelContentRenderer.handleCreativeItemClick(mouseX, mouseY, contentX, contentY, button)) {
                    return true;
                }
            }
        }
        return false;
    }

    @FunctionalInterface
    public interface FocusSetter {
        void setAllFocused(boolean focused);
    }
}

