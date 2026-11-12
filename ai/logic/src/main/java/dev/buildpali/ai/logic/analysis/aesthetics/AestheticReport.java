package dev.buildpali.ai.logic.analysis.aesthetics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 미적 평가 결과: 지표별 측정값/점수, 종합 점수, 개선 지점 목록.
 * 평가기는 "무엇이 문제인지"만 보고하며 특정 블록이나 형태를 처방하지 않습니다.
 */
public final class AestheticReport {

    /** 단일 지표 측정 결과. */
    public static final class MetricResult {
        private final AestheticMetric metric;
        private final double value;
        private final double low;
        private final double high;
        private final int score;
        private final String where;

        public MetricResult(AestheticMetric metric, double value, double low, double high, int score, String where) {
            this.metric = metric;
            this.value = value;
            this.low = low;
            this.high = high;
            this.score = score;
            this.where = where != null ? where : "";
        }

        public AestheticMetric metric() { return metric; }
        public double value() { return value; }
        public double low() { return low; }
        public double high() { return high; }
        public int score() { return score; }
        public String where() { return where; }
        public boolean isBelowBand() { return value < low; }
        public boolean isAboveBand() { return value > high; }
    }

    /** 개선이 필요한 지점. */
    public static final class Issue {
        private final AestheticMetric metric;
        private final double value;
        private final String where;
        private final String hint;
        private final int score;

        public Issue(AestheticMetric metric, double value, String where, String hint, int score) {
            this.metric = metric;
            this.value = value;
            this.where = where;
            this.hint = hint;
            this.score = score;
        }

        public AestheticMetric metric() { return metric; }
        public double value() { return value; }
        public String where() { return where; }
        public String hint() { return hint; }
        public int score() { return score; }
    }

    private final boolean evaluated;
    private final int overallScore;
    private final int targetScore;
    private final int blockCount;
    private final int[] size;
    private final Map<AestheticMetric, MetricResult> metrics;
    private final List<Issue> issues;
    private final String note;

    public AestheticReport(boolean evaluated, int overallScore, int targetScore, int blockCount, int[] size,
                           Map<AestheticMetric, MetricResult> metrics, List<Issue> issues, String note) {
        this.evaluated = evaluated;
        this.overallScore = overallScore;
        this.targetScore = targetScore;
        this.blockCount = blockCount;
        this.size = size != null ? size.clone() : new int[]{0, 0, 0};
        Map<AestheticMetric, MetricResult> m = new EnumMap<AestheticMetric, MetricResult>(AestheticMetric.class);
        if (metrics != null) m.putAll(metrics);
        this.metrics = Collections.unmodifiableMap(m);
        this.issues = Collections.unmodifiableList(issues != null ? new ArrayList<Issue>(issues) : new ArrayList<Issue>());
        this.note = note != null ? note : "";
    }

    public static AestheticReport notEvaluable(String reason, int targetScore, int blockCount) {
        return new AestheticReport(false, 0, targetScore, blockCount, null, null, null, reason);
    }

    public boolean isEvaluated() { return evaluated; }
    public int overallScore() { return overallScore; }
    public int targetScore() { return targetScore; }
    public boolean meetsTarget() { return evaluated && overallScore >= targetScore; }
    public int blockCount() { return blockCount; }
    public int[] size() { return size.clone(); }
    public Map<AestheticMetric, MetricResult> metrics() { return metrics; }
    public MetricResult metric(AestheticMetric m) { return metrics.get(m); }
    public List<Issue> issues() { return issues; }
    public String note() { return note; }

    /** LLM 피드백용 요약 (점수, 지표, 개선 지점). */
    public String toAgentFeedback() {
        StringBuilder sb = new StringBuilder();
        sb.append("Aesthetic Evaluation:\n");
        if (!evaluated) {
            sb.append("  • Not evaluable: ").append(note);
            return sb.toString();
        }
        sb.append("  • Score: ").append(overallScore).append("/100 (target ").append(targetScore).append(") -> ")
                .append(meetsTarget() ? "PASS" : "NEEDS REVISION").append('\n');
        sb.append("  • Blocks: ").append(blockCount).append(", Size: ")
                .append(size[0]).append('x').append(size[1]).append('x').append(size[2]).append('\n');
        sb.append("  • Metrics:\n");
        for (MetricResult r : metrics.values()) {
            sb.append("    - ").append(r.metric().name()).append(" = ").append(fmt(r.value()))
                    .append(" (band ").append(fmt(r.low())).append("..").append(fmt(r.high())).append(", score ")
                    .append(r.score()).append(")");
            if (!r.where().isEmpty()) sb.append(" @ ").append(r.where());
            sb.append('\n');
        }
        if (issues.isEmpty()) {
            sb.append("  • Issues: none");
        } else {
            sb.append("  • Issues (worst first):\n");
            for (Issue i : issues) {
                sb.append("    - [").append(i.metric().name()).append("] ");
                if (i.where() != null && !i.where().isEmpty()) sb.append(i.where()).append(": ");
                sb.append(i.hint()).append('\n');
            }
        }
        return sb.toString().trim();
    }

    private static String fmt(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) return String.valueOf((long) Math.rint(v));
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
