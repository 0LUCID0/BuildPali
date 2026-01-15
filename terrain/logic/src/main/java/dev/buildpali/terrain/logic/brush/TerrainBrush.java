package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Terrain 브러시 인터페이스.
 *
 * <p>지형 편집을 위한 브러시 동작을 정의한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface TerrainBrush {

    /**
     * 브러시 ID를 반환한다.
     *
     * @return 브러시 ID (예: "smooth", "erode")
     */
    String getId();

    /**
     * 브러시 표시 이름을 반환한다.
     *
     * @return 표시 이름
     */
    String getDisplayName();

    /**
     * 브러시를 적용할 위치들을 계산한다.
     *
     * @param center 중심 위치
     * @param radius 브러시 반경
     * @param intensity 강도 (0.0 ~ 1.0)
     * @param heightProvider 높이 정보 제공자
     * @return 적용할 블록 변경 목록
     */
    Iterable<TerrainChange> apply(
        BlockPos3i center,
        int radius,
        double intensity,
        HeightProvider heightProvider
    );

    /**
     * 높이 정보 제공 인터페이스
     */
    @FunctionalInterface
    interface HeightProvider {
        /**
         * 해당 XZ 위치에서 가장 높은 고체 블록의 Y 좌표를 반환한다.
         *
         * @param x X 좌표
         * @param z Z 좌표
         * @return 최상단 고체 블록 Y 좌표 (없으면 -1)
         */
        int getTopBlockY(int x, int z);
    }

    /**
     * 지형 변경 정보
     */
    class TerrainChange {
        private final BlockPos3i position;
        private final String blockId;
        private final ChangeType type;

        public TerrainChange(BlockPos3i position, String blockId, ChangeType type) {
            this.position = position;
            this.blockId = blockId;
            this.type = type;
        }

        public BlockPos3i getPosition() {
            return position;
        }

        public String getBlockId() {
            return blockId;
        }

        public ChangeType getType() {
            return type;
        }

        public enum ChangeType {
            /** 블록 배치 */
            PLACE,
            /** 블록 제거 */
            REMOVE,
            /** 블록 교체 */
            REPLACE
        }
    }
}

