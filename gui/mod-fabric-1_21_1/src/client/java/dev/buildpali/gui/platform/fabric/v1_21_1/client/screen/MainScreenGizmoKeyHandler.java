package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;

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
            // 0.5 -> 1 -> 2 -> 4 -> 0.5 (it went 1, 0.5, 2, 4); the stored index means 0 = 1, 1 = 0.5, 2 = 2, 3 = 4
            int[] order = {1, 0, 2, 3};
            int at = 0;
            for (int i = 0; i < order.length; i++) if (order[i] == s.selectedGridSnap) at = i;
            s.selectedGridSnap = order[(at + 1) % order.length];
            EditorConfigPersistenceManager.autoSaveSettings();
            String[] sizes = {"1", "0.5", "2", "4"};
            s.showToast(Text.translatable("gui.gizmo.toast.grid_snap",
                Text.translatable("gui.gizmo.snap.blocks", sizes[s.selectedGridSnap])).getString(), false);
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
