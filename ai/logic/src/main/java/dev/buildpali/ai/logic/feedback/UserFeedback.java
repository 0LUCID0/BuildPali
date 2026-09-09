package dev.buildpali.ai.logic.feedback;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import dev.buildpali.api.math.MathUtil;


/**
 * 사용자 피드백 데이터 모델
 *
 * AI 명령어에 대한 사용자의 평가/의견을 저장합니다.
 */
public class UserFeedback {

    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    /**
     * 만족도 점수 (1-5)
     */
    public enum SatisfactionLevel {
        VERY_UNSATISFIED(1, "Very Unsatisfied"),
        UNSATISFIED(2, "Unsatisfied"),
        NEUTRAL(3, "Neutral"),
        SATISFIED(4, "Satisfied"),
        VERY_SATISFIED(5, "Very Satisfied");

        public final int score;
        public final String displayName;

        SatisfactionLevel(int score, String displayName) {
            this.score = score;
            this.displayName = displayName;
        }
    }

    /**
     * 피드백 카테고리
     */
    public enum FeedbackCategory {
        POSITIVE("Strengths"),
        NEGATIVE("Weaknesses"),
        SUGGESTION("Improvement Suggestion"),
        BUG("Bug/Issue"),
        QUESTION("Question"),
        NEUTRAL("Neutral");

        public final String displayName;

        FeedbackCategory(String displayName) {
            this.displayName = displayName;
        }
    }

    // 기본 정보
    private final String feedbackId;
    private final String commandId;
    private final String playerId;
    private final LocalDateTime timestamp;

    // 평가
    private SatisfactionLevel satisfactionLevel;
    private int satisfactionScore;  // 1-5
    private double confidenceRating;  // 0-1 (AI 명령의 신뢰성)

    // 내용
    private String comment;
    private FeedbackCategory category;
    private List<String> tags;  // ["창의적", "빠른", "정확한", ...]

    // 메타데이터
    private String buildStyle;
    private int buildSize;
    private long processingTimeMs;

    public UserFeedback(String commandId, String playerId) {
        this.feedbackId = "fb_" + UUID.randomUUID().toString().substring(0, 8);
        this.commandId = commandId;
        this.playerId = playerId;
        this.timestamp = LocalDateTime.now();
        this.tags = new ArrayList<>();
        this.satisfactionLevel = SatisfactionLevel.NEUTRAL;
        this.satisfactionScore = 3;
        this.confidenceRating = 0.5;
    }

    /**
     * 만족도 설정
     */
    public void setSatisfactionLevel(SatisfactionLevel level) {
        this.satisfactionLevel = level;
        this.satisfactionScore = level.score;
    }

    public void setSatisfactionScore(int score) {
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("Score must be 1-5");
        }
        this.satisfactionScore = score;
        switch (score) {
            case 1:  this.satisfactionLevel = SatisfactionLevel.VERY_UNSATISFIED; break;
            case 2:  this.satisfactionLevel = SatisfactionLevel.UNSATISFIED; break;
            case 3:  this.satisfactionLevel = SatisfactionLevel.NEUTRAL; break;
            case 4:  this.satisfactionLevel = SatisfactionLevel.SATISFIED; break;
            case 5:  this.satisfactionLevel = SatisfactionLevel.VERY_SATISFIED; break;
            default: this.satisfactionLevel = SatisfactionLevel.NEUTRAL; break;
        }
    }

    /**
     * 신뢰도 평가 (0-1)
     */
    public void setConfidenceRating(double rating) {
        this.confidenceRating = MathUtil.clamp(rating, 0.0, 1.0);
    }

    /**
     * 피드백 의견
     */
    public void setComment(String comment) {
        this.comment = comment;
    }

    public void setCategory(FeedbackCategory category) {
        this.category = category;
    }

    /**
     * 태그 추가
     */
    public void addTag(String tag) {
        if (!tags.contains(tag)) {
            tags.add(tag);
        }
    }

    public void addTags(List<String> newTags) {
        newTags.forEach(this::addTag);
    }

    /**
     * 메타데이터 설정
     */
    public void setBuildStyle(String style) {
        this.buildStyle = style;
    }

    public void setBuildSize(int size) {
        this.buildSize = size;
    }

    public void setProcessingTimeMs(long time) {
        this.processingTimeMs = time;
    }

    /**
     * Getters
     */
    public String getFeedbackId() { return feedbackId; }
    public String getCommandId() { return commandId; }
    public String getPlayerId() { return playerId; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public int getSatisfactionScore() { return satisfactionScore; }
    public SatisfactionLevel getSatisfactionLevel() { return satisfactionLevel; }
    public double getConfidenceRating() { return confidenceRating; }
    public String getComment() { return comment; }
    public FeedbackCategory getCategory() { return category; }
    public List<String> getTags() { return new ArrayList<>(tags); }
    public String getBuildStyle() { return buildStyle; }
    public int getBuildSize() { return buildSize; }
    public long getProcessingTimeMs() { return processingTimeMs; }

    /**
     * 피드백 요약
     */
    public String getSummary() {
        return String.format(
            "[%s] %s - %s (satisfaction: %d/5, confidence: %.1f%%)\n" +
            "Comment: %s\n" +
            "Tags: %s",
            feedbackId,
            playerId,
            category != null ? category.displayName : "Unclassified",
            satisfactionScore,
            confidenceRating * 100,
            comment != null ? comment : "None",
            tags.isEmpty() ? "None" : String.join(", ", tags)
        );
    }

    /**
     * 피드백 품질 점수 (0-100)
     * 만족도 + 신뢰도 + 의견 상세도
     */
    public double getQualityScore() {
        double score = 0;

        // 만족도 기여도 (30%)
        score += (satisfactionScore / 5.0) * 30;

        // 신뢰도 기여도 (30%)
        score += confidenceRating * 30;

        // 의견 상세도 (20%)
        if (comment != null && !comment.isEmpty()) {
            int wordCount = WHITESPACE_PATTERN.split(comment).length;
            double detailScore = Math.min(1.0, wordCount / 20.0);
            score += detailScore * 20;
        }

        // 태그 기여도 (20%)
        if (!tags.isEmpty()) {
            double tagScore = Math.min(1.0, tags.size() / 5.0);
            score += tagScore * 20;
        }

        return score;
    }

    /**
     * 피드백이 학습에 적합한가?
     */
    public boolean isGoodForLearning() {
        return getQualityScore() >= 50 && comment != null && !comment.isEmpty();
    }

    @Override
    public String toString() {
        return getSummary();
    }
}

