package dev.buildpali.ai.logic.pipeline.layout;

import dev.buildpali.ai.logic.pipeline.artifacts.PlotLayout;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import dev.buildpali.api.terrain.noise.VoronoiNoise;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 순수 수학적 Voronoi 알고리즘으로 공간 구획 및 도로망 위상 그래프를 생성하는 기하학적 유틸리티.
 *
 * <p>블록 ID나 건축 양식에 대한 하드코딩이 일절 없으며,
 * 순수한 3D 노드와 세그먼트, 구획 박스 좌표만을 계산합니다.</p>
 */
public final class VoronoiLayoutGenerator {

    private static final int GRID_SPACING = 20;

    private VoronoiLayoutGenerator() {
    }

    /**
     * 기본 2D 도로망 생성 (하위 호환).
     */
    public static RoadNetwork generateRoadNetwork(int centerX, int centerY, int centerZ, int radius, long seed) {
        return generateRoadNetwork(centerX, centerY, centerZ, radius, seed, null);
    }

    /**
     * 지형 고도(TerrainProfile)를 반영한 3D 도로망 위상 그래프를 생성합니다.
     */
    public static RoadNetwork generateRoadNetwork(int centerX, int centerY, int centerZ, int radius, long seed, TerrainProfile profile) {
        List<RoadNetwork.Node> nodes = new ArrayList<>();
        List<RoadNetwork.Segment> segments = new ArrayList<>();

        VoronoiNoise noise = new VoronoiNoise(seed);
        noise.withDistanceType(VoronoiNoise.DistanceType.EUCLIDEAN);

        int steps = Math.max(1, radius / GRID_SPACING);

        // 1) 교차점 노드 생성 (노이즈 섭동 + 3D 지형 높이 샘플링)
        int nodeIndex = 0;
        for (int i = -steps; i <= steps; i++) {
            for (int j = -steps; j <= steps; j++) {
                int baseX = centerX + i * GRID_SPACING;
                int baseZ = centerZ + j * GRID_SPACING;

                double nx = noise.noise2D(baseX * 0.05, baseZ * 0.05);
                double nz = noise.noise2D(baseZ * 0.05, baseX * 0.05);

                int offsetX = (int) (nx * 5.0);
                int offsetZ = (int) (nz * 5.0);

                int finalX = baseX + offsetX;
                int finalZ = baseZ + offsetZ;
                int finalY = (profile != null) ? profile.getHeight(finalX, finalZ) : centerY;

                nodes.add(new RoadNetwork.Node(finalX, finalY, finalZ, "int_" + nodeIndex));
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
                    segments.add(new RoadNetwork.Segment(currentIndex, currentIndex + 1, 3, ""));
                }
                // 아래쪽 이웃과 연결
                if (i < rowLength - 1) {
                    segments.add(new RoadNetwork.Segment(currentIndex, currentIndex + rowLength, 3, ""));
                }
            }
        }

        return new RoadNetwork(nodes, segments);
    }

    /**
     * 기본 2D 부지 레이아웃 생성 (하위 호환).
     */
    public static PlotLayout generatePlotLayout(int centerX, int centerY, int centerZ, int radius, long seed) {
        return generatePlotLayout(centerX, centerY, centerZ, radius, seed, null);
    }

    /**
     * 지형 고도(TerrainProfile)를 반영하여 건물 부지(Plot) 좌표를 생성합니다.
     */
    public static PlotLayout generatePlotLayout(int centerX, int centerY, int centerZ, int radius, long seed, TerrainProfile profile) {
        List<PlotLayout.Plot> plots = new ArrayList<>();
        Random random = new Random(seed);
        VoronoiNoise noise = new VoronoiNoise(seed + 1);

        int steps = Math.max(1, radius / GRID_SPACING);

        for (int i = -steps; i < steps; i++) {
            for (int j = -steps; j < steps; j++) {
                int cellCenterX = centerX + i * GRID_SPACING + (GRID_SPACING / 2);
                int cellCenterZ = centerZ + j * GRID_SPACING + (GRID_SPACING / 2);

                double nx = noise.noise2D(cellCenterX * 0.05, cellCenterZ * 0.05);
                double nz = noise.noise2D(cellCenterZ * 0.05, cellCenterX * 0.05);

                int offsetX = (int) (nx * 3.0);
                int offsetZ = (int) (nz * 3.0);

                int finalX = cellCenterX + offsetX;
                int finalZ = cellCenterZ + offsetZ;
                int finalY = (profile != null) ? profile.getHeight(finalX, finalZ) : centerY;

                int width = 8 + random.nextInt(5);
                int length = 8 + random.nextInt(5);

                plots.add(new PlotLayout.Plot(finalX, finalY, finalZ, width, length, "plot"));
            }
        }

        return new PlotLayout(plots);
    }
}
