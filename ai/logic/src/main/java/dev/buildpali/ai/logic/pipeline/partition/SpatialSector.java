package dev.buildpali.ai.logic.pipeline.partition;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 대형 정착지/도시 공간 내의 독립적인 구역(District/Sector).
 *
 * <p>수학적 바운딩 박스, 중심 앵커, 인접 구역과의 연결 게이트(Portals)를 포함하며,
 * LLM이 해당 구역의 역할(role, e.g. "citadel", "residential", "market", "harbor", "farmland")과
 * 건축 스타일을 독립적으로 부여받아 국지 시공을 수행합니다.</p>
 */
public final class SpatialSector {

    private final String id;
    private final String name;
    private final String role;
    private final int minX;
    private final int minZ;
    private final int maxX;
    private final int maxZ;
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final List<BlockPos3i> boundaryPortals;
    private final List<String> neighborSectorIds;

    public SpatialSector(String id, String name, String role,
                         int minX, int minZ, int maxX, int maxZ,
                         int anchorX, int anchorY, int anchorZ,
                         List<BlockPos3i> boundaryPortals,
                         List<String> neighborSectorIds) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = (name != null && !name.isEmpty()) ? name : id;
        this.role = (role != null && !role.isEmpty()) ? role : "generic";
        this.minX = Math.min(minX, maxX);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxZ = Math.max(minZ, maxZ);
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.boundaryPortals = (boundaryPortals != null)
                ? Collections.unmodifiableList(new ArrayList<>(boundaryPortals))
                : Collections.<BlockPos3i>emptyList();
        this.neighborSectorIds = (neighborSectorIds != null)
                ? Collections.unmodifiableList(new ArrayList<>(neighborSectorIds))
                : Collections.<String>emptyList();
    }

    public String id() { return id; }
    public String name() { return name; }
    public String role() { return role; }
    public int minX() { return minX; }
    public int minZ() { return minZ; }
    public int maxX() { return maxX; }
    public int maxZ() { return maxZ; }
    public int anchorX() { return anchorX; }
    public int anchorY() { return anchorY; }
    public int anchorZ() { return anchorZ; }
    public int width() { return maxX - minX + 1; }
    public int depth() { return maxZ - minZ + 1; }
    public List<BlockPos3i> boundaryPortals() { return boundaryPortals; }
    public List<String> neighborSectorIds() { return neighborSectorIds; }

    /**
     * 특정 2D 좌표가 이 섹터의 경계 영역 내부인지 여부를 확인합니다.
     */
    public boolean contains(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /**
     * 역할을 갱신한 새로운 섹터 복사본을 반환합니다.
     */
    public SpatialSector withRole(String newRole) {
        return new SpatialSector(id, name, newRole, minX, minZ, maxX, maxZ,
                anchorX, anchorY, anchorZ, boundaryPortals, neighborSectorIds);
    }

    @Override
    public String toString() {
        return "SpatialSector{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", role='" + role + '\'' +
                ", bounds=[" + minX + ".." + maxX + ", " + minZ + ".." + maxZ + "]" +
                ", anchor=(" + anchorX + "," + anchorY + "," + anchorZ + ")" +
                '}';
    }
}
