package dev.buildpali.ai.logic.collection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 수집된 샘플 자동 분류 및 검증 시스템
 */
public final class AutoClassifier {

    /**
     * 분류 규칙 (휴리스틱)
     */
    static class ClassificationRule {
        final String name;
        final String description;
        final Criterion criterion;

        ClassificationRule(String name, String description, Criterion criterion) {
            this.name = name;
            this.description = description;
            this.criterion = criterion;
        }

        @FunctionalInterface
        interface Criterion {
            boolean evaluate(BuildSampleCollector.BuildSample sample);
        }
    }

    private final List<ClassificationRule> rules = new ArrayList<>();

    public AutoClassifier() {
        initializeRules();
    }

    /**
     * 분류 규칙 초기화
     */
    private void initializeRules() {
        // 규칙 1: 정밀도 (블록 다양성)
        rules.add(new ClassificationRule(
            "High Precision",
            "Diverse block types used (8+)",
            sample -> sample.blockComposition.size() > 8
        ));

        // 규칙 2: 구조 대칭 (구조 유형)
        rules.add(new ClassificationRule(
            "Symmetrical Structure",
            "Left-right/top-bottom symmetric structure",
            sample -> sample.structureType == BuildSampleCollector.StructureType.SYMMETRICAL
        ));

        // 규칙 3: 명령어 복잡도
        rules.add(new ClassificationRule(
            "High Complexity",
            "Complex command sequence (50+)",
            sample -> sample.commandSequence.size() > 50
        ));

        // 규칙 4: 품질 기준
        rules.add(new ClassificationRule(
            "High Quality",
            "High quality grade (GOOD or EXCELLENT)",
            sample -> sample.quality.ordinal() >= BuildSampleCollector.BuildQuality.GOOD.ordinal()
        ));

        // 규칙 5: 재사용성
        rules.add(new ClassificationRule(
            "Reusable Pattern",
            "Repeating pattern detected (modular structure)",
            sample -> sample.structureType == BuildSampleCollector.StructureType.MODULAR
        ));
    }

    /**
     * 샘플 분류 및 특성 추출
     */
    public ClassificationResult classify(BuildSampleCollector.BuildSample sample) {
        List<String> matchedRules = new ArrayList<>();
        double confidenceScore = 0.5;  // 기본 신뢰도

        // 매칭된 규칙 찾기
        for (ClassificationRule rule : rules) {
            if (rule.criterion.evaluate(sample)) {
                matchedRules.add(rule.name);
                confidenceScore += 0.1;  // 규칙당 +0.1
            }
        }

        // 신뢰도 정규화
        confidenceScore = Math.min(1.0, confidenceScore);

        // 학습적합도 판단
        boolean isGoodForLearning = confidenceScore >= 0.6 && sample.quality.ordinal() >= 1;

        return new ClassificationResult(
            sample.sampleId,
            matchedRules,
            confidenceScore,
            isGoodForLearning,
            generateLessons(sample, matchedRules)
        );
    }

    /**
     * 분류 결과
     */
    public static class ClassificationResult {
        public final String sampleId;
        public final List<String> matchedRules;
        public final double confidenceScore;  // 0-1
        public final boolean recommendForLearning;
        public final List<String> lessons;

        ClassificationResult(String sampleId, List<String> matchedRules, double confidence,
                           boolean recommend, List<String> lessons) {
            this.sampleId = sampleId;
            this.matchedRules = matchedRules;
            this.confidenceScore = confidence;
            this.recommendForLearning = recommend;
            this.lessons = lessons;
        }

        @Override
        public String toString() {
            return String.format(
                "Classification Result [%s]:\n" +
                "  Confidence: %.1f%%\n" +
                "  Training recommended: %s\n" +
                "  Traits: %s\n" +
                "  Lesson: %s",
                sampleId,
                confidenceScore * 100,
                recommendForLearning ? "✅ Yes" : "❌ No",
                String.join(", ", matchedRules.isEmpty() ? Collections.singletonList("Default") : matchedRules),
                String.join("; ", lessons.isEmpty() ? Collections.singletonList("None") : lessons)
            );
        }
    }

    /**
     * 교훈/패턴 생성
     */
    private List<String> generateLessons(BuildSampleCollector.BuildSample sample,
                                        List<String> rules) {
        List<String> lessons = new ArrayList<>();

        if (rules.contains("High Precision")) {
            lessons.add("Achieved visual richness through diverse block usage");
        }

        if (rules.contains("Symmetrical Structure")) {
            lessons.add("Symmetric structure looks stable and professional");
        }

        if (rules.contains("High Complexity")) {
            lessons.add("Complex commands enable high-quality builds");
        }

        if (rules.contains("Reusable Pattern")) {
            lessons.add("Repeating patterns aid prompt optimization");
        }

        if (sample.quality.ordinal() >= BuildSampleCollector.BuildQuality.GOOD.ordinal()) {
            lessons.add("Set polished build as the goal");
        }

        if (sample.blockComposition.size() <= 3) {
            lessons.add("Note: few block types may result in monotonous builds");
        }

        return lessons;
    }

    /**
     * 배치 분류
     */
    public List<ClassificationResult> classifyBatch(List<BuildSampleCollector.BuildSample> samples) {
        return samples.stream()
            .map(this::classify)
            .collect(Collectors.toList());
    }

    /**
     * 학습 권장 샘플만 필터링
     */
    public List<ClassificationResult> filterForLearning(List<ClassificationResult> results) {
        return results.stream()
            .filter(r -> r.recommendForLearning)
            .collect(Collectors.toList());
    }

    /**
     * 스타일별 샘플 그룹화
     */
    public Map<String, List<BuildSampleCollector.BuildSample>> groupByStyle(
        List<BuildSampleCollector.BuildSample> samples) {
        return samples.stream()
            .collect(Collectors.groupingBy(s -> s.buildStyle));
    }

    /**
     * 학습 품질 보고서
     */
    public String generateQualityReport(List<ClassificationResult> results) {
        long recommendCount = results.stream()
            .filter(r -> r.recommendForLearning)
            .count();

        double avgConfidence = results.stream()
            .mapToDouble(r -> r.confidenceScore)
            .average()
            .orElse(0);

        Map<String, Long> ruleFrequency = new HashMap<>();
        results.forEach(r -> r.matchedRules.forEach(rule ->
            ruleFrequency.put(rule, ruleFrequency.getOrDefault(rule, 0L) + 1)
        ));

        StringBuilder report = new StringBuilder();
        report.append("📊 Classification Quality Report\n\n");
        report.append(String.format("Training-recommended samples: %d / %d (%.1f%%)\n",
            recommendCount, results.size(),
            100.0 * recommendCount / results.size()));
        report.append(String.format("Avg confidence: %.1f%%\n\n", avgConfidence * 100));
        report.append("Trait distribution:\n");

        ruleFrequency.entrySet().stream()
            .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
            .forEach(e -> report.append(String.format("  • %s: %d\n", e.getKey(), e.getValue())));

        return report.toString();
    }

    /**
     * 학습 데이터 생성 제안
     */
    public String getTrainingRecommendations(List<ClassificationResult> results) {
        long total = results.size();
        long recommended = results.stream().filter(r -> r.recommendForLearning).count();
        long rejected = total - recommended;

        double rejectionRate = 100.0 * rejected / total;

        StringBuilder recommendations = new StringBuilder();
        recommendations.append("🎯 Training Data Generation Recommendations\n\n");

        if (recommended >= 50) {
            recommendations.append("✅ Sufficient training data available (50+)\n");
        } else if (recommended >= 30) {
            recommendations.append("⚠️ Moderate training data (30-50)\n");
            recommendations.append("   Consider collecting more samples.\n");
        } else {
            recommendations.append("❌ Insufficient training data (<30)\n");
            recommendations.append("   More samples required.\n");
        }

        if (rejectionRate > 30) {
            recommendations.append(String.format("\n⚠️ High rejection rate (%.1f%%)\n", rejectionRate));
            recommendations.append("   Consider reviewing collection criteria.\n");
        }

        recommendations.append(String.format("\nEstimated training time: %dh\n",
            Math.max(1, recommended / 20)));

        return recommendations.toString();
    }
}

