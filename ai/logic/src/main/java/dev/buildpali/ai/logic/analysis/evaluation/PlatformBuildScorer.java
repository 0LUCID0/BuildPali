package dev.buildpali.ai.logic.analysis.evaluation;

import java.util.Map;

/**
 * 플랫폼 독립적으로 마인크래프트 빌드의 점수를 계산하기 위한 SPI 인터페이스.
 * 플랫폼 모듈(예: Fabric, Forge 등)에서 이를 구현하여 등록합니다.
 */
public interface PlatformBuildScorer {
    Map<EvaluationDimension, Integer> calculateScores(String playerId);
}
