package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import dev.buildpali.gui.integration.CommandBuilder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * : 선택 박스 Face 핸들 드래그 시스템.
 *
 * <h3>사용법 (Axiom 스타일)</h3>
 * <ol>
 *   <li>선택 영역 근처에서 크로스헤어를 Face 핸들 위로 이동</li>
 *   <li>G 키를 눌러 "Grab 모드" 진입 — 가장 가까운 핸들이 활성화됨</li>
 *   <li>마우스를 이동해 해당 면을 확장/축소 (15px 이동마다 1블록)</li>
 *   <li>G 키 또는 ESC로 Grab 모드 종료</li>
 * </ol>
 *
 * <h3>핸들 색상 코딩</h3>
 * <ul>
 *   <li>X 축 면 — 빨강</li>
 *   <li>Y 축 면 — 초록</li>
 *   <li>Z 축 면 — 파랑</li>
 * </ul>
 */
public final class SelectionGrabHandler {

    public enum Face {
        NONE,
        X_MIN, X_MAX,
        Y_MIN, Y_MAX,
        Z_MIN, Z_MAX;

        /** 이 면의 법선 벡터 */
        public Vec3d normal() {
            return switch (this) {
                case X_MIN -> new Vec3d(-1, 0, 0);
                case X_MAX -> new Vec3d( 1, 0, 0);
                case Y_MIN -> new Vec3d( 0,-1, 0);
                case Y_MAX -> new Vec3d( 0, 1, 0);
                case Z_MIN -> new Vec3d( 0, 0,-1);
                case Z_MAX -> new Vec3d( 0, 0, 1);
                default    -> Vec3d.ZERO;
            };
        }

        /** 확장 명령 방향 ID */
        public String expandDir() {
            return switch (this) {
                case X_MIN -> "west";  case X_MAX -> "east";
                case Y_MIN -> "down";  case Y_MAX -> "up";
                case Z_MIN -> "north"; case Z_MAX -> "south";
                default    -> "up";
            };
        }
    }

    // ── 상태 ───────────────────────────────────────────
    private static Face hoveredFace  = Face.NONE;
    private static Face grabbedFace  = Face.NONE;

    /** Grab 시작 시 마우스 X 좌표 */
    private static double grabBaseMouseX = 0;
    /** Grab 시작 시 마우스 Y 좌표 */
    private static double grabBaseMouseY = 0;

    /** 마지막으로 명령을 보낸 픽셀 기준값 */
    private static double grabAccumX = 0;
    private static double grabAccumY = 0;

    /** 이동 1블록에 필요한 픽셀 수 */
    private static final double PX_PER_BLOCK = 15.0;

    private SelectionGrabHandler() {}

    // ── 매 틱 호출 (GuiEventHandler에서) ──────────────

    public static void tick() {
        if (grabbedFace != Face.NONE) return; // grab 중엔 hover 재계산 안 함
        EditorState f = EditorState.get();
        if (!f.hasSelection || f.selectionPos1 == null || f.selectionPos2 == null) {
            hoveredFace = Face.NONE;
            return;
        }
        hoveredFace = detectNearestHandle(f);
    }

    /**
     * 플레이어 시선에서 가장 가까운 Face 핸들을 감지한다.
     */
    private static Face detectNearestHandle(EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return Face.NONE;

        BlockPos p1 = f.selectionPos1, p2 = f.selectionPos2;
        double x1 = Math.min(p1.getX(), p2.getX()), y1 = Math.min(p1.getY(), p2.getY()), z1 = Math.min(p1.getZ(), p2.getZ());
        double x2 = Math.max(p1.getX(), p2.getX()) + 1, y2 = Math.max(p1.getY(), p2.getY()) + 1, z2 = Math.max(p1.getZ(), p2.getZ()) + 1;
        double mx = (x1 + x2) / 2, my = (y1 + y2) / 2, mz = (z1 + z2) / 2;

        // 플레이어 시선 방향
        Vec3d camPos = mc.player.getCameraPosVec(1.0f);
        Vec3d look   = mc.player.getRotationVec(1.0f);
        double reach = 12.0;

        // 핸들 위치 (각 면의 중심)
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
        double nearestDist = 2.5; // threshold (블록 단위)

        for (HandlePos hp : handles) {
            // 시선 선분에서 핸들까지 최단 거리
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

    // ── Grab 시작/종료 ─────────────────────────────────

    public static boolean startGrab(double mouseX, double mouseY) {
        if (hoveredFace == Face.NONE) return false;
        grabbedFace  = hoveredFace;
        grabBaseMouseX = mouseX;
        grabBaseMouseY = mouseY;
        grabAccumX = grabAccumY = 0;

        EditorState.get().showToast(
            "§b⊞ §fGrab: §e" + faceLabel(grabbedFace), false);
        return true;
    }

    public static void endGrab() {
        if (grabbedFace != Face.NONE) {
            EditorState.get().showToast("§8Grab 해제", false);
        }
        grabbedFace = Face.NONE;
        grabAccumX = grabAccumY = 0;
    }

    public static boolean isGrabbing() { return grabbedFace != Face.NONE; }
    public static Face getHoveredFace()  { return hoveredFace; }
    public static Face getGrabbedFace()  { return grabbedFace; }

    /**
     * 마우스 이동 델타를 받아 선택 영역을 실시간 갱신한다.
     * @param dx 마우스 X 델타 (픽셀)
     * @param dy 마우스 Y 델타 (픽셀)
     */
    public static void onMouseMove(double dx, double dy) {
        if (grabbedFace == Face.NONE) return;

        // 면의 법선 방향에 따라 마우스 축 선택
        Vec3d normal = grabbedFace.normal();
        // 주로 수평 이동 → X/Z 면, 수직 이동 → Y 면
        double accumulated;
        if (Math.abs(normal.y) > 0.5) {
            grabAccumY += dy;
            accumulated = grabAccumY;
        } else {
            grabAccumX += dx;
            accumulated = grabAccumX;
        }

        // PX_PER_BLOCK 픽셀마다 1블록 이동
        int blocks = (int)(accumulated / PX_PER_BLOCK);
        if (blocks == 0) return;

        // 기준 누적값 조정
        if (Math.abs(normal.y) > 0.5) grabAccumY -= blocks * PX_PER_BLOCK;
        else                           grabAccumX -= blocks * PX_PER_BLOCK;

        // 방향 결정: 법선 방향이 양수이면 앞으로 움직여야 확장, 아니면 반대
        // dx>0 (오른쪽 / 아래) → X+/Z+/Y- 면 확장, X-/Z-/Y+ 면 축소
        int amount = (int)(blocks * Math.signum(accumulated < 0 ? -1 : 1));

        if (amount > 0) {
            CommandBuilder.sendCommand("sel expand " + amount + " " + grabbedFace.expandDir());
        } else if (amount < 0) {
            CommandBuilder.sendCommand("sel contract " + (-amount) + " " + grabbedFace.expandDir());
        }
    }

    private static String faceLabel(Face face) {
        return switch (face) {
            case X_MIN -> "-X (서쪽)"; case X_MAX -> "+X (동쪽)";
            case Y_MIN -> "-Y (아래)"; case Y_MAX -> "+Y (위)";
            case Z_MIN -> "-Z (북쪽)"; case Z_MAX -> "+Z (남쪽)";
            default    -> "없음";
        };
    }
}



