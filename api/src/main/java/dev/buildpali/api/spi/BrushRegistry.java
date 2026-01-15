package dev.buildpali.api.spi;

/**
 * 브러시 레지스트리 인터페이스.
 * 확장 모듈이 커스텀 브러시를 등록할 수 있다.
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface BrushRegistry {

    /**
     * 브러시를 등록한다.
     *
     * @param brushId 브러시 ID (예: "smooth", "erode")
     * @param brush 브러시 인스턴스
     */
    void register(String brushId, Brush brush);

    /**
     * 브러시를 등록 해제한다.
     *
     * @param brushId 브러시 ID
     */
    void unregister(String brushId);

    /**
     * 브러시를 가져온다.
     *
     * @param brushId 브러시 ID
     * @return Brush 또는 null
     */
    Brush getBrush(String brushId);

    /**
     * 브러시가 등록되어 있는지 확인한다.
     *
     * @param brushId 브러시 ID
     * @return 등록 여부
     */
    boolean hasBrush(String brushId);

    /**
     * 등록된 모든 브러시 ID를 반환한다.
     *
     * @return 브러시 ID 목록
     */
    Iterable<String> getBrushIds();
}

