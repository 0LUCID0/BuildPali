package dev.buildpali.api.spi;

/**
 * BuildPali 확장 모듈 인터페이스.
 *
 * <p>다른 모듈(3dio, terrain, gui, ai)이 core에 기능을 등록하기 위해 구현한다.
 * ServiceLoader를 통해 자동으로 발견되고 로드된다.</p>
 *
 * <h2>사용 예시</h2>
 * <pre>
 * public class TerrainExtension implements BuildPaliExtension {
 *     &#64;Override
 *     public String getModuleId() { return "terrain"; }
 *
 *     &#64;Override
 *     public void onEnable(CoreServices services) {
 *         services.getBrushRegistry().register("smooth", new SmoothBrush());
 *     }
 * }
 * </pre>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface BuildPaliExtension {

    /**
     * 모듈의 고유 식별자를 반환한다.
     *
     * @return 모듈 ID (예: "gui", "terrain", "3dio", "ai")
     */
    String getModuleId();

    /**
     * 모듈의 표시 이름을 반환한다.
     *
     * @return 표시 이름 (예: "BuildPali 3D I/O")
     */
    default String getDisplayName() {
        return "BuildPali " + getModuleId();
    }

    /**
     * 모듈의 버전을 반환한다.
     *
     * @return 버전 문자열 (예: "0.1.0")
     */
    default String getVersion() {
        return "0.1.0";
    }

    /**
     * 모듈이 활성화될 때 호출된다.
     * 명령어, 브러시, 이벤트 핸들러 등을 등록한다.
     *
     * @param services core가 제공하는 서비스들
     */
    void onEnable(CoreServices services);

    /**
     * 모듈이 비활성화될 때 호출된다.
     * 리소스 정리를 수행한다.
     */
    default void onDisable() {
        // 기본 구현은 아무것도 하지 않음
    }

    /**
     * 모듈의 우선순위를 반환한다.
     * 낮은 값이 먼저 로드된다.
     *
     * @return 우선순위 (기본값: 100)
     */
    default int getPriority() {
        return 100;
    }
}

