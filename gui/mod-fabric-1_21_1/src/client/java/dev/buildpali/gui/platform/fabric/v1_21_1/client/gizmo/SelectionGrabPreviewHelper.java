package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Axis;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Face;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts;

/**
 * 선택 박스 Grab 프리뷰(Extrude, Rotate, Stack, Clone, Ghost) 및 라벨 변환 헬퍼.
 */
public final class SelectionGrabPreviewHelper {

    private SelectionGrabPreviewHelper() {}

    public static BlockPos[] builderExtrudePreview(Face grabbedFace, int builderExtrudeBlocks) {
        if (!"extrude".equals(EditorState.get().builderTool)) return null;
        if (grabbedFace == Face.NONE || builderExtrudeBlocks == 0) return null;
        EditorState f = EditorState.get();
        if (f.selectionPos1 == null || f.selectionPos2 == null) return null;
        int[] lo = {Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
                    Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()),
                    Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ())};
        int[] hi = {Math.max(f.selectionPos1.getX(), f.selectionPos2.getX()),
                    Math.max(f.selectionPos1.getY(), f.selectionPos2.getY()),
                    Math.max(f.selectionPos1.getZ(), f.selectionPos2.getZ())};
        Vec3d n = grabbedFace.normal();
        int axis = Math.abs(n.x) > 0.5 ? 0 : Math.abs(n.y) > 0.5 ? 1 : 2;
        int sign = (n.x + n.y + n.z) > 0 ? 1 : -1;
        int face = sign > 0 ? hi[axis] : lo[axis];
        int k = builderExtrudeBlocks;
        int[] a = lo.clone(), b = hi.clone();
        if (k > 0) {            // new layers beyond the face
            a[axis] = face + sign;
            b[axis] = face + sign * k;
        } else {                // layers carved from the face inward
            a[axis] = face;
            b[axis] = face - sign * (-k - 1);
        }
        return new BlockPos[]{ new BlockPos(a[0], a[1], a[2]), new BlockPos(b[0], b[1], b[2]) };
    }

    /** The rotated selection's box: turned about the grabbed axis, centred where it was (as the server puts it). */
    public static BlockPos[] builderRotatePreview(Axis grabbedAxis, double builderRotateDegrees) {
        String bt = EditorState.get().builderTool;
        if (!"rotate".equals(bt) || grabbedAxis == Axis.NONE || builderRotateDegrees == 0) return null;
        EditorState f = EditorState.get();
        if (f.selectionPos1 == null || f.selectionPos2 == null) return null;
        BlockPos min = new BlockPos(Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
            Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()), Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
        int[] size = {Math.abs(f.selectionPos1.getX() - f.selectionPos2.getX()) + 1,
            Math.abs(f.selectionPos1.getY() - f.selectionPos2.getY()) + 1, Math.abs(f.selectionPos1.getZ() - f.selectionPos2.getZ()) + 1};
        var axis = BuilderGhosts.axisOf(grabbedAxis);
        int[] n = ClipboardTransform.freeRotatedSize(size[0], size[1], size[2], axis, builderRotateDegrees);
        BlockPos a = BuilderGhosts.rotatedMin(min, size, axis, builderRotateDegrees);
        return new BlockPos[]{a, a.add(n[0] - 1, n[1] - 1, n[2] - 1)};
    }

    public static int builderStackCount(Axis grabbedAxis, int builderPendingBlocks) {
        String bt = EditorState.get().builderTool;
        if (!"stack".equals(bt) || grabbedAxis == Axis.NONE || builderPendingBlocks == 0) return 0;
        return stackCount(builderPendingBlocks, axisLength(grabbedAxis));
    }

    /**
     * Copies a stack drag of {@code blocks} along an axis {@code length} long makes: to the nearest whole copy, so a
     * drag under half a length is none (let go, nothing stacks). It was at least one for any drag - a nudge stacked a
     * copy - and the second came only at two whole lengths.
     */
    public static int stackCount(int blocks, int length) {
        return (int) Math.round(Math.abs(blocks) / (double) Math.max(1, length));
    }

    public static int[] builderStackStep(Axis grabbedAxis, int builderPendingBlocks) {
        int len = axisLength(grabbedAxis);
        int sign = builderPendingBlocks >= 0 ? 1 : -1;
        return switch (grabbedAxis) {
            case X -> new int[]{sign * len, 0, 0};
            case Y -> new int[]{0, sign * len, 0};
            case Z -> new int[]{0, 0, sign * len};
            default -> new int[]{0, 0, 0};
        };
    }

    public static int[] builderCloneOffset(Axis grabbedAxis, int builderPendingBlocks) {
        String bt = EditorState.get().builderTool;
        if (!"clone".equals(bt) || grabbedAxis == Axis.NONE || builderPendingBlocks == 0) return null;
        return switch (grabbedAxis) {
            case X -> new int[]{builderPendingBlocks, 0, 0};
            case Y -> new int[]{0, builderPendingBlocks, 0};
            case Z -> new int[]{0, 0, builderPendingBlocks};
            default -> null;
        };
    }

    public static int[] builderGhostOffset(Axis grabbedAxis, int builderPendingBlocks) {
        String bt = EditorState.get().builderTool;
        if (!("move".equals(bt) || "clone".equals(bt))) return null;
        if (grabbedAxis == Axis.NONE || builderPendingBlocks == 0) return null;
        return switch (grabbedAxis) {
            case X -> new int[]{builderPendingBlocks, 0, 0};
            case Y -> new int[]{0, builderPendingBlocks, 0};
            case Z -> new int[]{0, 0, builderPendingBlocks};
            default -> null;
        };
    }

    public static int axisLength(Axis axis) {
        EditorState f = EditorState.get();
        if (f.selectionPos1 == null || f.selectionPos2 == null) return 1;
        return switch (axis) {
            case X -> Math.abs(f.selectionPos2.getX() - f.selectionPos1.getX()) + 1;
            case Y -> Math.abs(f.selectionPos2.getY() - f.selectionPos1.getY()) + 1;
            case Z -> Math.abs(f.selectionPos2.getZ() - f.selectionPos1.getZ()) + 1;
            default -> 1;
        };
    }

    public static String directionForAxis(Axis axis, int dirSign) {
        return switch (axis) {
            case X -> dirSign > 0 ? "east" : "west";
            case Y -> dirSign > 0 ? "up" : "down";
            case Z -> dirSign > 0 ? "south" : "north";
            default -> "east";
        };
    }

    public static String faceLabel(Face face) {
        return switch (face) {
            case X_MIN -> Text.translatable("gui.grab.face.x_min").getString();
            case X_MAX -> Text.translatable("gui.grab.face.x_max").getString();
            case Y_MIN -> Text.translatable("gui.grab.face.y_min").getString();
            case Y_MAX -> Text.translatable("gui.grab.face.y_max").getString();
            case Z_MIN -> Text.translatable("gui.grab.face.z_min").getString();
            case Z_MAX -> Text.translatable("gui.grab.face.z_max").getString();
            default -> Text.translatable("gui.grab.face.none").getString();
        };
    }

    public static String axisLabel(Axis axis) {
        return switch (axis) {
            case X -> Text.translatable("gui.grab.axis.x").getString();
            case Y -> Text.translatable("gui.grab.axis.y").getString();
            case Z -> Text.translatable("gui.grab.axis.z").getString();
            default -> Text.translatable("gui.grab.axis.none").getString();
        };
    }

    public static String axisName(Axis axis) {
        return switch (axis) {
            case Y -> "y";
            case Z -> "z";
            default -> "x";
        };
    }
}
