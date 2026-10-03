package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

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

    private SelectionGrabHandler() {}

    public static void tick() {
        if (isGrabbing()) return;
        EditorState f = EditorState.get();
        if (!f.hasSelection || f.selectionPos1 == null || f.selectionPos2 == null) {
            hoveredFace = Face.NONE;
            hoveredAxis = Axis.NONE;
            return;
        }

        hoveredFace = SelectionGrabRayHelper.detectNearestFace(f.selectionPos1, f.selectionPos2);
        hoveredAxis = SelectionGrabRayHelper.detectNearestAxis(f.selectionPos1, f.selectionPos2);
    }

    public static boolean startGrab(double mouseX, double mouseY) {
        if (hoveredFace == Face.NONE) return false;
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
        f.showToast((bt.isEmpty() ? "§d⬚ §fObject Grab: §e" : "§d⬚ §f" + bt + ": §e")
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
        EditorState.get().showToast(Text.translatable("gui.grab.cancelled_toast").getString(), false);
    }

    private static void resetAllState() {
        grabbedFace = Face.NONE;
        grabbedAxis = Axis.NONE;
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

    /** The rotate tool's turn during a drag (0 when not rotating). */
    public static int builderRotateDegrees() {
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
        if (java.util.Set.of("move", "clone", "stack", "rotate", "flip", "extrude").contains(tool)) {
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

    public static int[] builderCloneOffset() {
        return SelectionGrabDragController.builderCloneOffset(grabbedAxis);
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
        SelectionGrabDragController.onMouseMove(dx, dy, grabbedFace, grabbedAxis);
    }
}
