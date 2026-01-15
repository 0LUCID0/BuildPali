package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Smooth 브러시 - 지형을 부드럽게 만든다.
 *
 * <p>주변 블록의 높이 평균을 계산하여 지형을 스무딩한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class SmoothBrush implements TerrainBrush {

    private static final String ID = "smooth";
    private static final String DISPLAY_NAME = "Smooth Brush";

    /** 채울 블록 (기본: 흙) */
    private String fillBlock = "minecraft:dirt";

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
     * 채울 블록을 설정한다.
     */
    public SmoothBrush withFillBlock(String blockId) {
        this.fillBlock = blockId;
        return this;
    }

    /**
     * 상단 블록을 설정한다.
     */
    public SmoothBrush withTopBlock(String blockId) {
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

        // 1. 반경 내 모든 위치의 현재 높이 수집
        Map<Long, Integer> heights = new HashMap<>();
        int centerX = center.getX();
        int centerZ = center.getZ();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                // 원형 브러시
                if (dx * dx + dz * dz > radius * radius) {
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

        // 2. 각 위치에 대해 주변 높이의 가중 평균 계산
        for (Map.Entry<Long, Integer> entry : heights.entrySet()) {
            long packed = entry.getKey();
            int x = unpackX(packed);
            int z = unpackZ(packed);
            int currentHeight = entry.getValue();

            // 주변 3x3 영역의 높이 평균 계산
            double sum = 0;
            int count = 0;

            for (int nx = x - 1; nx <= x + 1; nx++) {
                for (int nz = z - 1; nz <= z + 1; nz++) {
                    Integer neighborHeight = heights.get(packXZ(nx, nz));
                    if (neighborHeight != null) {
                        sum += neighborHeight;
                        count++;
                    }
                }
            }

            if (count == 0) continue;

            double avgHeight = sum / count;

            // intensity에 따라 현재 높이와 평균 높이 사이를 보간
            int targetHeight = (int) Math.round(
                currentHeight + (avgHeight - currentHeight) * intensity
            );

            // 3. 높이 변경 적용
            if (targetHeight > currentHeight) {
                // 높이 올리기 - 블록 추가
                for (int y = currentHeight + 1; y <= targetHeight; y++) {
                    String block = (y == targetHeight) ? topBlock : fillBlock;
                    changes.add(new TerrainChange(
                        BlockPos3i.of(x, y, z),
                        block,
                        TerrainChange.ChangeType.PLACE
                    ));
                }
                // 이전 최상단을 흙으로 교체 (잔디였다면)
                changes.add(new TerrainChange(
                    BlockPos3i.of(x, currentHeight, z),
                    fillBlock,
                    TerrainChange.ChangeType.REPLACE
                ));
            } else if (targetHeight < currentHeight) {
                // 높이 낮추기 - 블록 제거
                for (int y = currentHeight; y > targetHeight; y--) {
                    changes.add(new TerrainChange(
                        BlockPos3i.of(x, y, z),
                        "minecraft:air",
                        TerrainChange.ChangeType.REMOVE
                    ));
                }
                // 새 최상단을 잔디로 교체
                if (targetHeight >= 0) {
                    changes.add(new TerrainChange(
                        BlockPos3i.of(x, targetHeight, z),
                        topBlock,
                        TerrainChange.ChangeType.REPLACE
                    ));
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

