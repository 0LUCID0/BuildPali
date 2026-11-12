package dev.buildpali.ai.logic.pipeline.partition;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;

import java.util.*;

/**
 * 대형 공간 분할 계획(Spatial Partition Plan) 아티팩트.
 *
 * <p>거시 마스터플랜에 의해 분할된 구역(SpatialSector) 목록과
 * 구역 간 주간선 도로망(Arterial RoadNetwork) 정보를 보유합니다.</p>
 */
public final class SpatialPartitionPlan extends ModuleArtifact {

    public static final String KEY = "spatial.partition.plan";

    private final List<SpatialSector> sectors;
    private final RoadNetwork arterialRoads;
    private final int totalWidth;
    private final int totalDepth;

    public SpatialPartitionPlan(List<SpatialSector> sectors, RoadNetwork arterialRoads,
                                int totalWidth, int totalDepth) {
        super(KEY, buildMetadata(sectors, arterialRoads, totalWidth, totalDepth));
        this.sectors = (sectors != null)
                ? Collections.unmodifiableList(new ArrayList<>(sectors))
                : Collections.<SpatialSector>emptyList();
        this.arterialRoads = arterialRoads;
        this.totalWidth = totalWidth;
        this.totalDepth = totalDepth;
    }

    private static Map<String, Object> buildMetadata(List<SpatialSector> sectors,
                                                    RoadNetwork roads,
                                                    int width, int depth) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sectorCount", sectors != null ? sectors.size() : 0);
        map.put("totalWidth", width);
        map.put("totalDepth", depth);
        map.put("hasArterialRoads", roads != null);
        List<Map<String, Object>> sectorList = new ArrayList<>();
        if (sectors != null) {
            for (SpatialSector s : sectors) {
                Map<String, Object> sm = new LinkedHashMap<>();
                sm.put("id", s.id());
                sm.put("name", s.name());
                sm.put("role", s.role());
                sm.put("bounds", String.format("[%d..%d, %d..%d]", s.minX(), s.maxX(), s.minZ(), s.maxZ()));
                sectorList.add(sm);
            }
        }
        map.put("sectors", sectorList);
        return map;
    }

    public List<SpatialSector> sectors() {
        return sectors;
    }

    public RoadNetwork arterialRoads() {
        return arterialRoads;
    }

    public int totalWidth() {
        return totalWidth;
    }

    public int totalDepth() {
        return totalDepth;
    }

    public SpatialSector getSectorById(String id) {
        for (SpatialSector s : sectors) {
            if (s.id().equals(id)) return s;
        }
        return null;
    }

    public SpatialSector findSectorAt(int x, int z) {
        for (SpatialSector s : sectors) {
            if (s.contains(x, z)) return s;
        }
        return null;
    }
}
