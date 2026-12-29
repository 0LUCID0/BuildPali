package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.menu.MenuBarClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.FunctionalBlocksPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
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

    private final ViewportMouseInteractionHandler viewportHandler;
    private final PanelTabMouseInteractionHandler panelTabHandler;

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

        this.viewportHandler = new ViewportMouseInteractionHandler(client, stateManager, cameraController, activeToolHandler);
        this.panelTabHandler = new PanelTabMouseInteractionHandler(client, stateManager, tabStateManager);
    }

    public boolean handleMouseClick(double mouseX, double mouseY, int button, List<TabManager> tabManagers) {
        ViewportRaycastManager.refreshNow();   // the block under the cursor now, not as of the last frame
        stateManager.lastMouseX = mouseX;
        stateManager.lastMouseY = mouseY;

        if (ContextMenuRenderer.shouldIgnoreClick()) {
            return true;
        }

        if (button == 1 && dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.isGrabbing()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.cancelGrab();
            return true;
        }
        if (button == 1 && SelectionGrabHandler.isGrabbing()) {
            SelectionGrabHandler.cancelGrab();
            return true;
        }

        if (panelTabHandler.handlePropertiesPanelClick(mouseX, mouseY, tabManagers)) return true;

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

            if (panelTabHandler.handleTabClicks(mouseX, mouseY, tabManagers)) return true;

            if (panelTabHandler.handleMannequinDragStart(mouseX, mouseY, tabManagers)) return true;

            if (panelTabHandler.handleScrollbarClick(mouseX, mouseY, tabManagers)) return true;

            if (InventoryPanelClickHandler.handleInventorySlotClicks(mouseX, mouseY, false,
                tabManagers.toArray(new TabManager[0]), client, stateManager,
                () -> MouseCursorManager.lockMouse(client, stateManager),
                panelTabHandler::setAllTabManagersFocused)) return true;

            panelTabHandler.handlePanelFocusing(mouseX, mouseY, tabManagers);

            // 엔티티 기즈모 핸들 우선 (선택된 엔티티 핸들 위에 있을 때)
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.getHoveredHit() != null
                    && dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.onLeftClick(mouseX, mouseY)) {
                return true;
            }

            // 기즈모 핸들 직접 드래그 (AXIOM식): 호버 중인 축/면 핸들을 눌러 grab 시작
            if (!SelectionGrabHandler.isGrabbing()) {
                SelectionGrabHandler.tick();   // what's under the cursor now, not as of the last tick
                if (SelectionGrabHandler.getHoveredRing() != SelectionGrabHandler.Axis.NONE) {
                    if (SelectionGrabHandler.startRingGrab()) return true;   // the rotate tool's rings
                } else if (SelectionGrabHandler.getHoveredAxis() != SelectionGrabHandler.Axis.NONE) {
                    if (SelectionGrabHandler.startObjectGrab(mouseX, mouseY)) return true;
                } else if (SelectionGrabHandler.getHoveredFace() != SelectionGrabHandler.Face.NONE) {
                    if (SelectionGrabHandler.startGrab(mouseX, mouseY)) return true;
                }
            }

            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.onLeftClick(mouseX, mouseY)) {
                return true;
            }

            EditorState.get().resetDragPaint();
            viewportHandler.beginStrokeIfPainting(mouseX, mouseY);
            if (activeToolHandler.handleActiveToolClick(mouseX, mouseY, viewportHandler.getViewportBounds())) return true;

        } else if (button == 1) {
            if (client != null && client.currentScreen instanceof EditorUiSurface surface
                    && dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.onRightClick(mouseX, mouseY, surface)) {
                return true;
            }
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
                panelTabHandler::setAllTabManagersFocused)) return true;
        } else if (button == 2) {
            if (InventoryPanelClickHandler.handleInventoryWheelClick(mouseX, mouseY,
                tabManagers.toArray(new TabManager[0]), client, stateManager)) return true;
        }

        return viewportHandler.handleItemDropIntoViewport(mouseX, mouseY, button);
    }

    /**
     * The box select let go with a selection mode other than the box (sphere, cylinder, ellipsoid): the shape, as the
     * wand makes it - the block pressed is the centre, the block let go on its size. The mode was only read by the
     * in-game wand's clicks; the editor's box select set the two corners and the mode did nothing.
     */
    private static void finishShapedBoxSelect(EditorState st) {
        // the shape (sphere, cylinder, ellipsoid) the drag previewed, then - in add, subtract or intersect - what it
        // makes with the selection there was when the drag began (the server kept it: sel_base on the press)
        String cmd = ShapedBoxSelect.command(st.selectionMode, st.selectionPos1, st.selectionPos2);
        if (cmd != null) dev.buildpali.gui.integration.GuiEditorPackets.bpCommand(cmd);
        if ("chunk".equals(st.selectionMode) && st.selectionPos1 != null && st.selectionPos2 != null) {
            // chunk mode: the whole chunk columns the drag covered (the preview's box)
            net.minecraft.util.math.BlockPos[] b = ShapedBoxSelect.corners("chunk", st.selectionPos1, st.selectionPos2);
            dev.buildpali.gui.integration.GuiEditorPackets.selectPos(1, b[0]);
            dev.buildpali.gui.integration.GuiEditorPackets.selectPos(2, b[1]);
        }
        String op = SelectionModeResolver.resolveForActiveStroke(st);
        if (!"new".equals(op)) dev.buildpali.gui.integration.GuiEditorPackets.op("sel_combine", "", 1, op, "");
    }

    public boolean handleMouseDrag(double mouseX, double mouseY, int button, List<TabManager> tabManagers) {
        ViewportRaycastManager.refreshNow();
        if (button == 0 && dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.isGrabbing()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.onMouseDrag();
            stateManager.lastMouseX = mouseX;
            stateManager.lastMouseY = mouseY;
            return true;
        }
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

        if (panelTabHandler.handleMannequinDrag(mouseX)) {
            return true;
        }

        if (client == null || client.currentScreen == null) {
            return false;
        }

        if (dragSplitHandler.handleInventoryDragSplit(mouseX, mouseY, button, tabManagers)) {
            return true;
        }

        panelTabHandler.handleScrollbarDrag(mouseX, mouseY, tabManagers);

        return viewportHandler.handleViewportDrag(mouseX, mouseY, button);
    }

    public void dragCamera(ViewportBindings.Action action, double x, double y) {
        viewportHandler.dragCamera(action, x, y);
    }

    public boolean handleMouseScroll(double mouseX, double mouseY, double vertical, List<TabManager> tabManagers) {
        if (ItemPropertiesPanel.isVisible()) {
            if (ItemPropertiesPanel.handleScroll(mouseX, mouseY, vertical)) {
                return true;
            }
        }

        if (stateManager.isSelectingCount) {
            countSelectionHandler.adjustSelectedCount(vertical);
            return true;
        }

        if (panelTabHandler.handleInventoryHotbarScroll(mouseX, mouseY, vertical, tabManagers)) {
            return true;
        }

        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.onScroll(vertical)) {
            return true;
        }

        if (viewportHandler.handleViewportScroll(mouseX, mouseY, vertical)) {
            return true;
        }

        return panelTabHandler.handlePanelScroll(mouseX, mouseY, vertical, tabManagers);
    }

    public boolean handleMouseRelease(double mouseX, double mouseY, int button, List<TabManager> tabManagers) {
        ViewportRaycastManager.refreshNow();
        if (button == 0 && dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.isGrabbing()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.onMouseRelease();
            return true;
        }
        if (button == 1 && dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.isGrabbing()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.cancelGrab();
            return true;
        }
        if (button == 0 && SelectionGrabHandler.isGrabbing()) {
            SelectionGrabHandler.onMouseMove(0, 0);   // where the cursor was let go, not the move before it
            SelectionGrabHandler.endGrab();
            return true;
        }
        // the lasso's loop let go: what is seen inside it is selected
        if (button == 0 && ScreenLasso.active()) {
            ScreenLasso.add(mouseX, mouseY);
            var mc = MinecraftClient.getInstance();
            int n = ScreenLasso.finish(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
            EditorState.get().showToast(Text.translatable("gui.tool_state.lasso_done", n).getString(), false);
            return true;
        }
        // the box ends where the button was let go
        if (button == 0 && "region_select".equals(EditorState.get().activeTool)) {
            activeToolHandler.handleActiveToolDrag(mouseX, mouseY, viewportHandler.getViewportBounds());
            EditorState held = EditorState.get();
            if (held.boxDragging && held.selectionPos2 != null) dev.buildpali.gui.integration.GuiEditorPackets.selectPos(2, held.selectionPos2);
        }
        if (button == 1 && SelectionGrabHandler.isGrabbing()) {
            SelectionGrabHandler.cancelGrab();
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

        panelTabHandler.handleScrollbarRelease(tabManagers);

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
            EditorState st = EditorState.get();
            if (st.boxDragging && "region_select".equals(st.activeTool)) finishShapedBoxSelect(st);
            // a freehand stroke in intersect ends: the server keeps what it shares with the selection before (the
            // stroke was gathered as a set while painting; each dab intersected the last before)
            if ("freehand_select".equals(st.activeTool) && st.freehandLast != null) {
                if ("intersect".equals(SelectionModeResolver.resolveForActiveStroke(st))) {
                    dev.buildpali.gui.integration.GuiEditorPackets.op("sel_combine", "", 1, "intersect", "");
                }
                st.freehandLast = null;
            }
            st.resetDragPaint();
            st.boxDragging = false;
            st.activeStrokeSelMode = null;
            viewportHandler.endStrokeIfActive();
        }

        cameraController.disableNoClip(client);
        MouseCursorManager.unlockMouse(client, stateManager);
        return false;
    }
}