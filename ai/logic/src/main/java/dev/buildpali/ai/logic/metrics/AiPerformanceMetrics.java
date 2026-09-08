package dev.buildpali.ai.logic.metrics;

import java.util.*;

/**
 * AI 성능 메트릭 수집 및 분석 시스템
 */
public final class AiPerformanceMetrics {

    /**
     * 개별 요청의 성능 데이터
     */
    static class RequestMetric {
        enum Status { SUCCESS, PARTIAL, FAILED }

        final long timestamp;
        final String buildStyle;
        final int promptTokens;
        final int outputTokens;
        final long executionTimeMs;
        final Status status;
        final int qualityScore;  // 사용자 평가 0-100
        final String failureReason;  // status=FAILED일 때만

        RequestMetric(String buildStyle, int promptTokens, int outputTokens,
                     long executionTimeMs, Status status, int qualityScore,
                     String failureReason) {
            this.timestamp = System.currentTimeMillis();
            this.buildStyle = buildStyle;
            this.promptTokens = promptTokens;
            this.outputTokens = outputTokens;
            this.executionTimeMs = executionTimeMs;
            this.status = status;
            this.qualityScore = qualityScore;
            this.failureReason = failureReason;
        }
    }

    private final List<RequestMetric> metrics = new ArrayList<>();
    private final int maxMetricsSize;

    public AiPerformanceMetrics(int maxMetricsSize) {
        this.maxMetricsSize = maxMetricsSize;
    }

    /**
     * 요청 메트릭 기록
     */
    public void recordRequest(String buildStyle, int promptTokens, int outputTokens,
                             long executionTimeMs, RequestMetric.Status status,
                             int qualityScore, String failureReason) {
        if (metrics.size() >= maxMetricsSize) {
            metrics.remove(0);  // FIFO
        }

        metrics.add(new RequestMetric(
            buildStyle, promptTokens, outputTokens, executionTimeMs,
            status, qualityScore, failureReason
        ));
    }

    /**
     * 스타일별 성공률
     */
    public Map<String, Double> getSuccessRateByStyle() {
        Map<String, Integer> successCount = new HashMap<>();
        Map<String, Integer> totalCount = new HashMap<>();

        for (RequestMetric m : metrics) {
            totalCount.put(m.buildStyle, totalCount.getOrDefault(m.buildStyle, 0) + 1);
            if (m.status == RequestMetric.Status.SUCCESS || m.status == RequestMetric.Status.PARTIAL) {
                successCount.put(m.buildStyle, successCount.getOrDefault(m.buildStyle, 0) + 1);
            }
        }

        Map<String, Double> result = new HashMap<>();
        for (String style : totalCount.keySet()) {
            double rate = (100.0 * successCount.getOrDefault(style, 0)) / totalCount.get(style);
            result.put(style, rate);
        }
        return result;
    }

    /**
     * 평균 응답 시간
     */
    public long getAverageExecutionTime(String buildStyle) {
        long totalTime = metrics.stream()
            .filter(m -> m.buildStyle.equals(buildStyle))
            .mapToLong(m -> m.executionTimeMs)
            .sum();

        long count = metrics.stream()
            .filter(m -> m.buildStyle.equals(buildStyle))
            .count();

        return count > 0 ? totalTime / count : 0;
    }

    /**
     * 토큰 효율성 (품질당 토큰)
     */
    public Map<String, Double> getTokenEfficiency() {
        Map<String, Double> totalQuality = new HashMap<>();
        Map<String, Long> totalTokens = new HashMap<>();

        for (RequestMetric m : metrics) {
            totalQuality.put(m.buildStyle,
                totalQuality.getOrDefault(m.buildStyle, 0.0) + m.qualityScore);
            totalTokens.put(m.buildStyle,
                totalTokens.getOrDefault(m.buildStyle, 0L) + m.promptTokens + m.outputTokens);
        }

        Map<String, Double> efficiency = new HashMap<>();
        for (String style : totalQuality.keySet()) {
            double qual = totalQuality.get(style);
            long tokens = totalTokens.get(style);
            efficiency.put(style, tokens > 0 ? qual / tokens : 0);
        }
        return efficiency;
    }

    /**
     * 품질 분포
     */
    public Map<String, Integer> getQualityDistribution() {
        Map<String, Integer> distribution = new TreeMap<>();
        for (RequestMetric m : metrics) {
            String bucket;
            if (m.qualityScore >= 85) bucket = "Excellent(85-100)";
            else if (m.qualityScore >= 70) bucket = "Good(70-84)";
            else if (m.qualityScore >= 50) bucket = "Fair(50-69)";
            else bucket = "Poor(0-49)";

            distribution.put(bucket, distribution.getOrDefault(bucket, 0) + 1);
        }
        return distribution;
    }

    /**
     * 실패 원인 분석
     */
    public Map<String, Integer> getFailureReasons() {
        Map<String, Integer> reasons = new HashMap<>();
        for (RequestMetric m : metrics) {
            if (m.status == RequestMetric.Status.FAILED && m.failureReason != null) {
                reasons.put(m.failureReason, reasons.getOrDefault(m.failureReason, 0) + 1);
            }
        }
        return reasons;
    }

    /**
     * 종합 성능 보고서
     */
    public String generatePerformanceReport() {
        Map<String, Double> successRate = getSuccessRateByStyle();
        Map<String, Double> tokenEfficiency = getTokenEfficiency();
        Map<String, Integer> qualityDist = getQualityDistribution();
        Map<String, Integer> failureReasons = getFailureReasons();

        StringBuilder report = new StringBuilder();
        report.append("=== AI Performance Report ===\n\n");

        // 스타일별 성공률
        report.append("📊 Success rate by style:\n");
        successRate.forEach((style, rate) -> report.append(String.format("  • %s: %.1f%%\n", style, rate)));

        // 토큰 효율성
        report.append("\n⚡ Token efficiency (quality/token):\n");
        tokenEfficiency.forEach((style, eff) -> report.append(String.format("  • %s: %.4f\n", style, eff)));

        // 품질 분포
        report.append("\n📈 Quality distribution:\n");
        qualityDist.forEach((bucket, count) -> report.append(String.format("  • %s: %d\n", bucket, count)));

        // 실패 이유
        if (!failureReasons.isEmpty()) {
            report.append("\n⚠️ Main failure causes:\n");
            failureReasons.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(5)
                .forEach(e -> report.append(String.format("  • %s: %d\n", e.getKey(), e.getValue())));
        }

        report.append("\n📋 Statistics:\n")
            .append("  • Total requests: ").append(metrics.size()).append("\n")
            .append("  • Analysis period: last ").append(getTimeSpanHours()).append("h\n");

        return report.toString();
    }

    private long getTimeSpanHours() {
        if (metrics.isEmpty()) return 0;
        long oldest = metrics.get(0).timestamp;
        long newest = metrics.get(metrics.size() - 1).timestamp;
        return (newest - oldest) / 3600000;
    }

    /**
     * 트렌드 분석 (최근 성능 개선 추적)
     */
    public double getTrendScore() {
        if (metrics.size() < 10) return 0;

        // 최근 5개와 이전 5개의 품질 비교
        int recentQuality = metrics.stream()
            .skip(Math.max(0, metrics.size() - 5))
            .mapToInt(m -> m.qualityScore)
            .sum() / 5;

        int previousQuality = metrics.stream()
            .skip(Math.max(0, metrics.size() - 10))
            .limit(5)
            .mapToInt(m -> m.qualityScore)
            .sum() / 5;

        return recentQuality - previousQuality;  // 양수 = 개선
    }
}

