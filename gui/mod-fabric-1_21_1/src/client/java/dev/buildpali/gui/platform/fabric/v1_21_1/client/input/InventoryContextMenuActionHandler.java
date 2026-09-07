package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.menu.MenuServiceModule;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabPanelManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.Arrays;
import java.util.List;

/**
 * 인벤토리 컨텍스트 메뉴 액션 핸들러 (InventoryContextMenuActionHandler)
 * 책임: 컨텍스트 메뉴 선택 시 잘라내기/복사/붙여넣기/복제/드롭/삭제 및 속성 탭 열기 실행 전담
 */
public final class InventoryContextMenuActionHandler {

    private final MinecraftClient client;
    private final GuiStateManager stateManager;
    private final TabStateManager tabStateManager;

    public InventoryContextMenuActionHandler(MinecraftClient client, GuiStateManager stateManager, TabStateManager tabStateManager) {
        this.client = client;
        this.stateManager = stateManager;
        this.tabStateManager = tabStateManager;
    }

    /**
     * 컨텍스트 메뉴 항목 실행
     *
     * 0: 잘라내기
     * 1: 복사
     * 2: 붙여넣기
     * 3: 복제
     * 4: 버리기 (월드 드롭)
     * 5: 제거 (완전 삭제)
     * 6: 속성
     */
    public void handleContextMenuClick(int menuItem) {
        if (client == null || client.player == null) return;

        int targetSlot = ContextMenuRenderer.getTargetSlot();
        if (targetSlot < 0) return;

        ItemStack slotStack = client.player.getInventory().getStack(targetSlot);

        switch (menuItem) {
            case 0: // 잘라내기
                if (!slotStack.isEmpty()) {
                    stateManager.dragState.set(slotStack.copy());
                    client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                }
                break;

            case 1: // 복사
                if (!slotStack.isEmpty()) {
                    ItemStack copied = slotStack.copy();
                    copied.setCount(copied.getMaxCount());
                    stateManager.dragState.set(copied);
                }
                break;

            case 2: // 붙여넣기
                if (!stateManager.dragState.isEmpty()) {
                    ItemStack toPaste = stateManager.dragState.getStack().copy();
                    client.player.getInventory().setStack(targetSlot, toPaste);
                }
                break;

            case 3: // 복제
                if (!slotStack.isEmpty()) {
                    ItemStack duplicated = slotStack.copy();
                    duplicated.setCount(duplicated.getMaxCount());
                    stateManager.dragState.set(duplicated);
                }
                break;

            case 4: // 버리기 (월드에 드롭)
                if (!slotStack.isEmpty()) {
                    client.player.dropItem(slotStack, true);
                    client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                }
                break;

            case 5: // 제거 (완전 삭제)
                client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                return;

            case 6: // 속성
                ItemStack currentStack = client.player.getInventory().getStack(targetSlot);
                DockablePanel propertiesPanel = findPropertiesPanel();
                if (propertiesPanel != null) {
                    ItemPropertiesPanel.showWithSize(
                        propertiesPanel.x, propertiesPanel.y,
                        propertiesPanel.width, propertiesPanel.height,
                        currentStack, targetSlot);
                } else if (client.currentScreen != null) {
                    int panelX = (client.currentScreen.width - 400) / 2;
                    int panelY = (client.currentScreen.height - 600) / 2;
                    ItemPropertiesPanel.show(panelX, panelY, currentStack, targetSlot);
                }
                InventoryClickHandler.setFocusedSlot(targetSlot);
                break;
        }
    }

    public void openPropertiesTab(ItemStack stack, int slot) {
        if (client == null || client.currentScreen == null || tabStateManager == null) return;
        TabManager rightManager = tabStateManager.getTabManager("right");
        TabPanelManager.activateOrCreateItemPropertiesTab(
            rightManager,
            stack,
            slot,
            GuiLayoutConstants.RIGHT_PANEL_WIDTH,
            GuiLayoutConstants.TOOLBAR_HEIGHT,
            GuiLayoutConstants.TAB_BAR_HEIGHT,
            client.currentScreen.height,
            client.currentScreen.width
        );
    }

    public void handleMenuItemClick(int menuIndex, int itemIndex) {
        if (client == null || client.currentScreen == null || tabStateManager == null) return;
        MenuServiceModule.handleMenuItemClick(
            menuIndex,
            itemIndex,
            tabStateManager.getTabManager("left"),
            tabStateManager.getTabManager("right"),
            GuiLayoutConstants.LEFT_PANEL_WIDTH,
            GuiLayoutConstants.RIGHT_PANEL_WIDTH,
            GuiLayoutConstants.TOOLBAR_HEIGHT,
            GuiLayoutConstants.TAB_BAR_HEIGHT,
            client.currentScreen.width,
            client.currentScreen.height,
            client
        );
    }

    public DockablePanel findPropertiesPanel() {
        if (tabStateManager == null) return null;
        List<TabManager> managers = Arrays.asList(
            tabStateManager.getTabManager("left"),
            tabStateManager.getTabManager("right")
        );

        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                    return panel;
                }
            }
        }
        return null;
    }
}
