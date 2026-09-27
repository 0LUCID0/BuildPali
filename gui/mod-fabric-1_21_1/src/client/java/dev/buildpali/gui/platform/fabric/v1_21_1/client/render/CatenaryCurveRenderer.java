package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;

/**
 * Mathematically evaluates and renders 3D catenary curves for rope/cable previews.
 */
public final class CatenaryCurveRenderer {

    private CatenaryCurveRenderer() {}

    /**
     * Real-time 3D catenary curve rendering based on hyperbolic cosine math.
     */
    public static void renderCatenaryCurve(
            MatrixStack matrices, VertexConsumer lines,
            BlockPos a, BlockPos b, double slack,
            float r, float g, float bl, float al
    ) {
        double ax = a.getX() + 0.5, ay = a.getY() + 0.5, az = a.getZ() + 0.5;
        double bx = b.getX() + 0.5, by = b.getY() + 0.5, bz = b.getZ() + 0.5;
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double dh = Math.sqrt(dx * dx + dz * dz);
        double chord = Math.sqrt(dh * dh + dy * dy);
        double length = chord * slack;

        if (slack <= 1.001 || dh < 1e-4 || length - chord < 1e-4) {
            SelectionHandleRenderer.segment(matrices, lines, ax, ay, az, bx, by, bz, r, g, bl, al);
            return;
        }

        double want = Math.sqrt(Math.max(0.001, length * length - dy * dy));
        double lo = dh, hi = dh;
        while (catenarySpan(lo, dh) <= want && lo > 1e-6) lo /= 2;
        while (catenarySpan(hi, dh) > want && hi < 1e6) hi *= 2;
        for (int i = 0; i < 40; i++) {
            double mid = (lo + hi) / 2;
            if (catenarySpan(mid, dh) > want) lo = mid; else hi = mid;
        }
        double c = (lo + hi) / 2;
        double dyLen = Math.clamp(dy / length, -0.999, 0.999);
        double t0 = dh / 2 - c * 0.5 * Math.log((1 + dyLen) / (1 - dyLen));
        double s0 = c * Math.sinh(Math.clamp(-t0 / c, -50.0, 50.0));
        double k = -c * Math.cosh(Math.clamp(-t0 / c, -50.0, 50.0));

        int n = Math.max(12, Math.min(64, (int) Math.ceil(length * 2)));
        double prevX = ax, prevY = ay, prevZ = az;
        for (int i = 1; i <= n; i++) {
            double s = length * i / n;
            double asinhArg = (s + s0) / c;
            double asinhVal = Math.log(asinhArg + Math.sqrt(asinhArg * asinhArg + 1.0));
            double t = (i == n) ? dh : t0 + c * asinhVal;
            double coshArg = Math.clamp((t - t0) / c, -50.0, 50.0);
            double yVal = (i == n) ? dy : c * Math.cosh(coshArg) + k;
            double curX = ax + dx * t / dh;
            double curY = ay + yVal;
            double curZ = az + dz * t / dh;
            SelectionHandleRenderer.segment(matrices, lines, prevX, prevY, prevZ, curX, curY, curZ, r, g, bl, al);
            prevX = curX;
            prevY = curY;
            prevZ = curZ;
        }
    }

    private static double catenarySpan(double c, double dh) {
        if (c <= 1e-9) return 0;
        double arg = Math.min(50.0, dh / (2 * c));
        return 2 * c * Math.sinh(arg);
    }
}
