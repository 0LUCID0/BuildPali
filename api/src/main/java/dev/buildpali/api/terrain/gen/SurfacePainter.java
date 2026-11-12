package dev.buildpali.api.terrain.gen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 지형 복셀의 물리적 위치 및 지질 조건에 따라 블록 ID를 결정하는 도색 엔진.
 *
 * <p>우선순위가 지정된 {@link StrataRule} 목록을 순회하여
 * 가장 먼저 조건을 만족하는 규칙의 블록을 반환합니다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class SurfacePainter {

    private final List<StrataRule> rules;
    private final String fallbackBlockId;

    public SurfacePainter(List<StrataRule> rules, String fallbackBlockId) {
        this.rules = new ArrayList<>(rules);
        this.fallbackBlockId = fallbackBlockId;
    }

    public List<StrataRule> getRules() {
        return Collections.unmodifiableList(rules);
    }

    public String getFallbackBlockId() {
        return fallbackBlockId;
    }

    /**
     * 특정 복셀에 적합한 블록 ID를 질의한다.
     *
     * @param x X 좌표
     * @param y Y 좌표
     * @param z Z 좌표
     * @param surfaceY 표면 고도
     * @param depthFromSurface 표면으로부터의 깊이
     * @param slopeDegrees 경사도
     * @param waterLevel 수면 높이
     * @return 배치할 블록 ID
     */
    public String paintBlock(double x, int y, double z, double surfaceY, int depthFromSurface, double slopeDegrees, double waterLevel) {
        for (StrataRule rule : rules) {
            if (rule.matches(x, y, z, surfaceY, depthFromSurface, slopeDegrees, waterLevel)) {
                return rule.getBlockId();
            }
        }
        return fallbackBlockId;
    }

    /**
     * 자연 지형을 위한 표준 규칙 세트를 생성한다.
     * <ul>
     *   <li>가파른 절벽 (경사 45도 이상) -> stone</li>
     *   <li>수면 근처 및 수중 표면 -> sand / gravel</li>
     *   <li>완만한 육지 표면 -> grass_block</li>
     *   <li>표면 바로 아래 (깊이 1~3) -> dirt</li>
     *   <li>깊은 지하 (깊이 4 이상) -> stone</li>
     * </ul>
     */
    public static SurfacePainter createDefaultNaturalPainter() {
        List<StrataRule> rules = new ArrayList<>();

        // 1. 가파른 절벽 노출면 (최우선)
        rules.add(SimpleStrataRule.builder("minecraft:stone")
                .slopeRange(45.0, 90.0)
                .build());

        // 2. 수중 및 해안선 표면 (깊이 0~2)
        rules.add(SimpleStrataRule.builder("minecraft:sand")
                .underwaterOnly()
                .depthRange(0, 2)
                .build());

        // 3. 육지 완경사 최상단 표면 (깊이 0)
        rules.add(SimpleStrataRule.builder("minecraft:grass_block")
                .aboveWaterOnly()
                .depthRange(0, 0)
                .slopeRange(0.0, 44.9)
                .build());

        // 4. 표토 하단 레이어 (깊이 1~3)
        rules.add(SimpleStrataRule.builder("minecraft:dirt")
                .aboveWaterOnly()
                .depthRange(1, 3)
                .build());

        // 기본 지하 암반
        return new SurfacePainter(rules, "minecraft:stone");
    }
}
