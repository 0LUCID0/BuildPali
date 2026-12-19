package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.terrain.brush.TerrainBrush;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * Raise 브러시 - 지형을 높인다.
 *
 * <p>선택한 영역의 지형을 부드럽게 높인다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class RaiseBrush implements TerrainBrush {

    private static final String ID = "raise";
    private static final String DISPLAY_NAME = "Raise Brush";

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
    public RaiseBrush withFillBlock(String blockId) {
        this.fillBlock = blockId;
        return this;
    }

    /**
     * 상단 블록을 설정한다.
     */
    public RaiseBrush withTopBlock(String blockId) {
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

        // 높이 증가량 계산 (intensity 기반)
        int maxRaise = Math.max(1, (int) Math.ceil(intensity * 5));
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

                if (currentHeight < 0) {
                    continue;
                }

                // 거리에 따른 부드러운 감쇠 (가우시안 유사)
                double falloff = 1.0 - (distSq * invRadiusSq);
                falloff = falloff * falloff; // 더 부드러운 가장자리

                int raiseAmount = Math.max(1, (int) Math.round(maxRaise * falloff));

                // 이전 최상단을 흙으로 교체
                changes.add(new TerrainChange(
                    BlockPos3i.of(x, currentHeight, z),
                    fillBlock,
                    TerrainChange.ChangeType.REPLACE
                ));

                // 블록 추가
                for (int i = 1; i <= raiseAmount; i++) {
                    int y = currentHeight + i;
                    String block = (i == raiseAmount) ? topBlock : fillBlock;
                    changes.add(new TerrainChange(
                        BlockPos3i.of(x, y, z),
                        block,
                        TerrainChange.ChangeType.PLACE
                    ));
                }
            }
        }

        return changes;
    }
}

