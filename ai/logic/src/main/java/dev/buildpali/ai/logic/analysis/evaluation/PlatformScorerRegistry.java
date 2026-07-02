package dev.buildpali.ai.logic.analysis.evaluation;

/**
 * 플랫폼 빌드 스코어러 구현체를 등록하고 조회하는 글로벌 레지스트리.
 */
public final class PlatformScorerRegistry {
    private static PlatformBuildScorer activeScorer;

    private PlatformScorerRegistry() {}

    public static synchronized void setScorer(PlatformBuildScorer scorer) {
        activeScorer = scorer;
    }

    public static synchronized PlatformBuildScorer getScorer() {
        return activeScorer;
    }
}
