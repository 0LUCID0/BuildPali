package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.common.camera.ViewportBindings;
import dev.buildpali.gui.common.camera.ViewportBindings.Action;
import dev.buildpali.gui.common.layout.ViewportBounds;
import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiInputBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.SliderRest;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.BlockEyedropper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState.CloseKeyMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.minecraft.client.MinecraftClient;

import java.util.List;

/**
 * Owns mouse gesture state for dock splitters, popup-outside clicks, viewport camera orbits, tool clicks, and picking.
 */
final class EditorMouseGestureHandler {

    private boolean draggingLeftSplitter = false;
    private boolean draggingRightSplitter = false;
    private Action viewportGesture;
    private boolean pickOnRelease;
    private boolean movedDuringGesture;
    private double pressX, pressY;
    private int viewportButton = -1;
    private boolean viewportMouseCaptured = false;
    private boolean consumeNextPopupOutsideClick = false;

    interface Host {
        boolean shouldShowOnboarding(EditorState st);
        float[] lastVpSelBarRect();
        List<ImGuiLayoutState.Rect> floatingBlockRects();
        boolean isTextInputActive();
        boolean imguiAnyPopupOpen();
        void close();
        void setLeftDockWidth(int width);
        void setRightDockWidth(int width);
        ViewportBounds viewportBounds();
        ImGuiLayoutState.LayoutFrame lastLayout();
        ImGuiWindowManager windowManager();
        ImGuiOverlayPanels overlayPanels();
        GuiStateManager guiStateManager();
        GuiInputDispatcher inputDispatcher();
        MinecraftClient client();
        int width();
        int height();
        boolean hasShiftDown();
        boolean hasControlDown();
        boolean hasAltDown();
    }

    boolean isPointOverUiOverlay(double mx, double my, Host host) {
        return isPointOverFloatingUi(mx, my, host) || !host.viewportBounds().contains(mx, my);
    }

    boolean isPointOverFloatingUi(double mx, double my, Host host) {
        ImGuiOverlayPanels overlayPanels = host.overlayPanels();
        ImGuiWindowManager windowManager = host.windowManager();
        if (overlayPanels.editingWorkspace || windowManager.activeModal() != null || host.shouldShowOnboarding(EditorState.get())) {
            return true;
        }
        if (windowManager.activePopup() != null && isPointInOverlay(windowManager.activePopup(), mx, my, windowManager)) {
            return true;
        }
        for (EditorUiSurface.RegionSnapshot snap : windowManager.overlaySnapshots()) {
            if (snap.visible() && mx >= snap.x() && mx < snap.x() + snap.width()
                && my >= snap.y() && my < snap.y() + snap.height()) {
                return true;
            }
        }
        EditorUiSurface.RegionSnapshot tut = overlayPanels.lastTutorialSnapshot();
        if (tut != null && tut.visible() && mx >= tut.x() && mx < tut.x() + tut.width()
            && my >= tut.y() && my < tut.y() + tut.height()) {
            return true;
        }
        float[] vpSel = host.lastVpSelBarRect();
        if (vpSel != null && mx >= vpSel[0] && mx < vpSel[0] + vpSel[2]
            && my >= vpSel[1] && my < vpSel[1] + vpSel[3]) {
            return true;
        }
        List<ImGuiLayoutState.Rect> floating = host.floatingBlockRects();
        if (floating != null) {
            for (var rect : floating) if (rect.contains(mx, my)) return true;
        }
        return host.imguiAnyPopupOpen();
    }

    private static boolean isPointInOverlay(EditorScreenId id, double x, double y, ImGuiWindowManager windowManager) {
        for (EditorUiSurface.RegionSnapshot snap : windowManager.overlaySnapshots()) {
            if (snap.id().endsWith(id.id)) {
                return x >= snap.x() && x < snap.x() + snap.width() && y >= snap.y() && y < snap.y() + snap.height();
            }
        }
        return false;
    }

    void resetCapture() {
        viewportMouseCaptured = false;
    }

    boolean isDraggingSplitter() {
        return draggingLeftSplitter || draggingRightSplitter;
    }

    boolean mouseClicked(double mouseX, double mouseY, int button, Host host) {
        if (EditorState.get().closeKeyMode == CloseKeyMode.OPEN && GuiEventHandler.matchesOpenMouse(button)
                && !host.overlayPanels().isCapturingKeybind() && !host.isTextInputActive()) {
            host.close();
            return true;
        }
        HeldKeys.onMouseButton();

        ImGuiLayoutState.LayoutFrame lastLayout = host.lastLayout();
        if (button == 0 && lastLayout != null && !isPointOverFloatingUi(mouseX, mouseY, host)
                && mouseY >= lastLayout.leftDock().y()
                && mouseY < lastLayout.leftDock().y() + lastLayout.leftDock().height()) {
            int lx = lastLayout.leftDock().x() + lastLayout.leftDock().width();
            int rx = lastLayout.rightDock().x();
            if (lastLayout.leftDock().width() > 0 && Math.abs(mouseX - lx) <= 4) {
                draggingLeftSplitter = true;
                ImGuiInputBridge.onMouseMove(mouseX, mouseY);
                return true;
            }
            if (lastLayout.rightDock().width() > 0 && Math.abs(mouseX - rx) <= 4) {
                draggingRightSplitter = true;
                ImGuiInputBridge.onMouseMove(mouseX, mouseY);
                return true;
            }
        }

        ImGuiWindowManager windowManager = host.windowManager();
        // a list opened from inside the popup may reach past its edge: a click there is not one outside
        if (windowManager.activePopup() != null && !host.imguiAnyPopupOpen()
                && !isPointInOverlay(windowManager.activePopup(), mouseX, mouseY, windowManager)) {
            windowManager.closePopup();
            consumeNextPopupOutsideClick = true;
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            ImGuiInputBridge.onMouseButton(button, true);
            return true;
        }

        if (isPointOverUiOverlay(mouseX, mouseY, host)) {
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            ImGuiInputBridge.onMouseButton(button, true);
            return true;
        }

        if (viewportMouseCaptured) return true;
        viewportMouseCaptured = true;
        viewportButton = button;
        pressX = mouseX;
        pressY = mouseY;
        movedDuringGesture = false;
        EditorState st = EditorState.get();
        int chord = ViewportBindings.chord(button, host.hasShiftDown(), host.hasControlDown(), host.hasAltDown());
        viewportGesture = button < 3 ? ViewportBindings.drag(st.controlScheme, st.viewportBindings, chord) : null;
        pickOnRelease = button < 3 && ViewportBindings.get(st.controlScheme, st.viewportBindings, Action.PICK) == chord;
        GuiStateManager guiStateManager = host.guiStateManager();
        if (guiStateManager != null) {
            guiStateManager.lastMouseX = mouseX;
            guiStateManager.lastMouseY = mouseY;
        }
        ViewportRaycastManager.update(host.client(), mouseX, mouseY, host.width(), host.height(), host.viewportBounds());
        // whichever button the tool is on, the left one takes hold of a handle and puts it down, the right one lets it go
        boolean grabbing = EntityGizmoController.isGrabbing() || SelectionGrabHandler.isGrabbing();
        if (button == 0 && (grabbing || EntityGizmoController.getHoveredHit() != null || SelectionGrabHandler.onHandle())) {
            viewportGesture = Action.USE;
        } else if (button == 1 && grabbing) {
            viewportGesture = null;
        }
        GuiInputDispatcher inputDispatcher = host.inputDispatcher();
        if (inputDispatcher != null) {
            if (viewportGesture == Action.USE) inputDispatcher.handleMouseClick(mouseX, mouseY, 0, List.of());
            else if (button == 1 && grabbing) inputDispatcher.handleMouseClick(mouseX, mouseY, 1, List.of());
        }
        return true;
    }

    Boolean mouseDragged(double mouseX, double mouseY, int button, Host host) {
        ImGuiLayoutState.LayoutFrame lastLayout = host.lastLayout();
        if (draggingLeftSplitter && lastLayout != null) {
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            host.setLeftDockWidth((int) Math.round(SliderRest.rest(mouseX - lastLayout.leftRail().width(),
                ImGuiLayoutState.DEFAULT_LEFT_WIDTH)));
            return true;
        }
        if (draggingRightSplitter && lastLayout != null) {
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            host.setRightDockWidth((int) Math.round(SliderRest.rest(lastLayout.rightRail().x() - mouseX,
                ImGuiLayoutState.DEFAULT_RIGHT_WIDTH)));
            return true;
        }
        if (consumeNextPopupOutsideClick) {
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            return true;
        }
        GuiInputDispatcher inputDispatcher = host.inputDispatcher();
        if (viewportMouseCaptured) {
            if (button != viewportButton || inputDispatcher == null) return true;
            if (Math.hypot(mouseX - pressX, mouseY - pressY) >= 3) movedDuringGesture = true;
            if (pickOnRelease && !movedDuringGesture) return true;
            if (viewportGesture == Action.USE) {
                inputDispatcher.handleMouseDrag(mouseX, mouseY, 0, List.of());
            } else if (viewportGesture != null) {
                inputDispatcher.dragCamera(viewportGesture, mouseX, mouseY);
            }
            return true;
        }
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        if (ImGuiInputBridge.wantsCaptureMouse()) {
            return true;
        }
        return null;
    }

    Boolean mouseReleased(double mouseX, double mouseY, int button, Host host) {
        if (button == 0 && (draggingLeftSplitter || draggingRightSplitter)) {
            draggingLeftSplitter = false;
            draggingRightSplitter = false;
            return true;
        }
        GuiInputDispatcher inputDispatcher = host.inputDispatcher();
        MinecraftClient client = host.client();
        if (viewportMouseCaptured) {
            if (button != viewportButton) {
                ImGuiInputBridge.onMouseButton(button, false);
                return true;
            }
            viewportMouseCaptured = false;
            EditorCameraManager.endOrbit();
            if (viewportGesture == Action.USE && inputDispatcher != null) {
                inputDispatcher.handleMouseRelease(mouseX, mouseY, 0, List.of());
            } else if (pickOnRelease && !movedDuringGesture && Math.hypot(mouseX - pressX, mouseY - pressY) < 3
                    && client != null && client.world != null) {
                ViewportRaycastManager.update(client, mouseX, mouseY, host.width(), host.height(), host.viewportBounds());
                var pos = ViewportRaycastManager.getTargetBlockPos();
                if (pos != null) BlockEyedropper.pick(client, pos);
            } else if (button == 0 && viewportGesture == Action.LOOK && !movedDuringGesture && inputDispatcher != null
                    && (EditorState.get().activeTool == null || EditorState.get().activeTool.isBlank())) {
                // a click of the look button with no tool in hand picks what is under it
                inputDispatcher.handleMouseClick(mouseX, mouseY, 0, List.of());
                inputDispatcher.handleMouseRelease(mouseX, mouseY, 0, List.of());
            }
            return true;
        }
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        ImGuiInputBridge.onMouseButton(button, false);
        if (consumeNextPopupOutsideClick) {
            consumeNextPopupOutsideClick = false;
            return true;
        }
        return null;
    }

    Boolean mouseScrolled(double mouseX, double mouseY, double hAmount, double vAmount, Host host) {
        if (isPointOverUiOverlay(mouseX, mouseY, host)) {
            ImGuiInputBridge.onMouseScroll(hAmount, vAmount);
            return true;
        }
        GuiInputDispatcher inputDispatcher = host.inputDispatcher();
        if (inputDispatcher != null) {
            return inputDispatcher.handleMouseScroll(mouseX, mouseY, vAmount, List.of());
        }
        return null;
    }
}
