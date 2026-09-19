package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.modal.DecisionModalScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;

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

    private static double grabAccumX = 0;
    private static double grabAccumY = 0;

    // 빌더 모드(move/stack) 축 그랩: 드래그 동안 누적만 하고 릴리스 시 1회 적용.
    private static int    builderPendingBlocks = 0;
    private static String builderPendingDir = "";

    // 빌더 rotate/flip: 축 핸들 드래그로 90° 단계 / 반전 축을 정하고 릴리스 시 1회 적용.
    private static final double ROTATE_PX_PER_STEP = 40.0;
    private static final double FLIP_ARM_PX = 30.0;
    private static double rotateAccumPx = 0;
    private static int    builderRotateDegrees = 0;
    private static double flipAccumPx = 0;
    private static boolean builderFlipArmed = false;

    private static final double PX_PER_BLOCK = 15.0;

    // 광선-축 투영 드래그: 잡은 핸들이 월드 공간의 직선을 정의하고, 매 프레임 커서 광선을
    // 그 직선에 투영해 "잡기 시작 지점에서 몇 블록 왔는가"를 구한다. 카메라 방향과 무관하고
    // 부호가 구성상 올바르다. (이전의 픽셀 누적 방식은 부호를 두 번 곱해 항상 +방향만 나왔다.)
    private static Vec3d grabLineOrigin = null;
    private static Vec3d grabLineDir = null;
    private static double grabT0 = Double.NaN;
    private static int grabAppliedBlocks = 0;

    // 빌더 extrude: 면 핸들 드래그 = 면을 밀어내기(+)/깎기(-). 릴리스 시 1회 적용.
    private static int builderExtrudeBlocks = 0;
    private static SelectionObject3D objectPreview = null;
    private static boolean overlapModalOpen = false;
    private static int pendingShiftAmount = 0;
    private static final int MAX_COLLISION_SCAN_BLOCKS = 120000;

    private SelectionGrabHandler() {}

    public static void tick() {
        if (isGrabbing()) return;
        EditorState f = EditorState.get();
        if (!f.hasSelection || f.selectionPos1 == null || f.selectionPos2 == null) {
            hoveredFace = Face.NONE;
            hoveredAxis = Axis.NONE;
            return;
        }

        hoveredFace = detectNearestFace(f.selectionPos1, f.selectionPos2);
        hoveredAxis = detectNearestAxis(f.selectionPos1, f.selectionPos2);
    }

    private static Face detectNearestFace(BlockPos pos1, BlockPos pos2) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return Face.NONE;

        double x1 = Math.min(pos1.getX(), pos2.getX());
        double y1 = Math.min(pos1.getY(), pos2.getY());
        double z1 = Math.min(pos1.getZ(), pos2.getZ());
        double x2 = Math.max(pos1.getX(), pos2.getX()) + 1;
        double y2 = Math.max(pos1.getY(), pos2.getY()) + 1;
        double z2 = Math.max(pos1.getZ(), pos2.getZ()) + 1;
        double mx = (x1 + x2) / 2;
        double my = (y1 + y2) / 2;
        double mz = (z1 + z2) / 2;

        boolean inViewport = ViewportRaycastManager.isCursorInViewport();
        Vec3d camPos = (inViewport && ViewportRaycastManager.getCurrentRayOrigin() != null)
                ? ViewportRaycastManager.getCurrentRayOrigin() : mc.player.getCameraPosVec(1.0f);
        Vec3d look = (inViewport && ViewportRaycastManager.getCurrentRayDirection() != null)
                ? ViewportRaycastManager.getCurrentRayDirection() : mc.player.getRotationVec(1.0f);
        double reach = inViewport ? 64.0 : 12.0;

        record HandlePos(Face face, double hx, double hy, double hz) {}
        HandlePos[] handles = {
                new HandlePos(Face.X_MIN, x1, my, mz),
                new HandlePos(Face.X_MAX, x2, my, mz),
                new HandlePos(Face.Y_MIN, mx, y1, mz),
                new HandlePos(Face.Y_MAX, mx, y2, mz),
                new HandlePos(Face.Z_MIN, mx, my, z1),
                new HandlePos(Face.Z_MAX, mx, my, z2),
        };

        Face nearest = Face.NONE;
        double nearestDist = 2.5;
        for (HandlePos hp : handles) {
            Vec3d toHandle = new Vec3d(hp.hx() - camPos.x, hp.hy() - camPos.y, hp.hz() - camPos.z);
            double t = toHandle.dotProduct(look);
            if (t < 0 || t > reach) continue;
            Vec3d closest = camPos.add(look.multiply(t));
            double dist = closest.distanceTo(new Vec3d(hp.hx(), hp.hy(), hp.hz()));
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = hp.face();
            }
        }
        return nearest;
    }

    private static Axis detectNearestAxis(BlockPos pos1, BlockPos pos2) {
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

        record AxisPos(Axis axis, double x, double y, double z) {}
        AxisPos[] handles = {
                new AxisPos(Axis.X, cx + xLen, cy, cz),
                new AxisPos(Axis.Y, cx, cy + yLen, cz),
                new AxisPos(Axis.Z, cx, cy, cz + zLen)
        };

        Axis nearest = Axis.NONE;
        double nearestDist = 1.3;
        for (AxisPos hp : handles) {
            Vec3d toHandle = new Vec3d(hp.x() - camPos.x, hp.y() - camPos.y, hp.z() - camPos.z);
            double t = toHandle.dotProduct(look);
            if (t < 0 || t > reach) continue;
            Vec3d closest = camPos.add(look.multiply(t));
            double dist = closest.distanceTo(new Vec3d(hp.x(), hp.y(), hp.z()));
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = hp.axis();
            }
        }
        return nearest;
    }

    public static boolean startGrab(double mouseX, double mouseY) {
        if (hoveredFace == Face.NONE) return false;
        grabbedFace = hoveredFace;
        grabbedAxis = Axis.NONE;
        objectPreview = null;
        resetAccum();
        builderExtrudeBlocks = 0;
        EditorState fs = EditorState.get();
        if (fs.selectionPos1 != null && fs.selectionPos2 != null) {
            beginLineDrag(faceCenter(fs.selectionPos1, fs.selectionPos2, grabbedFace), grabbedFace.normal());
        }
        EditorState.get().showToast(Text.translatable("gui.grab.face_toast", faceLabel(grabbedFace)).getString(), false);
        return true;
    }

    public static boolean startObjectGrab(double mouseX, double mouseY) {
        EditorState f = EditorState.get();
        if (hoveredAxis == Axis.NONE || f.selectionPos1 == null || f.selectionPos2 == null) return false;
        grabbedAxis = hoveredAxis;
        grabbedFace = Face.NONE;
        objectPreview = SelectionObject3D.from(f.selectionPos1, f.selectionPos2);
        resetAccum();
        beginLineDrag(new Vec3d(objectPreview.centerX(), objectPreview.centerY(), objectPreview.centerZ()),
                      axisUnit(grabbedAxis));
        builderPendingBlocks = 0;
        builderPendingDir = "";
        resetRotateFlip();
        String bt = f.builderTool == null ? "" : f.builderTool;
        if ("move".equals(bt) || "clone".equals(bt)) {
            // 실블록 드래그 프리뷰용 스냅샷 요청 (AXIOM 스타일 — 와이어프레임 대신 실제 블록 텍스처)
            GuiEditorPackets.builderSnapshot();
        }
        f.showToast((bt.isEmpty() ? "§d⬚ §fObject Grab: §e" : "§d⬚ §f" + bt + ": §e") + axisLabel(grabbedAxis), false);
        return true;
    }

    public static void endGrab() {
        boolean wasGrabbing = isGrabbing();
        // 빌더 모드: 릴리스 시 누적 오프셋을 1회 명령으로 적용 (드래그 중 스팸/undo 폭발 방지)
        String bt = EditorState.get().builderTool;
        if (grabbedFace != Face.NONE && "extrude".equals(bt) && builderExtrudeBlocks != 0) {
            GuiEditorPackets.op("extrude_sel", builderExtrudeBlocks, grabbedFace.expandDir());
        }
        if (grabbedAxis != Axis.NONE && "rotate".equals(bt) && builderRotateDegrees != 0) {
            GuiEditorPackets.op("rotate_sel", builderRotateDegrees);
        }
        if (grabbedAxis != Axis.NONE && "flip".equals(bt) && builderFlipArmed) {
            GuiEditorPackets.op("flip_sel", 1, axisName(grabbedAxis));
        }
        if (grabbedAxis != Axis.NONE && bt != null && !bt.isEmpty() && builderPendingBlocks != 0) {
            int n = Math.abs(builderPendingBlocks);
            switch (bt) {
                case "move"  -> GuiEditorPackets.op("move", n, builderPendingDir);
                case "clone" -> GuiEditorPackets.op("clone", n, builderPendingDir);
                case "stack" -> {
                    int len = axisLength(grabbedAxis);
                    int count = Math.max(1, n / Math.max(1, len));
                    GuiEditorPackets.op("stack", count, builderPendingDir);
                }
                default -> { }
            }
        }
        if (wasGrabbing) {
            EditorState.get().showToast(Text.translatable("gui.grab.release_toast").getString(), false);
        }
        grabbedFace = Face.NONE;
        grabbedAxis = Axis.NONE;
        objectPreview = null;
        overlapModalOpen = false;
        pendingShiftAmount = 0;
        builderPendingBlocks = 0;
        builderPendingDir = "";
        builderExtrudeBlocks = 0;
        resetRotateFlip();
        resetAccum();
        grabLineOrigin = null;
        grabLineDir = null;
        grabT0 = Double.NaN;
        grabAppliedBlocks = 0;
    }

    /**
     * 진행 중인 Grab 변환 상태를 모두 되돌리고 취소한다 (Esc 키 또는 우클릭).
     */
    public static void cancelGrab() {
        if (!isGrabbing()) return;
        grabbedFace = Face.NONE;
        grabbedAxis = Axis.NONE;
        objectPreview = null;
        overlapModalOpen = false;
        pendingShiftAmount = 0;
        builderPendingBlocks = 0;
        builderPendingDir = "";
        builderExtrudeBlocks = 0;
        resetRotateFlip();
        resetAccum();
        grabLineOrigin = null;
        grabLineDir = null;
        grabT0 = Double.NaN;
        grabAppliedBlocks = 0;
        EditorState.get().showToast(Text.translatable("gui.grab.cancelled_toast").getString(), false);
    }

    /**
     * Grab 변환 축을 특정 축(X, Y, Z)으로 고정/전환한다 (X/Y/Z 키).
     */
    public static void setAxisConstraint(Axis axis) {
        if (axis == null || axis == Axis.NONE) return;
        EditorState f = EditorState.get();
        if (f.selectionPos1 == null || f.selectionPos2 == null) return;

        grabbedAxis = axis;
        grabbedFace = Face.NONE;
        if (objectPreview == null) {
            objectPreview = SelectionObject3D.from(f.selectionPos1, f.selectionPos2);
        }
        resetAccum();
        beginLineDrag(new Vec3d(objectPreview.centerX(), objectPreview.centerY(), objectPreview.centerZ()),
                      axisUnit(grabbedAxis));
        builderPendingBlocks = 0;
        builderPendingDir = "";
        resetRotateFlip();
        f.showToast(Text.translatable("gui.grab.axis_locked_toast", axisLabel(grabbedAxis)).getString(), false);
    }

    /**
     * 키보드 단축키(G: Move Grab, E: Extrude Grab)로부터 변환을 시작한다.
     */
    public static boolean startGrabFromKeyboard(boolean extrude) {
        EditorState f = EditorState.get();
        if (!f.hasSelection || f.selectionPos1 == null || f.selectionPos2 == null) {
            f.showToast(Text.translatable("gui.grab.no_selection").getString(), false);
            return false;
        }

        if (extrude) {
            Face targetFace = (hoveredFace != Face.NONE) ? hoveredFace : detectNearestFace(f.selectionPos1, f.selectionPos2);
            if (targetFace == Face.NONE) {
                targetFace = Face.Y_MAX;
            }
            grabbedFace = targetFace;
            grabbedAxis = Axis.NONE;
            objectPreview = null;
            resetAccum();
            builderExtrudeBlocks = 0;
            beginLineDrag(faceCenter(f.selectionPos1, f.selectionPos2, grabbedFace), grabbedFace.normal());
            f.showToast(Text.translatable("gui.grab.extrude_toast", faceLabel(grabbedFace)).getString(), false);
            return true;
        } else {
            Axis targetAxis = (hoveredAxis != Axis.NONE) ? hoveredAxis : detectNearestAxis(f.selectionPos1, f.selectionPos2);
            if (targetAxis == Axis.NONE) {
                targetAxis = Axis.X;
            }
            grabbedAxis = targetAxis;
            grabbedFace = Face.NONE;
            objectPreview = SelectionObject3D.from(f.selectionPos1, f.selectionPos2);
            resetAccum();
            beginLineDrag(new Vec3d(objectPreview.centerX(), objectPreview.centerY(), objectPreview.centerZ()),
                          axisUnit(grabbedAxis));
            builderPendingBlocks = 0;
            builderPendingDir = "";
            resetRotateFlip();
            String bt = f.builderTool == null ? "" : f.builderTool;
            if ("move".equals(bt) || "clone".equals(bt)) {
                GuiEditorPackets.builderSnapshot();
            }
            f.showToast(Text.translatable("gui.grab.move_toast", axisLabel(grabbedAxis)).getString(), false);
            return true;
        }
    }

    // ------------------------------------------------------ ray-axis projection

    private static void beginLineDrag(Vec3d origin, Vec3d dir) {
        grabLineOrigin = origin;
        grabLineDir = dir.normalize();
        grabAppliedBlocks = 0;
        Vec3d[] ray = currentRay();
        grabT0 = ray == null ? Double.NaN : closestParamOnLine(grabLineOrigin, grabLineDir, ray[0], ray[1]);
    }

    /**
     * Blocks travelled along the grabbed line since the grab began, or
     * {@link Integer#MIN_VALUE} when the cursor ray is parallel to the line
     * (looking straight down the axis), where no drag is meaningful.
     */
    private static int dragBlocks() {
        if (grabLineOrigin == null || grabLineDir == null) return Integer.MIN_VALUE;
        Vec3d[] ray = currentRay();
        if (ray == null) return Integer.MIN_VALUE;
        double t = closestParamOnLine(grabLineOrigin, grabLineDir, ray[0], ray[1]);
        if (Double.isNaN(t)) return Integer.MIN_VALUE;
        if (Double.isNaN(grabT0)) { grabT0 = t; return 0; }
        return (int) Math.round(t - grabT0);
    }

    private static Vec3d[] currentRay() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return null;
        boolean inViewport = ViewportRaycastManager.isCursorInViewport();
        Vec3d o = (inViewport && ViewportRaycastManager.getCurrentRayOrigin() != null)
                ? ViewportRaycastManager.getCurrentRayOrigin() : mc.player.getCameraPosVec(1.0f);
        Vec3d d = (inViewport && ViewportRaycastManager.getCurrentRayDirection() != null)
                ? ViewportRaycastManager.getCurrentRayDirection() : mc.player.getRotationVec(1.0f);
        return new Vec3d[]{o, d};
    }

    /**
     * Parameter {@code t} of the point on line {@code p0 + t*u} closest to the
     * ray {@code o + s*d} (closest approach of two lines). NaN when parallel.
     */
    static double closestParamOnLine(Vec3d p0, Vec3d u, Vec3d o, Vec3d d) {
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

    private static Vec3d axisUnit(Axis axis) {
        return switch (axis) {
            case Y -> new Vec3d(0, 1, 0);
            case Z -> new Vec3d(0, 0, 1);
            default -> new Vec3d(1, 0, 0);
        };
    }

    private static Vec3d faceCenter(BlockPos p1, BlockPos p2, Face face) {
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

    /**
     * 빌더 extrude 프리뷰: 밀어낸(+) 또는 깎아낼(-) 층이 차지할 박스. 드래그 중이 아니면 null.
     */
    public static BlockPos[] builderExtrudePreview() {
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

    private static void resetRotateFlip() {
        rotateAccumPx = 0;
        builderRotateDegrees = 0;
        flipAccumPx = 0;
        builderFlipArmed = false;
    }

    private static String axisName(Axis axis) {
        return switch (axis) {
            case Y -> "y";
            case Z -> "z";
            default -> "x";
        };
    }

    /**
     * 빌더 rotate 프리뷰: 회전 결과가 차지할 박스. 서버의
     * ClipboardEngine.transformSelectionInPlace 와 같은 중심 고정 계산을 써서,
     * 미리보기 박스와 실제 결과가 정확히 겹친다. 드래그 중이 아니면 null.
     */
    public static BlockPos[] builderRotatePreview() {
        String bt = EditorState.get().builderTool;
        if (!"rotate".equals(bt) || grabbedAxis == Axis.NONE || builderRotateDegrees == 0) return null;
        EditorState f = EditorState.get();
        if (f.selectionPos1 == null || f.selectionPos2 == null) return null;
        int minX = Math.min(f.selectionPos1.getX(), f.selectionPos2.getX());
        int maxX = Math.max(f.selectionPos1.getX(), f.selectionPos2.getX());
        int minY = Math.min(f.selectionPos1.getY(), f.selectionPos2.getY());
        int maxY = Math.max(f.selectionPos1.getY(), f.selectionPos2.getY());
        int minZ = Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ());
        int maxZ = Math.max(f.selectionPos1.getZ(), f.selectionPos2.getZ());
        int w = maxX - minX, l = maxZ - minZ;
        boolean swap = builderRotateDegrees == 90 || builderRotateDegrees == 270;
        int nw = swap ? l : w, nl = swap ? w : l;
        int nMinX = minX + Math.floorDiv(w - nw, 2);
        int nMinZ = minZ + Math.floorDiv(l - nl, 2);
        return new BlockPos[]{ new BlockPos(nMinX, minY, nMinZ), new BlockPos(nMinX + nw, maxY, nMinZ + nl) };
    }

    private static int axisLength(Axis axis) {
        EditorState f = EditorState.get();
        if (f.selectionPos1 == null || f.selectionPos2 == null) return 1;
        return switch (axis) {
            case X -> Math.abs(f.selectionPos2.getX() - f.selectionPos1.getX()) + 1;
            case Y -> Math.abs(f.selectionPos2.getY() - f.selectionPos1.getY()) + 1;
            case Z -> Math.abs(f.selectionPos2.getZ() - f.selectionPos1.getZ()) + 1;
            default -> 1;
        };
    }

    public static boolean isGrabbing() {
        return grabbedFace != Face.NONE || grabbedAxis != Axis.NONE;
    }

    public static boolean isObjectGrabbing() {
        return grabbedAxis != Axis.NONE;
    }

    /** 빌더 stack 프리뷰용: 현재 드래그가 만들 복제 개수 (0 = 없음). */
    public static int builderStackCount() {
        String bt = EditorState.get().builderTool;
        if (!"stack".equals(bt) || grabbedAxis == Axis.NONE || builderPendingBlocks == 0) return 0;
        return Math.max(1, Math.abs(builderPendingBlocks) / Math.max(1, axisLength(grabbedAxis)));
    }

    /** 빌더 stack 프리뷰용: 복제 방향 오프셋 (블록 단위, 축 1개만 non-zero). */
    public static int[] builderStackStep() {
        int len = axisLength(grabbedAxis);
        int sign = builderPendingBlocks >= 0 ? 1 : -1;
        return switch (grabbedAxis) {
            case X -> new int[]{sign * len, 0, 0};
            case Y -> new int[]{0, sign * len, 0};
            case Z -> new int[]{0, 0, sign * len};
            default -> new int[]{0, 0, 0};
        };
    }

    /**
     * 빌더 clone 프리뷰용: 드래그로 밀어낸 원시 블록 오프셋 (stack과 달리 선택 크기의
     * 배수로 스냅하지 않고 드래그한 만큼 그대로 — 원본은 그 자리에 남는다).
     * 드래그 중이 아니거나 clone 모드가 아니면 null.
     */
    public static int[] builderCloneOffset() {
        String bt = EditorState.get().builderTool;
        if (!"clone".equals(bt) || grabbedAxis == Axis.NONE || builderPendingBlocks == 0) return null;
        return switch (grabbedAxis) {
            case X -> new int[]{builderPendingBlocks, 0, 0};
            case Y -> new int[]{0, builderPendingBlocks, 0};
            case Z -> new int[]{0, 0, builderPendingBlocks};
            default -> null;
        };
    }

    /**
     * 빌더 move/clone 실블록 고스트 프리뷰용 원시 드래그 오프셋 (블록 단위, 축 1개만
     * non-zero). move/clone 둘 다 대상 — stack은 별도의 반복 고스트를 쓴다.
     * 드래그 중이 아니면 null.
     */
    public static int[] builderGhostOffset() {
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
        if (objectPreview != null && isObjectGrabbing()) {
            return objectPreview.previewPos1();
        }
        return state.selectionPos1;
    }

    public static BlockPos getRenderPos2(EditorState state) {
        if (objectPreview != null && isObjectGrabbing()) {
            return objectPreview.previewPos2();
        }
        return state.selectionPos2;
    }

    public static void onMouseMove(double dx, double dy) {
        if (grabbedFace != Face.NONE) {
            handleFaceGrabMove(dx, dy);
            return;
        }
        if (grabbedAxis != Axis.NONE) {
            handleObjectGrabMove(dx, dy);
        }
    }

    private static void handleFaceGrabMove(double dx, double dy) {
        // 면 법선 방향 직선 위로 커서를 투영: +는 바깥(확장), -는 안쪽(축소).
        int blocks = dragBlocks();
        if (blocks == Integer.MIN_VALUE) return;
        int delta = blocks - grabAppliedBlocks;
        if (delta == 0) return;
        grabAppliedBlocks = blocks;

        if ("extrude".equals(EditorState.get().builderTool)) {
            builderExtrudeBlocks = blocks;
            EditorState.get().showToast(blocks > 0 ? "§d⇥ §fextrude +" + blocks
                                                   : "§d⇤ §fcarve " + (-blocks), false);
            return;
        }
        if (delta > 0) {
            GuiEditorPackets.op("expand", delta, grabbedFace.expandDir());
        } else {
            GuiEditorPackets.op("contract", -delta, grabbedFace.expandDir());
        }
    }

    private static void handleObjectGrabMove(double dx, double dy) {
        String mode = EditorState.get().builderTool;
        if ("rotate".equals(mode)) {
            // 가로 드래그 40px 마다 90° (오른쪽 = 시계 방향). 어느 축 핸들이든 같다.
            rotateAccumPx += dx;
            int steps = (int) (rotateAccumPx / ROTATE_PX_PER_STEP);
            int deg = Math.floorMod(steps * 90, 360);
            if (deg != builderRotateDegrees) {
                builderRotateDegrees = deg;
                EditorState.get().showToast(deg == 0 ? "§d↻ §7cancel" : "§d↻ §f" + deg + "°", false);
            }
            return;
        }
        if ("flip".equals(mode)) {
            // 잡은 축 핸들을 조금 끌면 그 축으로 반전이 무장된다.
            flipAccumPx += Math.abs(dx) + Math.abs(dy);
            boolean armed = flipAccumPx >= FLIP_ARM_PX;
            if (armed != builderFlipArmed) {
                builderFlipArmed = armed;
                if (armed) {
                    EditorState.get().showToast("§d⇋ §fflip "
                            + axisName(grabbedAxis).toUpperCase(java.util.Locale.ROOT), false);
                }
            }
            return;
        }

        // 축 직선 위로 커서를 투영해 잡기 시작점부터의 절대 블록 수를 구한다 (부호 포함).
        int blocks = dragBlocks();
        if (blocks == Integer.MIN_VALUE) return;
        int amount = blocks - grabAppliedBlocks;
        if (amount == 0) return;
        grabAppliedBlocks = blocks;

        // 빌더 모드(move/stack): 드래그 동안 누적 + 프리뷰만, 명령은 릴리스 시 endGrab 에서.
        String bt = EditorState.get().builderTool;
        if (bt != null && !bt.isEmpty()) {
            builderPendingBlocks = blocks;
            builderPendingDir = directionForAxis(grabbedAxis, builderPendingBlocks >= 0 ? 1 : -1);
            // move 는 박스가 따라가고, stack 은 원본 박스 고정(반복 고스트는 렌더러가 표시).
            if ("move".equals(bt) && objectPreview != null) {
                int sx = grabbedAxis == Axis.X ? amount : 0;
                int sy = grabbedAxis == Axis.Y ? amount : 0;
                int sz = grabbedAxis == Axis.Z ? amount : 0;
                objectPreview = objectPreview.shift(sx, sy, sz);
            }
            return;
        }

        EditorState.OverlapResolutionPolicy policy = EditorState.get().overlapResolutionPolicy;
        CollisionCheckResult collision = checkCollisionForShift(amount);
        if (collision.hasCollision()) {
            if (policy == EditorState.OverlapResolutionPolicy.ALWAYS_CANCEL) {
                EditorState.get().showToast(Text.translatable("gui.grab.policy_cancel_toast").getString(), true);
                return;
            }
            if (policy == EditorState.OverlapResolutionPolicy.ASK) {
                openOverlapModal(amount, collision);
                return;
            }
        }

        applyObjectShift(amount);
    }

    private static String directionForAxis(Axis axis, int dirSign) {
        return switch (axis) {
            case X -> dirSign > 0 ? "east" : "west";
            case Y -> dirSign > 0 ? "up" : "down";
            case Z -> dirSign > 0 ? "south" : "north";
            default -> "east";
        };
    }

    private static void resetAccum() {
        grabAccumX = 0;
        grabAccumY = 0;
    }

    private static void applyObjectShift(int amount) {
        if (amount == 0 || grabbedAxis == Axis.NONE) {
            return;
        }
        int dir = amount > 0 ? 1 : -1;
        String axisDir = directionForAxis(grabbedAxis, dir);
        GuiEditorPackets.op("sel_shift", Math.abs(amount), axisDir);

        if (objectPreview != null) {
            int sx = 0, sy = 0, sz = 0;
            if (grabbedAxis == Axis.X) sx = amount;
            if (grabbedAxis == Axis.Y) sy = amount;
            if (grabbedAxis == Axis.Z) sz = amount;
            objectPreview = objectPreview.shift(sx, sy, sz);
        }
    }

    private static CollisionCheckResult checkCollisionForShift(int amount) {
        if (objectPreview == null || grabbedAxis == Axis.NONE || amount == 0) {
            return CollisionCheckResult.none();
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client != null ? client.world : null;
        if (world == null) {
            return CollisionCheckResult.none();
        }

        BlockPos srcPos1 = objectPreview.previewPos1();
        BlockPos srcPos2 = objectPreview.previewPos2();
        int dx = grabbedAxis == Axis.X ? amount : 0;
        int dy = grabbedAxis == Axis.Y ? amount : 0;
        int dz = grabbedAxis == Axis.Z ? amount : 0;
        BlockPos dstPos1 = srcPos1.add(dx, dy, dz);
        BlockPos dstPos2 = srcPos2.add(dx, dy, dz);

        int minX = Math.min(dstPos1.getX(), dstPos2.getX());
        int maxX = Math.max(dstPos1.getX(), dstPos2.getX());
        int minY = Math.min(dstPos1.getY(), dstPos2.getY());
        int maxY = Math.max(dstPos1.getY(), dstPos2.getY());
        int minZ = Math.min(dstPos1.getZ(), dstPos2.getZ());
        int maxZ = Math.max(dstPos1.getZ(), dstPos2.getZ());

        long volume = ((long) (maxX - minX + 1)) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > MAX_COLLISION_SCAN_BLOCKS) {
            return CollisionCheckResult.skipped();
        }

        int srcMinX = Math.min(srcPos1.getX(), srcPos2.getX());
        int srcMaxX = Math.max(srcPos1.getX(), srcPos2.getX());
        int srcMinY = Math.min(srcPos1.getY(), srcPos2.getY());
        int srcMaxY = Math.max(srcPos1.getY(), srcPos2.getY());
        int srcMinZ = Math.min(srcPos1.getZ(), srcPos2.getZ());
        int srcMaxZ = Math.max(srcPos1.getZ(), srcPos2.getZ());

        int collisions = 0;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (x >= srcMinX && x <= srcMaxX
                            && y >= srcMinY && y <= srcMaxY
                            && z >= srcMinZ && z <= srcMaxZ) {
                        continue;
                    }
                    mutable.set(x, y, z);
                    if (!world.getBlockState(mutable).isAir()) {
                        collisions++;
                    }
                }
            }
        }
        return new CollisionCheckResult(collisions, false);
    }

    private static void openOverlapModal(int amount, CollisionCheckResult result) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || overlapModalOpen || client.currentScreen != null) {
            return;
        }

        overlapModalOpen = true;
        pendingShiftAmount = amount;
        String line1 = result.skippedCheck
                ? Text.translatable("gui.grab.modal.skipped").getString()
                : Text.translatable("gui.grab.modal.collision", result.collisionCount).getString();
        final DecisionModalScreen[] ref = new DecisionModalScreen[1];
        DecisionModalScreen screen = new DecisionModalScreen(
                Text.translatable("gui.grab.modal.title").getString(),
                Text.translatable("gui.grab.modal.header").getString(),
                line1,
                Text.translatable("gui.grab.modal.warning").getString(),
                Text.translatable("gui.grab.modal.remember").getString(),
                Text.translatable("gui.grab.modal.allow").getString(),
                Text.translatable("gui.grab.modal.cancel").getString(),
                0xFFEFB06B,
                () -> {
                    if (ref[0] != null && ref[0].rememberChoice()) {
                        SelectionOverlapPolicyManager.persist(EditorState.OverlapResolutionPolicy.ALWAYS_ALLOW);
                    }
                    applyObjectShift(pendingShiftAmount);
                    overlapModalOpen = false;
                    pendingShiftAmount = 0;
                },
                () -> {
                    if (ref[0] != null && ref[0].rememberChoice()) {
                        SelectionOverlapPolicyManager.persist(EditorState.OverlapResolutionPolicy.ALWAYS_CANCEL);
                    }
                    overlapModalOpen = false;
                    pendingShiftAmount = 0;
                }
        );
        ref[0] = screen;
        client.setScreen(screen);
    }

    private record CollisionCheckResult(int collisionCount, boolean skippedCheck) {
        static CollisionCheckResult none() {
            return new CollisionCheckResult(0, false);
        }

        static CollisionCheckResult skipped() {
            return new CollisionCheckResult(0, true);
        }

        boolean hasCollision() {
            return skippedCheck || collisionCount > 0;
        }
    }

    private static String faceLabel(Face face) {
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

    private static String axisLabel(Axis axis) {
        return switch (axis) {
            case X -> Text.translatable("gui.grab.axis.x").getString();
            case Y -> Text.translatable("gui.grab.axis.y").getString();
            case Z -> Text.translatable("gui.grab.axis.z").getString();
            default -> Text.translatable("gui.grab.axis.none").getString();
        };
    }
}
