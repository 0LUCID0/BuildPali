package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Runs the editor's viewport keys (Settings > Keybindings) once text input has had its turn, so each key does one thing
 * whichever screen hosts the editor.
 *
 * <p>Parts:
 * <ul>
 *   <li>{@link #handle}: the order keys are tried in (camera, grab in progress, keymap actions)</li>
 *   <li>keymap actions: undo/redo, clipboard, rotate, flip, deselect, framing, grid snap</li>
 *   <li>gizmo keys: grab, extrude, axis lock, and the keys that end a grab</li>
 * </ul>
 */
public final class EditorKeyActions {

    private EditorKeyActions() {}

    /** Snap sizes in the order Ctrl+G walks them (stored index: 0 = 1, 1 = 0.5, 2 = 2, 3 = 4). */
    private static final int[] SNAP_ORDER = {1, 0, 2, 3};
    private static final String[] SNAP_SIZES = {"1", "0.5", "2", "4"};

    /**
     * A key pressed in the editor's viewport with no text field focused.
     *
     * @return true if it was one of the editor's keys (and it ran)
     */
    public static boolean handle(int keyCode, int scanCode, int modifiers) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var keys = BuildPaliKeybindingManager.get();
        if (dev.buildpali.gui.fabric.GuiEventHandler.matchesEditorCameraKey(keyCode, scanCode)) {
            EditorCameraManager.toggle(mc);
            return true;
        }
        if (EditorCameraManager.isActive()) {
            if (keys.matches("camera_teleport", keyCode, modifiers)) {
                EditorCameraManager.teleportPlayerToCamera(mc);
                return true;
            }
            if (keys.matches("camera_return", keyCode, modifiers)) {
                EditorCameraManager.returnCameraToPlayer(mc);
                return true;
            }
        }
        if (SelectionGrabHandler.isGrabbing()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
                SelectionGrabHandler.endGrab();
                return true;
            }
            SelectionGrabHandler.Axis axis = axisFor(keys, keyCode, modifiers, true);
            if (axis != null) {
                SelectionGrabHandler.setAxisConstraint(axis);
                return true;
            }
        }
        String id = match(keyCode, modifiers);
        return id != null && run(id);
    }

    /** Id of the editor-scope keymap entry this press matches, or null. */
    public static String match(int keyCode, int modifiers) {
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        for (BuildPaliKeybindingManager.KeyEntry e
                : BuildPaliKeybindingManager.get().getEntriesByScope(BuildPaliKeybindingManager.KeyScope.EDITOR)) {
            if (e.matchesCombo(ctrl, shift, alt, keyCode)) {
                return e.id;
            }
        }
        return null;
    }

    /** @return true if {@code id} is an action this runs (and it ran) */
    public static boolean run(String id) {
        switch (id) {
            case "undo":
                GuiEditorPackets.op("undo");
                return true;
            case "redo":
                GuiEditorPackets.op("redo");
                return true;
            case "rotate":
            case "rotate_rev":
                boolean reverse = "rotate_rev".equals(id);
                if (EntityGizmoController.hasSelection()) {
                    EntityGizmoController.rotateSelected(reverse ? -90.0 : 90.0);
                } else {
                    GuiEditorPackets.op("rotate", reverse ? -90 : 90);
                }
                return true;
            case "flip":
                // the cursor on a gizmo arrow or ring: the selection's blocks about that axis; else the clipboard
                if (SelectionGrabHandler.onHandle()) {
                    SelectionGrabHandler.flip(null);
                } else {
                    GuiEditorPackets.op("flip");
                }
                return true;
            case "deselect":
                SelectionCommandHelper.sendClearSelectionCommand();
                return true;
            case "copy":
                ClipboardCommandHelper.sendCopyCommandWithTracking();
                return true;
            case "cut":
                ClipboardCommandHelper.sendCutCommand();
                return true;
            case "paste":
                EditorState.get().armPastePlacement();
                BlockPos anchor = GhostBlockRenderer.pasteAnchor();
                if (anchor != null) GuiEditorPackets.pasteAt(anchor);
                return true;
            case "pivot_focus":
                return focusSelection();
            case "grid_snap":
                cycleGridSnap();
                return true;
            case "gizmo_grab":
            case "gizmo_extrude":
                if (!ViewportRaycastManager.isCursorInViewport()) return false;
                if (SelectionGrabHandler.isGrabbing()) SelectionGrabHandler.endGrab();
                else SelectionGrabHandler.startGrabFromKeyboard("gizmo_extrude".equals(id));
                return true;
            case "gizmo_axis_x":
            case "gizmo_axis_y":
            case "gizmo_axis_z":
                if (!ViewportRaycastManager.isCursorInViewport()) return false;
                SelectionGrabHandler.setAxisConstraint(switch (id) {
                    case "gizmo_axis_x" -> SelectionGrabHandler.Axis.X;
                    case "gizmo_axis_y" -> SelectionGrabHandler.Axis.Y;
                    default -> SelectionGrabHandler.Axis.Z;
                });
                return true;
            case "tool_select_box": {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.activateBoxSelectTool();
                return true;
            }
            case "tool_select_magic": {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.activateMagicSelectTool();
                return true;
            }
            case "tool_select_freehand": {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.activateFreehandSelectTool();
                return true;
            }
            case "tool_select_lasso": {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.activateLassoTool();
                return true;
            }
            case "tool_select_ruler": {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.activateRulerTool();
                return true;
            }
            case "tool_shape":
                QuickToolRegistry.toggle("quick.tool.shape", EditorState.get());
                return true;
            case "tool_line":
                QuickToolRegistry.toggle("quick.tool.line", EditorState.get());
                return true;
            case "tool_brush_sculpt":
                QuickToolRegistry.toggle("quick.brush.sculpt", EditorState.get());
                return true;
            case "tool_brush_terrain":
                QuickToolRegistry.toggle("quick.brush.terrain", EditorState.get());
                return true;
            case "tool_brush_paint":
                QuickToolRegistry.toggle("quick.brush.paint", EditorState.get());
                return true;
            case "tool_brush_scatter":
                QuickToolRegistry.toggle("quick.brush.scatter", EditorState.get());
                return true;
            case "tool_biome":
                QuickToolRegistry.toggle("quick.tool.biome", EditorState.get());
                return true;
            default:
                return false;
        }
    }

    /** The axis a key locks a grab to: its keymap entry, or (during a grab) Shift with the axis letter. */
    private static SelectionGrabHandler.Axis axisFor(BuildPaliKeybindingManager keys, int keyCode, int modifiers, boolean grabbing) {
        boolean shift = grabbing && (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        if (keys.matches("gizmo_axis_x", keyCode, modifiers) || (shift && keyCode == GLFW.GLFW_KEY_X)) return SelectionGrabHandler.Axis.X;
        if (keys.matches("gizmo_axis_y", keyCode, modifiers) || (shift && keyCode == GLFW.GLFW_KEY_Y)) return SelectionGrabHandler.Axis.Y;
        if (keys.matches("gizmo_axis_z", keyCode, modifiers) || (shift && keyCode == GLFW.GLFW_KEY_Z)) return SelectionGrabHandler.Axis.Z;
        return null;
    }

    /** Grid snap 0.5 -> 1 -> 2 -> 4 -> 0.5, saved and shown in a toast. */
    private static void cycleGridSnap() {
        EditorState s = EditorState.get();
        int at = 0;
        for (int i = 0; i < SNAP_ORDER.length; i++) if (SNAP_ORDER[i] == s.selectedGridSnap) at = i;
        s.selectedGridSnap = SNAP_ORDER[(at + 1) % SNAP_ORDER.length];
        EditorConfigPersistenceManager.autoSaveSettings();
        s.showToast(Text.translatable("gui.gizmo.toast.grid_snap",
            Text.translatable("gui.gizmo.snap.blocks", SNAP_SIZES[s.selectedGridSnap])).getString(), false);
    }

    /** The free camera framing the selection: backed off along the way it looks until the box fits, orbiting its centre. */
    private static boolean focusSelection() {
        var st = EditorState.get();
        if (!st.hasSelection || st.selectionPos1 == null || st.selectionPos2 == null) {
            st.showToast(Text.translatable("gui.grab.no_selection").getString(), true);
            return true;
        }
        var a = st.selectionPos1;
        var b = st.selectionPos2;
        Vec3d centre = new Vec3d(
            (Math.min(a.getX(), b.getX()) + Math.max(a.getX(), b.getX()) + 1) / 2.0,
            (Math.min(a.getY(), b.getY()) + Math.max(a.getY(), b.getY()) + 1) / 2.0,
            (Math.min(a.getZ(), b.getZ()) + Math.max(a.getZ(), b.getZ()) + 1) / 2.0);
        double size = Math.max(Math.abs(a.getX() - b.getX()), Math.max(Math.abs(a.getY() - b.getY()), Math.abs(a.getZ() - b.getZ()))) + 1;
        EditorCameraManager.focusOn(MinecraftClient.getInstance(), centre, size);
        return true;
    }
}
