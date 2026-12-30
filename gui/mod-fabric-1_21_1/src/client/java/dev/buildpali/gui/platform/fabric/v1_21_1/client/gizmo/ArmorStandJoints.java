package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.EulerAngle;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;

/**
 * Joint pivots, pose getters/setters, ray picking, and SNBT formatting for the armor stand 3D joint gizmo.
 */
public final class ArmorStandJoints {

    public static final int COUNT = 6;
    public static final String[] KEYS = {"Head", "Body", "LeftArm", "RightArm", "LeftLeg", "RightLeg"};
    public static final String[] LANG_KEYS = {"head", "body", "left_arm", "right_arm", "left_leg", "right_leg"};

    // Local joint pivots in model space (yaw 0 faces +Z, so left is +X and right is -X).
    private static final double[][] LOCAL_PIVOTS = {
        {0.0, 1.45, 0.0},       // Head
        {0.0, 1.15, 0.0},       // Body
        {0.3125, 1.375, 0.0},   // LeftArm
        {-0.3125, 1.375, 0.0},  // RightArm
        {0.125, 0.75, 0.0},     // LeftLeg
        {-0.125, 0.75, 0.0}     // RightLeg
    };

    private ArmorStandJoints() {}

    /** Horizontal facing rotation of the armor stand (about world Y, matching MC yaw convention). */
    public static Quaternionf facing(ArmorStandEntity stand) {
        return new Quaternionf().rotationY((float) Math.toRadians(-stand.getYaw()));
    }

    /** World-space pivot position of {@code joint} on {@code stand}. */
    public static Vec3d pivot(ArmorStandEntity stand, int joint) {
        double s = stand.isSmall() ? 0.5 : 1.0;
        double[] lp = LOCAL_PIVOTS[Math.max(0, Math.min(COUNT - 1, joint))];
        Vector3f v = facing(stand).transform(new Vector3f((float) (lp[0] * s), (float) (lp[1] * s), (float) (lp[2] * s)));
        return stand.getPos().add(v.x, v.y, v.z);
    }

    /** Compact gizmo layout centered at {@code joint}'s pivot for drawing and picking its 3 rotation rings. */
    public static GizmoLayout jointLayout(ArmorStandEntity stand, int joint, Vec3d cam) {
        Vec3d p = pivot(stand, joint);
        double r = stand.isSmall() ? 0.05 : 0.08;
        return GizmoLayout.ofBox(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r, p.z + r, cam);
    }

    /** Returns the nearest hit joint index (0..5) along the ray, or -1 if none is hit. */
    public static int hitJoint(ArmorStandEntity stand, Vec3d origin, Vec3d dir, double reach) {
        double radius = stand.isSmall() ? 0.11 : 0.15;
        double rSq = radius * radius;
        int best = -1;
        double bestT = reach;
        Vec3d d = dir.normalize();
        for (int i = 0; i < COUNT; i++) {
            Vec3d p = pivot(stand, i);
            Vec3d to = p.subtract(origin);
            double t = to.dotProduct(d);
            if (t <= 0.0 || t >= bestT) continue;
            Vec3d closest = origin.add(d.multiply(t));
            if (closest.squaredDistanceTo(p) <= rSq) {
                bestT = t;
                best = i;
            }
        }
        return best;
    }

    public static EulerAngle get(ArmorStandEntity stand, int joint) {
        return switch (joint) {
            case 0 -> stand.getHeadRotation();
            case 1 -> stand.getBodyRotation();
            case 2 -> stand.getLeftArmRotation();
            case 3 -> stand.getRightArmRotation();
            case 4 -> stand.getLeftLegRotation();
            case 5 -> stand.getRightLegRotation();
            default -> new EulerAngle(0f, 0f, 0f);
        };
    }

    public static void set(ArmorStandEntity stand, int joint, EulerAngle angle) {
        switch (joint) {
            case 0 -> stand.setHeadRotation(angle);
            case 1 -> stand.setBodyRotation(angle);
            case 2 -> stand.setLeftArmRotation(angle);
            case 3 -> stand.setRightArmRotation(angle);
            case 4 -> stand.setLeftLegRotation(angle);
            case 5 -> stand.setRightLegRotation(angle);
            default -> {}
        }
    }

    /** Returns a new EulerAngle with {@code axis} (0=pitch/X, 1=yaw/Y, 2=roll/Z) shifted by {@code deltaDeg}. */
    public static EulerAngle rotated(EulerAngle base, int axis, double deltaDeg) {
        float p = base.getPitch();
        float y = base.getYaw();
        float r = base.getRoll();
        if (axis == 0) p = (float) EntityGizmoMath.normalizeDegrees(p + deltaDeg);
        else if (axis == 1) y = (float) EntityGizmoMath.normalizeDegrees(y + deltaDeg);
        else if (axis == 2) r = (float) EntityGizmoMath.normalizeDegrees(r + deltaDeg);
        return new EulerAngle(p, y, r);
    }

    /** Formats a pose-only SNBT patch containing all 6 joints with {@code joint} set to {@code angle}. */
    public static String poseSnbt(ArmorStandEntity stand, int joint, EulerAngle angle) {
        StringBuilder out = new StringBuilder("{Pose:{");
        for (int i = 0; i < COUNT; i++) {
            EulerAngle a = i == joint ? angle : get(stand, i);
            out.append(String.format(Locale.ROOT, "%s%s:[%.1ff,%.1ff,%.1ff]",
                i == 0 ? "" : ",", KEYS[i], a.getPitch(), a.getYaw(), a.getRoll()));
        }
        return out.append("}}").toString();
    }
}
