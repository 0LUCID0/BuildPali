package dev.buildpali.api.terrain.gen;

/**
 * 지형 표면 및 지하 층위(Strata)에 블록을 할당하기 위한 범용 조건 규칙 인터페이스.
 *
 * <p>특정 테마나 바이옴에 종속되지 않고, 경사도, 고도, 깊이, 수면과의 관계 등
 * 순수 물리적/기하학적 속성을 기반으로 블록을 결정합니다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface StrataRule {

    /**
     * 해당 복셀 위치가 규칙에 부합하는지 평가한다.
     *
     * @param x X 좌표
     * @param y Y 좌표
     * @param z Z 좌표
     * @param surfaceY 해당 (X, Z)에서의 표면 고도
     * @param depthFromSurface 표면으로부터의 깊이 (0 = 표면 최상단, 1..N = 지하 깊이)
     * @param slopeDegrees 해당 (X, Z)에서의 경사도 (도 단위)
     * @param waterLevel 수면 높이
     * @return 일치 여부
     */
    boolean matches(double x, int y, double z, double surfaceY, int depthFromSurface, double slopeDegrees, double waterLevel);

    /**
     * 규칙 일치 시 배치할 블록 식별자.
     *
     * @return 블록 ID (예: "minecraft:stone")
     */
    String getBlockId();
}
