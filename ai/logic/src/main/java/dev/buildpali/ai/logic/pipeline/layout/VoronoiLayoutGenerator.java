package dev.buildpali.ai.logic.pipeline.layout;

import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.PlotLayout;
import dev.buildpali.terrain.logic.noise.VoronoiNoise;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * VoronoiNoise를 활용하여 도로망 및 건물 부지 배치를 절차적으로 생성하는 발전기.
 */
public final class VoronoiLayoutGenerator {

    private static final int GRID_SPACING = 20;

    private VoronoiLayoutGenerator() {
    }

    /**
     * 보로노이 셀 경계(도로망)를 생성합니다.
     */
    public static RoadNetwork generateRoadNetwork(int centerX, int centerY, int centerZ, int radius, long seed) {
        List<RoadNetwork.Node> nodes = new ArrayList<>();
        List<RoadNetwork.Segment> segments = new ArrayList<>();

        VoronoiNoise noise = new VoronoiNoise(seed);
        noise.withDistanceType(VoronoiNoise.DistanceType.EUCLIDEAN);

        // 그리드 영역 계산
        int steps = radius / GRID_SPACING;
        
        // 1) 교차점 노드 생성 (보로노이 꼭짓점 효과를 내기 위해 노이즈로 섭동)
        int nodeIndex = 0;
        for (int i = -steps; i <= steps; i++) {
            for (int j = -steps; j <= steps; j++) {
                int baseX = centerX + i * GRID_SPACING;
                int baseZ = centerZ + j * GRID_SPACING;

                // VoronoiNoise를 이용하여 교차점 좌표에 유기적인 변화(섭동) 주입
                double nx = noise.noise2D(baseX * 0.05, baseZ * 0.05);
                double nz = noise.noise2D(baseZ * 0.05, baseX * 0.05);

                int offsetX = (int) (nx * 5.0);
                int offsetZ = (int) (nz * 5.0);

                int finalX = baseX + offsetX;
                int finalZ = baseZ + offsetZ;

                nodes.add(new RoadNetwork.Node(finalX, centerY, finalZ, "int_" + nodeIndex));
                nodeIndex++;
            }
        }

        // 2) 노드 간 세그먼트(도로 연결망) 형성
        int rowLength = 2 * steps + 1;
        for (int i = 0; i < rowLength; i++) {
            for (int j = 0; j < rowLength; j++) {
                int currentIndex = i * rowLength + j;

                // 오른쪽 이웃과 연결
                if (j < rowLength - 1) {
                    segments.add(new RoadNetwork.Segment(currentIndex, currentIndex + 1, 3, "gravel"));
                }
                // 아래쪽 이웃과 연결
                if (i < rowLength - 1) {
                    segments.add(new RoadNetwork.Segment(currentIndex, currentIndex + rowLength, 3, "gravel"));
                }
            }
        }

        return new RoadNetwork(nodes, segments);
    }

    /**
     * 보로노이 셀 내부(건물 부지)를 구획하여 부지 레이아웃을 생성합니다.
     */
    public static PlotLayout generatePlotLayout(int centerX, int centerY, int centerZ, int radius, long seed) {
        List<PlotLayout.Plot> plots = new ArrayList<>();
        Random random = new Random(seed);
        VoronoiNoise noise = new VoronoiNoise(seed + 1);

        int steps = radius / GRID_SPACING;

        // 각 그리드 셀 내부 공간에 부지(Plot)를 1개씩 배치
        for (int i = -steps; i < steps; i++) {
            for (int j = -steps; j < steps; j++) {
                // 셀의 대략적인 중심점 계산
                int cellCenterX = centerX + i * GRID_SPACING + (GRID_SPACING / 2);
                int cellCenterZ = centerZ + j * GRID_SPACING + (GRID_SPACING / 2);

                // 노이즈 기반 섭동 주입
                double nx = noise.noise2D(cellCenterX * 0.05, cellCenterZ * 0.05);
                double nz = noise.noise2D(cellCenterZ * 0.05, cellCenterX * 0.05);

                int offsetX = (int) (nx * 3.0);
                int offsetZ = (int) (nz * 3.0);

                int finalX = cellCenterX + offsetX;
                int finalZ = cellCenterZ + offsetZ;

                // 도로 영역과의 침범 방지를 위해 크기를 8x8 ~ 12x12 사이로 동적 지정
                int width = 8 + random.nextInt(5);
                int length = 8 + random.nextInt(5);

                String type = random.nextDouble() > 0.3 ? "house" : "garden";
                plots.add(new PlotLayout.Plot(finalX, centerY, finalZ, width, length, type));
            }
        }

        return new PlotLayout(plots);
    }
}
