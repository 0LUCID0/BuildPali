package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach;

/**
 * Where the selection gizmo's handles are, one place for drawing them and for the mouse finding them (so what's
 * hovered is what's drawn there):
 * <ul>
 * <li>a face plate on each face (resize, or extrude): a square on the face's middle;</li>
 * <li>an axis arrow per axis (move, clone, stack, flip): a shaft and a cone out from the face on the camera's side,
 *     clear of that face's plate - the side flips with the camera, so all three stay in sight;</li>
 * <li>with the rotate tool, a ring per axis instead of the arrows (turn about that axis), round the centre in the
 *     plane across the axis, as wide as the selection is in that plane.</li>
 * </ul>
 * The box is the selection's outer bounds (max + 1).
 */
public final class GizmoLayout {

    /** The arrow: from 0.5 past the face, a shaft to 1.9, its cone to 2.8; the cone's radius. */
    public static final double ARROW_START = 0.5, ARROW_SHAFT_END = 1.9, ARROW_TIP = 2.8, CONE_RADIUS = 0.36;
    /** How near the ray must pass: an arrow, a ring (blocks). */
    private static final double ARROW_HIT = 0.45, RING_HIT = 0.35;

    public final double[] lo, hi, center, half;
    /** How much the handles (arrows, rings, their hit margins) are scaled: 1 is their size in blocks. */
    public final double scale;

    private GizmoLayout(BlockPos p1, BlockPos p2) {
        this(p1, p2, 1.0);
    }

    private GizmoLayout(BlockPos p1, BlockPos p2, double scale) {
        this(Math.min(p1.getX(), p2.getX()), Math.min(p1.getY(), p2.getY()), Math.min(p1.getZ(), p2.getZ()),
            Math.max(p1.getX(), p2.getX()) + 1, Math.max(p1.getY(), p2.getY()) + 1, Math.max(p1.getZ(), p2.getZ()) + 1,
            scale);
    }

    private GizmoLayout(double minX, double minY, double minZ,
                        double maxX, double maxY, double maxZ, double scale) {
        this.scale = scale;
        lo = new double[]{minX, minY, minZ};
        hi = new double[]{maxX, maxY, maxZ};
        center = new double[]{(lo[0] + hi[0]) / 2.0, (lo[1] + hi[1]) / 2.0, (lo[2] + hi[2]) / 2.0};
        half = new double[]{(hi[0] - lo[0]) / 2.0, (hi[1] - lo[1]) / 2.0, (hi[2] - lo[2]) / 2.0};
    }

    public static GizmoLayout of(BlockPos p1, BlockPos p2) {
        return new GizmoLayout(p1, p2);
    }

    /** Floating-point bounding-box gizmo layout for entities (§9.12). */
    public static GizmoLayout ofBox(double minX, double minY, double minZ,
                                    double maxX, double maxY, double maxZ, Vec3d cam) {
        double loX = Math.min(minX, maxX), hiX = Math.max(minX, maxX);
        double loY = Math.min(minY, maxY), hiY = Math.max(minY, maxY);
        double loZ = Math.min(minZ, maxZ), hiZ = Math.max(minZ, maxZ);
        if (cam == null) {
            return new GizmoLayout(loX, loY, loZ, hiX, hiY, hiZ, 1.0);
        }
        double dx = Math.max(Math.max(loX - cam.x, 0), cam.x - hiX);
        double dy = Math.max(Math.max(loY - cam.y, 0), cam.y - hiY);
        double dz = Math.max(Math.max(loZ - cam.z, 0), cam.z - hiZ);
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return new GizmoLayout(loX, loY, loZ, hiX, hiY, hiZ, Math.max(0.4, InteractionReach.gizmoScale(d)));
    }

    /**
     * The layout seen from {@code cam}: its handles scaled by the distance to the selection's nearest point and the
     * field of view (zoom included), so they keep their size on screen, near or far
     * ({@link dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach#gizmoScale}).
     */
    public static GizmoLayout of(BlockPos p1, BlockPos p2, Vec3d cam) {
        GizmoLayout plain = new GizmoLayout(p1, p2);
        if (cam == null) return plain;
        double dx = Math.max(Math.max(plain.lo[0] - cam.x, 0), cam.x - plain.hi[0]);
        double dy = Math.max(Math.max(plain.lo[1] - cam.y, 0), cam.y - plain.hi[1]);
        double dz = Math.max(Math.max(plain.lo[2] - cam.z, 0), cam.z - plain.hi[2]);
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return new GizmoLayout(p1, p2, InteractionReach.gizmoScale(d));
    }

    /** The arrow's start, shaft end, tip (blocks past the face) and cone radius at this layout's scale. */
    public double arrowStart() { return ARROW_START * scale; }
    public double arrowShaftEnd() { return ARROW_SHAFT_END * scale; }
    public double arrowTip() { return ARROW_TIP * scale; }
    public double coneRadius() { return CONE_RADIUS * scale; }

    public static int axisIndex(SelectionGrabHandler.Axis a) {
        return a == SelectionGrabHandler.Axis.X ? 0 : a == SelectionGrabHandler.Axis.Y ? 1 : 2;
    }

    public static SelectionGrabHandler.Axis axisOf(int k) {
        return k == 0 ? SelectionGrabHandler.Axis.X : k == 1 ? SelectionGrabHandler.Axis.Y : SelectionGrabHandler.Axis.Z;
    }

    public static int faceAxis(SelectionGrabHandler.Face f) {
        return switch (f) {
            case X_MIN, X_MAX -> 0;
            case Y_MIN, Y_MAX -> 1;
            default -> 2;
        };
    }

    public static int faceSign(SelectionGrabHandler.Face f) {
        return f == SelectionGrabHandler.Face.X_MAX || f == SelectionGrabHandler.Face.Y_MAX || f == SelectionGrabHandler.Face.Z_MAX ? 1 : -1;
    }

    public static SelectionGrabHandler.Face face(int k, int sign) {
        return switch (k) {
            case 0 -> sign > 0 ? SelectionGrabHandler.Face.X_MAX : SelectionGrabHandler.Face.X_MIN;
            case 1 -> sign > 0 ? SelectionGrabHandler.Face.Y_MAX : SelectionGrabHandler.Face.Y_MIN;
            default -> sign > 0 ? SelectionGrabHandler.Face.Z_MAX : SelectionGrabHandler.Face.Z_MIN;
        };
    }

    /** The two axes of the plane across axis {@code k} (the order rotations use: x,z for Y; y,z for X; x,y for Z). */
    public static int[] plane(int k) {
        return k == 0 ? new int[]{1, 2} : k == 1 ? new int[]{0, 2} : new int[]{0, 1};
    }

    /** A face plate's half-size: at most 0.9, at most 35 % of the face's shorter side. */
    public double plateHalf(int k) {
        int[] uv = plane(k);
        return Math.min(0.9, 0.35 * Math.min(2 * half[uv[0]], 2 * half[uv[1]]));
    }

    public double[] faceCenter(int k, int sign) {
        double[] c = center.clone();
        c[k] = sign > 0 ? hi[k] : lo[k];
        return c;
    }

    /** Which side of the box axis {@code k}'s arrow is on: the camera's. */
    public int arrowSide(int k, Vec3d cam) {
        double cc = k == 0 ? cam.x : k == 1 ? cam.y : cam.z;
        return cc >= center[k] ? 1 : -1;
    }

    /** A point on axis {@code k}'s arrow, {@code d} blocks out from its face. */
    public double[] arrowPoint(int k, int side, double d) {
        double[] p = center.clone();
        p[k] = (side > 0 ? hi[k] : lo[k]) + side * d;
        return p;
    }

    /** Ring {@code k}'s radius: the selection's half-extent in the ring's plane (its larger), and a block more. */
    /** A rotation ring's uniform sphere radius: outside the box and past the arrows' tips on all three axes. */
    public double ringRadius(int k) {
        double maxHalf = Math.max(half[0], Math.max(half[1], half[2]));
        return maxHalf + (ARROW_TIP + 0.6) * scale;
    }

    /** The angle (degrees) of where the ray meets ring {@code k}'s plane, about the centre; NaN if it doesn't. */
    public double ringAngle(int k, Vec3d o, Vec3d d) {
        double[] p = planeHit(k, center[k], o, d);
        if (p == null) return Double.NaN;
        int[] uv = plane(k);
        return Math.toDegrees(Math.atan2(p[uv[1]] - center[uv[1]], p[uv[0]] - center[uv[0]]));
    }

    // ── what the ray is on ──

    /** What the mouse ray points at: a kind ("face", "axis", "ring"), the axis or face, how far. */
    public record Hit(String kind, int axis, int sign, double t) {
        public SelectionGrabHandler.Face face() {
            return GizmoLayout.face(axis, sign);
        }
    }

    /** How far along the ray a handle still counts outside the viewport (inside it: the viewport's reach). */
    public static final double REACH_OUTSIDE = 12.0;

    /** The nearest handle along the ray within the viewport's reach, or null. */
    public Hit hit(Vec3d o, Vec3d d, boolean rings) {
        return hit(o, d, rings, InteractionReach.reach());
    }

    /** The nearest handle along the ray (the arrows, or with {@code rings} the rings) within {@code reach}, or null. */
    public Hit hit(Vec3d o, Vec3d d, boolean rings, double reach) {
        return hit(o, d, rings, !rings, reach);
    }

    /** The nearest of the faces and the handles shown (rings, arrows, or both) within {@code reach}, or null. */
    public Hit hit(Vec3d o, Vec3d d, boolean rings, boolean arrows, double reach) {
        return hit(o, d, rings, arrows, true, reach);
    }

    /** The nearest of the selected handle kinds (rings, arrows, face plates) within {@code reach}, or null. */
    public Hit hit(Vec3d o, Vec3d d, boolean rings, boolean arrows, boolean faces, double reach) {
        Hit found = hitAny(o, d, rings, arrows, faces);
        return found != null && found.t() <= reach ? found : null;
    }

    private Hit hitAny(Vec3d o, Vec3d d, boolean rings, boolean arrows, boolean faces) {
        Hit best = null;
        // a plate hit on its square: it wins over an arrow seen across it (each arrow starts at its face's middle, so
        // from an angle it lies over the plate, and being nearer the eye it took every press meant for the plate)
        Hit plate = null;
        Vec3d cam = o;
        for (int k = 0; k < 3; k++) {
            int[] uv = plane(k);
            double s = plateHalf(k);
            if (faces) {
                for (int sign : new int[]{-1, 1}) {
                    double[] fc = faceCenter(k, sign);
                    double[] p = planeHit(k, fc[k], o, d);
                    if (p != null && Math.abs(p[uv[0]] - fc[uv[0]]) <= s && Math.abs(p[uv[1]] - fc[uv[1]]) <= s) {
                        best = nearer(best, new Hit("face", k, sign, dist(o, p)));
                        plate = nearer(plate, new Hit("face", k, sign, dist(o, p)));
                    } else {
                        // a plate seen (nearly) edge-on can't be hit on its square: a ray close by its middle takes it
                        double[] near = segmentRay(fc, fc, o, d);
                        if (near != null && near[0] <= Math.max(0.3 * scale, s * 0.6)) best = nearer(best, new Hit("face", k, sign, near[1]));
                    }
                }
            }
            if (rings) {
                double[] p = planeHit(k, center[k], o, d);
                if (p != null) {
                    double r = Math.hypot(p[uv[0]] - center[uv[0]], p[uv[1]] - center[uv[1]]);
                    if (Math.abs(r - ringRadius(k)) <= RING_HIT * scale) best = nearer(best, new Hit("ring", k, 0, dist(o, p)));
                }
            }
            if (arrows) {
                int side = arrowSide(k, cam);
                double[] a = arrowPoint(k, side, arrowStart()), b = arrowPoint(k, side, arrowTip());
                double[] near = segmentRay(a, b, o, d);
                if (near != null && near[0] <= ARROW_HIT * scale) best = nearer(best, new Hit("axis", k, side, near[1]));
            }
        }
        return plate != null && best != null && "axis".equals(best.kind()) ? plate : best;
    }

    private static Hit nearer(Hit a, Hit b) {
        return a == null || b.t() < a.t() ? b : a;
    }

    /** Where the ray meets the plane coordinate[k] = c (in front of the eye), or null. */
    private static double[] planeHit(int k, double c, Vec3d o, Vec3d d) {
        double oc = k == 0 ? o.x : k == 1 ? o.y : o.z, dc = k == 0 ? d.x : k == 1 ? d.y : d.z;
        if (Math.abs(dc) < 1e-9) return null;
        double t = (c - oc) / dc;
        if (t <= 0) return null;
        return new double[]{o.x + d.x * t, o.y + d.y * t, o.z + d.z * t};
    }

    private static double dist(Vec3d o, double[] p) {
        return Math.sqrt((p[0] - o.x) * (p[0] - o.x) + (p[1] - o.y) * (p[1] - o.y) + (p[2] - o.z) * (p[2] - o.z));
    }

    /** The ray's closest approach to segment a-b: {distance, distance along the ray}, or null behind the eye. */
    private static double[] segmentRay(double[] a, double[] b, Vec3d o, Vec3d dir) {
        Vec3d u = new Vec3d(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
        Vec3d d = dir.normalize();
        Vec3d w = new Vec3d(a[0] - o.x, a[1] - o.y, a[2] - o.z);
        double aa = u.dotProduct(u), bb = u.dotProduct(d), cc = 1, dd = u.dotProduct(w), ee = d.dotProduct(w);
        double den = aa * cc - bb * bb;
        double s = den < 1e-9 ? 0 : Math.max(0, Math.min(1, (bb * ee - cc * dd) / den));
        Vec3d q = new Vec3d(a[0], a[1], a[2]).add(u.multiply(s));
        double t = q.subtract(o).dotProduct(d);
        if (t <= 0) return null;
        Vec3d r = o.add(d.multiply(t));
        return new double[]{r.distanceTo(q), t};
    }
}
