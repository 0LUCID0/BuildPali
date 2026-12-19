package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.terrain.brush.TerrainBrush;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * Lower 브러시 - 지형을 낮춘다.
 *
 * <p>선택한 영역의 지형을 부드럽게 낮춘다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class LowerBrush implements TerrainBrush {

    private static final String ID = "lower";
    private static final String DISPLAY_NAME = "Lower Brush";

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
    public LowerBrush withTopBlock(String blockId) {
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

        // 높이 감소량 계산 (intensity 기반)
        int maxLower = Math.max(1, (int) Math.ceil(intensity * 5));
        double radiusSq = BlockSampling.reachSquared(radius);
        double invRadiusSq = 1.0 / radiusSq;

        for (int dx = -radius; dx <= radius; dx++) {
            double dxSq = (double) dx * dx;
            double remZ2 = radiusSq - dxSq;
            if (remZ2 < 0) continue;
            int maxDz = (int) Math.sqrt(remZ2);
            for (int dz = -maxDz; dz <= maxDz; dz++) {
                double distSq = dxSq + (double) dz * dz;

                int x = centerX + dx;
                int z = centerZ + dz;
                int currentHeight = heightProvider.getTopBlockY(x, z);

                if (currentHeight < 1) {
                    continue; // Y=0 이하로는 내리지 않음
                }

                // 거리에 따른 부드러운 감쇠
                double falloff = 1.0 - (distSq * invRadiusSq);
                falloff = falloff * falloff;

                int lowerAmount = Math.max(1, (int) Math.round(maxLower * falloff));
                int targetHeight = Math.max(0, currentHeight - lowerAmount);

                // 블록 제거
                for (int y = currentHeight; y > targetHeight; y--) {
                    changes.add(new TerrainChange(
                        BlockPos3i.of(x, y, z),
                        "minecraft:air",
                        TerrainChange.ChangeType.REMOVE
                    ));
                }

                // 새 최상단에 잔디 배치
                changes.add(new TerrainChange(
                    BlockPos3i.of(x, targetHeight, z),
                    topBlock,
                    TerrainChange.ChangeType.REPLACE
                ));
            }
        }

        return changes;
    }
}

