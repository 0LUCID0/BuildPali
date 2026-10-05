package dev.buildpali.ai.logic.feedback;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * 사용자 피드백 수집 엔진
 *
 * AI 명령어에 대한 사용자 피드백을 수집하고 관리합니다.
 */
public class FeedbackCollector {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private final List<UserFeedback> feedbacks = new CopyOnWriteArrayList<>();
    private final Map<String, List<UserFeedback>> playerFeedbacks = new ConcurrentHashMap<>();
    private final Map<String, List<UserFeedback>> commandFeedbacks = new ConcurrentHashMap<>();
    private final ExecutorService executor;

    public FeedbackCollector() {
        this.executor = Executors.newFixedThreadPool(2);
    }

    /**
     * 피드백 제출
     */
    public void submit(UserFeedback feedback) {
        if (feedback == null) {
            throw new IllegalArgumentException("Feedback cannot be null");
        }

        // 메인 리스트에 추가
        feedbacks.add(feedback);

        // 플레이어별 인덱싱
        playerFeedbacks.computeIfAbsent(feedback.getPlayerId(), k -> new CopyOnWriteArrayList<>())
            .add(feedback);

        // 명령어별 인덱싱
        commandFeedbacks.computeIfAbsent(feedback.getCommandId(), k -> new CopyOnWriteArrayList<>())
            .add(feedback);

        LOG.info("{}", String.format(
            "✅ Feedback collected: [%s] %s session - %d/5",
            feedback.getFeedbackId(),
            feedback.getPlayerId(),
            feedback.getSatisfactionScore()
        ));
    }

    /**
     * 배치 제출
     */
    public void submitBatch(List<UserFeedback> feedbackList) {
        feedbackList.forEach(this::submit);
    }

    /**
     * 플레이어별 피드백 조회
     */
    public List<UserFeedback> getFeedbackByPlayer(String playerId) {
        return new ArrayList<>(playerFeedbacks.getOrDefault(playerId, new ArrayList<>()));
    }

    /**
     * 명령어별 피드백 조회
     */
    public List<UserFeedback> getFeedbackByCommand(String commandId) {
        return new ArrayList<>(commandFeedbacks.getOrDefault(commandId, new ArrayList<>()));
    }

    /**
     * 모든 피드백 조회
     */
    public List<UserFeedback> getAllFeedback() {
        return new ArrayList<>(feedbacks);
    }

    /**
     * 카테고리별 피드백 조회
     */
    public List<UserFeedback> getFeedbackByCategory(UserFeedback.FeedbackCategory category) {
        return feedbacks.stream()
            .filter(f -> f.getCategory() == category)
            .collect(Collectors.toList());
    }

    /**
     * 만족도별 피드백 조회
     */
    public List<UserFeedback> getFeedbackByScore(int minScore, int maxScore) {
        return feedbacks.stream()
            .filter(f -> f.getSatisfactionScore() >= minScore && f.getSatisfactionScore() <= maxScore)
            .collect(Collectors.toList());
    }

    /**
     * 학습에 적합한 피드백만
     */
    public List<UserFeedback> getLearnableFeedback() {
        return feedbacks.stream()
            .filter(UserFeedback::isGoodForLearning)
            .collect(Collectors.toList());
    }

    /**
     * 통계
     */
    public FeedbackStatistics getStatistics() {
        return new FeedbackStatistics(feedbacks);
    }

    /**
     * 피드백 통계
     */
    public static class FeedbackStatistics {
        public final int totalCount;
        public final double averageScore;
        public final double averageConfidence;
        public final int positiveCount;
        public final int negativeCount;
        public final int neutralCount;
        public final Map<UserFeedback.FeedbackCategory, Integer> categoryDistribution;

        public FeedbackStatistics(List<UserFeedback> feedbacks) {
            this.totalCount = feedbacks.size();
            this.averageScore = feedbacks.isEmpty() ? 0 :
                feedbacks.stream()
                    .mapToInt(UserFeedback::getSatisfactionScore)
                    .average()
                    .orElse(0);

            this.averageConfidence = feedbacks.isEmpty() ? 0 :
                feedbacks.stream()
                    .mapToDouble(UserFeedback::getConfidenceRating)
                    .average()
                    .orElse(0);

            this.positiveCount = (int) feedbacks.stream()
                .filter(f -> f.getSatisfactionScore() >= 4)
                .count();

            this.negativeCount = (int) feedbacks.stream()
                .filter(f -> f.getSatisfactionScore() <= 2)
                .count();

            this.neutralCount = totalCount - positiveCount - negativeCount;

            this.categoryDistribution = feedbacks.stream()
                .filter(f -> f.getCategory() != null)
                .collect(Collectors.groupingBy(
                    UserFeedback::getCategory,
                    Collectors.summingInt(f -> 1)
                ));
        }

        public String getSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("📊 Feedback Statistics\n");
            sb.append(String.format("  Total feedback: %d\n", totalCount));
            sb.append(String.format("  Avg satisfaction: %.2f/5\n", averageScore));
            sb.append(String.format("  Avg confidence: %.1f%%\n", averageConfidence * 100));
            sb.append(String.format("  Positive: %d (%d%%)\n", positiveCount, totalCount > 0 ? positiveCount * 100 / totalCount : 0));
            sb.append(String.format("  Negative: %d (%d%%)\n", negativeCount, totalCount > 0 ? negativeCount * 100 / totalCount : 0));
            sb.append(String.format("  Neutral: %d (%d%%)\n", neutralCount, totalCount > 0 ? neutralCount * 100 / totalCount : 0));

            if (!categoryDistribution.isEmpty()) {
                sb.append("\nDistribution by category:\n");
                categoryDistribution.forEach((cat, count) ->
                    sb.append(String.format("  %s: %d\n", cat.displayName, count))
                );
            }

            return sb.toString();
        }
    }

    /**
     * 피드백 내보내기 (학습/분석용)
     */
    public Map<String, Object> exportForAnalysis() {
        Map<String, Object> data = new HashMap<>();
        data.put("totalFeedback", feedbacks.size());
        data.put("feedbacks", feedbacks);
        data.put("statistics", getStatistics().getSummary());
        data.put("byPlayer", new HashMap<>(playerFeedbacks));
        data.put("byCommand", new HashMap<>(commandFeedbacks));
        return data;
    }

    /**
     * 피드백 초기화 (테스트용)
     */
    public void clear() {
        feedbacks.clear();
        playerFeedbacks.clear();
        commandFeedbacks.clear();
    }

    /**
     * 종료
     */
    public void shutdown() {
        executor.shutdown();
    }
}

