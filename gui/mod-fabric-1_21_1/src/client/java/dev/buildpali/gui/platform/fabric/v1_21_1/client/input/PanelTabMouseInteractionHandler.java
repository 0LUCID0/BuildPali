package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.SlotPositionCalculator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

import java.util.List;

/**
 * Handles mouse interactions with docked panels, tabs, scrollbars, inventory hotbars, and the player mannequin.
 */
public final class PanelTabMouseInteractionHandler {

    private final MinecraftClient client;
    private final GuiStateManager stateManager;
    private final TabStateManager tabStateManager;

    public PanelTabMouseInteractionHandler(
            MinecraftClient client,
            GuiStateManager stateManager,
            TabStateManager tabStateManager
    ) {
        this.client = client;
        this.stateManager = stateManager;
        this.tabStateManager = tabStateManager;
    }

    public boolean handlePropertiesPanelClick(double mouseX, double mouseY, List<TabManager> tabManagers) {
        if (tabManagers == null) return false;
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.PROPERTIES &&
                        panel.isMouseOver(mouseX, mouseY)) {
                    return panel.handlePropertiesClick(mouseX, mouseY);
                }
            }
        }
        return false;
    }

    public void setAllTabManagersFocused(boolean focused) {
        if (tabStateManager != null) {
            tabStateManager.setAllTabManagersFocused(focused);
        }
    }

    public boolean handleTabClicks(double mouseX, double mouseY, List<TabManager> tabManagers) {
        if (tabManagers.size() < 2 || client == null || client.currentScreen == null) return false;
        int width = client.currentScreen.width;
        int height = client.currentScreen.height;
        return MouseClickHandler.handleTabClick(mouseX, mouseY,
                tabManagers.get(0), tabManagers.get(1),
                GuiLayoutConstants.TOOLBAR_HEIGHT, GuiLayoutConstants.TAB_BAR_HEIGHT,
                GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                width, height, stateManager);
    }

    public boolean handleMannequinDragStart(double mouseX, double mouseY, List<TabManager> tabManagers) {
        if (tabManagers == null) return false;
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    if (MouseClickHandler.handleMannequinClick(panel, mouseX, mouseY, stateManager,
                            () -> MouseCursorManager.lockMouse(client, stateManager))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public boolean handleMannequinDrag(double mouseX) {
        if (stateManager.isDraggingMannequin) {
            double deltaX = mouseX - stateManager.lastDragMouseX;
            stateManager.playerMannequinYaw -= (float) (deltaX * 0.5f);
            stateManager.lastDragMouseX = mouseX;
            return true;
        }
        return false;
    }

    public void handlePanelFocusing(double mouseX, double mouseY, List<TabManager> tabManagers) {
        setAllTabManagersFocused(false);
        if (tabManagers == null) return;
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.isMouseOver(mouseX, mouseY)) {
                    manager.setFocused(true);
                    break;
                }
            }
        }
    }

    public boolean handleScrollbarClick(double mouseX, double mouseY, List<TabManager> tabManagers) {
        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null && panel.handleScrollbarClick(mouseX, mouseY)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public void handleScrollbarDrag(double mouseX, double mouseY, List<TabManager> tabManagers) {
        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null) {
                        panel.handleScrollbarDrag(mouseX, mouseY);
                    }
                }
            }
        }
    }

    public void handleScrollbarRelease(List<TabManager> tabManagers) {
        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null) {
                        panel.handleScrollbarRelease();
                    }
                }
            }
        }
    }

    public boolean handleInventoryHotbarScroll(double mouseX, double mouseY, double vertical, List<TabManager> tabManagers) {
        if (client != null && client.player != null && tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                        int[] firstSlotPos = SlotPositionCalculator.getSlotScreenPosition(0, panel);
                        int[] lastSlotPos = SlotPositionCalculator.getSlotScreenPosition(8, panel);

                        if (firstSlotPos != null && lastSlotPos != null) {
                            int SLOT_SIZE = 18;
                            int hotbarStartX = firstSlotPos[0];
                            int hotbarStartY = firstSlotPos[1];
                            int hotbarEndY = hotbarStartY + SLOT_SIZE;
                            int hotbarEndX = lastSlotPos[0] + SLOT_SIZE;

                            if (mouseY >= hotbarStartY && mouseY < hotbarEndY &&
                                    mouseX >= hotbarStartX && mouseX < hotbarEndX) {
                                int currentSlot = client.player.getInventory().selectedSlot;
                                int newSlot = currentSlot - (vertical > 0 ? 1 : -1);
                                newSlot = ((newSlot % 9) + 9) % 9;
                                client.player.getInventory().selectedSlot = newSlot;
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    public boolean handlePanelScroll(double mouseX, double mouseY, double vertical, List<TabManager> tabManagers) {
        if (tabManagers != null) {
            boolean isShiftPressed = Screen.hasShiftDown();
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null && panel.isMouseOver(mouseX, mouseY)) {
                        if (panel.handleScroll(mouseX, mouseY, vertical, isShiftPressed)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
}
