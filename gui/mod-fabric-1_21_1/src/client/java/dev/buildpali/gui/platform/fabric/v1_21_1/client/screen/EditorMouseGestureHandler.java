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
        boolean isPointOverUiOverlay(double mx, double my);
        boolean isPointOverFloatingUi(double mx, double my);
        boolean isPointInOverlay(EditorScreenId id, double x, double y);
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
        if (button == 0 && lastLayout != null && !host.isPointOverFloatingUi(mouseX, mouseY)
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
                && !host.isPointInOverlay(windowManager.activePopup(), mouseX, mouseY)) {
            windowManager.closePopup();
            consumeNextPopupOutsideClick = true;
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            ImGuiInputBridge.onMouseButton(button, true);
            return true;
        }

        if (host.isPointOverUiOverlay(mouseX, mouseY)) {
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
        if (host.isPointOverUiOverlay(mouseX, mouseY)) {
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
