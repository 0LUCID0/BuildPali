package dev.buildpali.gui.common.search;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 퍼지 매칭(Fuzzy Match) 유틸리티.
 *
 * <p>VSCode 스타일 비연속 문자 매칭 + 스코어 기반 정렬을 제공한다.</p>
 *
 * <h3>스코어 산정 기준</h3>
 * <ul>
 *   <li>접두어 완전 일치  → +100</li>
 *   <li>단어 이니셜 일치  → +50</li>
 *   <li>포함(contains)   → +30</li>
 *   <li>비연속 퍼지       → 10 × 매칭 수 - span</li>
 *   <li>매칭 없음        → {@code Integer.MIN_VALUE}</li>
 * </ul>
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
        if (target == null || query == null || query.isEmpty()) return 0;
        String t = target.toLowerCase();
        String q = query.toLowerCase();

        // 1. 접두어 완전 일치
        if (t.startsWith(q)) return 100 + (100 - q.length());

        // 2. 단어 이니셜 매칭 (예: "bs" → "Brush Studio")
        int ini = matchInitials(t, q);
        if (ini > 0) return 50 + ini;

        // 3. 포함(contains) 매칭
        if (t.contains(q)) return 30;

        // 4. 비연속 퍼지 매칭
        return matchFuzzy(t, q);
    }

    /**
     * 여러 후보(레이블, 커맨드, 키워드) 중 최대 점수를 반환한다.
     */
    public static int scoreAny(String query, String... candidates) {
        int best = Integer.MIN_VALUE;
        if (candidates == null) return best;
        for (String c : candidates) {
            int s = score(c, query);
            if (s > best) best = s;
        }
        return best;
    }

    /**
     * 후보 컬렉션에 대해 퍼지 점수를 매겨 상위 {@code limit}개의 매칭 항목을 점수 내림차순으로 반환한다.
     *
     * @param candidates 후보 문자열 컬렉션
     * @param query 사용자가 입력한 검색어
     * @param limit 최대 반환 개수
     * @return 정렬된 매칭 결과 목록
     */
    public static List<String> rankMatches(Collection<String> candidates, String query, int limit) {
        if (candidates == null || candidates.isEmpty() || limit <= 0) {
            return Collections.emptyList();
        }
        if (query == null || query.isBlank()) {
            return candidates.stream().limit(limit).toList();
        }
        String q = query.trim();
        record ScoredItem(String item, int score) {}
        return candidates.stream()
            .map(item -> new ScoredItem(item, score(item, q)))
            .filter(si -> si.score > Integer.MIN_VALUE)
            .sorted((a, b) -> Integer.compare(b.score, a.score))
            .limit(limit)
            .map(ScoredItem::item)
            .toList();
    }

    // ── 내부 헬퍼 ────────────────────────────────────────────

    private static int matchInitials(String target, String query) {
        StringBuilder sb = new StringBuilder(target.length() / 2 + 1);
        boolean atWordStart = true;
        for (int i = 0; i < target.length(); i++) {
            char c = target.charAt(i);
            if (Character.isWhitespace(c) || c == '-' || c == '_' || c == '/') {
                atWordStart = true;
            } else if (atWordStart) {
                sb.append(c);
                atWordStart = false;
            }
        }
        String ini = sb.toString();
        if (ini.startsWith(query)) return query.length() * 5;
        if (ini.contains(query)) return query.length() * 3;
        return 0;
    }

    private static int matchFuzzy(String target, String query) {
        int ti = 0, qi = 0, matched = 0;
        while (ti < target.length() && qi < query.length()) {
            if (target.charAt(ti) == query.charAt(qi)) {
                matched++;
                qi++;
            }
            ti++;
        }
        if (qi < query.length()) return Integer.MIN_VALUE;
        int span = ti;
        return Math.max(1, 10 * matched - span);
    }
}
