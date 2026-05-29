package dev.buildpali.ai.logic.prompt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 건축 스타일별 최적화된 프롬프트 템플릿 라이브러리
 */
public final class OptimizedPromptLibrary {

    /**
     * 건축 요청별 프롬프트 전략
     */
    public enum BuildStrategy {
        MEDIEVAL("중세 건축", "stone_bricks,oak_log,cobblestone", true, 3),
        MODERN("현대 건축", "concrete,glass,iron_block", false, 2),
        RUSTIC("시골풍", "oak_planks,dirt,grass_block", true, 4),
        JAPANESE("일본풍", "dark_oak_log,stone,cherry_log", true, 5),
        NATURAL("자연", "oak_log,dirt,moss_block", true, 4);

        private final String displayName;
        private final String recommendedMaterials;
        private final boolean useSymmetry;
        private final int complexityTier;  // 1=simple, 5=ultra-complex

        BuildStrategy(String displayName, String recommendedMaterials, boolean useSymmetry, int complexityTier) {
            this.displayName = displayName;
            this.recommendedMaterials = recommendedMaterials;
            this.useSymmetry = useSymmetry;
            this.complexityTier = complexityTier;
        }

        public String getDisplayName() { return displayName; }
        public String getRecommendedMaterials() { return recommendedMaterials; }
        public boolean usesSymmetry() { return useSymmetry; }
        public int getComplexityTier() { return complexityTier; }
    }

    /**
     * 스타일별 최적화 프롬프트 템플릿
     */
    static class PromptTemplate {
        private final String styleDefinition;
        private final String structureHints;
        private final String decorationGuidelines;
        private final String commonPatterns;
        private final String failureAvoidance;

        PromptTemplate(String styleDefinition, String structureHints, String decorationGuidelines,
                      String commonPatterns, String failureAvoidance) {
            this.styleDefinition = styleDefinition;
            this.structureHints = structureHints;
            this.decorationGuidelines = decorationGuidelines;
            this.commonPatterns = commonPatterns;
            this.failureAvoidance = failureAvoidance;
        }

        String format(String userRequest, String contextInfo) {
            return String.format(
                """
                [스타일] %s
                
                [구조 가이드] %s
                
                [현재 상황]
                %s
                
                [일반 패턴]
                %s
                
                [피해야 할 실수]
                %s
                
                [사용자 요청]
                %s
                
                [응답 형식]
                1. 계획 분석
                2. 추천 블록/구조
                3. 구체적 명령어 (최대 5개)
                4. 예상 결과""",
                styleDefinition, structureHints, contextInfo, commonPatterns, failureAvoidance, userRequest
            );
        }
    }

    private static final Map<BuildStrategy, PromptTemplate> templates = new HashMap<>();

    static {
        // 중세 스타일
        templates.put(BuildStrategy.MEDIEVAL, new PromptTemplate(
            "중세 성/요새 건축",
            "- 기초: 돌 또는 벽돌 기본\n" +
            "- 벽: 두껍고 견고한 구조\n" +
            "- 망루: 높이와 대칭성 유지\n" +
            "- 지붕: 뾰족한 피라미드 또는 박공 지붕",
            "- 횃불/랜턴으로 조명\n" +
            "- 현수막/깃발 추가\n" +
            "- 돌담으로 초라함 표현",
            "- 정사각형 또는 원형 기반\n" +
            "- 대칭축 중심 설계\n" +
            "- 5블록 이상 높이 유지",
            "- 벽이 너무 얇음 (최소 2블록)\n" +
            "- 지붕 없는 구조\n" +
            "- 불규칙한 높이차"
        ));

        // 현대 스타일
        templates.put(BuildStrategy.MODERN, new PromptTemplate(
            "현대식 빌드/하우스",
            "- 기초: 콘크리트 또는 쿼츠\n" +
            "- 벽: 얇고 정사각형\n" +
            "- 창문: 큰 유리창\n" +
            "- 지붕: 평평한 구조 또는 최소한의 경사",
            "- LED 조명 블록\n" +
            "- 미니멀한 데코\n" +
            "- 깔끔한 기하학적 패턴",
            "- 직각 중심\n" +
            "- 2-3층 높이\n" +
            "- 균등한 간격",
            "- 과도한 장식\n" +
            "- 불규칙한 지붕 높이\n" +
            "- 창문/문 없는 벽"
        ));

        // 시골 스타일
        templates.put(BuildStrategy.RUSTIC, new PromptTemplate(
            "시골풍 오두막/농장",
            "- 기초: 흙과 목재\n" +
            "- 벽: 목재와 돌 혼합\n" +
            "- 지붕: 가파른 박공지붕\n" +
            "- 주변: 자연 지형과 조화",
            "- 펜스와 문\n" +
            "- 화단 및 나무\n" +
            "- 목재 상자/오두막 요소",
            "- 비대칭적이지만 안정적\n" +
            "- 지형 활용\n" +
            "- 자연 재료 활용",
            "- 너무 대칭적\n" +
            "- 부자연스러운 배치\n" +
            "- 고급스러운 재료 과다 사용"
        ));

        // 일본풍
        templates.put(BuildStrategy.JAPANESE, new PromptTemplate(
            "일본풍 건축 (사찰/저택)",
            "- 기초: 돌 기단\n" +
            "- 벽: 목재와 화지\n" +
            "- 지붕: 곡선형 처마\n" +
            "- 기둥: 목재 노출",
            "- 장식용 정원\n" +
            "- 제한된 색상\n" +
            "- 측면 처마 강조",
            "- 3-4층 높이\n" +
            "- 중심축 기반\n" +
            "- 조화로운 비율",
            "- 지붕 처마 과다\n" +
            "- 복잡한 장식\n" +
            "- 돌과 나무 부조화"
        ));

        // 자연 스타일
        templates.put(BuildStrategy.NATURAL, new PromptTemplate(
            "자연 기반 구조 (나무집/숨겨진 기지)",
            "- 기초: 흙과 나무\n" +
            "- 벽: 나무와 광합성 블록\n" +
            "- 지붕: 자연 재료\n" +
            "- 위장: 주변 환경과 혼합",
            "- 나뭇가지 및 수풀\n" +
            "- 자연 채광\n" +
            "- 유기적 형태",
            "- 불규칙하지만 기능적\n" +
            "- 환경과 일체\n" +
            "- 수평/수직 라인 최소화",
            "- 정사각형 구조\n" +
            "- 과도한 밝기\n" +
            "- 인공적인 느낌"
        ));
    }

    /**
     * 스타일과 컨텍스트에 맞춘 최적화 프롬프트 생성
     */
    public static String generateOptimizedPrompt(
        BuildStrategy style,
        String userRequest,
        String selectionInfo,
        String environmentInfo,
        boolean useCaching
    ) {
        PromptTemplate template = templates.getOrDefault(style, templates.get(BuildStrategy.MODERN));

        String contextInfo = String.format(
            "선택 영역: %s\n환경: %s",
            selectionInfo, environmentInfo
        );

        String basePrompt = template.format(userRequest, contextInfo);

        if (useCaching) {
            basePrompt += "\n\n[캐시 활용] 유사한 이전 요청이 있으면 그 패턴을 따르세요.";
        }

        return basePrompt;
    }

    /**
     * 컨텍스트 정보 압축 (토큰 절감)
     */
    public static String compressContextInfo(
        BuildStrategy style,
        int selectionVolume,
        String topMaterials,
        String detectedPatterns
    ) {
        return String.format(
            "스타일:%s | 크기:%d블록 | 재료:%s | 패턴:%s",
            style.getDisplayName(),
            selectionVolume,
            topMaterials,
            detectedPatterns
        );
    }

    /**
     * 실패 패턴 학습: 피해야 할 실수 목록 동적 업데이트
     */
    static class FailurePattern {
        String pattern;
        int occurrences;
        BuildStrategy affectedStyle;

        FailurePattern(String pattern, BuildStrategy affectedStyle) {
            this.pattern = pattern;
            this.occurrences = 1;
            this.affectedStyle = affectedStyle;
        }

        void increment() { this.occurrences++; }
    }

    private static final List<FailurePattern> failurePatterns = new ArrayList<>();

    public static void recordFailure(String description, BuildStrategy style) {
        boolean found = false;
        for (FailurePattern fp : failurePatterns) {
            if (fp.pattern.equals(description) && fp.affectedStyle == style) {
                fp.increment();
                found = true;
                break;
            }
        }
        if (!found) {
            failurePatterns.add(new FailurePattern(description, style));
        }
    }

    public static String getTopFailurePatterns(BuildStrategy style, int limit) {
        return failurePatterns.stream()
            .filter(fp -> fp.affectedStyle == style)
            .sorted((a, b) -> Integer.compare(b.occurrences, a.occurrences))
            .limit(limit)
            .map(fp -> fp.pattern + " (" + fp.occurrences + "회)")
            .reduce((a, b) -> a + "\n  - " + b)
            .orElse("없음");
    }
}

