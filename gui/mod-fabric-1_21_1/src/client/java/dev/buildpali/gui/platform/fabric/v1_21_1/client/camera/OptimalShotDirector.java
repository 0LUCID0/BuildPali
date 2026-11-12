package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 *  OptimalShotDirector: 생성된 건축물의 크기(Bounding Box)를 동적으로 스캔하고,
 * 주변 지형 및 장애물과의 충돌/시야 차단을 레이캐스팅으로 분석하여
 * 다각도(정면, 3/4 쿼터뷰, 로우앵글 웅장샷, 하이앵글 조감샷) 최적 카메라를 자동 산출합니다.
 */
@Environment(EnvType.CLIENT)
public final class OptimalShotDirector {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-camera-director");

    public enum ShotType {
        FRONT("front", "정면 파사드 뷰"),
        QUARTER("quarter", "3/4 대각 시네마틱 뷰"),
        LOW_ANGLE("low", "상향 웜즈아이 웅장 뷰"),
        TOP_DOWN("top", "조감 버드아이 지붕 뷰");

        public final String id;
        public final String desc;
        ShotType(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }
    }

    public record CameraShot(
            Vec3d eyePos,
            float yaw,
            float pitch,
            BlockPos minBound,
            BlockPos maxBound,
            double width,
            double height,
            double depth,
            double score
    ) {}

    public record AngleShot(ShotType type, CameraShot shot) {}

    private OptimalShotDirector() {}

    /**
     * 지정된 탐색 영역 내에서 생성된 건축물의 Bounding Box를 동적으로 측정합니다.
     */
    public static Box measureStructureBounds(World world, BlockPos searchMin, BlockPos searchMax, Predicate<BlockState> ignoreFilter) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        boolean found = false;

        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int y = searchMin.getY(); y <= searchMax.getY(); y++) {
            for (int x = searchMin.getX(); x <= searchMax.getX(); x++) {
                for (int z = searchMin.getZ(); z <= searchMax.getZ(); z++) {
                    mutable.set(x, y, z);
                    BlockState state = world.getBlockState(mutable);
                    if (state.isAir()) continue;
                    if (ignoreFilter != null && ignoreFilter.test(state)) continue;

                    found = true;
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (z < minZ) minZ = z;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                    if (z > maxZ) maxZ = z;
                }
            }
        }

        if (!found) {
            return new Box(searchMin.getX(), searchMin.getY(), searchMin.getZ(),
                           searchMax.getX() + 1, searchMax.getY() + 1, searchMax.getZ() + 1);
        }

        return new Box(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
    }

    /**
     * 건축물을 다각도(정면, 3/4 대각, 로우앵글, 탑다운)에서 온전히 관찰할 수 있는 4개 앵글 샷을 산출합니다.
     */
    public static List<AngleShot> calculateMultiAngleShots(
            World world,
            Box bounds,
            double verticalFovDeg,
            double aspectRatio
    ) {
        double width = bounds.maxX - bounds.minX;
        double height = bounds.maxY - bounds.minY;
        double depth = bounds.maxZ - bounds.minZ;
        double radius = Math.max(width, depth) / 2.0;
        Vec3d center = bounds.getCenter();

        double halfFovVRad = Math.toRadians(verticalFovDeg / 2.0);
        double halfFovHRad = Math.atan(Math.tan(halfFovVRad) * aspectRatio);
        double distForHeight = (height / 2.0) / Math.tan(halfFovVRad);
        double distForWidth = (radius * 1.42) / Math.tan(halfFovHRad);
        double baseDist = Math.max(distForHeight, distForWidth) * 1.30;
        baseDist = Math.max(baseDist, 9.0);

        List<AngleShot> results = new ArrayList<>();

        // 1. 정면 파사드 샷 (Front View: 정남쪽 0도 방향)
        CameraShot front = findClearShot(world, bounds, 0.0, bounds.minY + 2.0, baseDist * 1.10,
                new Vec3d(center.x, bounds.minY + height * 0.45, center.z));
        results.add(new AngleShot(ShotType.FRONT, front));

        // 2. 3/4 대각 시네마틱 샷 (Quarter View: 남서 45도 방향)
        CameraShot quarter = findClearShot(world, bounds, 45.0, bounds.minY + height * 0.35, baseDist * 1.25,
                new Vec3d(center.x, bounds.minY + height * 0.45, center.z));
        results.add(new AngleShot(ShotType.QUARTER, quarter));

        // 3. 상향 웜즈아이 웅장 샷 (Low-Angle Hero View: 근접 상향)
        CameraShot low = findClearShot(world, bounds, 35.0, bounds.minY + 1.2, baseDist * 0.85,
                new Vec3d(center.x, bounds.minY + height * 0.65, center.z));
        results.add(new AngleShot(ShotType.LOW_ANGLE, low));

        // 4. 조감 버드아이 샷 (Top-Down Bird's-Eye View: 지붕 및 흉벽 투시)
        CameraShot top = findClearShot(world, bounds, 55.0, bounds.maxY + height * 0.45, baseDist * 1.15,
                new Vec3d(center.x, bounds.maxY - height * 0.15, center.z));
        results.add(new AngleShot(ShotType.TOP_DOWN, top));

        return results;
    }

    /**
     * 특정 방위각과 높이에서 장애물을 우회하며 레이캐스팅 검증된 카메라 샷을 탐색합니다.
     */
    private static CameraShot findClearShot(
            World world,
            Box bounds,
            double preferredAngleDeg,
            double camY,
            double distance,
            Vec3d targetPoint
    ) {
        Vec3d center = bounds.getCenter();
        double width = bounds.maxX - bounds.minX;
        double height = bounds.maxY - bounds.minY;
        double depth = bounds.maxZ - bounds.minZ;

        // 타겟 포인트 주변 검사점 (타겟, 상단, 하단)
        List<Vec3d> checkPoints = List.of(
                targetPoint,
                new Vec3d(center.x, bounds.maxY - 0.2, center.z),
                new Vec3d(center.x, bounds.minY + 0.5, center.z)
        );

        CameraShot best = null;
        double bestScore = -Double.MAX_VALUE;

        // 기본 요청 각도에서 좌우 ±35도 범위 내에서 장애물 없는 최적 각도 탐색
        for (double delta = 0; delta <= 35.0; delta += 7.0) {
            double[] offsets = (delta == 0) ? new double[]{0} : new double[]{delta, -delta};
            for (double off : offsets) {
                double angleDeg = preferredAngleDeg + off;
                double angleRad = Math.toRadians(angleDeg);

                double cx = center.x + Math.sin(angleRad) * distance;
                double cz = center.z + Math.cos(angleRad) * distance;
                Vec3d camPos = new Vec3d(cx, camY, cz);

                BlockPos bPos = BlockPos.ofFloored(camPos);
                if (!world.getBlockState(bPos).isAir()) continue;

                int clearCount = 0;
                for (Vec3d cp : checkPoints) {
                    BlockHitResult hit = world.raycast(new RaycastContext(
                            camPos,
                            cp,
                            RaycastContext.ShapeType.COLLIDER,
                            RaycastContext.FluidHandling.NONE,
                            MinecraftClient.getInstance().player
                    ));

                    if (hit.getType() == HitResult.Type.MISS) {
                        clearCount++;
                    } else {
                        BlockPos hp = hit.getBlockPos();
                        if (bounds.contains(hp.getX() + 0.5, hp.getY() + 0.5, hp.getZ() + 0.5)) {
                            clearCount++;
                        }
                    }
                }

                double score = clearCount * 10.0 - Math.abs(off) * 0.5;
                if (score > bestScore) {
                    bestScore = score;
                    double dx = targetPoint.x - camPos.x;
                    double dy = targetPoint.y - camPos.y;
                    double dz = targetPoint.z - camPos.z;
                    double horizDist = Math.sqrt(dx * dx + dz * dz);
                    float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    float pitch = (float) Math.toDegrees(Math.atan2(-dy, horizDist));

                    best = new CameraShot(
                            camPos, yaw, pitch,
                            BlockPos.ofFloored(bounds.minX, bounds.minY, bounds.minZ),
                            BlockPos.ofFloored(bounds.maxX - 1, bounds.maxY - 1, bounds.maxZ - 1),
                            width, height, depth, score
                    );

                    if (clearCount == checkPoints.size()) {
                        return best; // 완전 무장애면 즉시 채택
                    }
                }
            }
        }

        if (best == null) {
            double angleRad = Math.toRadians(preferredAngleDeg);
            Vec3d camPos = new Vec3d(center.x + Math.sin(angleRad) * distance, camY, center.z + Math.cos(angleRad) * distance);
            double dx = targetPoint.x - camPos.x;
            double dy = targetPoint.y - camPos.y;
            double dz = targetPoint.z - camPos.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float pitch = (float) Math.toDegrees(Math.atan2(-dy, horizDist));
            return new CameraShot(camPos, yaw, pitch,
                    BlockPos.ofFloored(bounds.minX, bounds.minY, bounds.minZ),
                    BlockPos.ofFloored(bounds.maxX - 1, bounds.maxY - 1, bounds.maxZ - 1),
                    width, height, depth, 0.0);
        }

        return best;
    }

    /**
     * 단일 최적 샷 계산 (기존 호환성 유지)
     */
    public static CameraShot calculateOptimalShot(
            World world,
            Box bounds,
            double verticalFovDeg,
            double aspectRatio
    ) {
        var shots = calculateMultiAngleShots(world, bounds, verticalFovDeg, aspectRatio);
        return shots.get(1).shot(); // 3/4 쿼터뷰 기본 반환
    }
}
