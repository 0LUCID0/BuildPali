package dev.buildpali.ai.logic.analytics;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

/**
 * AI 성능 종합 분석 및 리포팅 시스템
 */
public final class AiAnalyticsEngine {

    private final Path analyticsDir;
    private final Map<LocalDate, DailyStats> dailyStats = new TreeMap<>();

    /**
     * 일일 통계
     */
    static class DailyStats {
        final LocalDate date;
        int totalRequests;
        int successCount;
        int failureCount;
        int cachedCount;
        double totalQuality;
        long totalExecutionTime;
        Map<String, Integer> requestsByStyle = new HashMap<>();
        List<String> topFailures = new ArrayList<>();

        DailyStats(LocalDate date) {
            this.date = date;
        }

        void addResult(String style, boolean success, boolean cached, int quality, long execTime) {
            totalRequests++;
            if (success) successCount++;
            else failureCount++;
            if (cached) cachedCount++;
            totalQuality += quality;
            totalExecutionTime += execTime;
            requestsByStyle.put(style, requestsByStyle.getOrDefault(style, 0) + 1);
        }

        double getSuccessRate() {
            return totalRequests > 0 ? (100.0 * successCount) / totalRequests : 0;
        }

        double getAvgQuality() {
            return totalRequests > 0 ? totalQuality / totalRequests : 0;
        }

        double getAvgExecutionTime() {
            return totalRequests > 0 ? totalExecutionTime / totalRequests : 0;
        }

        double getCacheHitRate() {
            return totalRequests > 0 ? (100.0 * cachedCount) / totalRequests : 0;
        }
    }

    public AiAnalyticsEngine(Path analyticsDir) throws IOException {
        this.analyticsDir = analyticsDir;
        Files.createDirectories(analyticsDir);
        loadAnalytics();
    }

    /**
     * 분석 결과 저장
     */
    public void recordExecution(String style, boolean success, boolean cached, int quality, long execTime) {
        LocalDate today = LocalDate.now();
        DailyStats stats = dailyStats.computeIfAbsent(today, DailyStats::new);
        stats.addResult(style, success, cached, quality, execTime);
    }

    /**
     * 파일에서 분석 데이터 로드
     */
    private void loadAnalytics() throws IOException {
        // 기존 통계 파일 로드
        Path statsFile = analyticsDir.resolve("analytics.dat");
        if (Files.exists(statsFile)) {
            try (ObjectInputStream ois = new ObjectInputStream(
                    Files.newInputStream(statsFile))) {
                // 데이터 로드 로직
            } catch (IOException e) {
                // 손상된 파일 무시
            }
        }
    }

    /**
     * 분석 데이터 저장
     */
    public void save() throws IOException {
        Path statsFile = analyticsDir.resolve("analytics.dat");
        try (ObjectOutputStream oos = new ObjectOutputStream(
                Files.newOutputStream(statsFile))) {
            oos.writeObject(dailyStats);
        }
    }

    /**
     * 주간 분석 리포트
     */
    public String getWeeklyReport() {
        LocalDate today = LocalDate.now();
        LocalDate weekAgo = today.minusDays(7);

        Map<String, Integer> styleStats = new HashMap<>();
        double totalSuccessRate = 0;
        double totalCacheRate = 0;
        int reportDays = 0;

        for (LocalDate date = weekAgo; !date.isAfter(today); date = date.plusDays(1)) {
            DailyStats stats = dailyStats.get(date);
            if (stats != null) {
                totalSuccessRate += stats.getSuccessRate();
                totalCacheRate += stats.getCacheHitRate();
                reportDays++;

                for (Map.Entry<String, Integer> e : stats.requestsByStyle.entrySet()) {
                    styleStats.put(e.getKey(), styleStats.getOrDefault(e.getKey(), 0) + e.getValue());
                }
            }
        }

        StringBuilder report = new StringBuilder();
        report.append("=== 📊 주간 분석 리포트 ===\n\n");

        if (reportDays > 0) {
            report.append(String.format("✅ 성공률: %.1f%%\n", totalSuccessRate / reportDays));
            report.append(String.format("💾 캐시율: %.1f%%\n", totalCacheRate / reportDays));
        }

        report.append("\n📈 스타일별 요청:\n");
        styleStats.entrySet().stream()
            .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
            .forEach(e -> report.append(String.format("  • %s: %d건\n", e.getKey(), e.getValue())));

        return report.toString();
    }

    /**
     * 월간 분석 리포트
     */
    public String getMonthlyReport() {
        LocalDate today = LocalDate.now();
        LocalDate monthAgo = today.minusMonths(1);

        int totalRequests = 0;
        int successCount = 0;
        double totalQuality = 0;
        Map<String, Integer> failureReasons = new HashMap<>();

        for (DailyStats stats : dailyStats.values()) {
            if (!stats.date.isBefore(monthAgo) && !stats.date.isAfter(today)) {
                totalRequests += stats.totalRequests;
                successCount += stats.successCount;
                totalQuality += (stats.totalQuality);
            }
        }

        StringBuilder report = new StringBuilder();
        report.append("=== 📈 월간 분석 리포트 ===\n\n");
        report.append(String.format("총 요청: %d건\n", totalRequests));
        report.append(String.format("성공: %d건 (%.1f%%)\n",
            successCount, totalRequests > 0 ? (100.0 * successCount / totalRequests) : 0));
        report.append(String.format("평균 품질: %.1f/100\n",
            totalRequests > 0 ? totalQuality / totalRequests : 0));

        return report.toString();
    }

    /**
     * 트렌드 분석 (성능 개선도)
     */
    public String getTrendAnalysis() {
        LocalDate today = LocalDate.now();

        // 지난주 vs 이번주
        LocalDate lastWeekStart = today.minusDays(14);
        LocalDate thisWeekStart = today.minusDays(7);

        double lastWeekSuccess = calculateAverageMetric(lastWeekStart, thisWeekStart, "success");
        double thisWeekSuccess = calculateAverageMetric(thisWeekStart, today, "success");

        String trend = thisWeekSuccess > lastWeekSuccess ? "📈 개선" :
                      thisWeekSuccess < lastWeekSuccess ? "📉 악화" : "➡️ 유지";

        return String.format(
            "트렌드: %s\n" +
            "  • 지난주: %.1f%%\n" +
            "  • 이번주: %.1f%%\n" +
            "  • 변화: %+.1f%%",
            trend,
            lastWeekSuccess,
            thisWeekSuccess,
            thisWeekSuccess - lastWeekSuccess
        );
    }

    private double calculateAverageMetric(LocalDate start, LocalDate end, String metric) {
        double total = 0;
        int count = 0;

        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            DailyStats stats = dailyStats.get(date);
            if (stats != null) {
                switch (metric) {
                    case "success":
                        total += stats.getSuccessRate();
                        break;
                    case "quality":
                        total += stats.getAvgQuality();
                        break;
                    case "cache":
                        total += stats.getCacheHitRate();
                        break;
                }
                count++;
            }
        }

        return count > 0 ? total / count : 0;
    }

    /**
     * 최적화 제안
     */
    public List<String> getOptimizationSuggestions() {
        List<String> suggestions = new ArrayList<>();

        // 낮은 성공률 감지
        double recentSuccessRate = calculateAverageMetric(
            LocalDate.now().minusDays(7), LocalDate.now(), "success");

        if (recentSuccessRate < 60) {
            suggestions.add("⚠️ 최근 성공률이 60% 미만입니다. 프롬프트 템플릿 재검토 권장");
        }

        // 낮은 캐시율 감지
        DailyStats today = dailyStats.get(LocalDate.now());
        if (today != null && today.getCacheHitRate() < 30) {
            suggestions.add("💾 캐시 히트율이 30% 미만입니다. 요청 정규화 개선 권장");
        }

        // 느린 응답 시간 감지
        if (today != null && today.getAvgExecutionTime() > 3000) {
            suggestions.add("⚡ 평균 응답 시간이 3초 초과입니다. 병렬 처리 최적화 권장");
        }

        if (suggestions.isEmpty()) {
            suggestions.add("✅ 모든 지표가 정상 범위입니다");
        }

        return suggestions;
    }

    /**
     * 종합 건강도 점수 (0-100)
     */
    public int getHealthScore() {
        double successRate = calculateAverageMetric(
            LocalDate.now().minusDays(7), LocalDate.now(), "success");
        double quality = calculateAverageMetric(
            LocalDate.now().minusDays(7), LocalDate.now(), "quality");
        double cacheRate = calculateAverageMetric(
            LocalDate.now().minusDays(7), LocalDate.now(), "cache");

        // 가중 평균: 성공률 40% + 품질 40% + 캐시율 20%
        return (int) ((successRate * 0.4) + (quality * 0.4) + (cacheRate * 0.2));
    }
}

