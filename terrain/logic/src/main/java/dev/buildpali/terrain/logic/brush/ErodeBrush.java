package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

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

    /** 랜덤 시드 */
    private final Random random = new Random();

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

        int centerX = center.getX();
        int centerZ = center.getZ();

        // 반경 내 모든 위치의 현재 높이 수집
        Map<Long, Integer> heights = new HashMap<>();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distSq = dx * dx + dz * dz;
                if (distSq > radius * radius) {
                    continue;
                }

                int x = centerX + dx;
                int z = centerZ + dz;
                int height = heightProvider.getTopBlockY(x, z);

                if (height >= 0) {
                    heights.put(packXZ(x, z), height);
                }
            }
        }

        if (heights.isEmpty()) {
            return changes;
        }

        // 침식 시뮬레이션: 높은 곳에서 낮은 곳으로 블록 이동
        for (Map.Entry<Long, Integer> entry : heights.entrySet()) {
            long packed = entry.getKey();
            int x = unpackX(packed);
            int z = unpackZ(packed);
            int currentHeight = entry.getValue();

            // 중심에서의 거리 기반 감쇠
            double dx = x - centerX;
            double dz = z - centerZ;
            double dist = Math.sqrt(dx * dx + dz * dz);
            double falloff = 1.0 - (dist / radius);
            if (falloff <= 0) continue;

            // 주변에서 가장 낮은 이웃 찾기
            int lowestNeighborHeight = currentHeight;
            int[][] neighbors = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
            for (int[] dir : neighbors) {
                int nx = x + dir[0];
                int nz = z + dir[1];
                Integer neighborHeight = heights.get(packXZ(nx, nz));

                if (neighborHeight != null && neighborHeight < lowestNeighborHeight) {
                    lowestNeighborHeight = neighborHeight;
                }
            }

            // 높이 차이가 있으면 침식 적용
            int heightDiff = currentHeight - lowestNeighborHeight;
            if (heightDiff > 1) {
                // intensity와 falloff에 따라 침식량 결정
                double erosionChance = intensity * falloff * (heightDiff / 10.0);

                if (random.nextDouble() < erosionChance) {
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

