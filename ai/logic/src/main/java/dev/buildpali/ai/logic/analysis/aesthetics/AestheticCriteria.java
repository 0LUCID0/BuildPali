package dev.buildpali.ai.logic.analysis.aesthetics;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 미적 평가 기준 설정. 기본값은 {@link AestheticMetric}에서 오며, 호출자가 구간/가중치/제외 지표/목표 점수를 재정의합니다.
 * 예: 평지붕 모던 건축이면 {@code CROWN_TAPER}를 제외하는 식으로 의도에 맞게 조정합니다.
 */
public final class AestheticCriteria {

    /** 기본 통과 목표 점수. */
    public static final int DEFAULT_TARGET_SCORE = 75;

    private final Map<AestheticMetric, double[]> bands = new EnumMap<AestheticMetric, double[]>(AestheticMetric.class);
    private final Map<AestheticMetric, Double> weights = new EnumMap<AestheticMetric, Double>(AestheticMetric.class);
    private final Set<AestheticMetric> ignored = EnumSet.noneOf(AestheticMetric.class);
    private int targetScore = DEFAULT_TARGET_SCORE;

    public static AestheticCriteria defaults() {
        return new AestheticCriteria();
    }

    public AestheticCriteria withBand(AestheticMetric metric, double low, double high) {
        if (metric != null) bands.put(metric, new double[]{Math.min(low, high), Math.max(low, high)});
        return this;
    }

    public AestheticCriteria withWeight(AestheticMetric metric, double weight) {
        if (metric != null) weights.put(metric, Math.max(0.0, weight));
        return this;
    }

    public AestheticCriteria ignore(AestheticMetric metric) {
        if (metric != null) ignored.add(metric);
        return this;
    }

    /** 쉼표 구분 지표 이름 목록을 제외 처리합니다. 알 수 없는 이름은 무시합니다. */
    public AestheticCriteria ignoreAll(String commaSeparated) {
        if (commaSeparated == null) return this;
        for (String raw : commaSeparated.split(",")) {
            String name = raw.trim().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) continue;
            try {
                ignored.add(AestheticMetric.valueOf(name));
            } catch (IllegalArgumentException ignoredName) {
                // unknown metric name: skip
            }
        }
        return this;
    }

    public AestheticCriteria withTargetScore(int score) {
        this.targetScore = Math.max(0, Math.min(100, score));
        return this;
    }

    public double low(AestheticMetric m) {
        double[] b = bands.get(m);
        return b != null ? b[0] : m.defaultLow();
    }

    public double high(AestheticMetric m) {
        double[] b = bands.get(m);
        return b != null ? b[1] : m.defaultHigh();
    }

    public double weight(AestheticMetric m) {
        Double w = weights.get(m);
        return w != null ? w : m.defaultWeight();
    }

    public boolean isIgnored(AestheticMetric m) {
        return ignored.contains(m);
    }

    public Set<AestheticMetric> ignoredMetrics() {
        return Collections.unmodifiableSet(ignored);
    }

    public int targetScore() {
        return targetScore;
    }
}
