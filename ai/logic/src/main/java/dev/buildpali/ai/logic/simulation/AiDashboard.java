package dev.buildpali.ai.logic.simulation;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 실시간 모니터링을 위한 대시보드
 *
 * AI 성능을 시각화하고 모니터링합니다.
 */
public class AiDashboard {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private static final java.util.regex.Pattern NEWLINE_PATTERN = java.util.regex.Pattern.compile("\\n");

    /**
     * 대시보드 위젯 인터페이스
     */
    public interface DashboardWidget {
        String getName();
        String render();
        void update(PerformanceSnapshot snapshot);
    }

    /**
     * 성능 스냅샷 (일시점의 메트릭)
     */
    public static class PerformanceSnapshot {
        public final long timestamp;
        public final double averageConfidence;
        public final double successRate;
        public final long totalBlocksPlaced;
        public final double averageResponseTime;
        public final Map<String, Integer> topStyles;
        public final List<String> recentCommands;

        public PerformanceSnapshot(long time, double conf, double success,
                                  long blocks, double response,
                                  Map<String, Integer> styles,
                                  List<String> commands) {
            this.timestamp = time;
            this.averageConfidence = conf;
            this.successRate = success;
            this.totalBlocksPlaced = blocks;
            this.averageResponseTime = response;
            this.topStyles = new HashMap<>(styles);
            this.recentCommands = new ArrayList<>(commands);
        }
    }

    /**
     * 신뢰도 분포 위젯
     */
    public static class ConfidenceDistributionWidget implements DashboardWidget {
        private int excellent = 0;
        private int good = 0;
        private int fair = 0;
        private int poor = 0;

        @Override
        public String getName() {
            return "Confidence Distribution";
        }

        @Override
        public void update(PerformanceSnapshot snapshot) {
            // 신뢰도에 따라 분류
            double conf = snapshot.averageConfidence;
            if (conf >= 75) excellent++;
            else if (conf >= 60) good++;
            else if (conf >= 40) fair++;
            else poor++;
        }

        @Override
        public String render() {
            int total = excellent + good + fair + poor;
            if (total == 0) return "[No data]";

            StringBuilder sb = new StringBuilder();
            sb.append("Confidence Distribution:\n");

            // 85-100%
            int pct1 = (excellent * 100) / total;
            sb.append(String.format("  [%-10s] 85-100%%: %d (%d%%)\n",
                repeat("█", (pct1 / 10)), excellent, pct1));

            // 70-85%
            int pct2 = (good * 100) / total;
            sb.append(String.format("  [%-10s] 70-85%%: %d (%d%%)\n",
                repeat("█", (pct2 / 10)), good, pct2));

            // 50-70%
            int pct3 = (fair * 100) / total;
            sb.append(String.format("  [%-10s] 50-70%%: %d (%d%%)\n",
                repeat("█", (pct3 / 10)), fair, pct3));

            // <50%
            int pct4 = (poor * 100) / total;
            sb.append(String.format("  [%-10s] <50%%: %d (%d%%)\n",
                repeat("█", (pct4 / 10)), poor, pct4));

            return sb.toString();
        }

        private String repeat(String s, int count) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < count; i++) sb.append(s);
            return sb.toString();
        }
    }

    /**
     * 성능 요약 위젯
     */
    public static class PerformanceSummaryWidget implements DashboardWidget {
        private double totalConfidence = 0;
        private double totalSuccessRate = 0;
        private int sampleCount = 0;

        @Override
        public String getName() {
            return "Performance Summary";
        }

        @Override
        public void update(PerformanceSnapshot snapshot) {
            totalConfidence += snapshot.averageConfidence;
            totalSuccessRate += snapshot.successRate;
            sampleCount++;
        }

        @Override
        public String render() {
            if (sampleCount == 0) return "[No data]";

            double avgConf = totalConfidence / sampleCount;
            double avgSuccess = totalSuccessRate / sampleCount;

            return String.format(
                "📊 Performance Summary\n" +
                "  Avg confidence: %.1f/100\n" +
                "  Avg success rate: %.1f%%\n" +
                "  Total samples: %d\n",
                avgConf, avgSuccess, sampleCount
            );
        }
    }

    /**
     * 스타일별 성능 위젯
     */
    public static class StylePerformanceWidget implements DashboardWidget {
        private Map<String, Integer> styleStats = new HashMap<>();

        @Override
        public String getName() {
            return "Performance by Style";
        }

        @Override
        public void update(PerformanceSnapshot snapshot) {
            snapshot.topStyles.forEach((style, count) ->
                styleStats.merge(style, count, Integer::sum)
            );
        }

        @Override
        public String render() {
            if (styleStats.isEmpty()) return "[No data]";

            StringBuilder sb = new StringBuilder();
            sb.append("🎯 Top Styles\n");

            styleStats.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(5)
                .forEach(e -> sb.append(String.format("  %s: %d\n", e.getKey(), e.getValue())));

            return sb.toString();
        }
    }

    /**
     * 경고 위젯
     */
    public static class AlertWidget implements DashboardWidget {
        private List<String> alerts = new ArrayList<>();

        @Override
        public String getName() {
            return "Warnings & Alerts";
        }

        @Override
        public void update(PerformanceSnapshot snapshot) {
            if (snapshot.averageConfidence < 50) {
                alerts.add(String.format("⚠️  Low confidence: %.1f", snapshot.averageConfidence));
            }
            if (snapshot.successRate < 80) {
                alerts.add(String.format("⚠️  Low success rate: %.1f%%", snapshot.successRate));
            }
        }

        @Override
        public String render() {
            if (alerts.isEmpty()) {
                return "✅ No issues\n";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("⚠️  Warnings\n");
            for (String alert : alerts.stream().distinct().limit(5).collect(Collectors.toList())) {
                sb.append("  ").append(alert).append("\n");
            }
            return sb.toString();
        }
    }

    // 대시보드 상태
    private final List<DashboardWidget> widgets = new ArrayList<>();
    private final List<PerformanceSnapshot> snapshots = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler;
    private volatile boolean isRunning = false;

    public AiDashboard() {
        this.scheduler = Executors.newScheduledThreadPool(1);
        initializeWidgets();
    }

    /**
     * 위젯 초기화
     */
    private void initializeWidgets() {
        widgets.add(new PerformanceSummaryWidget());
        widgets.add(new ConfidenceDistributionWidget());
        widgets.add(new StylePerformanceWidget());
        widgets.add(new AlertWidget());
    }

    /**
     * 스냅샷 추가
     */
    public void recordSnapshot(PerformanceSnapshot snapshot) {
        snapshots.add(snapshot);

        // 최근 1000개만 유지
        if (snapshots.size() > 1000) {
            snapshots.remove(0);
        }

        // 모든 위젯 업데이트
        widgets.forEach(w -> w.update(snapshot));
    }

    /**
     * 대시보드 렌더링
     */
    public String render() {
        StringBuilder sb = new StringBuilder();

        sb.append("\n");
        sb.append("┌─────────────────────────────────────────────────┐\n");
        sb.append("│ 🤖 BuildPali AI Dashboard - Real-time Monitoring  │\n");
        sb.append("├─────────────────────────────────────────────────┤\n");

        for (DashboardWidget widget : widgets) {
            sb.append("│\n");
            String content = widget.render();
            for (String line : NEWLINE_PATTERN.split(content)) {
                sb.append("│ ").append(line).append("\n");
            }
        }

        sb.append("│\n");
        sb.append("└─────────────────────────────────────────────────┘\n");

        return sb.toString();
    }

    /**
     * 자동 갱신 시작
     */
    public void startAutoRefresh(long interval, TimeUnit unit) {
        if (isRunning) return;
        isRunning = true;

        scheduler.scheduleAtFixedRate(() -> {
            LOG.info("{}", render());
        }, 0, interval, unit);
    }

    /**
     * 자동 갱신 중지
     */
    public void stopAutoRefresh() {
        isRunning = false;
        scheduler.shutdown();
    }

    /**
     * 통계 조회
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new LinkedHashMap<>();

        if (snapshots.isEmpty()) {
            return stats;
        }

        double avgConf = snapshots.stream()
            .mapToDouble(s -> s.averageConfidence)
            .average()
            .orElse(0);

        double avgSuccess = snapshots.stream()
            .mapToDouble(s -> s.successRate)
            .average()
            .orElse(0);

        stats.put("average_confidence", avgConf);
        stats.put("average_success_rate", avgSuccess);
        stats.put("snapshot_count", snapshots.size());
        stats.put("latest_snapshot", snapshots.get(snapshots.size() - 1));

        return stats;
    }
}

