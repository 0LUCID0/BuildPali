package dev.buildpali.api.spi;

import dev.buildpali.api.world.BlockPos3i;

/**
 * 플레이어 선택 영역 접근 인터페이스.
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface SelectionAccess {

    /**
     * 첫 번째 위치를 반환한다.
     *
     * @return pos1 또는 null
     */
    BlockPos3i getPos1();

    /**
     * 두 번째 위치를 반환한다.
     *
     * @return pos2 또는 null
     */
    BlockPos3i getPos2();

    /**
     * 첫 번째 위치를 설정한다.
     *
     * @param pos 위치
     */
    void setPos1(BlockPos3i pos);

    /**
     * 두 번째 위치를 설정한다.
     *
     * @param pos 위치
     */
    void setPos2(BlockPos3i pos);

    /**
     * 선택이 완료되었는지 확인한다 (pos1과 pos2 모두 설정됨).
     *
     * @return 완료 여부
     */
    boolean isComplete();

    /**
     * 선택 영역의 최소 좌표를 반환한다.
     *
     * @return 최소 좌표
     */
    BlockPos3i getMin();

    /**
     * 선택 영역의 최대 좌표를 반환한다.
     *
     * @return 최대 좌표
     */
    BlockPos3i getMax();

    /**
     * 선택 영역의 블록 개수를 반환한다.
     *
     * @return 블록 개수
     */
    default long getVolume() {
        if (!isComplete()) return 0;
        BlockPos3i min = getMin();
        BlockPos3i max = getMax();
        long sizeX = (long)(max.getX() - min.getX()) + 1;
        long sizeY = (long)(max.getY() - min.getY()) + 1;
        long sizeZ = (long)(max.getZ() - min.getZ()) + 1;
        return sizeX * sizeY * sizeZ;
    }

    /**
     * 선택 영역을 초기화한다.
     */
    void clear();
}

