package dev.buildpali.ai.logic.simulation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 회귀 감지 엔진
 *
 * 새로운 코드 버전이 이전 버전보다 성능이 떨어지지 않도록 자동 검사합니다.
 */
public class RegressionDetector {

    /**
     * 기준 성능 지표
     */
    public static class BaselineMetrics {
        public final String version;
        public final long timestamp;
        public final Map<String, Double> metrics;  // metric_name -> value

        public BaselineMetrics(String version) {
            this.version = version;
            this.timestamp = System.currentTimeMillis();
            this.metrics = new HashMap<>();
        }

        public void setMetric(String name, double value) {
            metrics.put(name, value);
        }

        public double getMetric(String name) {
            return metrics.getOrDefault(name, 0.0);
        }

        @Override
        public String toString() {
            return String.format("Baseline[v%s] metrics=%d", version, metrics.size());
        }
    }

    /**
     * 회귀 검사 규칙
     */
    public static class RegressionCheckRule {
        public final String metricName;
        public final double maxAllowedDropPercentage;  // 예: 5.0 = 5% 이상 떨어지면 회귀
        public final double minAcceptableValue;        // 절대값 기준

        public RegressionCheckRule(String metricName, double maxDrop, double minValue) {
            this.metricName = metricName;
            this.maxAllowedDropPercentage = maxDrop;
            this.minAcceptableValue = minValue;
        }
    }

    /**
     * 회귀 감지 결과
     */
    public static class RegressionIssue {
        public final String metricName;
        public final double baselineValue;
        public final double actualValue;
        public final double dropPercentage;
        public final String severity;  // "CRITICAL", "WARNING", "INFO"

        public RegressionIssue(String metric, double baseline, double actual, String sev) {
            this.metricName = metric;
            this.baselineValue = baseline;
            this.actualValue = actual;
            this.dropPercentage = baseline > 0
                ? ((baseline - actual) / baseline) * 100
                : 0;
            this.severity = sev;
        }

        @Override
        public String toString() {
            return String.format(
                "%s - %s: %.2f → %.2f (-%.1f%%)",
                severity, metricName, baselineValue, actualValue, dropPercentage
            );
        }
    }

    /**
     * 회귀 감지 보고서
     */
    public static class RegressionReport {
        public final String reportId;
        public final String baselineVersion;
        public final String testVersion;
        public final long reportTime;
        public final List<RegressionIssue> issues;
        public final boolean hasRegression;
        public final double overallHealthScore;

        public RegressionReport(String reportId, String baseline, String test,
                               List<RegressionIssue> issues, boolean hasRegression,
                               double healthScore) {
            this.reportId = reportId;
            this.baselineVersion = baseline;
            this.testVersion = test;
            this.reportTime = System.currentTimeMillis();
            this.issues = new ArrayList<>(issues);
            this.hasRegression = hasRegression;
            this.overallHealthScore = healthScore;
        }

        public long getCriticalCount() {
            return issues.stream().filter(i -> "CRITICAL".equals(i.severity)).count();
        }

        public long getWarningCount() {
            return issues.stream().filter(i -> "WARNING".equals(i.severity)).count();
        }

        public String getSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("=== Regression Detection Report: %s ===\n\n", reportId));

            sb.append("📋 Basic Info\n");
            sb.append(String.format("  Baseline version: %s\n", baselineVersion));
            sb.append(String.format("  Test version: %s\n", testVersion));
            sb.append(String.format("  Check time: %d\n", reportTime));
            sb.append(String.format("  Overall health: %.2f/100\n\n", overallHealthScore));

            sb.append("🚨 Regression Status\n");
            if (hasRegression) {
                sb.append(String.format("  ❌ Regression detected\n"));
                sb.append(String.format("  Critical: %d\n", getCriticalCount()));
                sb.append(String.format("  Warning: %d\n\n", getWarningCount()));
            } else {
                sb.append(String.format("  ✅ No regression\n\n"));
            }

            if (!issues.isEmpty()) {
                sb.append("📊 Issue Details\n");
                for (RegressionIssue issue : issues) {
                    sb.append(String.format("  %s\n", issue));
                }
                sb.append("\n");
            }

            sb.append("💡 Recommendations\n");
            if (hasRegression) {
                sb.append("  1. Review recent changes\n");
                sb.append("  2. Test affected modules\n");
                sb.append("  3. Fix regression issues, then redeploy\n");
            } else {
                sb.append("  1. Safe to deploy\n");
                sb.append("  2. Continue monitoring\n");
            }

            return sb.toString();
        }
    }

    private final List<RegressionCheckRule> rules = new ArrayList<>();

    public RegressionDetector() {
        // 기본 규칙 설정
        addRule(new RegressionCheckRule("confidence_score", 5.0, 50.0));  // 신뢰도 5% 이상 하락 금지
        addRule(new RegressionCheckRule("success_rate", 10.0, 80.0));     // 성공률 10% 이상 하락 금지
        addRule(new RegressionCheckRule("response_time", 15.0, 0.0));     // 응답시간 15% 이상 증가 금지
        addRule(new RegressionCheckRule("symmetry_score", 8.0, 0.0));     // 대칭성 8% 이상 하락 금지
    }

    /**
     * 규칙 추가
     */
    public void addRule(RegressionCheckRule rule) {
        rules.add(rule);
    }

    /**
     * 회귀 감지 실행
     */
    public RegressionReport detectRegression(BaselineMetrics baseline, List<String> testCommands) {
        // 테스트 실행
        OfflineSimulationEngine engine = new OfflineSimulationEngine();
        engine.startSimulation("regression_test");

        for (String command : testCommands) {
            engine.executeCommand(command);
        }

        OfflineSimulationEngine.SimulationResult result = engine.endSimulation();

        // 메트릭 수집
        Map<String, Double> currentMetrics = collectMetrics(result);

        // 회귀 검사
        List<RegressionIssue> issues = new ArrayList<>();
        boolean hasRegression = false;

        for (RegressionCheckRule rule : rules) {
            double baselineValue = baseline.getMetric(rule.metricName);
            double currentValue = currentMetrics.getOrDefault(rule.metricName, 0.0);

            // 기준값이 없으면 패스
            if (baselineValue == 0) continue;

            // 응답시간은 높아지는 것을 감시 (역방향)
            double percentageChange;
            if ("response_time".equals(rule.metricName)) {
                percentageChange = ((currentValue - baselineValue) / baselineValue) * 100;
            } else {
                percentageChange = ((baselineValue - currentValue) / baselineValue) * 100;
            }

            // 회귀 판단
            if (percentageChange > rule.maxAllowedDropPercentage) {
                String severity = percentageChange > rule.maxAllowedDropPercentage * 2
                    ? "CRITICAL"
                    : "WARNING";

                issues.add(new RegressionIssue(
                    rule.metricName,
                    baselineValue,
                    currentValue,
                    severity
                ));

                if ("CRITICAL".equals(severity)) {
                    hasRegression = true;
                }
            }
        }

        // 건강도 스코어 계산
        double healthScore = calculateHealthScore(baseline, currentMetrics, issues);

        return new RegressionReport(
            "REGRESSION_" + System.nanoTime(),
            baseline.version,
            "current",
            issues,
            hasRegression,
            healthScore
        );
    }

    /**
     * 메트릭 수집
     */
    private Map<String, Double> collectMetrics(OfflineSimulationEngine.SimulationResult result) {
        Map<String, Double> metrics = new HashMap<>();

        metrics.put("confidence_score", result.metrics.getConfidenceScore());
        metrics.put("success_rate", result.metrics.getSuccessRate());
        metrics.put("response_time", (double) result.metrics.getElapsedTime());
        metrics.put("symmetry_score", result.metrics.getSymmetryScore());
        metrics.put("style_consistency", result.metrics.getStyleConsistency());
        metrics.put("pattern_recognition", result.metrics.getPatternRecognition());
        metrics.put("blocks_per_second", result.metrics.getBlocksPerSecond());

        return metrics;
    }

    /**
     * 건강도 스코어 계산 (0-100)
     */
    private double calculateHealthScore(BaselineMetrics baseline, Map<String, Double> current,
                                       List<RegressionIssue> issues) {
        double score = 100.0;

        for (RegressionIssue issue : issues) {
            if ("CRITICAL".equals(issue.severity)) {
                score -= 15;
            } else if ("WARNING".equals(issue.severity)) {
                score -= 5;
            }
        }

        return Math.max(0, score);
    }

    /**
     * 기준값 로드 (기본 구현)
     */
    public static BaselineMetrics createDefaultBaseline() {
        BaselineMetrics baseline = new BaselineMetrics("v1.0");
        baseline.setMetric("confidence_score", 65.0);
        baseline.setMetric("success_rate", 85.0);
        baseline.setMetric("response_time", 500.0);
        baseline.setMetric("symmetry_score", 75.0);
        baseline.setMetric("style_consistency", 70.0);
        baseline.setMetric("pattern_recognition", 60.0);
        baseline.setMetric("blocks_per_second", 1000.0);
        return baseline;
    }
}

