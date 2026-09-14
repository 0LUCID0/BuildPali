package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.menu.MenuBarClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.FunctionalBlocksPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;

import java.util.List;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.SlotPositionCalculator;
import net.minecraft.text.Text;

/**
 * Handles mouse click, drag, scroll, and release routing.
 */
public final class MouseInputRouter {
    private final MinecraftClient client;
    private final GuiStateManager stateManager;
    private final CameraController cameraController;
    private final TabStateManager tabStateManager;

    private final CountSelectionHandler countSelectionHandler;
    private final ActiveToolExecutionHandler activeToolHandler;
    private final InventoryDragSplitHandler dragSplitHandler;
    private final InventoryContextMenuActionHandler contextMenuActionHandler;

    public MouseInputRouter(MinecraftClient client, GuiStateManager stateManager,
                            CameraController cameraController, TabStateManager tabStateManager,
                            CountSelectionHandler countSelectionHandler, ActiveToolExecutionHandler activeToolHandler,
                            InventoryDragSplitHandler dragSplitHandler, InventoryContextMenuActionHandler contextMenuActionHandler) {
        this.client = client;
        this.stateManager = stateManager;
        this.cameraController = cameraController;
        this.tabStateManager = tabStateManager;
        this.countSelectionHandler = countSelectionHandler;
        this.activeToolHandler = activeToolHandler;
        this.dragSplitHandler = dragSplitHandler;
        this.contextMenuActionHandler = contextMenuActionHandler;
    }

    public boolean handleMouseClick(double mouseX, double mouseY, int button, List<TabManager> tabManagers) {
        stateManager.lastMouseX = mouseX;
        stateManager.lastMouseY = mouseY;

        if (ContextMenuRenderer.shouldIgnoreClick()) {
            return true;
        }

        if (handlePropertiesPanelClick(mouseX, mouseY, tabManagers)) return true;

        if (button == 0) {
            if (PanelClickHandler.handleWorldEditorPanelClicks(mouseX, mouseY,
                tabManagers.toArray(new TabManager[0]),
                this::setAllTabManagersFocused)) return true;
        }

        if (FunctionalBlocksPanel.isCloseButtonClicked(mouseX, mouseY)) {
            FunctionalBlocksPanel.hide();
            return true;
        }
        if (FunctionalBlocksPanel.handleClick(mouseX, mouseY)) return true;

        if (ContextMenuClickHandler.handleContextMenuClick(mouseX, mouseY, client, contextMenuActionHandler::openPropertiesTab))
            return true;

        if (button == 0) {
            if (ContextMenuRenderer.isVisible()) {
                if (!ContextMenuRenderer.shouldIgnoreClick()) {
                    int menuItem = ContextMenuRenderer.getClickedMenuItem(mouseX, mouseY);
                    if (menuItem >= 0) {
                        contextMenuActionHandler.handleContextMenuClick(menuItem);
                        ContextMenuRenderer.hide();
                        return true;
                    }
                    ContextMenuRenderer.hide();
                }
                return true;
            }

            if (MenuBarClickHandler.handleMenuClick(mouseX, mouseY, client.textRenderer,
                stateManager, contextMenuActionHandler::handleMenuItemClick)) return true;

            if (client.currentScreen != null &&
                PanelClickHandler.handleFunctionalBlockButtonClick(mouseX, mouseY,
                tabManagers.get(1), client.currentScreen.width, client.currentScreen.height)) return true;

            if (PanelClickHandler.handleHandSwapButtonClick(mouseX, mouseY, tabManagers.toArray(new TabManager[0])))
                return true;

            TabManager leftTabManager = tabStateManager.getTabManager("left");
            TabManager rightTabManager = tabStateManager.getTabManager("right");

            if (CreativePanelClickHandler.handleCreativeItemClick(mouseX, mouseY, button,
                leftTabManager, null, client.textRenderer, this::setAllTabManagersFocused)) return true;

            if (CreativePanelClickHandler.handleCreativeItemClick(mouseX, mouseY, button,
                null, rightTabManager, client.textRenderer, this::setAllTabManagersFocused)) return true;

            if (handleTabClicks(mouseX, mouseY, tabManagers)) return true;

            if (handleMannequinDragStart(mouseX, mouseY, tabManagers)) return true;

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

            if (InventoryPanelClickHandler.handleInventorySlotClicks(mouseX, mouseY, false,
                tabManagers.toArray(new TabManager[0]), client, stateManager,
                () -> MouseCursorManager.lockMouse(client, stateManager),
                this::setAllTabManagersFocused)) return true;

            handlePanelFocusing(mouseX, mouseY, tabManagers);

            // 기즈모 핸들 직접 드래그 (AXIOM식): 호버 중인 축/면 핸들을 눌러 grab 시작
            if (!SelectionGrabHandler.isGrabbing()) {
                if (SelectionGrabHandler.getHoveredAxis() != SelectionGrabHandler.Axis.NONE) {
                    if (SelectionGrabHandler.startObjectGrab(mouseX, mouseY)) return true;
                } else if (SelectionGrabHandler.getHoveredFace() != SelectionGrabHandler.Face.NONE) {
                    if (SelectionGrabHandler.startGrab(mouseX, mouseY)) return true;
                }
            }

            EditorState.get().resetDragPaint();
            beginStrokeIfPainting(mouseX, mouseY);
            if (activeToolHandler.handleActiveToolClick(mouseX, mouseY, getViewportBounds())) return true;

        } else if (button == 1) {
            if (stateManager.dragStartSlotForSplit != -1 && stateManager.dragButton == 0) {
                dragSplitHandler.cancelDragSplit();
                return true;
            }

            if (ContextMenuRenderer.isVisible()) {
                ContextMenuRenderer.hide();
                return true;
            }

            if (Screen.hasControlDown()) {
                int slot = dragSplitHandler.getInventorySlotUnderMouse(mouseX, mouseY, tabManagers);
                if (slot != -1) {
                    InventoryClickHandler.setFocusedSlot(slot);
                    ContextMenuRenderer.show((int) mouseX, (int) mouseY, slot);
                    return true;
                }
            }

            if (InventoryPanelClickHandler.handleInventorySlotClicks(mouseX, mouseY, true,
                tabManagers.toArray(new TabManager[0]), client, stateManager,
                () -> MouseCursorManager.lockMouse(client, stateManager),
                this::setAllTabManagersFocused)) return true;
        } else if (button == 2) {
            if (InventoryPanelClickHandler.handleInventoryWheelClick(mouseX, mouseY,
                tabManagers.toArray(new TabManager[0]), client, stateManager)) return true;
        }

        if (client != null && client.currentScreen != null && !stateManager.dragState.isEmpty() && button == 0) {
            ViewportBounds viewport = getViewportBounds();
            if (isInCenterArea(mouseX, mouseY, viewport.x, viewport.y, viewport.width, viewport.height)) {
                if (client.player != null) {
                    ItemStack toDrop = stateManager.dragState.getStack().copy();
                    client.player.dropItem(toDrop, true);
                    stateManager.dragState.clear();
                    return true;
                }
            }
        }

        return false;
    }

    public boolean handleMouseDrag(double mouseX, double mouseY, int button, List<TabManager> tabManagers) {
        // 기즈모 grab 중이면 화면 델타를 그랩 핸들러로 (카메라 회전보다 우선)
        if (button == 0 && SelectionGrabHandler.isGrabbing()) {
            SelectionGrabHandler.onMouseMove(mouseX - stateManager.lastMouseX, mouseY - stateManager.lastMouseY);
            stateManager.lastMouseX = mouseX;
            stateManager.lastMouseY = mouseY;
            return true;
        }

        if (stateManager.isDraggingTab && stateManager.draggedTabManager != null) {
            int sw = client.getWindow().getScaledWidth();
            int sh = client.getWindow().getScaledHeight();
            TabDragHandler dragHandler = new TabDragHandler(stateManager, sw, sh,
                GuiLayoutConstants.TOOLBAR_HEIGHT, GuiLayoutConstants.TAB_BAR_HEIGHT,
                GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH);
            dragHandler.updateDraggedTabPosition(mouseX, mouseY);
            return true;
        }

        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager == null) continue;
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.handleWorldEditorMouseDrag(mouseX, mouseY, button)) {
                    return true;
                }
            }
        }

        if (stateManager.isDraggingMannequin) {
            double deltaX = mouseX - stateManager.lastDragMouseX;
            stateManager.playerMannequinYaw -= (float)(deltaX * 0.5f);
            stateManager.lastDragMouseX = mouseX;
            return true;
        }

        if (client == null || client.currentScreen == null) {
            return false;
        }

        if (dragSplitHandler.handleInventoryDragSplit(mouseX, mouseY, button, tabManagers)) {
            return true;
        }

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

        ViewportBounds viewport = getViewportBounds();
        if (isInCenterArea(mouseX, mouseY, viewport.x, viewport.y, viewport.width, viewport.height)) {
            boolean altDown = Screen.hasAltDown();
            boolean dragPaintTool = EditorState.get().isDragPaintTool();

            // AXIOM 스타일: 도구가 arm 되어 있으면 좌드래그는 카메라 회전이 아니라 연속 적용
            if (button == 0 && !altDown && dragPaintTool) {
                stateManager.lastMouseX = mouseX;
                stateManager.lastMouseY = mouseY;
                activeToolHandler.handleActiveToolDrag(mouseX, mouseY, viewport);
                return true;
            }

            if (altDown || button == 1 || button == 2 || !dragPaintTool) {
                double dx = mouseX - stateManager.lastMouseX;
                double dy = mouseY - stateManager.lastMouseY;

                if (button == 0) {
                    cameraController.handleRotation(client, mouseX, mouseY);
                } else if (button == 2) {
                    cameraController.handlePan(client, dx, dy);
                } else if (button == 1) {
                    // 도구가 arm 되어 있으면 우드래그로 시점 회전(LMB는 도구에 양보), 아니면 dolly
                    if (dragPaintTool) {
                        cameraController.handleRotation(client, mouseX, mouseY);
                    } else {
                        cameraController.handleDolly(client, -dy);
                    }
                }

                stateManager.lastMouseX = mouseX;
                stateManager.lastMouseY = mouseY;
                return true;
            }
        }

        return false;
    }

    public boolean handleMouseScroll(double mouseX, double mouseY, double vertical, List<TabManager> tabManagers) {
        ViewportBounds viewport = getViewportBounds();

        if (ItemPropertiesPanel.isVisible()) {
            if (ItemPropertiesPanel.handleScroll(mouseX, mouseY, vertical)) {
                return true;
            }
        }

        if (stateManager.isSelectingCount) {
            countSelectionHandler.adjustSelectedCount(vertical);
            return true;
        }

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

        if (isInCenterArea(mouseX, mouseY, viewport.x, viewport.y, viewport.width, viewport.height)) {
            EditorState est = EditorState.get();
            if ("catenary".equals(est.activeTool) && est.catenaryStart != null) {
                est.catenarySlack = Math.clamp(est.catenarySlack + (vertical > 0 ? 0.05 : -0.05), 1.0, 5.0);
                est.showToast(Text.translatable("gui.toast.catenary_wheel", est.catenarySlack).getString(), false);
                return true;
            }
            cameraController.handleDolly(client, -vertical);
            return true;
        }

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

    public boolean handleMouseRelease(double mouseX, double mouseY, int button, List<TabManager> tabManagers) {
        if (button == 0 && SelectionGrabHandler.isGrabbing()) {
            SelectionGrabHandler.endGrab();
            return true;
        }

        if (stateManager.isDraggingTab && button == 0) {
            int sw = client.getWindow().getScaledWidth();
            int sh = client.getWindow().getScaledHeight();
            TabDragHandler dragHandler = new TabDragHandler(stateManager, sw, sh,
                GuiLayoutConstants.TOOLBAR_HEIGHT, GuiLayoutConstants.TAB_BAR_HEIGHT,
                GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH);
            dragHandler.endTabDrag(
                tabStateManager.getTabManager("left"),
                tabStateManager.getTabManager("right"),
                mouseX, mouseY
            );
            return true;
        }

        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager == null) continue;
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.isWorldEditorPanel()) {
                    panel.handleWorldEditorMouseDrag(mouseX, mouseY, -1);
                }
            }
        }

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

        if (stateManager.isDraggingMannequin && button == 0) {
            stateManager.isDraggingMannequin = false;
            MouseCursorManager.unlockMouse(client, stateManager);
            return true;
        }

        if (stateManager.isSelectingCount && button == 1) {
            countSelectionHandler.applySelectedCount();
        }

        if (stateManager.dragStartSlotForSplit != -1) {
            dragSplitHandler.applyDragSplit();
        }

        if (button == 0) {
            EditorState.get().resetDragPaint();
            endStrokeIfActive();
        }

        cameraController.disableNoClip(client);
        MouseCursorManager.unlockMouse(client, stateManager);
        return false;
    }

    /** 드래그 페인트 도구가 arm 된 상태에서 뷰포트를 누르면 undo 그룹화(스트로크)를 연다. */
    private void beginStrokeIfPainting(double mouseX, double mouseY) {
        EditorState st = EditorState.get();
        if (st.strokePaintActive || !st.isPaintEditTool()) return;
        ViewportBounds vp = getViewportBounds();
        if (!isInCenterArea(mouseX, mouseY, vp.x, vp.y, vp.width, vp.height)) return;
        st.strokePaintActive = true;
        GuiEditorPackets.strokeBegin();
    }

    /** 스트로크를 닫아 이번 드래그의 모든 편집을 하나의 undo 로 합친다. */
    private void endStrokeIfActive() {
        EditorState st = EditorState.get();
        if (!st.strokePaintActive) return;
        st.strokePaintActive = false;
        GuiEditorPackets.strokeEnd();
    }

    private boolean handlePropertiesPanelClick(double mouseX, double mouseY, List<TabManager> tabManagers) {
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

    private void setAllTabManagersFocused(boolean focused) {
        if (tabStateManager != null) {
            tabStateManager.setAllTabManagersFocused(focused);
        }
    }

    private boolean handleTabClicks(double mouseX, double mouseY, List<TabManager> tabManagers) {
        if (tabManagers.size() < 2 || client == null || client.currentScreen == null) return false;
        int width = client.currentScreen.width;
        int height = client.currentScreen.height;
        return MouseClickHandler.handleTabClick(mouseX, mouseY,
            tabManagers.get(0), tabManagers.get(1),
            GuiLayoutConstants.TOOLBAR_HEIGHT, GuiLayoutConstants.TAB_BAR_HEIGHT,
            GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH,
            width, height, stateManager);
    }

    private boolean handleMannequinDragStart(double mouseX, double mouseY, List<TabManager> tabManagers) {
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

    private void handlePanelFocusing(double mouseX, double mouseY, List<TabManager> tabManagers) {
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

    private boolean isInCenterArea(double mouseX, double mouseY, int centerX, int centerY,
                                   int centerWidth, int centerHeight) {
        return mouseX >= centerX && mouseX < centerX + centerWidth &&
               mouseY >= centerY && mouseY < centerY + centerHeight;
    }

    private ViewportBounds getViewportBounds() {
        if (client != null && client.currentScreen instanceof BuildPaliOwoMainScreen) {
            return ((BuildPaliOwoMainScreen) client.currentScreen).getViewportBounds();
        }
        int width = client != null && client.currentScreen != null ? client.currentScreen.width : 0;
        int height = client != null && client.currentScreen != null ? client.currentScreen.height : 0;
        return ViewportBounds.fromReserved(
            width,
            height,
            GuiLayoutConstants.TOOLBAR_HEIGHT,
            GuiLayoutConstants.LEFT_PANEL_WIDTH,
            GuiLayoutConstants.RIGHT_PANEL_WIDTH
        );
    }
}