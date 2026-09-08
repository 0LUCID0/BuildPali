package dev.buildpali.ai.logic.advanced;

import java.util.*;
import dev.buildpali.api.math.MathUtil;


/**
 * 사용자 프로필
 *
 * 플레이어의 선호도, 패턴, 성향을 저장합니다.
 */
public class UserProfile {

    /**
     * 건축 스타일 선호도 (0-100)
     */
    public static class StylePreference {
        public String style;
        public double score;
        public int interactionCount;
        public double satisfactionAverage;

        public StylePreference(String style) {
            this.style = style;
            this.score = 50;  // 기본값
            this.interactionCount = 0;
            this.satisfactionAverage = 3.0;
        }

        public void recordInteraction(double satisfaction) {
            this.interactionCount++;
            this.satisfactionAverage =
                (this.satisfactionAverage * (interactionCount - 1) + satisfaction) / interactionCount;
            // 점수 업데이트 (만족도 기반)
            this.score = 50 + (this.satisfactionAverage - 3) * 10;
            this.score = MathUtil.clamp(score, 10, 90);
        }
    }

    /**
     * 복잡도 수준
     */
    public enum BuildComplexity {
        SIMPLE(1, "Simple"),
        EASY(2, "Easy"),
        MEDIUM(3, "Medium"),
        HARD(4, "Hard"),
        EXPERT(5, "Expert");

        public final int level;
        public final String displayName;

        BuildComplexity(int level, String displayName) {
            this.level = level;
            this.displayName = displayName;
        }
    }

    // 프로필 정보
    private final String userId;
    private final long createdTime;
    private long lastUpdatedTime;

    // 선호도
    private Map<String, StylePreference> stylePreferences;
    private BuildComplexity preferredComplexity;
    private double complexityAdaptability;  // 얼마나 유연한지 (0-1)

    // 패턴
    private List<String> favoriteCommands;
    private Map<String, Integer> commandFrequency;
    private double learningSpeed;  // 학습 속도 (0-1)

    // 메타데이터
    private int totalInteractions;
    private double satisfactionScore;
    private double loyaltyScore;  // 사용자 충성도 (0-1)

    public UserProfile(String userId) {
        this.userId = userId;
        this.createdTime = System.currentTimeMillis();
        this.lastUpdatedTime = createdTime;

        this.stylePreferences = new HashMap<>();
        this.preferredComplexity = BuildComplexity.MEDIUM;
        this.complexityAdaptability = 0.5;

        this.favoriteCommands = new ArrayList<>();
        this.commandFrequency = new HashMap<>();
        this.learningSpeed = 0.1;  // 초기 학습 속도

        this.totalInteractions = 0;
        this.satisfactionScore = 3.5;
        this.loyaltyScore = 0.5;
    }

    /**
     * 스타일 상호작용 기록
     */
    public void recordStyleInteraction(String style, double satisfaction) {
        StylePreference pref = stylePreferences.computeIfAbsent(style, StylePreference::new);
        pref.recordInteraction(satisfaction);
        updateProfileMetrics();
    }

    /**
     * 명령어 사용 기록
     */
    public void recordCommand(String command) {
        commandFrequency.merge(command, 1, Integer::sum);

        if (!favoriteCommands.contains(command)) {
            favoriteCommands.add(command);
        }

        updateProfileMetrics();
    }

    /**
     * 복잡도 설정
     */
    public void setPreferredComplexity(BuildComplexity complexity) {
        this.preferredComplexity = complexity;
    }

    /**
     * 프로필 메트릭 업데이트
     */
    private void updateProfileMetrics() {
        this.totalInteractions++;
        this.lastUpdatedTime = System.currentTimeMillis();

        // 학습 속도 조정 (상호작용이 많을수록 빠름)
        this.learningSpeed = Math.min(0.5, 0.1 + (totalInteractions / 1000.0));

        // 충성도 점수 계산 (만족도 + 상호작용 + 최근 활동)
        double timeDaysSinceCreation = (System.currentTimeMillis() - createdTime) / (1000.0 * 86400);
        double loyalFactor = Math.min(1.0, totalInteractions / 100.0);
        this.loyaltyScore = (satisfactionScore / 5.0) * loyalFactor;
    }

    /**
     * 프로필 요약
     */
    public String getProfileSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("👤 User Profile: %s\n", userId));
        sb.append(String.format("  Total interactions: %d\n", totalInteractions));
        sb.append(String.format("  Avg satisfaction: %.1f/5\n", satisfactionScore));
        sb.append(String.format("  Preferred complexity: %s\n", preferredComplexity.displayName));

        String topStyle = stylePreferences.values().stream()
            .max(Comparator.comparingDouble(s -> s.score))
            .map(s -> s.style)
            .orElse("None");

        sb.append(String.format("  Top style: %s\n", topStyle));
        sb.append(String.format("  Learning rate: %.1f%%\n", learningSpeed * 100));
        sb.append(String.format("  Loyalty: %.1f%%\n", loyaltyScore * 100));

        return sb.toString();
    }

    // Getters
    public String getUserId() { return userId; }
    public Map<String, StylePreference> getStylePreferences() { return new HashMap<>(stylePreferences); }
    public BuildComplexity getPreferredComplexity() { return preferredComplexity; }
    public double getComplexityAdaptability() { return complexityAdaptability; }
    public List<String> getFavoriteCommands() { return new ArrayList<>(favoriteCommands); }
    public Map<String, Integer> getCommandFrequency() { return new HashMap<>(commandFrequency); }
    public double getLearningSpeed() { return learningSpeed; }
    public int getTotalInteractions() { return totalInteractions; }
    public double getSatisfactionScore() { return satisfactionScore; }
    public double getLoyaltyScore() { return loyaltyScore; }

    /**
     * 프로필 정확도 (0-100)
     */
    public double getProfileAccuracy() {
        // 상호작용이 많을수록, 최근에 업데이트될수록 정확도 높음
        double timeDaysSinceUpdate = (System.currentTimeMillis() - lastUpdatedTime) / (1000.0 * 86400);
        double recencyFactor = Math.max(0.5, 1.0 - timeDaysSinceUpdate / 30);  // 30일 반감
        double interactionFactor = Math.min(1.0, totalInteractions / 100.0);

        return (interactionFactor * 70 + recencyFactor * 30);
    }
}

