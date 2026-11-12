package dev.buildpali.ai.logic.pipeline.partition;

import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * 대형 공간을 수학적으로 독립된 섹터(SpatialSector) 및 주간선 연결망으로 분할하는 유틸리티.
 *
 * <p>하드코딩 0 원칙: 특정 블록 ID나 테마를 강제하지 않으며,
 * 순수한 3D 공간 기하학과 위상 그래프(노드, 간선, 바운딩 박스, 관문 포털)만을 연산합니다.</p>
 */
public final class SpatialPartitioner {

    private SpatialPartitioner() {}

    /**
     * 캔버스 영역을 균일/유기적 크기의 그리드 섹터로 분할하고 주간선 도로망을 연결합니다.
     *
     * @param centerX 중심 X
     * @param centerZ 중심 Z
     * @param radius 반경 (전체 폭 = 2 * radius)
     * @param targetSectorSize 각 섹터의 목표 크기 (예: 60)
     * @param groundLevel 기본 Y 고도
     * @param profile 지형 프로파일 (선택)
     * @return 공간 분할 계획
     */
    public static SpatialPartitionPlan partition(int centerX, int centerZ,
                                                 int radius,
                                                 int targetSectorSize,
                                                 int groundLevel,
                                                 TerrainProfile profile) {
        int minX = centerX - radius;
        int minZ = centerZ - radius;
        int maxX = centerX + radius;
        int maxZ = centerZ + radius;

        int totalWidth = maxX - minX + 1;
        int totalDepth = maxZ - minZ + 1;

        int divisions = Math.max(1, (int) Math.round((double) (2 * radius) / targetSectorSize));
        int sectorWidth = totalWidth / divisions;
        int sectorDepth = totalDepth / divisions;

        SpatialSector[][] grid = new SpatialSector[divisions][divisions];
        List<SpatialSector> allSectors = new ArrayList<>();

        // 1) 1차 패스: 개별 섹터 바운딩 박스 및 앵커 생성
        for (int r = 0; r < divisions; r++) {
            for (int c = 0; c < divisions; c++) {
                int sMinX = minX + c * sectorWidth;
                int sMaxX = (c == divisions - 1) ? maxX : (sMinX + sectorWidth - 1);
                int sMinZ = minZ + r * sectorDepth;
                int sMaxZ = (r == divisions - 1) ? maxZ : (sMinZ + sectorDepth - 1);

                int anchorX = (sMinX + sMaxX) / 2;
                int anchorZ = (sMinZ + sMaxZ) / 2;
                int anchorY = (profile != null) ? profile.getHeight(anchorX, anchorZ) : groundLevel;

                String id = String.format(Locale.ROOT, "sector_%d_%d", r, c);
                String name = String.format(Locale.ROOT, "District [%d,%d]", r, c);

                SpatialSector sector = new SpatialSector(id, name, "unassigned",
                        sMinX, sMinZ, sMaxX, sMaxZ,
                        anchorX, anchorY, anchorZ,
                        Collections.<BlockPos3i>emptyList(),
                        Collections.<String>emptyList());

                grid[r][c] = sector;
            }
        }

        // 2) 2차 패스: 인접 이웃 연결 및 경계 관문(Portals) 계산
        List<RoadNetwork.Node> arterialNodes = new ArrayList<>();
        List<RoadNetwork.Segment> arterialSegments = new ArrayList<>();
        Map<String, Integer> anchorNodeIndices = new HashMap<>();

        for (int r = 0; r < divisions; r++) {
            for (int c = 0; c < divisions; c++) {
                SpatialSector current = grid[r][c];
                List<String> neighbors = new ArrayList<>();
                List<BlockPos3i> portals = new ArrayList<>();

                // 앵커 노드 추가
                int myNodeIdx = arterialNodes.size();
                arterialNodes.add(new RoadNetwork.Node(current.anchorX(), current.anchorY(), current.anchorZ(), "anchor_" + current.id()));
                anchorNodeIndices.put(current.id(), myNodeIdx);

                // 동쪽 이웃 확인
                if (c + 1 < divisions) {
                    SpatialSector east = grid[r][c + 1];
                    neighbors.add(east.id());
                    int portalX = (current.maxX() + east.minX()) / 2;
                    int portalZ = (current.minZ() + current.maxZ()) / 2;
                    int portalY = (profile != null) ? profile.getHeight(portalX, portalZ) : groundLevel;
                    portals.add(new BlockPos3i(portalX, portalY, portalZ));
                }
                // 서쪽 이웃 확인
                if (c - 1 >= 0) {
                    neighbors.add(grid[r][c - 1].id());
                }
                // 남쪽 이웃 확인
                if (r + 1 < divisions) {
                    SpatialSector south = grid[r + 1][c];
                    neighbors.add(south.id());
                    int portalX = (current.minX() + current.maxX()) / 2;
                    int portalZ = (current.maxZ() + south.minZ()) / 2;
                    int portalY = (profile != null) ? profile.getHeight(portalX, portalZ) : groundLevel;
                    portals.add(new BlockPos3i(portalX, portalY, portalZ));
                }
                // 북쪽 이웃 확인
                if (r - 1 >= 0) {
                    neighbors.add(grid[r - 1][c].id());
                }

                SpatialSector updated = new SpatialSector(current.id(), current.name(), current.role(),
                        current.minX(), current.minZ(), current.maxX(), current.maxZ(),
                        current.anchorX(), current.anchorY(), current.anchorZ(),
                        portals, neighbors);
                grid[r][c] = updated;
                allSectors.add(updated);
            }
        }

        // 3) 주간선 도로 세그먼트 연결 (폭 5블록의 광역 간선 도로)
        for (int r = 0; r < divisions; r++) {
            for (int c = 0; c < divisions; c++) {
                SpatialSector curr = grid[r][c];
                int currIdx = anchorNodeIndices.get(curr.id());

                if (c + 1 < divisions) {
                    int eastIdx = anchorNodeIndices.get(grid[r][c + 1].id());
                    arterialSegments.add(new RoadNetwork.Segment(currIdx, eastIdx, 5, "arterial"));
                }
                if (r + 1 < divisions) {
                    int southIdx = anchorNodeIndices.get(grid[r + 1][c].id());
                    arterialSegments.add(new RoadNetwork.Segment(currIdx, southIdx, 5, "arterial"));
                }
            }
        }

        RoadNetwork arterialRoads = new RoadNetwork(arterialNodes, arterialSegments);
        return new SpatialPartitionPlan(allSectors, arterialRoads, totalWidth, totalDepth);
    }
}
