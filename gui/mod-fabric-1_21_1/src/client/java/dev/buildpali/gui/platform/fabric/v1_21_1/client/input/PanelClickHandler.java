package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.FunctionalBlocksPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;

/**
 * 패널 클릭 핸들러
 * 책임: 각종 패널 클릭 처리
 */
public class PanelClickHandler {

    /**
     * 속성 패널 클릭 처리
     */
    public static boolean handlePropertiesPanelClicks(double mouseX, double mouseY,
                                                     TabManager leftBottomTabManager,
                                                     TabManager leftTabManager,
                                                     TabManager leftTopTabManager,
                                                     FocusSetter focusSetter) {
        TabManager[] managers = {leftBottomTabManager, leftTabManager, leftTopTabManager};
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel activePanel = manager.getActivePanel();
                if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES &&
                    activePanel.isMouseOver(mouseX, mouseY)) {
                    focusSetter.setAllFocused(false);
                    manager.setFocused(true);
                    if (activePanel.handlePropertiesClick(mouseX, mouseY)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 기능성 블록 버튼 클릭 처리
     */
    public static boolean handleFunctionalBlockButtonClick(double mouseX, double mouseY,
                                                          TabManager rightTabManager,
                                                          int screenWidth, int screenHeight) {
        if (rightTabManager != null) {
            DockablePanel activeRightPanel = rightTabManager.getActivePanel();
            if (activeRightPanel != null && activeRightPanel.panelType == DockablePanel.PanelType.CREATIVE) {
                int buttonX = activeRightPanel.x + activeRightPanel.width - 90;
                int buttonY = activeRightPanel.y + 5;
                if (mouseX >= buttonX && mouseX < buttonX + 80 && mouseY >= buttonY && mouseY < buttonY + 18) {
                    FunctionalBlocksPanel.show(screenWidth / 2 - 125, screenHeight / 2 - 200);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 손 바꾸기 버튼 클릭 처리
     */
    public static boolean handleHandSwapButtonClick(double mouseX, double mouseY,
                                                   TabManager[] managers) {
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY &&
                    panel.isMouseOver(mouseX, mouseY)) {
                    int inventoryStartX = panel.x + 10;
                    int hotbarCenterX = inventoryStartX + (4 * 22) + 9;
                    int mannequinX = hotbarCenterX - 5;
                    int offhandSlotX = mannequinX - 63;
                    int offhandSlotY = panel.y + 75 - 25;
                    if (PanelContentRenderer.handleHandSwapButtonClick(mouseX, mouseY, offhandSlotX, offhandSlotY)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 슬롯 포커싱 처리
     */
    public static boolean handleSlotFocusing(double mouseX, double mouseY,
                                            TabManager[] managers) {
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    int clickedSlot = panel.getClickedSlot(mouseX, mouseY);
                    if (clickedSlot != -1 && clickedSlot != 41) {
                        InventoryClickHandler.setFocusedSlot(clickedSlot);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 월드 에디터 패널 클릭 처리
     * (SHAPE, SELECTION, CLIPBOARD, HISTORY, TERRAIN, IO, AI, SETTINGS)
     */
    public static boolean handleWorldEditorPanelClicks(double mouseX, double mouseY,
                                                       TabManager[] allManagers,
                                                       FocusSetter focusSetter) {
        for (TabManager manager : allManagers) {
            if (manager == null) continue;
            DockablePanel panel = manager.getActivePanel();
            if (panel != null && panel.isWorldEditorPanel() && panel.isMouseOver(mouseX, mouseY)) {
                focusSetter.setAllFocused(false);
                manager.setFocused(true);
                if (panel.handleWorldEditorClick(mouseX, mouseY)) {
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

