package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.advanced.AiStrategyLearningOrchestrator;
import dev.buildpali.ai.logic.advanced.AiStrategyCircuitBreaker;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiStrategySnapshotReader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
/**
 * Strategy performance monitoring command handlers (/bp ai strategy).
 */
public final class AiStrategyHandler {
    private static final int RECENT_TREND_ROWS = 5;
    private static final DateTimeFormatter TREND_TIME_FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
    private static final String SEPARATOR = "----------------------------------------------";
    private static final RewardPreset PRESET_CONSERVATIVE =
            new RewardPreset("conservative", "success-focused", 0.55, 0.20, 0.20, 0.05);
    private static final RewardPreset PRESET_BALANCED =
            new RewardPreset("balanced", "default balanced", 0.40, 0.30, 0.20, 0.10);
    private static final RewardPreset PRESET_AGGRESSIVE =
            new RewardPreset("aggressive", "quality/satisfaction boost", 0.30, 0.45, 0.20, 0.05);
    private AiStrategyHandler() {}
    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }
    public static int executeStrategyStatus(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        source.sendFeedback(() -> Text.literal("[AI] Strategy Performance Status"), false);
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        Map<String, AiStrategyLearningOrchestrator.StrategyPerformance> report = rt.getStrategyPerformanceReport();
        if (report.isEmpty()) {
            source.sendFeedback(() -> Text.literal("  No performance data yet - use /bp ai agent to generate data"), false);
        } else {
            List<AiStrategyLearningOrchestrator.StrategyPerformance> sorted = sortByReward(report);
            displaySummary(source, sorted);
            displayRecentTrend(source, rt);
            displayStrategyPerformances(source, sorted);
        }
        displayBestStrategy(source, rt);
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> Text.literal("Hint: /bp ai strategy weights | /bp ai strategy reset"), false);
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        return Command.SINGLE_SUCCESS;
    }
    public static int executeStrategyWeights(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        source.sendFeedback(() -> Text.literal("[AI] Current Reward Weights"), false);
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        displayWeights(source, rt.getRewardWeights());
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> Text.literal("Formula: score = success*w1 + quality*w2 + satisfaction*w3 + latency*w4"), false);
        source.sendFeedback(() -> Text.literal("Preset: /bp ai strategy preset <conservative|balanced|aggressive>"), false);
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        return Command.SINGLE_SUCCESS;
    }
    public static int executeStrategyPreset(CommandContext<ServerCommandSource> ctx, String presetName) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        RewardPreset preset = resolvePreset(presetName);
        if (preset == null) {
            source.sendFeedback(() -> Text.literal("[AI] Unknown preset: " + presetName), false);
            source.sendFeedback(() -> Text.literal("[AI] Valid presets: conservative | balanced | aggressive"), false);
            return 0;
        }
        rt.setRewardWeights(preset.successWeight, preset.qualityWeight,
                preset.satisfactionWeight, preset.latencyWeight);
        double[] w = rt.getRewardWeights();
        source.sendFeedback(() -> Text.literal("[AI] Preset applied: " + preset.name + " (" + preset.description + ")"), false);
        source.sendFeedback(() -> Text.literal(String.format(
                "Weights: success %.1f%% | quality %.1f%% | satisfaction %.1f%% | latency %.1f%%",
                w[0] * 100.0, w[1] * 100.0, w[2] * 100.0, w[3] * 100.0)), false);
        return Command.SINGLE_SUCCESS;
    }
    public static int executeStrategyReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        rt.resetRewardWeights();
        source.sendFeedback(() -> Text.literal("[AI] Reward weights reset to defaults."), false);
        source.sendFeedback(() -> Text.literal("Default: success 40%, quality 30%, satisfaction 20%, latency 10%"), false);
        return Command.SINGLE_SUCCESS;
    }
    public static int executeStrategyCompare(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        source.sendFeedback(() -> Text.literal("[AI] Strategy A/B Comparison"), false);
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        Map<String, AiStrategyLearningOrchestrator.StrategyPerformance> report = rt.getStrategyPerformanceReport();
        if (report.isEmpty()) {
            source.sendFeedback(() -> Text.literal("  No performance data yet - use /bp ai agent to generate data"), false);
        } else {
            List<AiStrategyLearningOrchestrator.StrategyPerformance> sorted = sortByReward(report);
            source.sendFeedback(() -> Text.literal("  Strategy       | Trials | Success%  | AvgReward  | Rank"), false);
            source.sendFeedback(() -> Text.literal("  -----------------------------------------------------"), false);
            int rank = 1;
            for (AiStrategyLearningOrchestrator.StrategyPerformance perf : sorted) {
                final int r = rank++;
                String rankPrefix = r == 1 ? "[best]" : r == sorted.size() ? "[last]" : "      ";
                source.sendFeedback(() -> Text.literal(String.format(
                        "  %s %-12s | %6d | %6.1f%%   | %8.3f   | #%d",
                        rankPrefix, perf.strategyId, perf.impressions,
                        perf.successRate * 100.0, perf.averageReward, r)), false);
            }
            source.sendFeedback(() -> Text.literal(""), false);
            double[] w = rt.getRewardWeights();
            source.sendFeedback(() -> Text.literal(String.format(
                    "[Current Weights] success=%.0f%% quality=%.0f%% satisfaction=%.0f%% latency=%.0f%%",
                    w[0] * 100, w[1] * 100, w[2] * 100, w[3] * 100)), false);
            source.sendFeedback(() -> Text.literal("[Preset] conservative(success 55%) | balanced(default) | aggressive(quality 45%)"), false);
        }
        source.sendFeedback(() -> Text.literal("Hint: /bp ai strategy preset <conservative|balanced|aggressive>"), false);
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        return Command.SINGLE_SUCCESS;
    }
    public static int executeStrategyCircuit(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        source.sendFeedback(() -> Text.literal("[AI] Strategy Circuit Breaker State"), false);
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        String[] strategies = {"baseline", "cot", "fewshot"};
        boolean anyOpen = false;
        for (String strategyId : strategies) {
            AiStrategyCircuitBreaker.State state = rt.getCircuitBreakerState(strategyId);
            String stateLabel;
            switch (state) {
                case CLOSED:
                    stateLabel = "CLOSED  (normal)";
                    break;
                case OPEN:
                    stateLabel = "OPEN    (tripped)";
                    anyOpen = true;
                    break;
                case HALF_OPEN:
                    stateLabel = "HALF_OPEN (probing)";
                    break;
                default:
                    stateLabel = state.name();
            }
            final String label = stateLabel;
            source.sendFeedback(() -> Text.literal(String.format("  %-10s: %s", strategyId, label)), false);
        }
        if (anyOpen) {
            source.sendFeedback(() -> Text.literal(""), false);
            source.sendFeedback(() -> Text.literal("[Warning] One or more strategies are tripped. Failures may increase."), false);
            source.sendFeedback(() -> Text.literal("Reset: /bp ai strategy circuit reset"), false);
        } else {
            source.sendFeedback(() -> Text.literal(""), false);
            source.sendFeedback(() -> Text.literal("All strategies are operating normally."), false);
        }
        source.sendFeedback(() -> Text.literal(SEPARATOR), false);
        return Command.SINGLE_SUCCESS;
    }
    public static int executeStrategyCircuitReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        rt.resetCircuitBreaker();
        source.sendFeedback(() -> Text.literal("[AI] All strategy circuit breakers have been reset."), false);
        source.sendFeedback(() -> Text.literal("All strategies are now in CLOSED (normal) state."), false);
        return Command.SINGLE_SUCCESS;
    }
    // ---- private helpers ----
    private static void displayStrategyPerformances(
            ServerCommandSource source,
            List<AiStrategyLearningOrchestrator.StrategyPerformance> sortedReport) {
        source.sendFeedback(() -> Text.literal("[Strategy Details]"), false);
        int rank = 1;
        for (var perf : sortedReport) {
            final int currentRank = rank++;
            source.sendFeedback(() -> Text.literal(String.format(
                    "  #%d %s: trials=%d  success=%.1f%%  reward=%.3f",
                    currentRank, perf.strategyId, perf.impressions,
                    perf.successRate * 100, perf.averageReward)), false);
        }
    }
    private static void displaySummary(ServerCommandSource source,
            List<AiStrategyLearningOrchestrator.StrategyPerformance> sortedReport) {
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
        source.sendFeedback(() -> Text.literal("[Summary]"), false);
        source.sendFeedback(() -> Text.literal(String.format(
                "  strategies=%d  total-trials=%d  overall-success=%.1f%%  weighted-reward=%.3f",
                strategyCount, finalTotalImpressions, finalSuccessRate * 100.0, finalWeightedReward)), false);
    }
    private static List<AiStrategyLearningOrchestrator.StrategyPerformance> sortByReward(
            Map<String, AiStrategyLearningOrchestrator.StrategyPerformance> report) {
        List<AiStrategyLearningOrchestrator.StrategyPerformance> sorted = new ArrayList<>(report.values());
        sorted.sort((a, b) -> {
            int byReward = Double.compare(b.averageReward, a.averageReward);
            if (byReward != 0) return byReward;
            return Long.compare(b.impressions, a.impressions);
        });
        return sorted;
    }
    private static void displayRecentTrend(ServerCommandSource source, AiRuntime rt) {
        AiStrategySnapshotReader.RecentTrend trend =
                AiStrategySnapshotReader.readRecentTrend(rt.getStrategySnapshotFile(), RECENT_TREND_ROWS);
        if (!trend.hasData()) {
            source.sendFeedback(() -> Text.literal("[Trend] No snapshot data yet"), false);
            return;
        }
        String lastTime = TREND_TIME_FORMAT.format(
                Instant.ofEpochMilli(trend.lastTimestampMs)
                        .atZone(ZoneId.systemDefault()));
        source.sendFeedback(() -> Text.literal(String.format(
                "[Trend] last %d snapshots: success=%.1f%%(%s) reward=%.3f(%s) p95=%.1fms(%s) at=%s",
                trend.rows,
                trend.averageSuccessRate * 100.0, formatTrendDirection(trend.successRateDelta, true),
                trend.averageReward, formatTrendDirection(trend.averageRewardDelta, true),
                trend.averageP95LatencyMs, formatTrendDirection(trend.p95LatencyDelta, false),
                lastTime)), false);
    }
    private static String formatTrendDirection(double delta, boolean higherIsBetter) {
        final double epsilon = 1.0e-9;
        if (Math.abs(delta) < epsilon) return "~";
        if (higherIsBetter) return delta > 0.0 ? "+" : "-";
        return delta < 0.0 ? "+" : "-";
    }
    private static RewardPreset resolvePreset(String rawName) {
        if (rawName == null) return null;
        String name = rawName.trim().toLowerCase();
        return switch (name) {
            case "conservative", "safe", "stable" -> PRESET_CONSERVATIVE;
            case "balanced", "default", "normal" -> PRESET_BALANCED;
            case "aggressive", "quality", "boost" -> PRESET_AGGRESSIVE;
            default -> null;
        };
    }
    private static void displayBestStrategy(ServerCommandSource source, AiRuntime rt) {
        var best = rt.getBestStrategy();
        if (best != null) {
            source.sendFeedback(() -> Text.literal(""), false);
            source.sendFeedback(() -> Text.literal("[Best Strategy]"), false);
            source.sendFeedback(() -> Text.literal(String.format(
                    "  %s  (reward=%.3f  success=%.1f%%)",
                    best.strategyId, best.averageReward, best.successRate * 100)), false);
        }
    }
    private static void displayWeights(ServerCommandSource source, double[] weights) {
        source.sendFeedback(() -> Text.literal("[Current Weights]"), false);
        source.sendFeedback(() -> Text.literal(String.format("  success:      %5.1f%%", weights[0] * 100)), false);
        source.sendFeedback(() -> Text.literal(String.format("  quality:      %5.1f%%", weights[1] * 100)), false);
        source.sendFeedback(() -> Text.literal(String.format("  satisfaction: %5.1f%%", weights[2] * 100)), false);
        source.sendFeedback(() -> Text.literal(String.format("  latency:      %5.1f%%", weights[3] * 100)), false);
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