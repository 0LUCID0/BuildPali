package dev.buildpali.ai.logic.feedback;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 피드백 분석 엔진
 *
 * 사용자 피드백을 분석하여 패턴과 인사이트를 추출합니다.
 */
public class FeedbackAnalyzer {

    private final SentimentAnalyzer sentimentAnalyzer;

    public FeedbackAnalyzer() {
        this.sentimentAnalyzer = new SentimentAnalyzer();
    }

    /**
     * 피드백 분석
     */
    public FeedbackInsights analyze(List<UserFeedback> feedbacks) {
        if (feedbacks.isEmpty()) {
            return new FeedbackInsights();
        }

        FeedbackInsights insights = new FeedbackInsights();

        // 기본 통계
        insights.totalCount = feedbacks.size();
        insights.averageScore = feedbacks.stream()
            .mapToInt(UserFeedback::getSatisfactionScore)
            .average()
            .orElse(0);

        insights.averageConfidence = feedbacks.stream()
            .mapToDouble(UserFeedback::getConfidenceRating)
            .average()
            .orElse(0);

        // 만족도 분포
        insights.satisfactionDistribution = feedbacks.stream()
            .collect(Collectors.groupingBy(
                UserFeedback::getSatisfactionScore,
                Collectors.counting()
            ));

        // 카테고리 분포
        insights.categoryDistribution = feedbacks.stream()
            .filter(f -> f.getCategory() != null &&
                         f.getCategory() != UserFeedback.FeedbackCategory.NEUTRAL)
            .collect(Collectors.groupingBy(
                UserFeedback::getCategory,
                Collectors.counting()
            ));

        // 태그 분석
        insights.tagFrequency = analyzeTagFrequency(feedbacks);
        insights.commonIssues = extractCommonIssues(feedbacks);
        insights.topSuggestions = extractTopSuggestions(feedbacks);

        // 감정 분석
        insights.sentimentDistribution = analyzeSentiments(feedbacks);

        // 플레이어 세그먼트
        insights.playerSegments = analyzePlayerSegments(feedbacks);

        // 문제 영역
        insights.problemAreas = identifyProblemAreas(feedbacks);

        return insights;
    }

    /**
     * 태그 빈도 분석
     */
    private Map<String, Integer> analyzeTagFrequency(List<UserFeedback> feedbacks) {
        return feedbacks.stream()
            .flatMap(f -> f.getTags().stream())
            .collect(Collectors.groupingBy(
                String::toString,
                Collectors.summingInt(t -> 1)
            ))
            .entrySet().stream()
            .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
            .limit(10)
            .collect(Collectors.toMap(
                Map.Entry::getKey,
                Map.Entry::getValue,
                (e1, e2) -> e1,
                LinkedHashMap::new
            ));
    }

    /**
     * 일반적인 문제점 추출
     */
    private List<String> extractCommonIssues(List<UserFeedback> feedbacks) {
        return feedbacks.stream()
            .filter(f -> f.getCategory() == UserFeedback.FeedbackCategory.BUG ||
                        f.getCategory() == UserFeedback.FeedbackCategory.NEGATIVE)
            .filter(f -> f.getComment() != null && !f.getComment().isEmpty())
            .map(UserFeedback::getComment)
            .collect(Collectors.groupingBy(
                String::toString,
                Collectors.counting()
            ))
            .entrySet().stream()
            .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
            .limit(5)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
    }

    /**
     * 상위 제안사항 추출
     */
    private List<String> extractTopSuggestions(List<UserFeedback> feedbacks) {
        return feedbacks.stream()
            .filter(f -> f.getCategory() == UserFeedback.FeedbackCategory.SUGGESTION)
            .filter(f -> f.getComment() != null && !f.getComment().isEmpty())
            .map(UserFeedback::getComment)
            .collect(Collectors.groupingBy(
                String::toString,
                Collectors.counting()
            ))
            .entrySet().stream()
            .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
            .limit(5)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
    }

    /**
     * 감정 분석
     */
    private Map<String, Double> analyzeSentiments(List<UserFeedback> feedbacks) {
        Map<String, Double> sentiments = new LinkedHashMap<>();

        double positive = feedbacks.stream()
            .filter(f -> f.getSatisfactionScore() >= 4)
            .count();

        double negative = feedbacks.stream()
            .filter(f -> f.getSatisfactionScore() <= 2)
            .count();

        double neutral = feedbacks.stream()
            .filter(f -> f.getSatisfactionScore() == 3)
            .count();

        double total = feedbacks.size();
        sentiments.put("positive", positive / total);
        sentiments.put("negative", negative / total);
        sentiments.put("neutral", neutral / total);

        return sentiments;
    }

    /**
     * 플레이어 세그먼트 분석
     */
    private Map<String, Map<String, Object>> analyzePlayerSegments(List<UserFeedback> feedbacks) {
        Map<String, List<UserFeedback>> byPlayer = feedbacks.stream()
            .collect(Collectors.groupingBy(UserFeedback::getPlayerId));

        Map<String, Map<String, Object>> segments = new LinkedHashMap<>();

        for (Map.Entry<String, List<UserFeedback>> entry : byPlayer.entrySet()) {
            String playerId = entry.getKey();
            List<UserFeedback> playerFeedbacks = entry.getValue();

            Map<String, Object> segment = new LinkedHashMap<>();
            segment.put("feedbackCount", playerFeedbacks.size());
            segment.put("averageScore", playerFeedbacks.stream()
                .mapToInt(UserFeedback::getSatisfactionScore)
                .average()
                .orElse(0));
            segment.put("averageConfidence", playerFeedbacks.stream()
                .mapToDouble(UserFeedback::getConfidenceRating)
                .average()
                .orElse(0));

            segments.put(playerId, segment);
        }

        return segments;
    }

    /**
     * 문제 영역 파악
     */
    private List<String> identifyProblemAreas(List<UserFeedback> feedbacks) {
        List<String> problems = new ArrayList<>();

        FeedbackCollector.FeedbackStatistics stats = new FeedbackCollector.FeedbackStatistics(feedbacks);

        // 낮은 만족도
        if (stats.averageScore < 3.0) {
            problems.add(String.format("Low avg satisfaction: %.1f/5", stats.averageScore));
        }

        // 높은 부정 비율
        double negativeRate = feedbacks.isEmpty() ? 0 : (double) stats.negativeCount / feedbacks.size();
        if (negativeRate > 0.25) {
            problems.add(String.format("High negative feedback rate: %.1f%%", negativeRate * 100));
        }

        // 낮은 신뢰도
        if (stats.averageConfidence < 0.6) {
            problems.add(String.format("Low confidence: %.1f%%", stats.averageConfidence * 100));
        }

        return problems;
    }

    /**
     * 피드백 인사이트
     */
    public static class FeedbackInsights {
        public int totalCount = 0;
        public double averageScore = 0;
        public double averageConfidence = 0;
        public Map<Integer, Long> satisfactionDistribution = new LinkedHashMap<>();
        public Map<UserFeedback.FeedbackCategory, Long> categoryDistribution = new LinkedHashMap<>();
        public Map<String, Integer> tagFrequency = new LinkedHashMap<>();
        public List<String> commonIssues = new ArrayList<>();
        public List<String> topSuggestions = new ArrayList<>();
        public Map<String, Double> sentimentDistribution = new LinkedHashMap<>();
        public Map<String, Map<String, Object>> playerSegments = new LinkedHashMap<>();
        public List<String> problemAreas = new ArrayList<>();

        public String generateReport() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Feedback Analysis Report ===\n\n");

            sb.append("📊 Basic Statistics\n");
            sb.append(String.format("  Total feedback: %d\n", totalCount));
            sb.append(String.format("  Avg satisfaction: %.2f/5\n", averageScore));
            sb.append(String.format("  Avg confidence: %.1f%%\n\n", averageConfidence * 100));

            sb.append("😊 Sentiment Distribution\n");
            sentimentDistribution.forEach((sentiment, ratio) ->
                sb.append(String.format("  %s: %.1f%%\n", sentiment, ratio * 100))
            );
            sb.append("\n");

            sb.append("⚠️  Problem Areas\n");
            if (problemAreas.isEmpty()) {
                sb.append("  No issues\n");
            } else {
                problemAreas.forEach(p -> sb.append(String.format("  • %s\n", p)));
            }
            sb.append("\n");

            sb.append("🏷️  Top Tags\n");
            tagFrequency.entrySet().stream().limit(5).forEach(e ->
                sb.append(String.format("  %s: %d\n", e.getKey(), e.getValue()))
            );
            sb.append("\n");

            sb.append("💡 Key Suggestions\n");
            if (topSuggestions.isEmpty()) {
                sb.append("  No suggestions\n");
            } else {
                topSuggestions.forEach(s -> sb.append(String.format("  • %s\n", s)));
            }

            return sb.toString();
        }
    }
}

