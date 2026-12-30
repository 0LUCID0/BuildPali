package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.common.math.FlightSpeedSteps;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 *  BuildPali 에디터 카메라 관리자 (Axiom 스타일 독립 Freecam / 6DOF 비행 엔진)
 *
 * <p>플레이어 엔티티 본체와 분리된 가상 카메라 뷰포트를 제공합니다.
 * 서버로 불필요한 이동 패킷을 전송하지 않으므로 러버밴딩이나 낙하 대미지 없이
 * 100% NoClip 자유 비행, Orbit(공전), Pan(패닝), 휠 속도 조절이 가능합니다.</p>
 */
@Environment(EnvType.CLIENT)
public final class EditorCameraManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-camera");

    private static boolean active = false;

    // 카메라 위치 및 각도
    private static Vec3d pos = Vec3d.ZERO;
    private static Vec3d prevPos = Vec3d.ZERO;
    private static float yaw = 0.0f;
    private static float prevYaw = 0.0f;
    private static float pitch = 0.0f;
    private static float prevPitch = 0.0f;

    // 비행 속도 (기본 1.0f, 마우스 휠로 0.05f ~ 20.0f 조절)
    private static float flightSpeed = 1.0f;
    private static final float MIN_FLIGHT_SPEED = 0.05f;
    private static final float MAX_FLIGHT_SPEED = 20.0f;

    // 원래 플레이어 상태 보존
    private static Vec3d savedPlayerPos = Vec3d.ZERO;
    private static Vec3d initialEyePos;
    private static float savedPlayerYaw = 0.0f;
    private static float savedPlayerPitch = 0.0f;

    // Orbit 피봇 기준점 및 거리
    private static Vec3d orbitPivot = null;
    private static double orbitDistance = 10.0;

    private EditorCameraManager() {}

    public static boolean isActive() {
        return active;
    }

    public static void toggle(MinecraftClient client) {
        if (active) {
            disable(client);
        } else {
            enable(client);
        }
    }

    public static void enable(MinecraftClient client) {
        enable(client, false);
    }

    public static void enable(MinecraftClient client, boolean silent) {
        if (client == null || client.player == null) return;
        if (active) return; // 이미 활성화된 경우 위치 재설정 방지 (리사이즈 등)

        active = true;

        savedPlayerPos = client.player.getPos();
        savedPlayerYaw = client.player.getYaw();
        savedPlayerPitch = client.player.getPitch();

        // 플레이어의 눈 위치에서 카메라 시작
        pos = client.player.getEyePos();
        initialEyePos = pos;
        prevPos = pos;
        yaw = client.player.getYaw();
        prevYaw = yaw;
        pitch = client.player.getPitch();
        prevPitch = pitch;

        // 동기화된 기본 비행 속도 적용
        flightSpeed = (float) Math.max(0.2, EditorState.get().flightSpeed);

        LOGGER.debug("Editor Camera Mode activated at {}", pos);
        if (!silent) {
            showFeedback(client, Text.translatable("gui.editor_cam.activated", String.format("%.1f", flightSpeed)).getString());
        }
    }

    public static void disable(MinecraftClient client) {
        disable(client, false);
    }

    public static void disable(MinecraftClient client, boolean silent) {
        if (!active) return;

        active = false;
        orbitPivot = null;

        LOGGER.debug("Editor Camera Mode deactivated");
        if (client != null && !silent) {
            showFeedback(client, Text.translatable("gui.editor_cam.deactivated").getString());
        }
    }

    public static void tick() {
        if (!active) return;
        prevPos = pos;
        prevYaw = yaw;
        prevPitch = pitch;
    }

    /**
     * 마우스 휠 스크롤로 비행 속도 실시간 가감 (Axiom/Unreal 스타일)
     */
    public static void handleScrollSpeed(double scrollDelta, MinecraftClient client) {
        if (!active || scrollDelta == 0.0) return;

        // fixed steps, so 0.9 goes to 1.0 (x1.2 made it 1.08, shown as 1.1)
        float next = FlightSpeedSteps.next(flightSpeed, scrollDelta > 0);
        flightSpeed = Math.max(MIN_FLIGHT_SPEED, Math.min(MAX_FLIGHT_SPEED, next));
        FirstPersonToolMode.syncSpeedFromCamera(flightSpeed);
        EditorState.get().flightSpeed = flightSpeed;

        if (client != null) {
            showFeedback(client, Text.translatable("gui.editor_cam.speed", FlightSpeedSteps.format(flightSpeed)).getString());
        }
    }

    /**
     * WASD + Space/Shift 6DOF 비행 이동 처리
     */
    public static void moveFlight(boolean fwd, boolean bwd, boolean left, boolean right,
                                  boolean up, boolean down, boolean boost, float dt) {
        if (!active) return;

        // boost: the settings' sprint multiplier (2.0-8.0, 2.5 by default)
        float boostBy = (float) Math.max(1.0, Math.min(8.0, EditorState.get().shiftSpeedMultiplier));
        float speed = flightSpeed * (boost ? boostBy : 1.0f) * 15.0f * dt;

        float yawRad = (float) Math.toRadians(yaw);
        float pitchRad = (float) Math.toRadians(pitch);

        // 시선 방향 벡터
        double fwdX = -MathHelper.sin(yawRad) * MathHelper.cos(pitchRad);
        double fwdY = -MathHelper.sin(pitchRad);
        double fwdZ = MathHelper.cos(yawRad) * MathHelper.cos(pitchRad);

        // 우측 수평 벡터: yaw 0 faces +Z, so the right hand points to -X. (cos, sin) is the LEFT vector (vanilla's
        // movementInputToVelocity adds it for a positive, i.e. leftward, sideways input), which swapped A and D
        double rightX = -MathHelper.cos(yawRad);
        double rightZ = -MathHelper.sin(yawRad);

        double dx = 0, dy = 0, dz = 0;

        if (fwd) {
            dx += fwdX * speed;
            dy += fwdY * speed;
            dz += fwdZ * speed;
        }
        if (bwd) {
            dx -= fwdX * speed;
            dy -= fwdY * speed;
            dz -= fwdZ * speed;
        }
        if (right) {
            dx += rightX * speed;
            dz += rightZ * speed;
        }
        if (left) {
            dx -= rightX * speed;
            dz -= rightZ * speed;
        }
        if (up) {
            dy += speed;
        }
        if (down) {
            dy -= speed;
        }

        pos = pos.add(dx, dy, dz);
    }

    /**
     * 마우스 드래그 회전 (Look / Freecam Rotation)
     */
    public static void handleLook(double deltaX, double deltaY) {
        if (!active) return;

        yaw += (float) deltaX * 0.15f;
        pitch += (float) deltaY * 0.15f;
        pitch = MathHelper.clamp(pitch, -90.0f, 90.0f);
    }

    /**
     * Alt+드래그 궤도(Orbit) 회전: 타겟 피봇을 중심으로 공전
     */
    public static void handleOrbit(double deltaX, double deltaY, Vec3d pivotPoint) {
        if (!active) return;
        if (pivotPoint != null) beginOrbit(pivotPoint);
        if (orbitPivot == null) {
            handleLook(deltaX, deltaY);
            return;
        }
        // the camera goes round the pivot by the drag, and turns by as much, so the pivot stays where it was on screen
        // (it set the camera straight onto the pivot from yaw/pitch, so the view jumped on the first move)
        Vec3d to = orbitPivot.subtract(pos);
        double dist = Math.max(1.0, to.length());
        double fy = MathHelper.clamp(to.y / dist, -1.0, 1.0);
        float pitchOff = (float) Math.toDegrees(-Math.asin(fy));
        float yawOff = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float dYaw = (float) deltaX * 0.25f;
        float newPitchOff = MathHelper.clamp(pitchOff + (float) deltaY * 0.25f, -89.0f, 89.0f);
        float dPitch = newPitchOff - pitchOff;
        yawOff += dYaw;
        yaw += dYaw;
        pitch = MathHelper.clamp(pitch + dPitch, -90.0f, 90.0f);

        float yr = (float) Math.toRadians(yawOff), pr = (float) Math.toRadians(newPitchOff);
        Vec3d fwd = new Vec3d(-MathHelper.sin(yr) * MathHelper.cos(pr), -MathHelper.sin(pr), MathHelper.cos(yr) * MathHelper.cos(pr));
        pos = orbitPivot.subtract(fwd.multiply(dist));
    }

    /** An orbit drag starts round {@code pivot} (the block under the cursor, else the selection, else ahead). */
    public static void beginOrbit(Vec3d pivot) {
        orbitPivot = pivot;
        orbitDistance = Math.max(1.0, pos.distanceTo(pivot));
    }

    /** The orbit drag ended: the next one picks its own pivot (an old one pulled the camera back to it). */
    public static void endOrbit() {
        orbitPivot = null;
    }

    public static boolean isOrbiting() {
        return orbitPivot != null;
    }

    /** Where the camera looks from, and its forward direction (for an orbit's fallback pivot). */
    public static Vec3d position() {
        return pos;
    }

    public static Vec3d forward() {
        float yr = (float) Math.toRadians(yaw), pr = (float) Math.toRadians(pitch);
        return new Vec3d(-MathHelper.sin(yr) * MathHelper.cos(pr), -MathHelper.sin(pr), MathHelper.cos(yr) * MathHelper.cos(pr));
    }

    /**
     * Shift+중클릭 패닝(Pan): 시선에 수직인 2D 평면을 따라 카메라 위치 이동
     */
    public static void handlePan(double right, double up) {
        if (!active) return;

        double panSpeed = flightSpeed * 0.02;

        float yawRad = (float) Math.toRadians(yaw);
        float pitchRad = (float) Math.toRadians(pitch);
        float sy = MathHelper.sin(yawRad), cy = MathHelper.cos(yawRad), sp = MathHelper.sin(pitchRad), cp = MathHelper.cos(pitchRad);

        // the screen's right and up in the world (Minecraft: yaw 0 looks south, +Z; its right is west, -X). The right
        // vector had the sign flipped (it was the left), so a sideways drag went the opposite way to an up/down one.
        double rightX = -cy, rightZ = -sy;
        double upX = -sy * sp, upY = cp, upZ = cy * sp;

        pos = pos.add((rightX * right + upX * up) * panSpeed, (upY * up) * panSpeed, (rightZ * right + upZ * up) * panSpeed);
    }

    /** Moves the camera {@code forward} screen units along where it looks (a forward / back drag or the wheel). */
    public static void handleDolly(double forward) {
        if (!active) return;
        float yawRad = (float) Math.toRadians(yaw), pitchRad = (float) Math.toRadians(pitch);
        double speed = flightSpeed * 0.05;
        pos = pos.add(-MathHelper.sin(yawRad) * MathHelper.cos(pitchRad) * forward * speed,
            -MathHelper.sin(pitchRad) * forward * speed,
            MathHelper.cos(yawRad) * MathHelper.cos(pitchRad) * forward * speed);
    }

    /**
     * 현재 카메라 위치로 플레이어 본체 텔레포트 ('T' 키)
     */
    public static void teleportPlayerToCamera(MinecraftClient client) {
        if (!active || client == null || client.player == null) return;

        double tx;
        double ty;
        double tz;
        if (initialEyePos != null && pos.squaredDistanceTo(initialEyePos) < 1.0e-6) {
            tx = savedPlayerPos.x;
            ty = savedPlayerPos.y;
            tz = savedPlayerPos.z;
        } else {
            double eyeHeight = client.player.getStandingEyeHeight();
            tx = pos.x;
            ty = pos.y - eyeHeight;
            tz = pos.z;
        }

        // there is no /bp tp: this sent "/bp tp ..." to chat and the player never moved
        GuiEditorPackets.teleport(tx, ty, tz, yaw, pitch);
        showFeedback(client, GuiText.tr("gui.editor_cam.tp_success", tx, ty, tz).getString());
    }

    /**
     * 카메라를 원래 플레이어 위치로 복귀 ('Backspace' / 'Home' 키)
     */
    public static void returnCameraToPlayer(MinecraftClient client) {
        if (!active || client == null || client.player == null) return;

        pos = client.player.getEyePos();
        prevPos = pos;
        yaw = client.player.getYaw();
        prevYaw = yaw;
        pitch = client.player.getPitch();
        prevPitch = pitch;

        showFeedback(client, Text.translatable("gui.editor_cam.returned").getString());
    }

    /**
     * Frames a box of {@code size} blocks round {@code centre}: the free camera on (if it wasn't), still looking the way
     * it did, backed off from the centre until the box fits the view, and orbiting the centre from then on.
     */
    public static void focusOn(MinecraftClient client, Vec3d centre, double size) {
        if (centre == null) return;
        if (!active) enable(client, true);
        if (!active) return;
        double fov = Math.toRadians(client.options.getFov().getValue());
        double distance = Math.max(4.0, size * 0.75 / Math.tan(fov / 2) + size / 2);
        float yawRad = (float) Math.toRadians(yaw), pitchRad = (float) Math.toRadians(pitch);
        Vec3d look = new Vec3d(-MathHelper.sin(yawRad) * MathHelper.cos(pitchRad), -MathHelper.sin(pitchRad),
            MathHelper.cos(yawRad) * MathHelper.cos(pitchRad));
        setView(centre.subtract(look.multiply(distance)), yaw, pitch);
        orbitPivot = centre;
        orbitDistance = distance;
    }

    /** Puts the free camera at {@code eye}, looking along yaw/pitch (saved views). */
    public static void setView(Vec3d eye, float newYaw, float newPitch) {
        if (!active || eye == null) return;
        pos = eye;
        prevPos = eye;
        yaw = newYaw;
        prevYaw = newYaw;
        pitch = newPitch;
        prevPitch = newPitch;
    }

    // ── 카메라 보간 좌표 Getter ──

    public static Vec3d getPos() {
        return pos != null ? pos : Vec3d.ZERO;
    }

    public static Vec3d getInterpolatedPos(float tickDelta) {
        return prevPos.lerp(pos, tickDelta);
    }

    public static double getX(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevPos.x, pos.x);
    }

    public static double getY(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevPos.y, pos.y);
    }

    public static double getZ(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevPos.z, pos.z);
    }

    public static float getYaw(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevYaw, yaw);
    }

    public static float getPitch(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevPitch, pitch);
    }

    public static float getFlightSpeed() {
        return flightSpeed;
    }

    public static void setFlightSpeed(float speed) {
        flightSpeed = MathHelper.clamp(speed, MIN_FLIGHT_SPEED, MAX_FLIGHT_SPEED);
    }

    private static void showFeedback(MinecraftClient client, String msg) {
        if (client != null && client.player != null) {
            client.player.sendMessage(GuiText.tr("gui.editor_cam.feedback", msg), true);
        }
    }
}
