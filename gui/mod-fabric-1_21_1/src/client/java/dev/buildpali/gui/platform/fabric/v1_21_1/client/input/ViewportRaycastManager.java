package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;

/**
 * 2D 마우스 화면 좌표를 3D 마인크래프트 월드 좌표로 투사하는 스크린-투-월드 레이캐스터.
 * 중앙 뷰포트 위의 마우스 커서 위치에서 카메라 렌즈를 통과하는 3D 광선을 발사하여
 * 타겟 블록과 접촉면(Side)을 실시간으로 산출합니다.
 */
public final class ViewportRaycastManager {

    private static BlockHitResult currentHit = null;
    private static Vec3d currentRayOrigin = null;
    private static Vec3d currentRayDirection = null;
    private static boolean cursorInViewport = false;

    // Test hook (editor harness only): a synthetic cursor ray that overrides the
    // mouse, so gizmo drags can be driven end-to-end without a real pointer.
    private static Vec3d testRayOrigin = null;
    private static Vec3d testRayDirection = null;

    /** Forces the cursor ray; pass nulls to return control to the mouse. */
    public static void setTestRay(Vec3d origin, Vec3d direction) {
        testRayOrigin = origin;
        testRayDirection = direction;
    }

    private ViewportRaycastManager() {}

    /** The screen size and viewport the last frame's update used, for {@link #refreshNow()}. */
    private static int lastScreenWidth, lastScreenHeight;
    private static ViewportBounds lastBounds;

    /**
     * The ray and the block under the cursor again, from where the cursor is now. The frame's update runs at draw time,
     * but a press, a drag step and a release arrive between frames: read as of the frame before, a drag's last move was
     * lost - a box ended a block short of the release, an arrow moved one step too few.
     */
    public static void clear() {
        currentHit = null;
        currentRayOrigin = null;
        currentRayDirection = null;
        cursorInViewport = false;
        lastNdc = null;
    }

    public static void refreshNow() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || lastBounds == null || lastScreenWidth <= 0 || mc.getWindow().getWidth() <= 0 || mc.getWindow().getHeight() <= 0) return;
        double mx = mc.mouse.getX() * lastScreenWidth / mc.getWindow().getWidth();
        double my = mc.mouse.getY() * lastScreenHeight / mc.getWindow().getHeight();
        update(mc, mx, my, lastScreenWidth, lastScreenHeight, lastBounds);
    }

    public static void update(MinecraftClient client, double mouseX, double mouseY,
                              int screenWidth, int screenHeight, ViewportBounds bounds) {
        lastScreenWidth = screenWidth;
        lastScreenHeight = screenHeight;
        lastBounds = bounds;
        if (client == null || client.world == null || client.player == null) {
            cursorInViewport = false;
            currentHit = null;
            return;
        }

        // 뷰포트 바운즈 검사 + 플로팅(분리) 패널 가림 판정
        if (bounds != null) {
            cursorInViewport = mouseX >= bounds.x && mouseX < bounds.x + bounds.width &&
                               mouseY >= bounds.y && mouseY < bounds.y + bounds.height;
        } else {
            cursorInViewport = true;
        }
        if (cursorInViewport && dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get()
                .isFloatingHit(mouseX, mouseY, screenWidth, screenHeight)) {
            cursorInViewport = false;
        }

        Camera camera = client.gameRenderer != null ? client.gameRenderer.getCamera() : null;
        if (camera == null) return;

        Vec3d camPos = camera.getPos();
        currentRayOrigin = camPos;

        // a gizmo handle held keeps following the cursor past the viewport's edge: the player's look in its place made a
        // ring's angle jump back to where the drag began (a big ring runs off a narrow viewport)
        boolean grabbing = SelectionGrabHandler.isGrabbing();
        if ((!cursorInViewport && !grabbing) || screenWidth <= 0 || screenHeight <= 0) {
            // 뷰포트 외부이거나 유효하지 않은 경우, 플레이어 기본 크로스헤어 타겟으로 폴백
            if (client.crosshairTarget instanceof BlockHitResult bhr) {
                currentHit = bhr;
            }
            currentRayDirection = client.player.getRotationVec(1.0f);
            return;
        }

        // 1. Normalized Device Coordinates (NDC: [-1, 1])
        double ndcX = (2.0 * mouseX / screenWidth) - 1.0;
        double ndcY = 1.0 - (2.0 * mouseY / screenHeight);
        lastNdc = new double[]{ ndcX, ndcY };

        // 2. Camera Field of View (FOV) & Aspect Ratio
        // the FOV the frame was drawn with, not the setting: zoom and dynamic FOV change it
        double fovDegrees = CameraOffsetHelper.worldFov(
                client.options.getFov().getValue());
        double tanHalfFov = Math.tan(Math.toRadians(fovDegrees * 0.5));
        double aspect = (double) screenWidth / (double) screenHeight;

        // 3. View Space ray direction (Camera looks down -Z)
        double viewX = ndcX * tanHalfFov * aspect;
        double viewY = ndcY * tanHalfFov;
        double viewZ = -1.0;

        // 4. World Space Transform using Camera Rotation
        Quaternionf rotation = camera.getRotation();
        Vector3f dir = new Vector3f((float) viewX, (float) viewY, (float) viewZ);
        rotation.transform(dir);
        dir.normalize();

        currentRayDirection = new Vec3d(dir.x, dir.y, dir.z);

        // 5. 3D Block Raycast in World
        Vec3d rayStart = camPos;
        Vec3d rayEnd = rayStart.add(currentRayDirection.multiply(InteractionReach.reach()));

        RaycastContext context = new RaycastContext(
                rayStart,
                rayEnd,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                client.player
        );

        BlockHitResult hit = client.world.raycast(context);
        currentHit = hit;
    }

    public static BlockHitResult getCurrentHit() {
        if (testRayOrigin != null && testRayDirection != null) {
            // test hook: the block under the synthetic cursor, like the per-frame raycast
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.world != null && client.player != null) {
                return client.world.raycast(new RaycastContext(testRayOrigin,
                        testRayOrigin.add(testRayDirection.normalize().multiply(InteractionReach.reach())),
                        RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, client.player));
            }
        }
        if (currentHit != null) return currentHit;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.crosshairTarget instanceof BlockHitResult bhr) {
            return bhr;
        }
        return null;
    }

    /**
     * The block the editor should target for previews / tool application:
     * the mouse-cursor screen-to-world hit, falling back to the player's
     * crosshair. Never returns a MISS (returns {@code null} instead).
     */
    public static BlockHitResult previewHit() {
        BlockHitResult h = getCurrentHit();
        if (h != null && h.getType() != HitResult.Type.MISS) return h;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.crosshairTarget instanceof BlockHitResult bhr
                && bhr.getType() != HitResult.Type.MISS) {
            return bhr;
        }
        return null;
    }

    /** The cursor's ray, {origin, direction}: the harness's synthetic one when set, else this frame's; null if none. */
    public static Vec3d[] effectiveRay() {
        if (testRayOrigin != null && testRayDirection != null) return new Vec3d[]{testRayOrigin, testRayDirection};
        if (currentRayOrigin != null && currentRayDirection != null) return new Vec3d[]{currentRayOrigin, currentRayDirection};
        return null;
    }

    public static Vec3d getCurrentRayOrigin() {
        return testRayOrigin != null ? testRayOrigin : currentRayOrigin;
    }

    /** The cursor's place on screen (-1..1 each way) at the last update in the viewport, or null. */
    private static double[] lastNdc;

    public static double[] lastNdc() {
        return lastNdc;
    }

    /** The cursor ray's direction (the test ray when one is set). */
    public static Vec3d getRayDirection() {
        return getCurrentRayDirection();
    }

    public static Vec3d getCurrentRayDirection() {
        return testRayDirection != null ? testRayDirection : currentRayDirection;
    }

    public static boolean isCursorInViewport() {
        return testRayOrigin != null || cursorInViewport;
    }

    public static BlockPos getTargetBlockPos() {
        BlockHitResult hit = getCurrentHit();
        return (hit != null && hit.getType() != HitResult.Type.MISS) ? hit.getBlockPos() : null;
    }

    public static Direction getTargetSide() {
        BlockHitResult hit = getCurrentHit();
        return (hit != null && hit.getType() != HitResult.Type.MISS) ? hit.getSide() : Direction.UP;
    }
}
