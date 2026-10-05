package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Direction;
import org.lwjgl.glfw.GLFW;
import dev.buildpali.gui.integration.GuiEditorPackets;

/**
 * Runs the editor keymap (Settings > Keybindings): Ctrl+Z / Ctrl+Y, R / Shift+R,
 * F, Ctrl+D, Ctrl+C / Ctrl+X / Ctrl+V. The keymap was only ever shown and rebound in the settings panel;
 * nothing inside the editor acted on it, so these keys did nothing there.
 */
public final class EditorKeyActions {

    private EditorKeyActions() {}

    /** Id of the editor-scope keymap entry this press matches, or null. */
    public static String match(int keyCode, int modifiers) {
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        for (BuildPaliKeybindingManager.KeyEntry e
                : BuildPaliKeybindingManager.get().getEntriesByScope(BuildPaliKeybindingManager.KeyScope.EDITOR)) {
            if (e.keyCode == keyCode && e.useCtrl == ctrl && e.useShift == shift && e.useAlt == alt) {
                return e.id;
            }
        }
        return null;
    }

    /** @return true if {@code id} is an action this runs (and it ran) */
    public static boolean run(String id) {
        switch (id) {
            case "undo":
                ClipboardCommandHelper.sendUndoCommand();
                return true;
            case "redo":
            case "redo_alt":
                ClipboardCommandHelper.sendRedoCommand();
                return true;
            case "rotate":
                ClipboardCommandHelper.sendRotateCommand(90);        // the clipboard, as the paste preview shows
                return true;
            case "rotate_rev":
                ClipboardCommandHelper.sendRotateCommand(270);
                return true;
            case "flip":
                // the cursor on a gizmo arrow or ring: the selection's blocks about that axis; else the clipboard
                if (dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.onHandle()) {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.flip(null);
                    return true;
                }
                ClipboardCommandHelper.sendFlipCommand(sidewaysAxis());
                return true;
            case "deselect":
                SelectionCommandHelper.sendClearSelectionCommand();
                return true;
            case "copy":
                ClipboardCommandHelper.sendCopyCommandWithTracking();
                return true;
            case "cut":
                GuiEditorPackets.op("cut");
                return true;
            case "paste":
                ClipboardCommandHelper.sendPasteCommand();          // at the preview, like the button
                return true;
            case "noclip":
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState.setNoClip(
                    !dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState.noClip);
                return true;
            case "pivot_focus":
                return focusSelection();
            default:
                return false;
        }
    }

    /** Left-right as the viewer sees it: looking along Z mirrors X, and vice versa. */
    /** The free camera framing the selection: backed off along the way it looks until the box fits, orbiting its centre. */
    private static boolean focusSelection() {
        var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
        if (!st.hasSelection || st.selectionPos1 == null || st.selectionPos2 == null) {
            st.showToast(net.minecraft.text.Text.translatable("gui.grab.no_selection").getString(), true);
            return true;
        }
        var a = st.selectionPos1;
        var b = st.selectionPos2;
        net.minecraft.util.math.Vec3d centre = new net.minecraft.util.math.Vec3d(
            (Math.min(a.getX(), b.getX()) + Math.max(a.getX(), b.getX()) + 1) / 2.0,
            (Math.min(a.getY(), b.getY()) + Math.max(a.getY(), b.getY()) + 1) / 2.0,
            (Math.min(a.getZ(), b.getZ()) + Math.max(a.getZ(), b.getZ()) + 1) / 2.0);
        double size = Math.max(Math.abs(a.getX() - b.getX()), Math.max(Math.abs(a.getY() - b.getY()), Math.abs(a.getZ() - b.getZ()))) + 1;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.focusOn(
            net.minecraft.client.MinecraftClient.getInstance(), centre, size);
        return true;
    }

    private static String sidewaysAxis() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Direction facing = mc != null && mc.gameRenderer != null
            ? Direction.fromRotation(mc.gameRenderer.getCamera().getYaw()) : Direction.NORTH;
        return facing.getAxis() == Direction.Axis.Z ? "x" : "z";
    }
}
