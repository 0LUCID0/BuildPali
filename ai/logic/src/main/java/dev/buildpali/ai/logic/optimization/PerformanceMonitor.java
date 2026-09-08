package dev.buildpali.ai.logic.optimization;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 성능 모니터링 엔진
 *
 * 실시간 성능 추적 및 자동 최적화 제안
 */
public class PerformanceMonitor {

    /**
     * 성능 메트릭
     */
    public static class PerformanceMetrics {
        public LocalDateTime timestamp;
        public double responseTimeP50Ms;
        public double responseTimeP95Ms;
        public double responseTimeP99Ms;
        public double cacheHitRate;
        public double errorRate;
        public long requestsPerSecond;
        public long activeConnections;
        public double cpuUtilization;
        public double memoryUtilization;
        public double userSatisfactionScore;

        public PerformanceMetrics() {
            this.timestamp = LocalDateTime.now();
        }
    }

    /**
     * 성능 리포트
     */
    public static class PerformanceReport {
        public LocalDateTime reportTime;
        public PerformanceMetrics currentMetrics;
        public PerformanceMetrics baselineMetrics;
        public List<String> improvements;
        public List<String> recommendations;
        public double healthScore;

        public PerformanceReport() {
            this.reportTime = LocalDateTime.now();
            this.improvements = new ArrayList<>();
            this.recommendations = new ArrayList<>();
        }

        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Performance Report ===\n\n");

            sb.append("📊 Current Metrics:\n");
            sb.append(String.format("  P50 response time: %dms\n", (long) currentMetrics.responseTimeP50Ms));
            sb.append(String.format("  P95 response time: %dms\n", (long) currentMetrics.responseTimeP95Ms));
            sb.append(String.format("  P99 response time: %dms\n", (long) currentMetrics.responseTimeP99Ms));
            sb.append(String.format("  Cache hit rate: %.1f%%\n", currentMetrics.cacheHitRate * 100));
            sb.append(String.format("  Error rate: %.2f%%\n", currentMetrics.errorRate * 100));
            sb.append(String.format("  Throughput: %d req/s\n", currentMetrics.requestsPerSecond));
            sb.append(String.format("  Satisfaction: %.1f/5\n\n", currentMetrics.userSatisfactionScore));

            if (!improvements.isEmpty()) {
                sb.append("✅ Improved metrics:\n");
                improvements.forEach(i -> sb.append(String.format("  • %s\n", i)));
                sb.append("\n");
            }

            if (!recommendations.isEmpty()) {
                sb.append("💡 Recommendations:\n");
                recommendations.forEach(r -> sb.append(String.format("  • %s\n", r)));
                sb.append("\n");
            }

            sb.append(String.format("🏥 Health score: %.1f/100\n", healthScore));

            return sb.toString();
        }
    }

    private final List<PerformanceMetrics> metricsHistory;
    private PerformanceMetrics baselineMetrics;

    public PerformanceMonitor() {
        this.metricsHistory = new CopyOnWriteArrayList<>();
        this.baselineMetrics = createBaseline();
    }

    /**
     * 기준값 생성 (Phase 5)
     */
    private PerformanceMetrics createBaseline() {
        PerformanceMetrics baseline = new PerformanceMetrics();
        baseline.responseTimeP50Ms = 200;
        baseline.responseTimeP95Ms = 500;
        baseline.responseTimeP99Ms = 800;
        baseline.cacheHitRate = 0.45;
        baseline.errorRate = 0.005;
        baseline.requestsPerSecond = 1000;
        baseline.cpuUtilization = 0.65;
        baseline.memoryUtilization = 0.60;
        baseline.userSatisfactionScore = 4.2;
        return baseline;
    }

    /**
     * 메트릭 기록
     */
    public void recordMetrics(PerformanceMetrics metrics) {
        metricsHistory.add(metrics);

        // 최근 1000개 메트릭만 유지
        if (metricsHistory.size() > 1000) {
            metricsHistory.remove(0);
        }
    }

    /**
     * 리포트 생성
     */
    public PerformanceReport generateReport() {
        PerformanceReport report = new PerformanceReport();

        if (metricsHistory.isEmpty()) {
            return report;
        }

        PerformanceMetrics current = metricsHistory.get(metricsHistory.size() - 1);
        report.currentMetrics = current;
        report.baselineMetrics = baselineMetrics;

        // 개선 검출
        detectImprovements(report);

        // 권장사항 생성
        generateRecommendations(report);

        // 건강도 계산
        report.healthScore = calculateHealthScore(current);

        return report;
    }

    /**
     * 개선 검출
     */
    private void detectImprovements(PerformanceReport report) {
        PerformanceMetrics current = report.currentMetrics;
        PerformanceMetrics baseline = report.baselineMetrics;

        if (current.responseTimeP95Ms < baseline.responseTimeP95Ms) {
            double improvement = (baseline.responseTimeP95Ms - current.responseTimeP95Ms) /
                                 baseline.responseTimeP95Ms * 100;
            report.improvements.add(String.format(
                "Response time P95: %dms → %dms (-%.1f%%)",
                (long) baseline.responseTimeP95Ms,
                (long) current.responseTimeP95Ms,
                improvement
            ));
        }

        if (current.cacheHitRate > baseline.cacheHitRate) {
            double improvement = (current.cacheHitRate - baseline.cacheHitRate) * 100;
            report.improvements.add(String.format(
                "Cache hit rate: %.1f%% → %.1f%% (+%.1f%%)",
                baseline.cacheHitRate * 100,
                current.cacheHitRate * 100,
                improvement
            ));
        }

        if (current.requestsPerSecond > baseline.requestsPerSecond) {
            double improvement = (current.requestsPerSecond - baseline.requestsPerSecond) /
                                 baseline.requestsPerSecond * 100;
            report.improvements.add(String.format(
                "Throughput: %d → %d req/s (+%.1f%%)",
                baseline.requestsPerSecond,
                current.requestsPerSecond,
                improvement
            ));
        }
    }

    /**
     * 권장사항 생성
     */
    private void generateRecommendations(PerformanceReport report) {
        PerformanceMetrics current = report.currentMetrics;

        if (current.responseTimeP95Ms > 400) {
            report.recommendations.add("Response time is high. Consider cache optimization.");
        }

        if (current.cacheHitRate < 0.65) {
            report.recommendations.add("Cache hit rate is low. Consider increasing cache size.");
        }

        if (current.cpuUtilization > 0.80) {
            report.recommendations.add("CPU usage is high. Adjust parallelization level.");
        }

        if (current.memoryUtilization > 0.80) {
            report.recommendations.add("Memory usage is high. Clean up expired cache entries.");
        }

        if (current.errorRate > 0.01) {
            report.recommendations.add("Error rate is high. Analyze error causes.");
        }

        if (current.userSatisfactionScore < 4.0) {
            report.recommendations.add("User satisfaction is low. Prioritize response time improvement.");
        }
    }

    /**
     * 건강도 계산 (0-100)
     */
    private double calculateHealthScore(PerformanceMetrics metrics) {
        double score = 100;

        // 응답시간 (P95)
        if (metrics.responseTimeP95Ms > 1000) score -= 30;
        else if (metrics.responseTimeP95Ms > 500) score -= 15;
        else if (metrics.responseTimeP95Ms > 300) score -= 5;

        // 캐시 히트율
        if (metrics.cacheHitRate < 0.50) score -= 20;
        else if (metrics.cacheHitRate < 0.65) score -= 10;

        // 에러율
        if (metrics.errorRate > 0.02) score -= 25;
        else if (metrics.errorRate > 0.01) score -= 15;

        // 만족도
        if (metrics.userSatisfactionScore < 3.5) score -= 20;
        else if (metrics.userSatisfactionScore < 4.0) score -= 10;

        return Math.max(0, score);
    }

    /**
     * 메트릭 히스토리 조회
     */
    public List<PerformanceMetrics> getMetricsHistory() {
        return new ArrayList<>(metricsHistory);
    }

    /**
     * 최근 평균
     */
    public PerformanceMetrics getAverageMetrics(int lastCount) {
        int count = Math.min(lastCount, metricsHistory.size());
        if (count == 0) return new PerformanceMetrics();

        PerformanceMetrics avg = new PerformanceMetrics();
        List<PerformanceMetrics> recent = metricsHistory.subList(
            metricsHistory.size() - count,
            metricsHistory.size()
        );

        avg.responseTimeP50Ms = recent.stream().mapToDouble(m -> m.responseTimeP50Ms).average().orElse(0);
        avg.responseTimeP95Ms = recent.stream().mapToDouble(m -> m.responseTimeP95Ms).average().orElse(0);
        avg.responseTimeP99Ms = recent.stream().mapToDouble(m -> m.responseTimeP99Ms).average().orElse(0);
        avg.cacheHitRate = recent.stream().mapToDouble(m -> m.cacheHitRate).average().orElse(0);
        avg.errorRate = recent.stream().mapToDouble(m -> m.errorRate).average().orElse(0);
        avg.requestsPerSecond = (long) recent.stream().mapToDouble(m -> m.requestsPerSecond).average().orElse(0);
        avg.userSatisfactionScore = recent.stream().mapToDouble(m -> m.userSatisfactionScore).average().orElse(0);

        return avg;
    }
}

