package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.advanced.Phase10LearningOrchestrator;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.Phase11SnapshotReader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Phase 10 전략 성과 모니터링 핸들러 (/bp ai strategy)
 *
 * 책임:
 * - 현재 생성 전략의 성과 통계 표시
 * - 보상 함수 가중치 표시 및 안내
 * - 보상 가중치 초기화
 */
public final class AiStrategyHandler {
    private static final int RECENT_TREND_ROWS = 5;
    private static final DateTimeFormatter TREND_TIME_FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

    private static final RewardPreset PRESET_CONSERVATIVE =
            new RewardPreset("conservative", "성공률 안정화 우선", 0.55, 0.20, 0.20, 0.05);
    private static final RewardPreset PRESET_BALANCED =
            new RewardPreset("balanced", "기본 균형형", 0.40, 0.30, 0.20, 0.10);
    private static final RewardPreset PRESET_AGGRESSIVE =
            new RewardPreset("aggressive", "품질/만족도 강화형", 0.30, 0.45, 0.20, 0.05);

    private AiStrategyHandler() {
    }

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    /**
     * /bp ai strategy status - 전략 성과 모니터링
     */
    public static int executeStrategyStatus(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();

        source.sendFeedback(() -> Text.literal("§6═════════════════════════════════════"), false);
        source.sendFeedback(() -> Text.literal("§6[AI] Phase 10: 전략 성과 모니터링"), false);
        source.sendFeedback(() -> Text.literal("§6═════════════════════════════════════"), false);

        Map<String, Phase10LearningOrchestrator.StrategyPerformance> report = rt.getStrategyPerformanceReport();

        if (report.isEmpty()) {
            source.sendFeedback(() -> Text.literal("§7(아직 성과 데이터가 없습니다)"), false);
        } else {
            List<Phase10LearningOrchestrator.StrategyPerformance> sorted = sortByReward(report);
            displaySummary(source, sorted);
            displayRecentTrend(source, rt);
            displayStrategyPerformances(source, sorted);
        }

        displayBestStrategy(source, rt);

        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> Text.literal("§7도움: /bp ai strategy weights (가중치 확인) | /bp ai strategy reset (초기화)"), false);
        source.sendFeedback(() -> Text.literal("§6═════════════════════════════════════"), false);

        return Command.SINGLE_SUCCESS;
    }

    /**
     * /bp ai strategy weights - 현재 보상 함수 가중치 표시
     */
    public static int executeStrategyWeights(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();

        double[] weights = rt.getRewardWeights();

        source.sendFeedback(() -> Text.literal("§6═════════════════════════════════════"), false);
        source.sendFeedback(() -> Text.literal("§6[AI] 보상 함수 가중치 설정"), false);
        source.sendFeedback(() -> Text.literal("§6═════════════════════════════════════"), false);

        displayWeights(source, weights);

        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> Text.literal("§7보상 함수: 점수 = 성공×w1 + 품질×w2 + 만족도×w3 + 지연시간×w4"), false);
        source.sendFeedback(() -> Text.literal("§7명령어 형식: /bp ai strategy weights <s> <q> <sat> <lat> (정규화됨)"), false);
        source.sendFeedback(() -> Text.literal("§6═════════════════════════════════════"), false);

        return Command.SINGLE_SUCCESS;
    }

    /**
     * /bp ai strategy preset <conservative|balanced|aggressive>
     * 빠른 A/B 실험용 가중치 프리셋 적용.
     */
    public static int executeStrategyPreset(CommandContext<ServerCommandSource> ctx, String presetName) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();

        RewardPreset preset = resolvePreset(presetName);
        if (preset == null) {
            source.sendError(Text.literal("[AI] 알 수 없는 프리셋: " + presetName));
            source.sendFeedback(() -> Text.literal("[AI] 사용 가능: conservative | balanced | aggressive"), false);
            return 0;
        }

        rt.setRewardWeights(
                preset.successWeight,
                preset.qualityWeight,
                preset.satisfactionWeight,
                preset.latencyWeight
        );

        double[] normalized = rt.getRewardWeights();
        source.sendFeedback(() -> Text.literal("§a[AI] ✓ 전략 프리셋 적용: " + preset.name + " (" + preset.description + ")"), false);
        source.sendFeedback(() -> Text.literal(String.format(
                "§7가중치: 성공 %.1f%% | 품질 %.1f%% | 만족도 %.1f%% | 지연시간 %.1f%%",
                normalized[0] * 100.0,
                normalized[1] * 100.0,
                normalized[2] * 100.0,
                normalized[3] * 100.0
        )), false);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * /bp ai strategy reset - 보상 가중치를 기본값으로 초기화
     */
    public static int executeStrategyReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();

        rt.resetRewardWeights();

        source.sendFeedback(() -> Text.literal("§a[AI] ✓ 보상 가중치를 기본값으로 초기화했습니다."), false);
        source.sendFeedback(() -> Text.literal("§7기본: 성공 40%, 품질 30%, 만족도 20%, 지연시간 10%"), false);

        return Command.SINGLE_SUCCESS;
    }

    /**
     * 모든 전략의 성과 통계 표시
     */
    private static void displayStrategyPerformances(
            ServerCommandSource source,
            List<Phase10LearningOrchestrator.StrategyPerformance> sortedReport) {
        source.sendFeedback(() -> Text.literal("§e[전략 성능]"), false);
        int rank = 1;
        for (var perf : sortedReport) {
            final int currentRank = rank++;
            source.sendFeedback(() -> Text.literal(String.format(
                    "  §f#%d %s: §7시도 %d회, 성공 %.1f%%, 보상=%.3f",
                    currentRank, perf.strategyId, perf.impressions, perf.successRate * 100, perf.averageReward)), false);
        }
    }

    /**
     * 전체 관측 요약(전략 수/총 시도/성공률/평균보상) 표시.
     */
    private static void displaySummary(ServerCommandSource source, List<Phase10LearningOrchestrator.StrategyPerformance> sortedReport) {
        long totalImpressions = 0L;
        long totalSuccess = 0L;
        double rewardSum = 0.0;

        for (var perf : sortedReport) {
            totalImpressions += perf.impressions;
            totalSuccess += perf.successCount;
            rewardSum += perf.averageReward * perf.impressions;
        }

        double successRate = totalImpressions == 0 ? 0.0 : (double) totalSuccess / totalImpressions;
        double weightedReward = totalImpressions == 0 ? 0.0 : rewardSum / totalImpressions;
        final int strategyCount = sortedReport.size();
        final long finalTotalImpressions = totalImpressions;
        final double finalSuccessRate = successRate;
        final double finalWeightedReward = weightedReward;

        source.sendFeedback(() -> Text.literal("§b[요약]"), false);
        source.sendFeedback(() -> Text.literal(String.format(
                "  전략 %d개 | 총 시도 %d회 | 평균 성공률 %.1f%% | 평균 보상 %.3f",
                strategyCount, finalTotalImpressions, finalSuccessRate * 100.0, finalWeightedReward)), false);
    }

    /**
     * 평균 보상 내림차순 정렬(동률이면 시도 횟수 내림차순).
     */
    private static List<Phase10LearningOrchestrator.StrategyPerformance> sortByReward(
            Map<String, Phase10LearningOrchestrator.StrategyPerformance> report) {
        List<Phase10LearningOrchestrator.StrategyPerformance> sorted = new ArrayList<>(report.values());
        sorted.sort((a, b) -> {
            int byReward = Double.compare(b.averageReward, a.averageReward);
            if (byReward != 0) {
                return byReward;
            }
            return Long.compare(b.impressions, a.impressions);
        });
        return sorted;
    }

    /**
     * 최근 스냅샷 추세(최근 N개 평균) 표시.
     */
    private static void displayRecentTrend(ServerCommandSource source, AiRuntime rt) {
        Phase11SnapshotReader.RecentTrend trend =
                Phase11SnapshotReader.readRecentTrend(rt.getPhase11SnapshotFile(), RECENT_TREND_ROWS);
        if (!trend.hasData()) {
            source.sendFeedback(() -> Text.literal("§8[추세] 스냅샷 데이터 없음"), false);
            return;
        }

        String lastTime = TREND_TIME_FORMAT.format(
                Instant.ofEpochMilli(trend.lastTimestampMs)
                        .atZone(ZoneId.systemDefault())
        );
        source.sendFeedback(() -> Text.literal(String.format(
                "§d[추세] 최근 %d개 평균: 성공률 %.1f%% (%s) | 보상 %.3f (%s) | p95 %.1fms (%s) | 마지막 %s",
                trend.rows,
                trend.averageSuccessRate * 100.0,
                formatTrendDirection(trend.successRateDelta, true),
                trend.averageReward,
                formatTrendDirection(trend.averageRewardDelta, true),
                trend.averageP95LatencyMs,
                formatTrendDirection(trend.p95LatencyDelta, false),
                lastTime
        )), false);
    }

    private static String formatTrendDirection(double delta, boolean higherIsBetter) {
        final double epsilon = 1.0e-9;
        if (Math.abs(delta) < epsilon) {
            return "→";
        }

        if (higherIsBetter) {
            return delta > 0.0 ? "↑" : "↓";
        }
        return delta < 0.0 ? "↑" : "↓";
    }

    private static RewardPreset resolvePreset(String rawName) {
        if (rawName == null) {
            return null;
        }
        String name = rawName.trim().toLowerCase();
        return switch (name) {
            case "conservative", "safe", "stable" -> PRESET_CONSERVATIVE;
            case "balanced", "default", "normal" -> PRESET_BALANCED;
            case "aggressive", "quality", "boost" -> PRESET_AGGRESSIVE;
            default -> null;
        };
    }

    /**
     * 최고 성과 전략 표시
     */
    private static void displayBestStrategy(ServerCommandSource source, AiRuntime rt) {
        var best = rt.getBestStrategy();
        if (best != null) {
            source.sendFeedback(() -> Text.literal(""), false);
            source.sendFeedback(() -> Text.literal("§a[최고 성과 전략]"), false);
            source.sendFeedback(() -> Text.literal(String.format(
                    "  §f%s (보상: %.3f, 성공률: %.1f%%)",
                    best.strategyId, best.averageReward, best.successRate * 100)), false);
        }
    }

    /**
     * 보상 함수 가중치 표시
     */
    private static void displayWeights(ServerCommandSource source, double[] weights) {
        source.sendFeedback(() -> Text.literal("§e[현재 가중치]"), false);
        source.sendFeedback(() -> Text.literal(String.format(
                "  성공(Success):     %5.1f%%", weights[0] * 100)), false);
        source.sendFeedback(() -> Text.literal(String.format(
                "  품질(Quality):     %5.1f%%", weights[1] * 100)), false);
        source.sendFeedback(() -> Text.literal(String.format(
                "  만족도(Satisfaction): %5.1f%%", weights[2] * 100)), false);
        source.sendFeedback(() -> Text.literal(String.format(
                "  지연시간(Latency):    %5.1f%%", weights[3] * 100)), false);
    }

    private static final class RewardPreset {
        private final String name;
        private final String description;
        private final double successWeight;
        private final double qualityWeight;
        private final double satisfactionWeight;
        private final double latencyWeight;

        private RewardPreset(String name, String description,
                             double successWeight, double qualityWeight,
                             double satisfactionWeight, double latencyWeight) {
            this.name = name;
            this.description = description;
            this.successWeight = successWeight;
            this.qualityWeight = qualityWeight;
            this.satisfactionWeight = satisfactionWeight;
            this.latencyWeight = latencyWeight;
        }
    }
}

