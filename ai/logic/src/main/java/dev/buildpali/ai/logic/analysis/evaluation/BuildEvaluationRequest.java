package dev.buildpali.ai.logic.analysis.evaluation;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import dev.buildpali.api.math.MathUtil;


/**
 * 편향 방지형 건축 평가 입력 모델.
 */
public final class BuildEvaluationRequest {
    private final Map<EvaluationDimension, Integer> dimensionScores;
    private final int humanReviewScore;
    private final int hiddenAuditScore;
    private final double similarityToRecentBuilds;

    private BuildEvaluationRequest(Builder builder) {
        this.dimensionScores = Collections.unmodifiableMap(new EnumMap<>(builder.dimensionScores));
        this.humanReviewScore = builder.humanReviewScore;
        this.hiddenAuditScore = builder.hiddenAuditScore;
        this.similarityToRecentBuilds = builder.similarityToRecentBuilds;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Map<EvaluationDimension, Integer> getDimensionScores() {
        return dimensionScores;
    }

    public int getHumanReviewScore() {
        return humanReviewScore;
    }

    public int getHiddenAuditScore() {
        return hiddenAuditScore;
    }

    public double getSimilarityToRecentBuilds() {
        return similarityToRecentBuilds;
    }

    public static final class Builder {
        private final Map<EvaluationDimension, Integer> dimensionScores = new EnumMap<>(EvaluationDimension.class);
        private int humanReviewScore = 60;
        private int hiddenAuditScore = 60;
        private double similarityToRecentBuilds = 0.5;

        public Builder score(EvaluationDimension dimension, int score) {
            dimensionScores.put(dimension, clampScore(score));
            return this;
        }

        public Builder humanReviewScore(int score) {
            this.humanReviewScore = clampScore(score);
            return this;
        }

        public Builder hiddenAuditScore(int score) {
            this.hiddenAuditScore = clampScore(score);
            return this;
        }

        public Builder similarityToRecentBuilds(double similarity) {
            this.similarityToRecentBuilds = clampUnit(similarity);
            return this;
        }

        public BuildEvaluationRequest build() {
            for (EvaluationDimension dimension : EvaluationDimension.values()) {
                dimensionScores.putIfAbsent(dimension, 50);
            }
            return new BuildEvaluationRequest(this);
        }

        private static int clampScore(int value) {
            return MathUtil.clamp(value, 0, 100);
        }

        private static double clampUnit(double value) {
            return MathUtil.clamp(value, 0.0, 1.0);
        }
    }
}

