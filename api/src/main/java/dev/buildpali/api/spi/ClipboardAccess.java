package dev.buildpali.api.spi;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Map;

/**
 * 플레이어 클립보드 접근 인터페이스.
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface ClipboardAccess {

    /**
     * 클립보드 데이터를 반환한다.
     *
     * @return 블록 위치 -> 블록 ID 맵, 또는 null
     */
    Map<BlockPos3i, String> getData();

    /**
     * 클립보드 원점을 반환한다.
     *
     * @return 원점 좌표
     */
    BlockPos3i getOrigin();

    /**
     * 클립보드에 데이터를 설정한다.
     *
     * @param data 블록 데이터
     * @param origin 원점
     * @return 저장된 블록 수, 또는 -1 (제한 초과)
     */
    int setData(Map<BlockPos3i, String> data, BlockPos3i origin);

    /**
     * 클립보드 크기를 반환한다.
     *
     * @return 블록 개수
     */
    int getSize();

    /**
     * 클립보드를 회전한다.
     *
     * @param angleDegrees 회전 각도 (90, 180, 270)
     */
    void rotate(int angleDegrees);

    /**
     * 클립보드를 뒤집는다.
     *
     * @param axis 축 ("x", "y", "z")
     */
    void flip(String axis);

    /**
     * 클립보드를 초기화한다.
     */
    void clear();

    /**
     * 클립보드가 비어있는지 확인한다.
     *
     * @return 비어있으면 true
     */
    default boolean isEmpty() {
        return getSize() == 0;
    }

    /**
     * API Clipboard 인터페이스로 변환한다.
     *
     * @return Clipboard 또는 null
     */
    Clipboard toClipboard();

    /**
     * API Clipboard에서 데이터를 로드한다.
     *
     * @param clipboard 클립보드
     */
    void fromClipboard(Clipboard clipboard);
}

