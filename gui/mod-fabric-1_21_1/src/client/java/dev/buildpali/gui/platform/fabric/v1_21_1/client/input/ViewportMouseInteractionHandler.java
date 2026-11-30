package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;

/**
 * Handles mouse events within the 3D editor viewport: camera rotation/pan/dolly,
 * tool continuous dragging/painting, stroke undo grouping, catenary slack adjustment,
 * and item dropping into the viewport.
 */
public final class ViewportMouseInteractionHandler {

    private final MinecraftClient client;
    private final GuiStateManager stateManager;
    private final CameraController cameraController;
    private final ActiveToolExecutionHandler activeToolHandler;

    public ViewportMouseInteractionHandler(
            MinecraftClient client,
            GuiStateManager stateManager,
            CameraController cameraController,
            ActiveToolExecutionHandler activeToolHandler
    ) {
        this.client = client;
        this.stateManager = stateManager;
        this.cameraController = cameraController;
        this.activeToolHandler = activeToolHandler;
    }

    public ViewportBounds getViewportBounds() {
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

    public boolean isInCenterArea(double mouseX, double mouseY, int centerX, int centerY,
                                  int centerWidth, int centerHeight) {
        return mouseX >= centerX && mouseX < centerX + centerWidth &&
                mouseY >= centerY && mouseY < centerY + centerHeight;
    }

    public void beginStrokeIfPainting(double mouseX, double mouseY) {
        EditorState st = EditorState.get();
        if (st.strokePaintActive || !st.isPaintEditTool()) return;
        ViewportBounds vp = getViewportBounds();
        if (!isInCenterArea(mouseX, mouseY, vp.x, vp.y, vp.width, vp.height)) return;
        st.strokePaintActive = true;
        StrokeSurface.begin();
        GuiEditorPackets.strokeBegin();
    }

    public void endStrokeIfActive() {
        EditorState st = EditorState.get();
        if (!st.strokePaintActive) return;
        st.strokePaintActive = false;
        StrokeSurface.end();
        GuiEditorPackets.strokeEnd();
    }

    public boolean handleItemDropIntoViewport(double mouseX, double mouseY, int button) {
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

    public boolean handleViewportDrag(double mouseX, double mouseY, int button) {
        ViewportBounds viewport = getViewportBounds();
        if (!isInCenterArea(mouseX, mouseY, viewport.x, viewport.y, viewport.width, viewport.height)) {
            return false;
        }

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
                if (dragPaintTool) {
                    cameraController.handleRotation(client, mouseX, mouseY);
                } else {
                    // pulling the mouse toward you (down) comes closer, as the dolly drag does in other 3D editors
                    cameraController.handleDolly(client, dy);
                }
            }

            stateManager.lastMouseX = mouseX;
            stateManager.lastMouseY = mouseY;
            return true;
        }

        return false;
    }

    private static boolean panelRefreshQueued;

    /**
     * The tool panel built again with the radius Ctrl+wheel set, once for a burst of wheel ticks (its slider kept the
     * value it was built with, so it showed one radius and the tool used another).
     */
    private static void refreshPanelSoon() {
        if (panelRefreshQueued) return;
        panelRefreshQueued = true;
        MinecraftClient.getInstance().send(() -> {
            panelRefreshQueued = false;
            if (MinecraftClient.getInstance().currentScreen
                    instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen scr) {
                scr.rebuildAllDockTabs();
            }
        });
    }

    public boolean handleViewportScroll(double mouseX, double mouseY, double vertical) {
        ViewportBounds viewport = getViewportBounds();
        if (isInCenterArea(mouseX, mouseY, viewport.x, viewport.y, viewport.width, viewport.height)) {
            EditorState est = EditorState.get();
            if ("catenary".equals(est.activeTool) && est.catenaryStart != null) {
                est.catenarySlack = Math.clamp(est.catenarySlack + (vertical > 0 ? 0.05 : -0.05), 1.0, 5.0);
                est.showToast(GuiText.tr("gui.toast.catenary_wheel", est.catenarySlack).getString(), false);
                return true;
            }
            if (net.minecraft.client.gui.screen.Screen.hasControlDown()
                    && ("left_brush".equals(est.activeTool) || "shape".equals(est.activeTool))) {
                int delta = vertical > 0 ? 1 : -1;
                if ("left_brush".equals(est.activeTool)) {
                    est.brushRadius = Math.clamp(est.brushRadius + delta, 1, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.brushRadius());
                    // as the slider does: the server's brush takes the new radius (it kept painting the old one)
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.BrushPanelView.reconfigureBrush(est);
                } else {
                    est.shapePreviewRadius = Math.clamp(est.shapePreviewRadius + delta, 1, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.shapeRadius());
                }
                refreshPanelSoon();
                return true;
            }
            cameraController.handleDolly(client, -vertical);
            return true;
        }
        return false;
    }
}
