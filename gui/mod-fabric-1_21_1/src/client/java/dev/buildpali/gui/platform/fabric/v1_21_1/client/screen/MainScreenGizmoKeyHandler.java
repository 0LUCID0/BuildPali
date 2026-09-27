package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionOverlapPolicyManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.AiChatView;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Handles Blender-style gizmo shortcuts (G, E, X, Y, Z), axis constraints, and snapping shortcuts.
 */
public class MainScreenGizmoKeyHandler {

    private final BuildPaliOwoMainScreen screen;
    private final BuildPaliModalCoordinator modalCoordinator;
    private final MainScreenInputCoordinator coordinator;

    public MainScreenGizmoKeyHandler(BuildPaliOwoMainScreen screen,
                                     BuildPaliModalCoordinator modalCoordinator,
                                     MainScreenInputCoordinator coordinator) {
        this.screen = screen;
        this.modalCoordinator = modalCoordinator;
        this.coordinator = coordinator;
    }

    public boolean handleGizmoShortcut(int keyCode, int modifiers) {
        if (coordinator.textInputFocused() || AiChatView.isChatInputFocused() || modalCoordinator.isAnyModalOpen()) {
            return false;
        }

        // Ctrl+G: Cycle grid snap
        if (keyCode == GLFW.GLFW_KEY_G && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            EditorState s = EditorState.get();
            s.selectedGridSnap = (s.selectedGridSnap + 1) % 4;
            EditorConfigPersistenceManager.autoSaveSettings();
            String[] snapLabels = new String[] { "1.0 Block", "0.5 Block", "2.0 Blocks", "4.0 Blocks" };
            s.showToast(Text.translatable("gui.gizmo.toast.grid_snap", snapLabels[s.selectedGridSnap]).getString(), false);
            return true;
        }

        // Ctrl+O: Cycle overlap policy
        if (keyCode == GLFW.GLFW_KEY_O && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            EditorState s = EditorState.get();
            var nextPolicy = SelectionOverlapPolicyManager.next(s.overlapResolutionPolicy);
            SelectionOverlapPolicyManager.persist(nextPolicy);
            s.showToast(Text.translatable("gui.gizmo.toast.overlap_policy", SelectionOverlapPolicyManager.label(nextPolicy)).getString(), false);
            return true;
        }

        // ── 3D Viewport Gizmo Shortcuts (Blender-style G, E, X/Y/Z) ──
        if (SelectionGrabHandler.isGrabbing()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
                SelectionGrabHandler.endGrab();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_X && (modifiers == 0 || (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
                SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.X);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_Y && (modifiers == 0 || (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
                SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.Y);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_Z && (modifiers == 0 || (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
                SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.Z);
                return true;
            }
        }

        boolean inViewportZone = (screen.getActivePanelZone() == PanelZone.VIEWPORT)
                || ViewportRaycastManager.isCursorInViewport();

        if (inViewportZone) {
            if (keyCode == GLFW.GLFW_KEY_G && (modifiers == 0 || (modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
                if (SelectionGrabHandler.isGrabbing()) {
                    SelectionGrabHandler.endGrab();
                } else {
                    SelectionGrabHandler.startGrabFromKeyboard(false);
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_E && modifiers == 0) {
                if (SelectionGrabHandler.isGrabbing()) {
                    SelectionGrabHandler.endGrab();
                } else {
                    SelectionGrabHandler.startGrabFromKeyboard(true);
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_X && modifiers == 0) {
                SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.X);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_Y && modifiers == 0) {
                SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.Y);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_Z && modifiers == 0) {
                SelectionGrabHandler.setAxisConstraint(SelectionGrabHandler.Axis.Z);
                return true;
            }
        }

        return false;
    }
}
