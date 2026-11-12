package dev.buildpali.api.world;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * 복셀 세계에 배치될 블록의 정규화된 중간 표현 (IR: Intermediate Representation).
 * <p>
 * 엔진과 도구 계층에서 텍스트 명령 방언(setblock vs bp edit fill 등)에 의존하지 않고,
 * 표준 블록 좌표와 블록 상태를 다룰 수 있도록 캡슐화합니다.
 * </p>
 */
public final class BlockPlacement {

    private final int x;
    private final int y;
    private final int z;
    private final String blockId;
    private final Map<String, String> properties;

    public BlockPlacement(int x, int y, int z, String blockId) {
        this(x, y, z, blockId, Collections.<String, String>emptyMap());
    }

    public BlockPlacement(int x, int y, int z, String blockId, Map<String, String> properties) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.blockId = Objects.requireNonNull(blockId, "blockId must not be null");
        this.properties = properties != null ? properties : Collections.<String, String>emptyMap();
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
    public String getBlockId() { return blockId; }
    public Map<String, String> getProperties() { return properties; }

    /**
     * 바닐라 마인크래프트 /setblock 명령 문자열로 직렬화합니다.
     */
    public String toSetblockCommand() {
        if (properties.isEmpty()) {
            return "setblock " + x + " " + y + " " + z + " " + blockId;
        }
        StringBuilder sb = new StringBuilder("setblock ")
                .append(x).append(" ")
                .append(y).append(" ")
                .append(z).append(" ")
                .append(blockId).append("[");
        int i = 0;
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            if (i > 0) sb.append(",");
            sb.append(entry.getKey()).append("=").append(entry.getValue());
            i++;
        }
        sb.append("]");
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BlockPlacement that = (BlockPlacement) o;
        if (x != that.x || y != that.y || z != that.z) return false;
        if (!blockId.equals(that.blockId)) return false;
        return properties.equals(that.properties);
    }

    @Override
    public int hashCode() {
        int result = x;
        result = 31 * result + y;
        result = 31 * result + z;
        result = 31 * result + blockId.hashCode();
        result = 31 * result + properties.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "BlockPlacement{" +
                "x=" + x +
                ", y=" + y +
                ", z=" + z +
                ", blockId='" + blockId + '\'' +
                ", properties=" + properties +
                '}';
    }
}
