package dev.buildpali.ai.logic.analysis.evaluation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import dev.buildpali.api.math.MathUtil;


/**
 * 점수 편향(Goodhart's Law) 완화를 위한 건축 평가기.
 */
public final class AntiBiasBuildEvaluator {
    private static final int MIN_PERFORMANCE = 55;
    private static final int MIN_SAFETY = 55;

    private final Map<EvaluationDimension, Double> weights;

    public AntiBiasBuildEvaluator() {
        Map<EvaluationDimension, Double> defaultWeights = new EnumMap<>(EvaluationDimension.class);
        defaultWeights.put(EvaluationDimension.AESTHETICS, 0.25);
        defaultWeights.put(EvaluationDimension.FUNCTIONALITY, 0.20);
        defaultWeights.put(EvaluationDimension.STRUCTURAL_QUALITY, 0.15);
        defaultWeights.put(EvaluationDimension.CONTEXT_FIT, 0.15);
        defaultWeights.put(EvaluationDimension.SURVIVAL_SAFETY, 0.10);
        defaultWeights.put(EvaluationDimension.PERFORMANCE, 0.15);
        this.weights = defaultWeights;
    }

    public BuildEvaluationResult evaluate(BuildEvaluationRequest request) {
        List<String> notes = new ArrayList<>();
        Map<EvaluationDimension, Integer> scores = request.getDimensionScores();

        int visibleScore = weightedScore(scores);
        int adjusted = applyAntiBiasAdjustments(request, visibleScore, notes);

        int finalScore = (int) Math.round(adjusted * 0.7 + request.getHumanReviewScore() * 0.3);

        boolean passed = checkCriticalThresholds(scores, notes);

        return new BuildEvaluationResult(
            visibleScore,
            clampScore(adjusted),
            clampScore(finalScore),
            passed,
            notes
        );
    }

    private int weightedScore(Map<EvaluationDimension, Integer> scores) {
        double total = 0.0;
        for (Map.Entry<EvaluationDimension, Double> entry : weights.entrySet()) {
            total += entry.getValue() * scores.getOrDefault(entry.getKey(), 50);
        }
        return clampScore((int) Math.round(total));
    }

    private int applyAntiBiasAdjustments(BuildEvaluationRequest request, int visibleScore, List<String> notes) {
        int adjusted = visibleScore;

        // 다양성 보너스: 최근 결과와 너무 비슷하면 점수 부스팅을 제한
        int diversityBonus = (int) Math.round((1.0 - request.getSimilarityToRecentBuilds()) * 8.0);
        adjusted += diversityBonus;
        if (diversityBonus <= 2) {
            notes.add("Low diversity: high similarity to recent builds.");
        } else {
            notes.add("Diversity bonus applied: +" + diversityBonus);
        }

        // 숨은 감사 점수(비공개 테스트셋)에 크게 뒤처지면 과적합 페널티 부여
        int hiddenAuditGap = visibleScore - request.getHiddenAuditScore();
        if (hiddenAuditGap >= 15) {
            int penalty = Math.min(12, hiddenAuditGap / 2);
            adjusted -= penalty;
            notes.add("Hidden appreciation penalty: -" + penalty + " (public/private gap " + hiddenAuditGap + ")");
        }

        // 단일 축 몰빵 패턴 감지: 최고점과 최저점이 크게 벌어지면 페널티
        int spread = dimensionSpread(request.getDimensionScores());
        if (spread >= 40) {
            adjusted -= 6;
            notes.add("Metric bias warning: skewed spread (" + spread + ")");
        }

        return clampScore(adjusted);
    }

    private boolean checkCriticalThresholds(Map<EvaluationDimension, Integer> scores, List<String> notes) {
        boolean performancePass = scores.getOrDefault(EvaluationDimension.PERFORMANCE, 0) >= MIN_PERFORMANCE;
        boolean safetyPass = scores.getOrDefault(EvaluationDimension.SURVIVAL_SAFETY, 0) >= MIN_SAFETY;

        if (!performancePass) {
            notes.add("Rejected: performance score below minimum (" + MIN_PERFORMANCE + ") threshold.");
        }
        if (!safetyPass) {
            notes.add("Rejected: survival safety score below minimum (" + MIN_SAFETY + ") threshold.");
        }

        return performancePass && safetyPass;
    }

    private int dimensionSpread(Map<EvaluationDimension, Integer> scores) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;

        for (EvaluationDimension dimension : EvaluationDimension.values()) {
            int value = scores.getOrDefault(dimension, 50);
            min = Math.min(min, value);
            max = Math.max(max, value);
        }

        return max - min;
    }

    private static int clampScore(int value) {
        return MathUtil.clamp(value, 0, 100);
    }
}

