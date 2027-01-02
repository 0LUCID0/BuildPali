package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/**
 * 선택 박스 Grab 시스템.
 * - 기본 G: Face 핸들(확장/축소)
 * - Shift+G: Object 축 이동(선택 집합 이동)
 */
public final class SelectionGrabHandler {

    public enum Face {
        NONE,
        X_MIN, X_MAX,
        Y_MIN, Y_MAX,
        Z_MIN, Z_MAX;

        public Vec3d normal() {
            return switch (this) {
                case X_MIN -> new Vec3d(-1, 0, 0);
                case X_MAX -> new Vec3d(1, 0, 0);
                case Y_MIN -> new Vec3d(0, -1, 0);
                case Y_MAX -> new Vec3d(0, 1, 0);
                case Z_MIN -> new Vec3d(0, 0, -1);
                case Z_MAX -> new Vec3d(0, 0, 1);
                default -> Vec3d.ZERO;
            };
        }

        public String expandDir() {
            return switch (this) {
                case X_MIN -> "west";
                case X_MAX -> "east";
                case Y_MIN -> "down";
                case Y_MAX -> "up";
                case Z_MIN -> "north";
                case Z_MAX -> "south";
                default -> "up";
            };
        }
    }

    public enum Axis {
        NONE, X, Y, Z
    }

    private static Face hoveredFace = Face.NONE;
    private static Face grabbedFace = Face.NONE;
    private static Axis hoveredAxis = Axis.NONE;
    private static Axis grabbedAxis = Axis.NONE;
    /** A rotation ring under the mouse, or grabbed (the rotate tool shows rings in place of the axis arrows). */
    private static Axis hoveredRing = Axis.NONE;
    private static boolean ringGrab;

    private SelectionGrabHandler() {}

    public static void tick() {
        if (isGrabbing()) return;
        EditorState f = EditorState.get();
        hoveredFace = Face.NONE;
        hoveredAxis = Axis.NONE;
        hoveredRing = Axis.NONE;
        if (!f.hasSelection || f.selectionPos1 == null || f.selectionPos2 == null) return;
        if (!handlesActive()) return;
        // the handle the ray meets first, from the same layout the gizmo is drawn with
        Vec3d[] ray = SelectionGrabRayHelper.currentRay();
        if (ray == null) return;
        double reach = ViewportRaycastManager.isCursorInViewport()
            ? InteractionReach.reach()
            : GizmoLayout.REACH_OUTSIDE;   // outside the viewport a selection far off down the ray doesn't take the click
        GizmoLayout.Hit hit = GizmoLayout.of(f.selectionPos1, f.selectionPos2, ray[0]).hit(ray[0], ray[1], ringsShown(), arrowsShown(), reach);
        if (hit == null) return;
        hoveredIndex = hit.axis();
        hoveredSign = hit.sign();
        switch (hit.kind()) {
            case "face" -> hoveredFace = hit.face();
            case "axis" -> hoveredAxis = GizmoLayout.axisOf(hit.axis());
            case "ring" -> hoveredRing = GizmoLayout.axisOf(hit.axis());
            default -> { }
        }
    }

    /**
     * Whether the gizmo shows its rotation rings: with no builder mode picked (round the arrows, a ring dragged turns
     * the selection) and in the rotate mode. The selection tool's gizmo edits the box itself: no rings.
     */
    public static boolean ringsShown() {
        if (!handlesActive()) return false;
        EditorState f = EditorState.get();
        if ("rotate".equals(f.builderTool)) return true;
        return (f.builderTool == null || f.builderTool.isBlank()) && !boxEditing();
    }

    /** Whether the gizmo shows its axis arrows (all but the rotate mode, whose handles are the rings). */
    public static boolean arrowsShown() {
        return handlesActive() && !"rotate".equals(EditorState.get().builderTool);
    }

    /**
     * The tools the gizmo's handles work alongside: none, or the box select tool (its handles edit the box). Magic,
     * freehand, lasso and the ruler press on the blocks inside a selection: a handle there took the press (a second
     * lasso loop drawn over the first selection grabbed its face).
     */
    private static final Set<String> SELECTING_TOOLS = Set.of("region_select");

    /**
     * Whether the gizmo's handles show and take presses: with no tool on or the box tool. A tool that works on blocks
     * (a brush, a shape, click replace...) gets its clicks even where a handle is - click replace needs a selection, so
     * its gizmo was always there, and a press on a block under a ring or an arrow grabbed the handle instead.
     */
    public static boolean handlesActive() {
        String t = EditorState.get().activeTool;
        return (t == null || t.isBlank() || SELECTING_TOOLS.contains(t)) && !shapedSelection();
    }

    /**
     * A shaped selection (sphere, cylinder, their set operations, a lasso...): it shows its shape, so the box's arrows,
     * plates and face handles stay off with the box (the arrows were left standing round the shape).
     */
    public static boolean shapedSelection() {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.shape() != null
            || !dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.faces().isEmpty();
    }

    /** The box select tool on: the gizmo resizes and moves the selection box, not the blocks in it. */
    private static boolean boxEditing() {
        return "region_select".equals(EditorState.get().activeTool);
    }

    /** Set for a harness case: the drag reads Alt as held (stack instead of move). */
    public static boolean testAlt;
    /** Whether this drag's mode was taken from what was dragged (put back to none when it ends). */
    private static boolean modeFromHandle;

    /**
     * With no builder mode picked, what a drag does comes from what is dragged: a face extrudes, an arrow moves the
     * blocks (with Alt held, stacks copies), a ring turns them. The box select tool's gizmo edits the box instead.
     */
    private static void modeFor(String handle) {
        EditorState f = EditorState.get();
        if (f.builderTool != null && !f.builderTool.isBlank()) return;
        if (boxEditing()) return;
        f.builderTool = switch (handle) {
            case "face" -> "extrude";
            case "ring" -> "rotate";
            default -> testAlt || Screen.hasAltDown() ? "stack" : "move";
        };
        modeFromHandle = true;
    }

    /**
     * Flips the selection's blocks about {@code axis} ("x", "y", "z"), or with null the hovered arrow's or ring's axis,
     * else the horizontal axis the camera looks along (the F key).
     */
    public static boolean flip(String axis) {
        EditorState f = EditorState.get();
        if (!f.hasSelection || f.selectionPos1 == null || f.selectionPos2 == null) {
            f.showToast(Text.translatable("gui.grab.no_selection").getString(), false);
            return false;
        }
        if (axis == null) {
            tick();
            Axis a = hoveredAxis != Axis.NONE ? hoveredAxis : hoveredRing;
            if (a != Axis.NONE) axis = SelectionGrabPreviewHelper.axisName(a);
            else {
                Vec3d[] ray = SelectionGrabRayHelper.currentRay();
                axis = ray != null && Math.abs(ray[1].z) > Math.abs(ray[1].x) ? "z" : "x";
            }
        }
        GuiEditorPackets.op("flip_sel", 1, axis);
        f.showToast(GuiText.tr("gui.toast.flip", axis.toUpperCase(Locale.ROOT)).getString(), false);
        return true;
    }

    /** The hovered handle's axis (0 x, 1 y, 2 z) and side (-1, 1; 0 for a ring), as of the last {@link #tick()}. */
    private static int hoveredIndex = 1, hoveredSign = 0;

    /**
     * What the handle under the cursor points along, for its menu: {axis, way} - "x" and "east" for the +X arrow or
     * face; a ring's axis, and the way the camera faces.
     */
    public static String[] handleTarget() {
        String axis = new String[]{"x", "y", "z"}[Math.max(0, Math.min(2, hoveredIndex))];
        String dir;
        if (hoveredSign == 0) {
            var p = MinecraftClient.getInstance().player;
            dir = p == null ? "north" : p.getHorizontalFacing().asString();
        } else {
            int i = Math.max(0, Math.min(2, hoveredIndex));
            dir = dev.buildpali.core.logic.type.Direction.toward(i == 0 ? hoveredSign : 0, i == 1 ? hoveredSign : 0,
                i == 2 ? hoveredSign : 0).word();
        }
        return new String[]{axis, dir};
    }

    /** Whether the cursor is on one of the gizmo's handles (a face, an arrow, a ring) - where its menu opens. */
    public static boolean onHandle() {
        tick();
        return hoveredFace != Face.NONE || hoveredAxis != Axis.NONE || hoveredRing != Axis.NONE;
    }

    public static Axis getHoveredRing() {
        return hoveredRing;
    }

    /** Whether the grab is a ring's. */
    public static boolean isRingGrab() {
        return ringGrab && grabbedAxis != Axis.NONE;
    }

    /** Grabs the hovered rotation ring: dragging along it turns the selection about its axis. */
    public static boolean startRingGrab() {
        EditorState f = EditorState.get();
        if (hoveredRing == Axis.NONE || f.selectionPos1 == null || f.selectionPos2 == null) return false;
        modeFor("ring");
        grabbedAxis = hoveredRing;
        grabbedFace = Face.NONE;
        ringGrab = true;
        SelectionGrabDragController.initObjectPreview(f.selectionPos1, f.selectionPos2);
        Vec3d[] ray = SelectionGrabRayHelper.currentRay();
        double angle = ray == null ? Double.NaN
            : GizmoLayout.of(f.selectionPos1, f.selectionPos2).ringAngle(GizmoLayout.axisIndex(grabbedAxis), ray[0], ray[1]);
        SelectionGrabDragController.beginRing(angle);
        snapshotFor(f.builderTool == null ? "" : f.builderTool);
        f.showToast(SelectionGrabPreviewHelper.axisLabel(grabbedAxis), false);
        return true;
    }

    public static boolean startGrab(double mouseX, double mouseY) {
        if (hoveredFace == Face.NONE) return false;
        modeFor("face");
        grabbedFace = hoveredFace;
        grabbedAxis = Axis.NONE;
        SelectionGrabDragController.clearObjectPreview();
        EditorState fs = EditorState.get();
        if (fs.selectionPos1 != null && fs.selectionPos2 != null) {
            SelectionGrabRayHelper.beginLineDrag(
                    SelectionGrabRayHelper.faceCenter(fs.selectionPos1, fs.selectionPos2, grabbedFace),
                    grabbedFace.normal());
        }
        snapshotFor(fs.builderTool == null ? "" : fs.builderTool);
        EditorState.get().showToast(Text.translatable("gui.grab.face_toast",
                SelectionGrabPreviewHelper.faceLabel(grabbedFace)).getString(), false);
        return true;
    }

    public static boolean startObjectGrab(double mouseX, double mouseY) {
        EditorState f = EditorState.get();
        if (hoveredAxis == Axis.NONE || f.selectionPos1 == null || f.selectionPos2 == null) return false;
        modeFor("axis");
        grabbedAxis = hoveredAxis;
        grabbedFace = Face.NONE;
        SelectionGrabDragController.initObjectPreview(f.selectionPos1, f.selectionPos2);
        SelectionObject3D object = SelectionGrabDragController.getObjectPreview();
        SelectionGrabRayHelper.beginLineDrag(
                new Vec3d(object.centerX(), object.centerY(), object.centerZ()),
                SelectionGrabRayHelper.axisUnit(grabbedAxis));
        SelectionGrabDragController.resetRotateFlip();
        String bt = f.builderTool == null ? "" : f.builderTool;
        snapshotFor(bt);
        f.showToast((bt.isEmpty() ? "Object Grab: " : bt + ": ")
                + SelectionGrabPreviewHelper.axisLabel(grabbedAxis), false);
        return true;
    }

    public static void endGrab() {
        boolean wasGrabbing = isGrabbing();
        SelectionGrabDragController.executeEndGrabPackets(grabbedFace, grabbedAxis);
        if (wasGrabbing) {
            EditorState.get().showToast(Text.translatable("gui.grab.release_toast").getString(), false);
        }
        resetAllState();
    }

    public static void cancelGrab() {
        if (!isGrabbing()) return;
        resetAllState();
        EditorState.get().showToast(Text.translatable("gui.grab.canceled_toast").getString(), false);
    }

    public static void resetAllState() {
        if (modeFromHandle) {
            EditorState.get().builderTool = "";
            modeFromHandle = false;
        }
        grabbedFace = Face.NONE;
        grabbedAxis = Axis.NONE;
        ringGrab = false;
        SelectionGrabDragController.resetDragState();
        SelectionGrabRayHelper.resetLineDrag();
        SelectionGrabCollisionHandler.reset();
    }

    public static void setAxisConstraint(Axis axis) {
        if (axis == null || axis == Axis.NONE) return;
        EditorState f = EditorState.get();
        if (f.selectionPos1 == null || f.selectionPos2 == null) return;

        grabbedAxis = axis;
        grabbedFace = Face.NONE;
        SelectionGrabDragController.initObjectPreview(f.selectionPos1, f.selectionPos2);
        SelectionObject3D object = SelectionGrabDragController.getObjectPreview();
        SelectionGrabRayHelper.beginLineDrag(
                new Vec3d(object.centerX(), object.centerY(), object.centerZ()),
                SelectionGrabRayHelper.axisUnit(grabbedAxis));
        SelectionGrabDragController.resetRotateFlip();
        f.showToast(Text.translatable("gui.grab.axis_locked_toast",
                SelectionGrabPreviewHelper.axisLabel(grabbedAxis)).getString(), false);
    }

    public static boolean startGrabFromKeyboard(boolean extrude) {
        EditorState f = EditorState.get();
        if (!f.hasSelection || f.selectionPos1 == null || f.selectionPos2 == null) {
            f.showToast(Text.translatable("gui.grab.no_selection").getString(), false);
            return false;
        }

        // the keys take a drag's mode as the mouse does: E a face (extrude), G an arrow (move the blocks)
        modeFor(extrude ? "face" : "axis");
        if (extrude) {
            Face targetFace = (hoveredFace != Face.NONE) ? hoveredFace
                    : SelectionGrabRayHelper.detectNearestFace(f.selectionPos1, f.selectionPos2);
            if (targetFace == Face.NONE) {
                targetFace = Face.Y_MAX;
            }
            grabbedFace = targetFace;
            grabbedAxis = Axis.NONE;
            SelectionGrabDragController.clearObjectPreview();
            SelectionGrabRayHelper.beginLineDrag(
                    SelectionGrabRayHelper.faceCenter(f.selectionPos1, f.selectionPos2, grabbedFace),
                    grabbedFace.normal());
            snapshotFor(f.builderTool == null ? "" : f.builderTool);
            f.showToast(Text.translatable("gui.grab.extrude_toast",
                    SelectionGrabPreviewHelper.faceLabel(grabbedFace)).getString(), false);
            return true;
        } else {
            Axis targetAxis = (hoveredAxis != Axis.NONE) ? hoveredAxis
                    : SelectionGrabRayHelper.detectNearestAxis(f.selectionPos1, f.selectionPos2);
            if (targetAxis == Axis.NONE) {
                targetAxis = Axis.X;
            }
            grabbedAxis = targetAxis;
            grabbedFace = Face.NONE;
            SelectionGrabDragController.initObjectPreview(f.selectionPos1, f.selectionPos2);
            SelectionObject3D object = SelectionGrabDragController.getObjectPreview();
            SelectionGrabRayHelper.beginLineDrag(
                    new Vec3d(object.centerX(), object.centerY(), object.centerZ()),
                    SelectionGrabRayHelper.axisUnit(grabbedAxis));
            SelectionGrabDragController.resetRotateFlip();
            snapshotFor(f.builderTool == null ? "" : f.builderTool);
            f.showToast(Text.translatable("gui.grab.move_toast",
                    SelectionGrabPreviewHelper.axisLabel(grabbedAxis)).getString(), false);
            return true;
        }
    }

    /** The rotate tool's turn during a drag, in degrees (0 when not rotating). */
    public static double builderRotateDegrees() {
        return isObjectGrabbing() && "rotate".equals(EditorState.get().builderTool) ? SelectionGrabDragController.builderRotateDegrees() : 0;
    }

    /** Whether a flip drag is armed. */
    public static boolean builderFlipArmed() {
        return isObjectGrabbing() && "flip".equals(EditorState.get().builderTool) && SelectionGrabDragController.builderFlipArmed();
    }

    /** The extrude tool's layers during a face drag (0 when not extruding). */
    public static int builderExtrudeBlocks() {
        return grabbedFace != Face.NONE && "extrude".equals(EditorState.get().builderTool) ? SelectionGrabDragController.builderExtrudeBlocks() : 0;
    }

    /** The builder tools that show the selection's blocks while dragged ask the server for them as the drag starts. */
    private static void snapshotFor(String tool) {
        if (Set.of("move", "clone", "stack", "rotate", "flip", "extrude").contains(tool)) {
            ClipboardGhostStore.setDragBlocks(Map.of(), false);   // those of the selection before are not this one's
            GuiEditorPackets.builderSnapshot();
        }
    }

    public static BlockPos[] builderExtrudePreview() {
        return SelectionGrabDragController.builderExtrudePreview(grabbedFace);
    }

    public static BlockPos[] builderRotatePreview() {
        return SelectionGrabDragController.builderRotatePreview(grabbedAxis);
    }

    public static boolean isGrabbing() {
        return grabbedFace != Face.NONE || grabbedAxis != Axis.NONE;
    }

    public static boolean isObjectGrabbing() {
        return grabbedAxis != Axis.NONE;
    }

    public static int builderStackCount() {
        return SelectionGrabDragController.builderStackCount(grabbedAxis);
    }

    public static int[] builderStackStep() {
        return SelectionGrabDragController.builderStackStep(grabbedAxis);
    }

    public static int[] builderGhostOffset() {
        return SelectionGrabDragController.builderGhostOffset(grabbedAxis);
    }

    public static Face getHoveredFace() {
        return hoveredFace;
    }

    public static Face getGrabbedFace() {
        return grabbedFace;
    }

    public static Axis getHoveredAxis() {
        return hoveredAxis;
    }

    public static Axis getGrabbedAxis() {
        return grabbedAxis;
    }

    public static BlockPos getRenderPos1(EditorState state) {
        return SelectionGrabDragController.getRenderPos1(state, isObjectGrabbing());
    }

    public static BlockPos getRenderPos2(EditorState state) {
        return SelectionGrabDragController.getRenderPos2(state, isObjectGrabbing());
    }

    public static void onMouseMove(double dx, double dy) {
        if (isRingGrab()) {   // the angle the ray is at on the ring's plane, snapped unless Shift is held
            EditorState f = EditorState.get();
            Vec3d[] ray = SelectionGrabRayHelper.currentRay();
            if (ray != null && f.selectionPos1 != null && f.selectionPos2 != null) {
                SelectionGrabDragController.ringMove(GizmoLayout.of(f.selectionPos1, f.selectionPos2)
                    .ringAngle(GizmoLayout.axisIndex(grabbedAxis), ray[0], ray[1]), Screen.hasShiftDown());
            }
            return;
        }
        SelectionGrabDragController.onMouseMove(dx, dy, grabbedFace, grabbedAxis);
    }
}
