package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;

/**
 * GUI 입력 디스패처 (GuiInputDispatcher)
 * 책임: SRP(단일 책임 원칙)에 따라 입력 이벤트를 MouseInputRouter 및 KeyboardInputRouter로 라우팅하는 최상위 디스패처.
 */
public class GuiInputDispatcher {

    private final CameraController cameraController;
    private final MouseInputRouter mouseInputRouter;
    private final KeyboardInputRouter keyboardInputRouter;

    public GuiInputDispatcher(MinecraftClient client, GuiStateManager stateManager,
                              TabStateManager tabStateManager,
                              PanelLayoutManager panelLayoutManager) {
        this.cameraController = new CameraController(stateManager);

        CountSelectionHandler countSelectionHandler = new CountSelectionHandler(client, stateManager);
        ActiveToolExecutionHandler activeToolHandler = new ActiveToolExecutionHandler(client);
        InventoryDragSplitHandler dragSplitHandler = new InventoryDragSplitHandler(client, stateManager);
        InventoryKeyboardHandler keyboardHandler = new InventoryKeyboardHandler(client, stateManager);
        InventoryContextMenuActionHandler contextMenuActionHandler = new InventoryContextMenuActionHandler(client, stateManager, tabStateManager);

        this.mouseInputRouter = new MouseInputRouter(
            client, stateManager, this.cameraController, tabStateManager,
            countSelectionHandler, activeToolHandler, dragSplitHandler, contextMenuActionHandler
        );

        this.keyboardInputRouter = new KeyboardInputRouter(
            stateManager, tabStateManager, dragSplitHandler, keyboardHandler
        );
    }

    public boolean handleMouseClick(double mouseX, double mouseY, int button, List<TabManager> tabManagers) {
        return mouseInputRouter.handleMouseClick(mouseX, mouseY, button, tabManagers);
    }

    public boolean handleMouseDrag(double mouseX, double mouseY, int button,
                                   List<TabManager> tabManagers) {
        return mouseInputRouter.handleMouseDrag(mouseX, mouseY, button, tabManagers);
    }

    public void dragCamera(ViewportBindings.Action action, double x, double y) {
        mouseInputRouter.dragCamera(action, x, y);
    }

    public boolean handleMouseScroll(double mouseX, double mouseY, double vertical,
                                     List<TabManager> tabManagers) {
        return mouseInputRouter.handleMouseScroll(mouseX, mouseY, vertical, tabManagers);
    }

    public boolean handleMouseRelease(double mouseX, double mouseY, int button,
                                      List<TabManager> tabManagers) {
        return mouseInputRouter.handleMouseRelease(mouseX, mouseY, button, tabManagers);
    }

    public boolean handleKeyPress(int keyCode, int scanCode, int modifiers) {
        return keyboardInputRouter.handleKeyPress(keyCode, scanCode, modifiers);
    }

    public boolean handleCharType(char chr, int modifiers) {
        return keyboardInputRouter.handleCharType(chr, modifiers);
    }

    public static void updatePropertiesPanelWithFocusedItem(List<TabManager> tabManagers,
                                                            int slotIndex, ItemStack itemStack) {
        if (tabManagers == null || itemStack == null || itemStack.isEmpty()) {
            return;
        }

        for (TabManager manager : tabManagers) {
            if (manager == null) continue;

            DockablePanel activePanel = manager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES) {
                activePanel.setPropertiesItem(itemStack, slotIndex);
            }

            for (TabManager.Tab tab : manager.getTabs()) {
                if (tab.panel != null && tab.panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                    tab.panel.setPropertiesItem(itemStack, slotIndex);
                }
            }
        }
    }

    public CameraController getCameraController() {
        return this.cameraController;
    }
}
