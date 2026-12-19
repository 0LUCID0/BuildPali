package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.terrain.brush.TerrainBrush;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.Arrays;

/**
 * Erode 브러시 - 지형을 침식시킨다.
 *
 * <p>자연스러운 침식 효과를 시뮬레이션하여 지형을 깎아낸다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class ErodeBrush implements TerrainBrush {

    private static final String ID = "erode";
    private static final String DISPLAY_NAME = "Erode Brush";

    /** 상단 블록 (기본: 잔디) */
    private String topBlock = "minecraft:grass_block";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return DISPLAY_NAME;
    }

    /**
     * 상단 블록을 설정한다.
     */
    public ErodeBrush withTopBlock(String blockId) {
        this.topBlock = blockId;
        return this;
    }

    @Override
    public Iterable<TerrainChange> apply(
            BlockPos3i center,
            int radius,
            double intensity,
            HeightProvider heightProvider) {

        List<TerrainChange> changes = new ArrayList<>();

        int diam = 2 * radius + 1;
        int[] heightGrid = new int[diam * diam];
        Arrays.fill(heightGrid, -1);

        int centerX = center.getX();
        int centerZ = center.getZ();
        int radiusSq = (int) BlockSampling.reachSquared(radius);
        boolean hasHeights = false;

        // 반경 내 모든 위치의 현재 높이 수집 (Zero Allocation 플랫 배열)
        for (int dx = -radius; dx <= radius; dx++) {
            int dxSq = dx * dx;
            int remZ2 = radiusSq - dxSq;
            if (remZ2 < 0) continue;
            int maxDz = (int) Math.sqrt(remZ2);
            int rowOffset = (dx + radius) * diam;
            for (int dz = -maxDz; dz <= maxDz; dz++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                int height = heightProvider.getTopBlockY(x, z);

                if (height >= 0) {
                    heightGrid[rowOffset + (dz + radius)] = height;
                    hasHeights = true;
                }
            }
        }

        if (!hasHeights) {
            return changes;
        }

        double invRadius = 1.0 / radius;

        // 침식 시뮬레이션: 높은 곳에서 낮은 곳으로 블록 이동 (O(1) 인덱스 및 제로 할당)
        for (int dx = -radius; dx <= radius; dx++) {
            int dxSq = dx * dx;
            int remZ2 = radiusSq - dxSq;
            if (remZ2 < 0) continue;
            int maxDz = (int) Math.sqrt(remZ2);
            int rowOffset = (dx + radius) * diam;
            int x = centerX + dx;
            for (int dz = -maxDz; dz <= maxDz; dz++) {
                int distSq = dxSq + dz * dz;
                if (distSq >= radiusSq) continue;

                int currentHeight = heightGrid[rowOffset + (dz + radius)];
                if (currentHeight < 0) continue;

                int z = centerZ + dz;

                // 중심에서의 거리 기반 감쇠
                double dist = Math.sqrt((double) distSq);
                double falloff = 1.0 - (dist * invRadius);
                if (falloff <= 0) continue;

                // 주변 4방향에서 가장 낮은 이웃 찾기 (배열 할당 없이 직접 검사)
                int lowestNeighborHeight = currentHeight;

                if (dx > -radius) {
                    int h = heightGrid[(dx - 1 + radius) * diam + (dz + radius)];
                    if (h >= 0 && h < lowestNeighborHeight) lowestNeighborHeight = h;
                }
                if (dx < radius) {
                    int h = heightGrid[(dx + 1 + radius) * diam + (dz + radius)];
                    if (h >= 0 && h < lowestNeighborHeight) lowestNeighborHeight = h;
                }
                if (dz > -radius) {
                    int h = heightGrid[rowOffset + (dz - 1 + radius)];
                    if (h >= 0 && h < lowestNeighborHeight) lowestNeighborHeight = h;
                }
                if (dz < radius) {
                    int h = heightGrid[rowOffset + (dz + 1 + radius)];
                    if (h >= 0 && h < lowestNeighborHeight) lowestNeighborHeight = h;
                }

                // 높이 차이가 있으면 침식 적용
                int heightDiff = currentHeight - lowestNeighborHeight;
                if (heightDiff > 1) {
                    // intensity와 falloff에 따라 침식량 결정
                    double erosionChance = intensity * falloff * (heightDiff / 10.0);

                    if (ThreadLocalRandom.current().nextDouble() < erosionChance) {
                        // 현재 위치에서 블록 제거
                        changes.add(new TerrainChange(
                            BlockPos3i.of(x, currentHeight, z),
                            "minecraft:air",
                            TerrainChange.ChangeType.REMOVE
                        ));

                        // 새 최상단에 잔디 배치
                        if (currentHeight > 0) {
                            changes.add(new TerrainChange(
                                BlockPos3i.of(x, currentHeight - 1, z),
                                topBlock,
                                TerrainChange.ChangeType.REPLACE
                            ));
                        }
                    }
                }
            }
        }

        return changes;
    }

    private static long packXZ(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    private static int unpackX(long packed) {
        return (int) (packed >> 32);
    }

    private static int unpackZ(long packed) {
        return (int) packed;
    }
}

