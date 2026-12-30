package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Axis;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Face;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * 선택 박스 Grab 시스템의 3D 광선 판정 및 직선 투영 수학 헬퍼.
 */
public final class SelectionGrabRayHelper {

    private static Vec3d grabLineOrigin = null;
    private static Vec3d grabLineDir = null;
    private static double grabT0 = Double.NaN;
    private static int grabAppliedBlocks = 0;

    private SelectionGrabRayHelper() {}

    private static final Vec3d UNIT_X = new Vec3d(1, 0, 0);
    private static final Vec3d UNIT_Y = new Vec3d(0, 1, 0);
    private static final Vec3d UNIT_Z = new Vec3d(0, 0, 1);

    public static Face detectNearestFace(BlockPos pos1, BlockPos pos2) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return Face.NONE;

        double x1 = Math.min(pos1.getX(), pos2.getX());
        double y1 = Math.min(pos1.getY(), pos2.getY());
        double z1 = Math.min(pos1.getZ(), pos2.getZ());
        double x2 = Math.max(pos1.getX(), pos2.getX()) + 1;
        double y2 = Math.max(pos1.getY(), pos2.getY()) + 1;
        double z2 = Math.max(pos1.getZ(), pos2.getZ()) + 1;
        double mx = (x1 + x2) * 0.5;
        double my = (y1 + y2) * 0.5;
        double mz = (z1 + z2) * 0.5;

        boolean inViewport = ViewportRaycastManager.isCursorInViewport();
        Vec3d camPos = (inViewport && ViewportRaycastManager.getCurrentRayOrigin() != null)
                ? ViewportRaycastManager.getCurrentRayOrigin() : mc.player.getCameraPosVec(1.0f);
        Vec3d look = (inViewport && ViewportRaycastManager.getCurrentRayDirection() != null)
                ? ViewportRaycastManager.getCurrentRayDirection() : mc.player.getRotationVec(1.0f);
        double reach = inViewport ? 64.0 : 12.0;

        double cx = camPos.x, cy = camPos.y, cz = camPos.z;
        double lx = look.x, ly = look.y, lz = look.z;

        Face nearest = Face.NONE;
        double nearestDistSq = 2.5 * 2.5;

        double d;
        if ((d = distanceSqToRay(x1, my, mz, cx, cy, cz, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Face.X_MIN; }
        if ((d = distanceSqToRay(x2, my, mz, cx, cy, cz, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Face.X_MAX; }
        if ((d = distanceSqToRay(mx, y1, mz, cx, cy, cz, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Face.Y_MIN; }
        if ((d = distanceSqToRay(mx, y2, mz, cx, cy, cz, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Face.Y_MAX; }
        if ((d = distanceSqToRay(mx, my, z1, cx, cy, cz, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Face.Z_MIN; }
        if ((d = distanceSqToRay(mx, my, z2, cx, cy, cz, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Face.Z_MAX; }

        return nearest;
    }

    public static Axis detectNearestAxis(BlockPos pos1, BlockPos pos2) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return Axis.NONE;

        SelectionObject3D object = SelectionObject3D.from(pos1, pos2);
        double cx = object.centerX(), cy = object.centerY(), cz = object.centerZ();
        double hx = object.halfX(), hy = object.halfY(), hz = object.halfZ();
        double xLen = Math.max(1.2, hx + 0.8);
        double yLen = Math.max(1.2, hy + 0.8);
        double zLen = Math.max(1.2, hz + 0.8);

        boolean inViewport = ViewportRaycastManager.isCursorInViewport();
        Vec3d camPos = (inViewport && ViewportRaycastManager.getCurrentRayOrigin() != null)
                ? ViewportRaycastManager.getCurrentRayOrigin() : mc.player.getCameraPosVec(1.0f);
        Vec3d look = (inViewport && ViewportRaycastManager.getCurrentRayDirection() != null)
                ? ViewportRaycastManager.getCurrentRayDirection() : mc.player.getRotationVec(1.0f);
        double reach = inViewport ? 64.0 : 14.0;

        double camX = camPos.x, camY = camPos.y, camZ = camPos.z;
        double lx = look.x, ly = look.y, lz = look.z;

        Axis nearest = Axis.NONE;
        double nearestDistSq = 1.3 * 1.3;

        double d;
        if ((d = distanceSqToRay(cx + xLen, cy, cz, camX, camY, camZ, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Axis.X; }
        if ((d = distanceSqToRay(cx, cy + yLen, cz, camX, camY, camZ, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Axis.Y; }
        if ((d = distanceSqToRay(cx, cy, cz + zLen, camX, camY, camZ, lx, ly, lz, reach)) < nearestDistSq) { nearestDistSq = d; nearest = Axis.Z; }

        return nearest;
    }

    private static double distanceSqToRay(double px, double py, double pz,
                                          double cx, double cy, double cz,
                                          double lx, double ly, double lz,
                                          double reach) {
        double tox = px - cx, toy = py - cy, toz = pz - cz;
        double t = tox * lx + toy * ly + toz * lz;
        if (t < 0.0 || t > reach) return Double.MAX_VALUE;
        double qx = cx + lx * t, qy = cy + ly * t, qz = cz + lz * t;
        double dx = qx - px, dy = qy - py, dz = qz - pz;
        return dx * dx + dy * dy + dz * dz;
    }

    public static void beginLineDrag(Vec3d origin, Vec3d dir) {
        grabLineOrigin = origin;
        grabLineDir = dir.normalize();
        grabAppliedBlocks = 0;
        Vec3d[] ray = currentRay();
        grabT0 = ray == null ? Double.NaN : closestParamOnLine(grabLineOrigin, grabLineDir, ray[0], ray[1]);
    }

    public static void resetLineDrag() {
        grabLineOrigin = null;
        grabLineDir = null;
        grabT0 = Double.NaN;
        grabAppliedBlocks = 0;
    }

    public static int getGrabAppliedBlocks() {
        return grabAppliedBlocks;
    }

    public static void setGrabAppliedBlocks(int appliedBlocks) {
        grabAppliedBlocks = appliedBlocks;
    }

    public static int dragBlocks() {
        if (grabLineOrigin == null || grabLineDir == null) return Integer.MIN_VALUE;
        Vec3d[] ray = currentRay();
        if (ray == null) return Integer.MIN_VALUE;
        double t = closestParamOnLine(grabLineOrigin, grabLineDir, ray[0], ray[1]);
        if (Double.isNaN(t)) return Integer.MIN_VALUE;
        if (Double.isNaN(grabT0)) { grabT0 = t; return 0; }
        return (int) Math.round(t - grabT0);
    }

    public static Vec3d[] currentRay() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return null;
        // a held handle follows the cursor past the viewport's edge (the player's look there sent a ring back to its start)
        boolean inViewport = ViewportRaycastManager.isCursorInViewport()
                || SelectionGrabHandler.isGrabbing()
                || EntityGizmoController.isGrabbing();
        Vec3d o =(inViewport && ViewportRaycastManager.getCurrentRayOrigin() != null)
                ? ViewportRaycastManager.getCurrentRayOrigin() : mc.player.getCameraPosVec(1.0f);
        Vec3d d = (inViewport && ViewportRaycastManager.getCurrentRayDirection() != null)
                ? ViewportRaycastManager.getCurrentRayDirection() : mc.player.getRotationVec(1.0f);
        return new Vec3d[]{o, d};
    }

    public static double closestParamOnLine(Vec3d p0, Vec3d u, Vec3d o, Vec3d d) {
        Vec3d w0 = p0.subtract(o);
        double a = u.dotProduct(u);
        double b = u.dotProduct(d);
        double c = d.dotProduct(d);
        double dd = u.dotProduct(w0);
        double e = d.dotProduct(w0);
        double denom = a * c - b * b;
        if (Math.abs(denom) < 1e-6) return Double.NaN;
        return (b * e - c * dd) / denom;
    }

    public static Vec3d axisUnit(Axis axis) {
        return switch (axis) {
            case Y -> UNIT_Y;
            case Z -> UNIT_Z;
            default -> UNIT_X;
        };
    }

    public static Vec3d faceCenter(BlockPos p1, BlockPos p2, Face face) {
        double x1 = Math.min(p1.getX(), p2.getX()), x2 = Math.max(p1.getX(), p2.getX()) + 1;
        double y1 = Math.min(p1.getY(), p2.getY()), y2 = Math.max(p1.getY(), p2.getY()) + 1;
        double z1 = Math.min(p1.getZ(), p2.getZ()), z2 = Math.max(p1.getZ(), p2.getZ()) + 1;
        double mx = (x1 + x2) / 2, my = (y1 + y2) / 2, mz = (z1 + z2) / 2;
        return switch (face) {
            case X_MIN -> new Vec3d(x1, my, mz);
            case X_MAX -> new Vec3d(x2, my, mz);
            case Y_MIN -> new Vec3d(mx, y1, mz);
            case Y_MAX -> new Vec3d(mx, y2, mz);
            case Z_MIN -> new Vec3d(mx, my, z1);
            case Z_MAX -> new Vec3d(mx, my, z2);
            default -> new Vec3d(mx, my, mz);
        };
    }
}
