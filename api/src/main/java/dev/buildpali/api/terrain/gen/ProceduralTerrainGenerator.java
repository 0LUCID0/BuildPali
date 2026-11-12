package dev.buildpali.api.terrain.gen;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.terrain.brush.TerrainBrush;

import java.util.ArrayList;
import java.util.List;

/**
 * 0지형(평지/공허)에서 테마에 구애받지 않는 절차적 랜드스케이프를 생성하는 코어 엔진.
 *
 * <p>{@link GenerativeHeightmap}의 수학적 고도장과 {@link SurfacePainter}의 도색 규칙을 결합하여
 * 지정된 영역 내의 복셀 배치/변경 목록({@link TerrainBrush.TerrainChange})을 생성합니다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class ProceduralTerrainGenerator {

    private final GenerativeHeightmap heightmap;
    private final SurfacePainter painter;
    private final double waterLevel;
    private final String fluidBlockId;

    public ProceduralTerrainGenerator(GenerativeHeightmap heightmap, SurfacePainter painter, double waterLevel) {
        this(heightmap, painter, waterLevel, "minecraft:water");
    }

    public ProceduralTerrainGenerator(GenerativeHeightmap heightmap,
                                      SurfacePainter painter,
                                      double waterLevel,
                                      String fluidBlockId) {
        this.heightmap = heightmap;
        this.painter = painter;
        this.waterLevel = waterLevel;
        this.fluidBlockId = fluidBlockId;
    }

    public GenerativeHeightmap getHeightmap() {
        return heightmap;
    }

    public SurfacePainter getPainter() {
        return painter;
    }

    public double getWaterLevel() {
        return waterLevel;
    }

    /**
     * 지정된 2D 영역과 Y 범위 내에서 지형 블록 변경 목록을 일괄 생성한다.
     *
     * @param minX 최소 X
     * @param minZ 최소 Z
     * @param maxX 최대 X (포함)
     * @param maxZ 최대 Z (포함)
     * @param minY 최소 Y 고도
     * @param maxY 최대 Y 고도
     * @return 지형 변경 목록
     */
    public List<TerrainBrush.TerrainChange> generateRegion(int minX, int minZ, int maxX, int maxZ, int minY, int maxY) {
        List<TerrainBrush.TerrainChange> changes = new ArrayList<>();
        generateRegion(minX, minZ, maxX, maxZ, minY, maxY, changes::add);
        return changes;
    }

    /**
     * 콜백 소비자를 통해 스트리밍 방식으로 지형 변경을 방출한다. (대규모 생성 시 메모리 절약)
     *
     * @param minX 최소 X
     * @param minZ 최소 Z
     * @param maxX 최대 X
     * @param maxZ 최대 Z
     * @param minY 최소 Y
     * @param maxY 최대 Y
     * @param consumer 지형 변경 콜백
     */
    public void generateRegion(int minX, int minZ, int maxX, int maxZ, int minY, int maxY, TerrainConsumer consumer) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                double surfaceY = heightmap.getHeight(x, z);
                double slope = heightmap.getSlopeDegrees(x, z);
                int intSurfaceY = (int) Math.round(surfaceY);

                // 고체 지형 블록 채우기
                int topSolidY = Math.min(intSurfaceY, maxY);
                for (int y = minY; y <= topSolidY; y++) {
                    int depth = intSurfaceY - y;
                    String blockId = painter.paintBlock(x, y, z, surfaceY, depth, slope, waterLevel);
                    consumer.accept(new TerrainBrush.TerrainChange(
                            new BlockPos3i(x, y, z),
                            blockId,
                            TerrainBrush.TerrainChange.ChangeType.PLACE
                    ));
                }

                // 수면 이하의 빈 공간에 유체(물/용암 등) 채우기 (지정된 경우에만)
                if (fluidBlockId != null && !fluidBlockId.isEmpty() && intSurfaceY < waterLevel) {
                    int waterTop = Math.min((int) Math.floor(waterLevel), maxY);
                    for (int y = intSurfaceY + 1; y <= waterTop; y++) {
                        consumer.accept(new TerrainBrush.TerrainChange(
                                new BlockPos3i(x, y, z),
                                fluidBlockId,
                                TerrainBrush.TerrainChange.ChangeType.PLACE
                        ));
                    }
                }
            }
        }
    }

    /**
     * 스트리밍 방식 복셀 변경 소비자 함수형 인터페이스.
     */
    @FunctionalInterface
    public interface TerrainConsumer {
        void accept(TerrainBrush.TerrainChange change);
    }
}
