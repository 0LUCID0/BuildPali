package dev.buildpali.api.spi;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;

/**
 * 브러시 인터페이스.
 * 브러시는 특정 위치에서 월드를 수정하는 도구이다.
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface Brush {

    /**
     * 브러시 ID를 반환한다.
     *
     * @return 브러시 ID
     */
    String getId();

    /**
     * 브러시 이름을 반환한다.
     *
     * @return 표시 이름
     */
    default String getName() {
        return getId();
    }

    /**
     * 브러시 설명을 반환한다.
     *
     * @return 설명
     */
    default String getDescription() {
        return "";
    }

    /**
     * 브러시를 적용한다.
     *
     * @param context 브러시 실행 컨텍스트
     * @return 영향받은 블록 수
     */
    int apply(BrushContext context);

    /**
     * 브러시 컨텍스트.
     * 브러시 실행에 필요한 정보를 담는다.
     */
    interface BrushContext {
        /**
         * 브러시 중심 위치를 반환한다.
         */
        BlockPos3i getCenter();

        /**
         * 브러시 크기(반지름)를 반환한다.
         */
        int getSize();

        /**
         * 브러시 강도(intensity)를 반환한다.
         */
        double getIntensity();

        /**
         * 월드 접근 인터페이스를 반환한다.
         */
        WorldAccess getWorld();

        /**
         * 플레이어 ID를 반환한다.
         */
        String getPlayerId();

        /**
         * 브러시 설정값을 가져온다.
         *
         * @param key 설정 키
         * @param defaultValue 기본값
         * @return 설정값
         */
        <T> T getSetting(String key, T defaultValue);
    }
}

