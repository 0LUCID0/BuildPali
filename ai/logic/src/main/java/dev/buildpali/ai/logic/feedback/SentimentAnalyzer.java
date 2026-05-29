package dev.buildpali.ai.logic.feedback;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 감정 분석 엔진
 *
 * 텍스트 피드백으로부터 감정을 추출합니다.
 */
public class SentimentAnalyzer {

    /**
     * 감정 점수
     */
    public enum SentimentType {
        VERY_POSITIVE(1.0, "매우 긍정적"),
        POSITIVE(0.5, "긍정적"),
        NEUTRAL(0.0, "중립적"),
        NEGATIVE(-0.5, "부정적"),
        VERY_NEGATIVE(-1.0, "매우 부정적");

        public final double score;
        public final String displayName;

        SentimentType(double score, String displayName) {
            this.score = score;
            this.displayName = displayName;
        }
    }

    private static final Map<String, Double> POSITIVE_WORDS = Map.ofEntries(
        Map.entry("좋", 0.8),
        Map.entry("훌륭", 1.0),
        Map.entry("완벽", 1.0),
        Map.entry("훌륭한", 1.0),
        Map.entry("멋진", 0.9),
        Map.entry("탁월", 0.9),
        Map.entry("우수", 0.9),
        Map.entry("훌륭", 1.0),
        Map.entry("만족", 0.8),
        Map.entry("추천", 0.7),
        Map.entry("감사", 0.7),
        Map.entry("정확", 0.8),
        Map.entry("빠른", 0.7),
        Map.entry("효율", 0.7),
        Map.entry("창의", 0.8)
    );

    private static final Map<String, Double> NEGATIVE_WORDS = Map.ofEntries(
        Map.entry("나쁨", -0.8),
        Map.entry("최악", -1.0),
        Map.entry("끔찍", -0.9),
        Map.entry("불만", -0.7),
        Map.entry("문제", -0.6),
        Map.entry("버그", -0.8),
        Map.entry("오류", -0.7),
        Map.entry("느린", -0.6),
        Map.entry("비효율", -0.7),
        Map.entry("복잡", -0.5),
        Map.entry("이해못", -0.7),
        Map.entry("혼란", -0.6),
        Map.entry("잘못", -0.8),
        Map.entry("실패", -0.8),
        Map.entry("안됨", -0.7)
    );

    /**
     * 문장의 감정 분석
     */
    public double analyzeSentiment(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }

        double score = 0;
        int wordCount = 0;

        // 긍정 단어 찾기
        for (Map.Entry<String, Double> entry : POSITIVE_WORDS.entrySet()) {
            if (text.contains(entry.getKey())) {
                score += entry.getValue();
                wordCount++;
            }
        }

        // 부정 단어 찾기
        for (Map.Entry<String, Double> entry : NEGATIVE_WORDS.entrySet()) {
            if (text.contains(entry.getKey())) {
                score += entry.getValue();
                wordCount++;
            }
        }

        // 정규화
        if (wordCount > 0) {
            score = score / wordCount;
        }

        // -1 to 1 범위로 제한
        return Math.max(-1.0, Math.min(1.0, score));
    }

    /**
     * 감정 타입 판정
     */
    public SentimentType getSentimentType(String text) {
        double score = analyzeSentiment(text);

        if (score > 0.7) return SentimentType.VERY_POSITIVE;
        if (score > 0.2) return SentimentType.POSITIVE;
        if (score < -0.7) return SentimentType.VERY_NEGATIVE;
        if (score < -0.2) return SentimentType.NEGATIVE;
        return SentimentType.NEUTRAL;
    }

    /**
     * 주요 감정 단어 추출
     */
    public List<String> extractSentimentKeywords(String text) {
        List<String> keywords = new ArrayList<>();

        for (String word : POSITIVE_WORDS.keySet()) {
            if (text.contains(word)) {
                keywords.add("+" + word);
            }
        }

        for (String word : NEGATIVE_WORDS.keySet()) {
            if (text.contains(word)) {
                keywords.add("-" + word);
            }
        }

        return keywords;
    }
}

