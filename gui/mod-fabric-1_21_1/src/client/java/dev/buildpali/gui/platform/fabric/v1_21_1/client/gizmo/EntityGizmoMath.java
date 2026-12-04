package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import java.util.Locale;

/**
 * Pure math & spec formatting utilities for viewport entity gizmo snapping (§9.12).
 */
public final class EntityGizmoMath {

    private EntityGizmoMath() {}

    public static double snapMoveStep(boolean ctrl, boolean shift) {
        if (ctrl) return 1.0;
        if (shift) return 0.01;
        return 0.0625;
    }

    public static double snapWheelStep(boolean ctrl, boolean shift) {
        if (ctrl) return 1.0;
        if (shift) return 0.25;
        return 0.0625;
    }

    public static double snapValue(double raw, double step) {
        if (step <= 0.0 || !Double.isFinite(raw)) return raw;
        return Math.round(raw / step) * step;
    }

    public static double snapAngle(double rawDeg, boolean shift) {
        if (!Double.isFinite(rawDeg)) return 0.0;
        double wrapped = normalizeDegrees(rawDeg);
        double step = shift ? 1.0 : 15.0;
        return Math.round(wrapped / step) * step;
    }

    public static double normalizeDegrees(double deg) {
        double d = deg % 360.0;
        if (d > 180.0) d -= 360.0;
        if (d < -180.0) d += 360.0;
        return d;
    }

    public static double snapScale(double raw, boolean shift) {
        double clamped = Math.max(0.05, Math.min(16.0, raw));
        return shift ? Math.round(clamped * 100.0) / 100.0 : Math.round(clamped * 20.0) / 20.0;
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

    public static String formatUniformScaleSpec(double factor) {
        double f = Math.max(0.05, Math.min(16.0, factor));
        return String.format(Locale.ROOT, "scale=%.4f,%.4f,%.4f", f, f, f);
    }
}
