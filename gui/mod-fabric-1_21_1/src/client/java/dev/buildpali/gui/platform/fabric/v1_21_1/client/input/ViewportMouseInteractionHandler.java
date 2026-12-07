package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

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
        if (client != null && client.currentScreen instanceof EditorUiSurface surface) {
            return surface.getViewportBounds();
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
        EditorState st = EditorState.get();
        if (button == 0 && st.isDragPaintTool()) {
            stateManager.lastMouseX = mouseX;
            stateManager.lastMouseY = mouseY;
            activeToolHandler.handleActiveToolDrag(mouseX, mouseY, viewport);
            return true;
        }
        if (button == 0 && "minecraft".equals(st.mouseScheme) && (st.activeTool == null || st.activeTool.isBlank())) {
            dragCamera(ViewportBindings.Action.LOOK, mouseX, mouseY);
            return true;
        }
        return false;
    }

    public void dragCamera(ViewportBindings.Action action, double x, double y) {
        EditorState st = EditorState.get();
        double dx = x - stateManager.lastMouseX;
        double dy = y - stateManager.lastMouseY;
        double lx = st.mouseInvertX ? -dx : dx;
        double ly = st.mouseInvertY ? -dy : dy;
        if (action == ViewportBindings.Action.ORBIT && !EditorCameraManager.isActive()) EditorCameraManager.enable(client, true);
        if (EditorCameraManager.isActive()) {
            switch (action) {
                case ORBIT -> {
                    if (!EditorCameraManager.isOrbiting()) EditorCameraManager.beginOrbit(resolveOrbitPivot());
                    EditorCameraManager.handleOrbit(lx, ly, null);
                }
                case LOOK -> EditorCameraManager.handleLook(lx * 1.5, ly * 1.5);
                case PAN -> EditorCameraManager.handlePan(st.mousePanInvert ? dx : -dx, st.mousePanInvert ? -dy : dy);
                case DOLLY -> EditorCameraManager.handleDolly(st.mouseDollyInvert ? dy : -dy);
                default -> { }
            }
        } else {
            switch (action) {
                case LOOK -> cameraController.handleRotation(client, stateManager.lastMouseX + lx, stateManager.lastMouseY + ly);
                case PAN -> cameraController.handlePan(client, st.mousePanInvert ? -dx : dx, st.mousePanInvert ? -dy : dy);
                case DOLLY -> cameraController.handleDolly(client, st.mouseDollyInvert ? -dy : dy);
                default -> { }
            }
        }
        stateManager.lastMouseX = x;
        stateManager.lastMouseY = y;
    }

    private static Vec3d resolveOrbitPivot() {
        BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            return Vec3d.ofCenter(hit.getBlockPos());
        }
        EditorState st = EditorState.get();
        if (st.selectionPos1 != null && st.selectionPos2 != null) {
            return new Vec3d(
                (st.selectionPos1.getX() + st.selectionPos2.getX()) * 0.5 + 0.5,
                (st.selectionPos1.getY() + st.selectionPos2.getY()) * 0.5 + 0.5,
                (st.selectionPos1.getZ() + st.selectionPos2.getZ()) * 0.5 + 0.5
            );
        }
        return EditorCameraManager.position().add(EditorCameraManager.forward().multiply(12.0));
    }

    private static boolean panelRefreshQueued;

    /**
     * The tool panel built again with the radius Ctrl+wheel set, once for a burst of wheel ticks (its slider kept the
     * value it was built with, so it showed one radius and the tool used another).
     */
    private static void refreshPanelSoon() {
        // ImGui renders live EditorState values every frame.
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
            int chord = ViewportBindings.chord(3, Screen.hasShiftDown(), Screen.hasControlDown(), Screen.hasAltDown());
            boolean zoom = ViewportBindings.get(est.mouseScheme, est.viewportBindings, ViewportBindings.Action.ZOOM) == chord;
            boolean radiusWheel = ViewportBindings.get(est.mouseScheme, est.viewportBindings, ViewportBindings.Action.BRUSH_RADIUS) == chord;
            boolean strengthWheel = ViewportBindings.get(est.mouseScheme, est.viewportBindings, ViewportBindings.Action.BRUSH_STRENGTH) == chord;
            if (!zoom && radiusWheel && ("left_brush".equals(est.activeTool) || "shape".equals(est.activeTool))) {
                int delta = vertical > 0 ? 1 : -1;
                if ("left_brush".equals(est.activeTool)) {
                    est.brushRadius = Math.clamp(est.brushRadius + delta, 1, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.brushRadius());
                    BrushToolLogic.reconfigureBrush(est);
                } else {
                    est.shapePreviewRadius = Math.clamp(est.shapePreviewRadius + delta, 1, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.shapeRadius());
                }
                refreshPanelSoon();
                return true;
            }
            if (!zoom && strengthWheel && "left_brush".equals(est.activeTool)) {
                float delta = (vertical > 0) ? 0.5f : -0.5f;
                SculptModeHandler.setStrength(SculptModeHandler.getStrength() + delta);
                if (client != null && client.player != null) {
                    String str = String.format(java.util.Locale.ROOT, "%.1f", SculptModeHandler.getStrength());
                    client.player.sendMessage(GuiText.tr("gui.sculpt.hud_status", est.brushRadius, str), true);
                }
                refreshPanelSoon();
                return true;
            }
            if (EditorCameraManager.isActive()) {
                if (zoom) {
                    EditorCameraManager.handleDolly(vertical * 12.0);
                } else {
                    EditorCameraManager.handleScrollSpeed(vertical, client);
                }
                return true;
            }
            if (zoom || (est.viewportBindings == null && "minecraft".equals(est.mouseScheme) && chord == 3)) {
                cameraController.handleDolly(client, -vertical);
            }
            return true;
        }
        return false;
    }
}
