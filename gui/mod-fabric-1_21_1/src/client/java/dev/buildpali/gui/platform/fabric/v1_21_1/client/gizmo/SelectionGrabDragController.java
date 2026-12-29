package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Axis;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Face;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import java.util.Locale;

/**
 * 선택 박스 Grab 드래그 모션 및 이동/회전/반전 변형을 제어하는 컨트롤러.
 */
public final class SelectionGrabDragController {

    // 빌더 모드(move/stack) 축 그랩: 드래그 동안 누적만 하고 릴리스 시 1회 적용.
    private static int    builderPendingBlocks = 0;
    private static String builderPendingDir = "";

    // 빌더 rotate/flip: 축 핸들 드래그로 90° 단계 / 반전 축을 정하고 릴리스 시 1회 적용.
    private static final double ROTATE_PX_PER_STEP = 40.0;
    private static final double FLIP_ARM_PX = 30.0;
    private static double rotateAccumPx = 0;
    /** The rotate tool's turn so far, in degrees: quarter turns from an axis handle, any angle from a ring. */
    private static double builderRotateDegrees = 0;
    /** A ring drag: the angle it was grabbed at, the last angle seen, the turn summed (unwrapped). */
    private static double ringLastAngle = Double.NaN, ringSum = 0;
    /** A ring turn snaps to this many degrees unless Shift is held (then free, to a tenth of a degree). */
    public static final double RING_SNAP = 15.0;
    private static double flipAccumPx = 0;
    private static boolean builderFlipArmed = false;

    // 빌더 extrude: 면 핸들 드래그 = 면을 밀어내기(+)/깎기(-). 릴리스 시 1회 적용.
    private static int builderExtrudeBlocks = 0;
    private static SelectionObject3D objectPreview = null;

    private SelectionGrabDragController() {}

    public static void initObjectPreview(BlockPos p1, BlockPos p2) {
        objectPreview = SelectionObject3D.from(p1, p2);
    }

    public static SelectionObject3D getObjectPreview() {
        return objectPreview;
    }

    public static void clearObjectPreview() {
        objectPreview = null;
    }

    public static void resetDragState() {
        objectPreview = null;
        builderPendingBlocks = 0;
        builderPendingDir = "";
        builderExtrudeBlocks = 0;
        resetRotateFlip();
    }

    public static void resetRotateFlip() {
        rotateAccumPx = 0;
        builderRotateDegrees = 0;
        ringLastAngle = Double.NaN;
        ringSum = 0;
        flipAccumPx = 0;
        builderFlipArmed = false;
    }

    /** The rotate tool's turn so far (degrees; any angle from a ring). */
    public static double builderRotateDegrees() {
        return builderRotateDegrees;
    }

    /** The ring drag's summed turn before snapping, for drawing the swept arc. */
    public static double ringSweep() {
        return ringSum;
    }

    /** A ring is grabbed at {@code angle} (degrees about its centre). */
    public static void beginRing(double angle) {
        resetRotateFlip();
        ringLastAngle = angle;
    }

    /** The ring drag: the ray's angle on the ring's plane now; the turn snapped (15 degrees) unless Shift is held. */
    public static void ringMove(double angle, boolean free) {
        if (Double.isNaN(angle)) return;
        if (Double.isNaN(ringLastAngle)) {
            ringLastAngle = angle;
            return;
        }
        double d = angle - ringLastAngle;
        while (d > 180) d -= 360;
        while (d < -180) d += 360;
        ringSum += d;
        ringLastAngle = angle;
        double deg = free ? Math.round(ringSum * 10) / 10.0 : Math.round(ringSum / RING_SNAP) * RING_SNAP;
        deg = ((deg % 360) + 360) % 360;
        if (deg != builderRotateDegrees) {
            builderRotateDegrees = deg;
            EditorState.get().showToast(deg == 0 ? "cancel" : formatDegrees(deg) + "°", false);
        }
    }

    /** "90", "22.5": an angle as the panel and the packet write it. */
    public static String formatDegrees(double deg) {
        return deg == Math.rint(deg) ? String.valueOf((long) deg) : String.valueOf(Math.round(deg * 10) / 10.0);
    }

    /** Whether the flip tool's drag has gone far enough to flip. */
    public static boolean builderFlipArmed() {
        return builderFlipArmed;
    }

    /** The extrude tool's layers so far (+ out, - carved). */
    public static int builderExtrudeBlocks() {
        return builderExtrudeBlocks;
    }

    public static BlockPos[] builderExtrudePreview(Face grabbedFace) {
        return SelectionGrabPreviewHelper.builderExtrudePreview(grabbedFace, builderExtrudeBlocks);
    }

    public static BlockPos[] builderRotatePreview(Axis grabbedAxis) {
        return SelectionGrabPreviewHelper.builderRotatePreview(grabbedAxis, builderRotateDegrees);
    }

    public static int builderStackCount(Axis grabbedAxis) {
        return SelectionGrabPreviewHelper.builderStackCount(grabbedAxis, builderPendingBlocks);
    }

    public static int[] builderStackStep(Axis grabbedAxis) {
        return SelectionGrabPreviewHelper.builderStackStep(grabbedAxis, builderPendingBlocks);
    }

    public static int[] builderCloneOffset(Axis grabbedAxis) {
        return SelectionGrabPreviewHelper.builderCloneOffset(grabbedAxis, builderPendingBlocks);
    }

    public static int[] builderGhostOffset(Axis grabbedAxis) {
        return SelectionGrabPreviewHelper.builderGhostOffset(grabbedAxis, builderPendingBlocks);
    }

    public static BlockPos getRenderPos1(EditorState state, boolean isObjectGrabbing) {
        if (objectPreview != null && isObjectGrabbing) {
            return objectPreview.previewPos1();
        }
        return state.selectionPos1;
    }

    public static BlockPos getRenderPos2(EditorState state, boolean isObjectGrabbing) {
        if (objectPreview != null && isObjectGrabbing) {
            return objectPreview.previewPos2();
        }
        return state.selectionPos2;
    }

    public static void onMouseMove(double dx, double dy, Face grabbedFace, Axis grabbedAxis) {
        if (grabbedFace != Face.NONE) {
            handleFaceGrabMove(dx, dy, grabbedFace);
            return;
        }
        if (grabbedAxis != Axis.NONE) {
            handleObjectGrabMove(dx, dy, grabbedAxis);
        }
    }

    private static void handleFaceGrabMove(double dx, double dy, Face grabbedFace) {
        int blocks = SelectionGrabRayHelper.dragBlocks();
        if (blocks == Integer.MIN_VALUE) return;
        int delta = blocks - SelectionGrabRayHelper.getGrabAppliedBlocks();
        if (delta == 0) return;
        SelectionGrabRayHelper.setGrabAppliedBlocks(blocks);

        if ("extrude".equals(EditorState.get().builderTool)) {
            builderExtrudeBlocks = blocks;
            EditorState.get().showToast(blocks > 0 ? "extrude +" + blocks
                                                   : "carve " + (-blocks), false);
            return;
        }
        if (delta > 0) {
            // "drag": the server leaves out the chat line it prints for each step
            GuiEditorPackets.op("expand", "", delta, grabbedFace.expandDir(), "drag");
        } else {
            GuiEditorPackets.op("contract", "", -delta, grabbedFace.expandDir(), "drag");
        }
    }

    private static void handleObjectGrabMove(double dx, double dy, Axis grabbedAxis) {
        String mode = EditorState.get().builderTool;
        if ("rotate".equals(mode)) {
            rotateAccumPx += dx;
            int steps = (int) (rotateAccumPx / ROTATE_PX_PER_STEP);
            int deg = Math.floorMod(steps * 90, 360);
            if (deg != builderRotateDegrees) {
                builderRotateDegrees = deg;
                EditorState.get().showToast(deg == 0 ? "cancel" : deg + "°", false);
            }
            return;
        }
        if ("flip".equals(mode)) {
            flipAccumPx += Math.abs(dx) + Math.abs(dy);
            boolean armed = flipAccumPx >= FLIP_ARM_PX;
            if (armed != builderFlipArmed) {
                builderFlipArmed = armed;
                if (armed) {
                    EditorState.get().showToast(GuiText.tr("gui.toast.flip",
                            SelectionGrabPreviewHelper.axisName(grabbedAxis).toUpperCase(Locale.ROOT)).getString(), false);
                }
            }
            return;
        }

        int blocks = SelectionGrabRayHelper.dragBlocks();
        if (blocks == Integer.MIN_VALUE) return;
        int amount = blocks - SelectionGrabRayHelper.getGrabAppliedBlocks();
        if (amount == 0) return;
        SelectionGrabRayHelper.setGrabAppliedBlocks(blocks);

        String bt = EditorState.get().builderTool;
        if (bt != null && !bt.isEmpty()) {
            builderPendingBlocks = blocks;
            builderPendingDir = SelectionGrabPreviewHelper.directionForAxis(grabbedAxis, builderPendingBlocks >= 0 ? 1 : -1);
            if ("move".equals(bt) && objectPreview != null) {
                int sx = grabbedAxis == Axis.X ? amount : 0;
                int sy = grabbedAxis == Axis.Y ? amount : 0;
                int sz = grabbedAxis == Axis.Z ? amount : 0;
                objectPreview = objectPreview.shift(sx, sy, sz);
            }
            return;
        }

        EditorState.OverlapResolutionPolicy policy = EditorState.get().overlapResolutionPolicy;
        SelectionGrabCollisionHandler.CollisionCheckResult collision =
                SelectionGrabCollisionHandler.checkCollisionForShift(objectPreview, grabbedAxis, amount);
        if (collision.hasCollision()) {
            if (policy == EditorState.OverlapResolutionPolicy.ALWAYS_CANCEL) {
                EditorState.get().showToast(Text.translatable("gui.grab.policy_cancel_toast").getString(), true);
                return;
            }
            if (policy == EditorState.OverlapResolutionPolicy.ASK) {
                SelectionGrabCollisionHandler.openOverlapModal(amount, collision, (shift) -> applyObjectShift(shift, grabbedAxis));
                return;
            }
        }

        applyObjectShift(amount, grabbedAxis);
    }

    public static void applyObjectShift(int amount, Axis grabbedAxis) {
        if (amount == 0 || grabbedAxis == Axis.NONE) {
            return;
        }
        int dir = amount > 0 ? 1 : -1;
        String axisDir = SelectionGrabPreviewHelper.directionForAxis(grabbedAxis, dir);
        GuiEditorPackets.op("sel_shift", "", Math.abs(amount), axisDir, "drag");

        if (objectPreview != null) {
            int sx = 0, sy = 0, sz = 0;
            if (grabbedAxis == Axis.X) sx = amount;
            if (grabbedAxis == Axis.Y) sy = amount;
            if (grabbedAxis == Axis.Z) sz = amount;
            objectPreview = objectPreview.shift(sx, sy, sz);
        }
    }

    public static void executeEndGrabPackets(Face grabbedFace, Axis grabbedAxis) {
        String bt = EditorState.get().builderTool;
        if (grabbedFace != Face.NONE && "extrude".equals(bt) && builderExtrudeBlocks != 0) {
            GuiEditorPackets.op("extrude_sel", builderExtrudeBlocks, grabbedFace.expandDir());
        }
        if (grabbedAxis != Axis.NONE && "rotate".equals(bt) && builderRotateDegrees != 0) {
            // about the axis grabbed (an axis handle, or a ring); the angle in the arg (any), whole degrees in amount
            GuiEditorPackets.op("rotate_sel", formatDegrees(builderRotateDegrees), (int) Math.round(builderRotateDegrees),
                SelectionGrabPreviewHelper.axisName(grabbedAxis), "");
        }
        if (grabbedAxis != Axis.NONE && "flip".equals(bt) && builderFlipArmed) {
            GuiEditorPackets.op("flip_sel", 1, SelectionGrabPreviewHelper.axisName(grabbedAxis));
        }
        if (grabbedAxis != Axis.NONE && bt != null && !bt.isEmpty() && builderPendingBlocks != 0) {
            int n = Math.abs(builderPendingBlocks);
            switch (bt) {
                case "move", "clone" -> SelectionCommandHelper.sendCarry(bt, n, builderPendingDir);
                case "stack" -> {
                    // the count the preview showed (none for a drag under half a length)
                    int count = SelectionGrabPreviewHelper.stackCount(n, SelectionGrabPreviewHelper.axisLength(grabbedAxis));
                    if (count > 0) SelectionCommandHelper.sendCarry("stack", count, builderPendingDir);
                }
                default -> { }
            }
        }
    }
}
