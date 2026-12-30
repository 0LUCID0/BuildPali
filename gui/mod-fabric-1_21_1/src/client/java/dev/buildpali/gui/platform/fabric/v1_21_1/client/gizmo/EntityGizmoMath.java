package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;

/**
 * Pure math & spec formatting utilities for viewport entity gizmo snapping (§9.12).
 */
public final class EntityGizmoMath {

    private EntityGizmoMath() {}

    /** How far one notch of the wheel moves: the chosen step, a whole block with Ctrl, fine with Shift. */
    public static double wheelStep(double chosen, boolean ctrl, boolean shift) {
        return ctrl ? 1.0 : shift ? 0.01 : chosen;
    }

    /** The part of the way to the next mark, on either side of one, over which a drag rests on it. */
    static final double REST = 0.2;
    /** The same on the marks people aim for: whole blocks, every 45 degrees, whole sizes. */
    static final double FIRM_REST = 0.35;

    /** How a drag takes the marks of its step: passing them freely, resting on each a little, or going from one to the next. */
    public enum Marks { NONE, REST, EXACT }

    /**
     * {@code raw} as {@code marks} takes it. Resting has no jump: what a mark holds back is caught up by the way to the
     * next one, so halfway between two marks the drag is where the mouse is. Marks that are whole multiples of {@code firm} hold longer.
     */
    public static double take(double raw, double step, double firm, Marks marks) {
        if (marks == Marks.NONE || step <= 0.0 || !Double.isFinite(raw)) return raw;
        double mark = snapValue(raw, step);
        if (marks == Marks.EXACT) return mark;
        double rest = Math.abs(mark / firm - Math.rint(mark / firm)) < 1e-6 ? FIRM_REST : REST;
        double off = (raw - mark) / step, past = Math.max(0.0, Math.abs(off) - rest) / (0.5 - rest) * 0.5;
        return mark + Math.copySign(past, off) * step;
    }

    public static double snapValue(double raw, double step) {
        if (step <= 0.0 || !Double.isFinite(raw)) return raw;
        return Math.round(raw / step) * step;
    }

    /** Degrees within half a turn either way, taken by {@code marks}. */
    public static double takeAngle(double rawDeg, double step, Marks marks) {
        if (!Double.isFinite(rawDeg)) return 0.0;
        return take(normalizeDegrees(rawDeg), step, 45, marks);
    }

    public static double normalizeDegrees(double deg) {
        double d = deg % 360.0;
        if (d > 180.0) d -= 360.0;
        if (d < -180.0) d += 360.0;
        return d;
    }

    /** How many times as large, taken by {@code marks}. */
    public static double takeScale(double raw, double step, Marks marks) {
        return Math.max(0.05, Math.min(16.0, take(raw, step, 1, marks)));
    }

    /** The turn a ring gives: about the world's x, y or z, y in the sense of an entity's yaw. */
    public static Quaternionf worldTurn(int axis, double degrees) {
        float r = (float) Math.toRadians(degrees);
        return switch (axis) {
            case 0 -> new Quaternionf().rotateX(r);
            case 2 -> new Quaternionf().rotateZ(r);
            default -> new Quaternionf().rotateY(-r);
        };
    }

    /** World-space delta quaternion equivalent to turning about a rotated entity's local {@code axis}. */
    public static Quaternionf localDeltaTurn(int axis, double degrees, Quaternionf localRot) {
        Quaternionf localDelta = worldTurn(axis, degrees);
        if (localRot == null) return localDelta;
        return new Quaternionf(localRot).mul(localDelta).mul(new Quaternionf(localRot).conjugate());
    }

    /** Formats a target world rotation quaternion as {@code rot_abs=1;rot=rx,ry,rz} matching {@link #turnDegrees}. */
    public static String formatAbsTurnSpec(Quaternionf q) {
        Vector3f r = new Quaternionf(q).getEulerAnglesYXZ(new Vector3f());
        float rx = (float) Math.toDegrees(r.x);
        float ry = 0f - (float) Math.toDegrees(r.y);
        float rz = (float) Math.toDegrees(r.z);
        return String.format(Locale.ROOT, "rot_abs=1;rot=%.3f,%.3f,%.3f", rx, ry, rz);
    }

    /** Where {@code at} comes when everything about {@code pivot} is turned and grown. */
    public static Vec3d about(Vec3d at, Vec3d pivot, Quaternionf turn, double scale) {
        Vec3d arm = at.subtract(pivot);
        Vector3f turned = turn.transform(new Vector3f((float) arm.x, (float) arm.y, (float) arm.z));
        return pivot.add(turned.x * scale, turned.y * scale, turned.z * scale);
    }

    /** The point several entities turn and grow about, added to their spec. */
    public static String formatPivot(Vec3d at) {
        return String.format(Locale.ROOT, ";pivot=%.4f,%.4f,%.4f", at.x, at.y, at.z);
    }

    public static String formatMoveDeltaSpec(double dx, double dy, double dz) {
        return String.format(Locale.ROOT, "pos=%.4f,%.4f,%.4f", dx, dy, dz);
    }

    public static String formatRotateDeltaSpec(int axis, double degrees) {
        double rx = axis == 0 ? degrees : 0.0;
        double ry = axis == 1 ? degrees : 0.0;
        double rz = axis == 2 ? degrees : 0.0;
        return String.format(Locale.ROOT, "rot=%.2f,%.2f,%.2f", rx, ry, rz);
    }

    /**
     * A display's whole turn as degrees about x, then y and z, each in its ring's sense: the entity's yaw and pitch
     * with its model's {@code left} turn inside them.
     */
    public static Vector3f turnDegrees(float yaw, float pitch, Quaternionf left) {
        Vector3f r = new Quaternionf().rotationYXZ((float) Math.toRadians(-yaw), (float) Math.toRadians(pitch), 0f)
            .mul(left).getEulerAnglesYXZ(new Vector3f());
        // 0 - y, not -y: no "-0.0" in the window
        return new Vector3f((float) Math.toDegrees(r.x), 0f - (float) Math.toDegrees(r.y), (float) Math.toDegrees(r.z));
    }

    /** The turn typed in the window: the whole value, not a change to it. */
    public static String formatTurnSpec(float[] degrees) {
        return String.format(Locale.ROOT, "rot_abs=1;rot=%.3f,%.3f,%.3f", degrees[0], degrees[1], degrees[2]);
    }

    /** The size typed in the window: the whole value, not a change to it. */
    public static String formatSizeSpec(float[] size) {
        return String.format(Locale.ROOT, "scale_abs=1;scale=%.4f,%.4f,%.4f", size[0], size[1], size[2]);
    }

    public static String formatUniformScaleSpec(double factor) {
        double f = Math.max(0.05, Math.min(16.0, factor));
        return String.format(Locale.ROOT, "scale=%.4f,%.4f,%.4f", f, f, f);
    }

    /** Scales only one axis ({@code 0}=X, {@code 1}=Y, {@code 2}=Z) by {@code factor}. */
    public static String formatAxisScaleSpec(int axis, double factor) {
        return formatAxisScaleSpec(axis, factor, 0);
    }

    /** Scales one axis by {@code factor}; when {@code anchorSign} is +1/-1, keeps the opposite face fixed. */
    public static String formatAxisScaleSpec(int axis, double factor, int anchorSign) {
        double f = Math.max(0.05, Math.min(16.0, factor));
        double sx = axis == 0 ? f : 1.0;
        double sy = axis == 1 ? f : 1.0;
        double sz = axis == 2 ? f : 1.0;
        String base = String.format(Locale.ROOT, "scale=%.4f,%.4f,%.4f", sx, sy, sz);
        return anchorSign == 0 ? base : base + String.format(Locale.ROOT, ";scale_anchor=%d:%d", axis, anchorSign > 0 ? 1 : -1);
    }
}
