package dev.buildpali.ai.logic.advanced;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.api.math.MathUtil;


/**
 * 사용자 프로필 학습기
 *
 * 사용자 패턴을 학습하고 맞춤 제안을 생성합니다.
 */
public class UserProfileLearner {

    private final Map<String, UserProfile> profiles = new ConcurrentHashMap<>();

    /**
     * 사용자 프로필 생성
     */
    public UserProfile createProfile(String userId) {
        return profiles.computeIfAbsent(userId, UserProfile::new);
    }

    /**
     * 사용자 프로필 조회
     */
    public UserProfile getProfile(String userId) {
        return profiles.get(userId);
    }

    /**
     * 맞춤 제안 생성
     */
    public PersonalizedRecommendation generateRecommendation(String userId) {
        UserProfile profile = getProfile(userId);
        if (profile == null) {
            return new PersonalizedRecommendation("Default", 50);
        }

        PersonalizedRecommendation recommendation = new PersonalizedRecommendation();

        // 1. 선호 스타일 선택
        String preferredStyle = profile.getStylePreferences()
            .values().stream()
            .max(Comparator.comparingDouble(s -> s.score))
            .map(s -> s.style)
            .orElse("MODERN");
        recommendation.setStyle(preferredStyle);

        // 2. 복잡도 적응
        int complexityLevel = MathUtil.clamp(
            profile.getPreferredComplexity().level +
            (profile.getTotalInteractions() > 50 ? 1 : 0),
            1,
            5
        );
        recommendation.setComplexityLevel(complexityLevel);

        // 3. 세부 가중치 계산
        double styleWeight = profile.getStylePreferences().get(preferredStyle).score / 100.0;
        double confidenceScore = 50 + (styleWeight * 30) + (profile.getProfileAccuracy() / 5);
        recommendation.setConfidenceScore(Math.min(95, confidenceScore));

        // 4. 개인화 가중치
        Map<String, Double> personalizedParams = new HashMap<>();
        personalizedParams.put("symmetry",
            preferredStyle.contains("MEDIEVAL") ? 0.8 : 0.5);
        personalizedParams.put("detail_level",
            complexityLevel / 5.0);
        personalizedParams.put("color_diversity",
            0.5 + profile.getLoyaltyScore() * 0.3);

        recommendation.setPersonalizedParameters(personalizedParams);

        return recommendation;
    }

    /**
     * 전체 프로필 통계
     */
    public ProfileStatistics getStatistics() {
        ProfileStatistics stats = new ProfileStatistics();
        stats.totalUsers = profiles.size();
        stats.averageSatisfaction = profiles.values().stream()
            .mapToDouble(UserProfile::getSatisfactionScore)
            .average()
            .orElse(0);
        stats.averageLoyalty = profiles.values().stream()
            .mapToDouble(UserProfile::getLoyaltyScore)
            .average()
            .orElse(0);

        return stats;
    }

    /**
     * 프로필 통계
     */
    public static class ProfileStatistics {
        public int totalUsers;
        public double averageSatisfaction;
        public double averageLoyalty;

        public String toString() {
            return String.format(
                "Profile Statistics\n" +
                "  Total users: %d\n" +
                "  Avg satisfaction: %.1f/5\n" +
                "  Avg loyalty: %.1f%%",
                totalUsers,
                averageSatisfaction,
                averageLoyalty * 100
            );
        }
    }

    /**
     * 맞춤 제안
     */
    public static class PersonalizedRecommendation {
        public String recommendedStyle;
        public int complexityLevel;
        public double confidenceScore;
        public Map<String, Double> personalizedParameters;

        public PersonalizedRecommendation() {
            this("MODERN", 3);
        }

        public PersonalizedRecommendation(String style, int complexity) {
            this.recommendedStyle = style;
            this.complexityLevel = complexity;
            this.confidenceScore = 60;
            this.personalizedParameters = new HashMap<>();
        }

        public void setStyle(String style) { this.recommendedStyle = style; }
        public void setComplexityLevel(int level) { this.complexityLevel = level; }
        public void setConfidenceScore(double score) { this.confidenceScore = score; }
        public void setPersonalizedParameters(Map<String, Double> params) {
            this.personalizedParameters = new HashMap<>(params);
        }

        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("🎯 Personalized Suggestions\n"));
            sb.append(String.format("  Style: %s\n", recommendedStyle));
            sb.append(String.format("  Complexity: %d/5\n", complexityLevel));
            sb.append(String.format("  Confidence: %.1f%%\n", confidenceScore));

            if (!personalizedParameters.isEmpty()) {
                sb.append("  Personalization params:\n");
                personalizedParameters.forEach((k, v) ->
                    sb.append(String.format("    %s: %.1f%%\n", k, v * 100))
                );
            }

            return sb.toString();
        }
    }
}

