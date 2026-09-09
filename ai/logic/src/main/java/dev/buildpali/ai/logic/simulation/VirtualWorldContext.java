package dev.buildpali.ai.logic.simulation;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 오프라인 시뮬레이션용 가상 월드 컨텍스트
 *
 * 실제 게임 없이 AI 명령어 실행 결과를 시뮬레이션합니다.
 */
public class VirtualWorldContext {

    /**
     * 3D 좌표 (X, Y, Z)
     */
    public static class BlockPos {
        public int x, y, z;

        public BlockPos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BlockPos)) return false;
            BlockPos p = (BlockPos) o;
            return x == p.x && y == p.y && z == p.z;
        }

        @Override
        public int hashCode() {
            return (x * 31 + y) * 31 + z;
        }

        @Override
        public String toString() {
            return String.format("(%d,%d,%d)", x, y, z);
        }

        public static class Mutable extends BlockPos {
            public Mutable() { super(0, 0, 0); }
            public void set(int x, int y, int z) {
                this.x = x;
                this.y = y;
                this.z = z;
            }
        }
    }

    /**
     * 가상 블록 상태
     */
    public static class VirtualBlockState {
        public static final VirtualBlockState AIR = new VirtualBlockState("air");

        public final String blockType;  // "stone", "oak_log", etc.
        public final Map<String, String> properties;  // {"facing": "north", ...}

        public VirtualBlockState(String blockType) {
            this.blockType = blockType;
            this.properties = new HashMap<>();
        }

        public VirtualBlockState(String blockType, Map<String, String> properties) {
            this.blockType = blockType;
            this.properties = new HashMap<>(properties);
        }

        public VirtualBlockState withProperty(String key, String value) {
            VirtualBlockState copy = new VirtualBlockState(blockType, properties);
            copy.properties.put(key, value);
            return copy;
        }

        @Override
        public String toString() {
            if (properties.isEmpty())
                return blockType;
            return blockType + properties;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof VirtualBlockState)) return false;
            VirtualBlockState v = (VirtualBlockState) o;
            return blockType.equals(v.blockType) && properties.equals(v.properties);
        }

        @Override
        public int hashCode() {
            return 31 * blockType.hashCode() + properties.hashCode();
        }
    }

    // 월드 데이터
    private final Map<BlockPos, VirtualBlockState> blockMap;
    private final Map<String, Integer> blockCount;
    private final BlockPos.Mutable queryPos = new BlockPos.Mutable();

    // 선택 영역
    private BlockPos minPoint;
    private BlockPos maxPoint;

    // 메타데이터
    private final String worldId;
    private final long creationTime;
    private String buildStyle = "UNKNOWN";
    private Map<String, Object> metadata = new HashMap<>();

    public VirtualWorldContext(String worldId) {
        this.worldId = worldId;
        this.creationTime = System.currentTimeMillis();
        this.blockMap = new HashMap<>();
        this.blockCount = new HashMap<>();
    }

    /**
     * 블록 설정
     */
    public void setBlock(BlockPos pos, VirtualBlockState state) {
        if (state == null) {
            blockMap.remove(pos);
            blockCount.compute(state.blockType, (k, v) -> v == null ? 0 : v - 1);
        } else {
            // 기존 블록 제거
            VirtualBlockState old = blockMap.remove(pos);
            if (old != null) {
                blockCount.compute(old.blockType, (k, v) -> v == null ? 0 : v - 1);
            }

            // 새 블록 추가
            blockMap.put(pos, state);
            blockCount.compute(state.blockType, (k, v) -> v == null ? 1 : v + 1);

            // 선택 영역 갱신
            updateSelectionBounds(pos);
        }
    }

    /**
     * 블록 조회
     */
    public VirtualBlockState getBlock(BlockPos pos) {
        VirtualBlockState state = blockMap.get(pos);
        return state != null ? state : VirtualBlockState.AIR;
    }

    public synchronized VirtualBlockState getBlock(int x, int y, int z) {
        queryPos.set(x, y, z);
        VirtualBlockState state = blockMap.get(queryPos);
        return state != null ? state : VirtualBlockState.AIR;
    }

    /**
     * 영역 내 모든 블록 채우기
     */
    public void fillRegion(BlockPos min, BlockPos max, VirtualBlockState state) {
        int minX = Math.min(min.x, max.x);
        int maxX = Math.max(min.x, max.x);
        int minY = Math.min(min.y, max.y);
        int maxY = Math.max(min.y, max.y);
        int minZ = Math.min(min.z, max.z);
        int maxZ = Math.max(min.z, max.z);

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    setBlock(new BlockPos(x, y, z), state);
                }
            }
        }
    }

    /**
     * 선택 영역 설정
     */
    public void setSelection(BlockPos min, BlockPos max) {
        this.minPoint = new BlockPos(
            Math.min(min.x, max.x),
            Math.min(min.y, max.y),
            Math.min(min.z, max.z)
        );
        this.maxPoint = new BlockPos(
            Math.max(min.x, max.x),
            Math.max(min.y, max.y),
            Math.max(min.z, max.z)
        );
    }

    private void updateSelectionBounds(BlockPos pos) {
        if (minPoint == null || maxPoint == null) {
            minPoint = pos;
            maxPoint = pos;
        } else {
            minPoint = new BlockPos(
                Math.min(minPoint.x, pos.x),
                Math.min(minPoint.y, pos.y),
                Math.min(minPoint.z, pos.z)
            );
            maxPoint = new BlockPos(
                Math.max(maxPoint.x, pos.x),
                Math.max(maxPoint.y, pos.y),
                Math.max(maxPoint.z, pos.z)
            );
        }
    }

    /**
     * 선택 영역의 블록 수
     */
    public int getSelectionVolume() {
        if (minPoint == null || maxPoint == null) return 0;
        int dx = Math.abs(maxPoint.x - minPoint.x) + 1;
        int dy = Math.abs(maxPoint.y - minPoint.y) + 1;
        int dz = Math.abs(maxPoint.z - minPoint.z) + 1;
        return dx * dy * dz;
    }

    /**
     * 배치된 총 블록 수
     */
    public int getTotalBlockCount() {
        return blockMap.size();
    }

    /**
     * 특정 블록 타입의 개수
     */
    public int getBlockCount(String blockType) {
        return blockCount.getOrDefault(blockType, 0);
    }

    /**
     * 모든 블록 타입 분포
     */
    public Map<String, Integer> getBlockComposition() {
        return new HashMap<>(blockCount);
    }

    /**
     * 선택 영역의 블록 타입 분포
     */
    public Map<String, Integer> getSelectionComposition() {
        Map<String, Integer> result = new HashMap<>();
        if (minPoint == null || maxPoint == null) return result;

        for (int x = minPoint.x; x <= maxPoint.x; x++) {
            for (int y = minPoint.y; y <= maxPoint.y; y++) {
                for (int z = minPoint.z; z <= maxPoint.z; z++) {
                    VirtualBlockState state = getBlock(x, y, z);
                    if (!state.blockType.equals("air")) {
                        result.compute(state.blockType, (k, v) -> v == null ? 1 : v + 1);
                    }
                }
            }
        }
        return result;
    }

    /**
     * 대칭성 분석 (X축)
     */
    public double analyzeSymmetryX() {
        if (minPoint == null || maxPoint == null) return 0.0;

        int centerX = (minPoint.x + maxPoint.x) / 2;
        int differences = 0;
        int checks = 0;

        for (int x = minPoint.x; x <= centerX; x++) {
            int mirrorX = centerX - (x - centerX);
            for (int y = minPoint.y; y <= maxPoint.y; y++) {
                for (int z = minPoint.z; z <= maxPoint.z; z++) {
                    VirtualBlockState left = getBlock(x, y, z);
                    VirtualBlockState right = getBlock(mirrorX, y, z);
                    if (!left.equals(right)) differences++;
                    checks++;
                }
            }
        }

        return checks > 0 ? 1.0 - (double) differences / checks : 1.0;
    }

    /**
     * 스냅샷 저장 (복사)
     */
    public VirtualWorldContext createSnapshot() {
        VirtualWorldContext snapshot = new VirtualWorldContext(worldId + "_snapshot");
        snapshot.blockMap.putAll(this.blockMap);
        snapshot.blockCount.putAll(this.blockCount);
        snapshot.minPoint = this.minPoint;
        snapshot.maxPoint = this.maxPoint;
        snapshot.buildStyle = this.buildStyle;
        snapshot.metadata.putAll(this.metadata);
        return snapshot;
    }

    /**
     * 메타데이터 설정
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    public void setBuildStyle(String style) {
        this.buildStyle = style;
    }

    public String getBuildStyle() {
        return buildStyle;
    }

    public String getWorldId() {
        return worldId;
    }

    @Override
    public String toString() {
        return String.format(
            "VirtualWorldContext[%s] blocks=%d, style=%s",
            worldId, getTotalBlockCount(), buildStyle
        );
    }
}

