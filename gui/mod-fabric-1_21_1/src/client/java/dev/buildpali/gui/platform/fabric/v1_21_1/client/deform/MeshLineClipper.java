package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

/**
 * Pure Liang-Barsky 2D segment clipper for mesh previews.
 */
public final class MeshLineClipper {

    private MeshLineClipper() {}

    /** Clips a segment onto [minX,maxX] x [minY,maxY] via Liang-Barsky, or returns null when outside. */
    public static int[] clipLine(int x1, int y1, int x2, int y2, int minX, int minY, int maxX, int maxY) {
        if (minX > maxX || minY > maxY) return null;
        double dx = (double) x2 - x1;
        double dy = (double) y2 - y1;
        double t0 = 0.0;
        double t1 = 1.0;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {(double) x1 - minX, (double) maxX - x1, (double) y1 - minY, (double) maxY - y1};
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0.0) {
                if (q[i] < 0.0) return null;
            } else {
                double t = q[i] / p[i];
                if (p[i] < 0.0) {
                    if (t > t1) return null;
                    if (t > t0) t0 = t;
                } else {
                    if (t < t0) return null;
                    if (t < t1) t1 = t;
                }
            }
        }
        return new int[]{
            (int) Math.round(x1 + t0 * dx),
            (int) Math.round(y1 + t0 * dy),
            (int) Math.round(x1 + t1 * dx),
            (int) Math.round(y1 + t1 * dy)
        };
    }
}
