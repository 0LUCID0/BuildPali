package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

/**
 * 퍼지 매칭(Fuzzy Match) 유틸리티 (하위 호환 래퍼).
 *
 * <p>실제 구현은 멀티로더 공통 모듈인 {@link dev.buildpali.gui.common.search.FuzzyMatcher}에 위임한다.</p>
 */
public final class FuzzyMatcher {

    private FuzzyMatcher() {}

    /**
     * 대상 문자열과 쿼리의 퍼지 매칭 점수를 반환한다.
     *
     * @param target 검색 대상 (레이블/커맨드/키워드)
     * @param query  사용자 입력 쿼리
     * @return 점수 (높을수록 관련성 높음). 매칭 실패 시 {@code Integer.MIN_VALUE}
     */
    public static int score(String target, String query) {
        return dev.buildpali.gui.common.search.FuzzyMatcher.score(target, query);
    }

    /**
     * 여러 후보(레이블, 커맨드, 키워드) 중 최대 점수를 반환한다.
     */
    public static int scoreAny(String query, String... candidates) {
        return dev.buildpali.gui.common.search.FuzzyMatcher.scoreAny(query, candidates);
    }
}
