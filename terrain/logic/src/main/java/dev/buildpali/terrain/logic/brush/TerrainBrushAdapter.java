package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.terrain.brush.TerrainBrush;

import dev.buildpali.api.spi.Brush;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

/**
 * Core SPI Brush 인터페이스를 구현하는 Terrain 브러시 래퍼.
 *
 * <p>TerrainBrush를 Core의 Brush SPI와 통합한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class TerrainBrushAdapter implements Brush {

    private final TerrainBrush terrainBrush;

    /**
     * TerrainBrush를 Core SPI Brush로 래핑한다.
     *
     * @param terrainBrush 래핑할 terrain 브러시
     */
    public TerrainBrushAdapter(TerrainBrush terrainBrush) {
        this.terrainBrush = terrainBrush;
    }

    @Override
    public String getId() {
        return "terrain:" + terrainBrush.getId();
    }

    @Override
    public String getName() {
        return terrainBrush.getDisplayName();
    }

    @Override
    public String getDescription() {
        return "Terrain brush: " + terrainBrush.getDisplayName();
    }

    @Override
    public int apply(BrushContext context) {
        BlockPos3i center = context.getCenter();
        int radius = context.getSize();
        double intensity = context.getIntensity();

        // 높이 제공자 생성 (WorldAccess 사용)
        TerrainBrush.HeightProvider heightProvider = (x, z) -> {
            // WorldAccess를 통해 최상단 블록 Y 찾기
            for (int y = 319; y >= -64; y--) {
                BlockPos3i pos = BlockPos3i.of(x, y, z);
                if (context.getWorld().getBlock(pos) != null) {
                    String blockId = context.getWorld().getBlock(pos).getId();
                    if (!blockId.equals("minecraft:air")) {
                        return y;
                    }
                }
            }
            return -1;
        };

        // TerrainBrush 적용
        Iterable<TerrainBrush.TerrainChange> changes = terrainBrush.apply(
            center, radius, intensity, heightProvider
        );

        // 변경사항 적용
        int count = 0;
        for (TerrainBrush.TerrainChange change : changes) {
            BlockPos3i pos = change.getPosition();

            switch (change.getType()) {
                case PLACE:
                case REPLACE:
                    context.getWorld().setBlock(pos, SimpleBlock.of(change.getBlockId()));
                    count++;
                    break;
                case REMOVE:
                    context.getWorld().setBlock(pos, SimpleBlock.of("minecraft:air"));
                    count++;
                    break;
            }
        }

        return count;
    }

    /**
     * 내부 TerrainBrush를 반환한다.
     */
    public TerrainBrush getTerrainBrush() {
        return terrainBrush;
    }
}

