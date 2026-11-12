package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.strategy.AiStrategyLearningOrchestrator;
import dev.buildpali.ai.logic.strategy.AiStrategyCircuitBreaker;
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
import java.util.Locale;
import java.util.Map;

/** Strategy performance monitoring command handlers (i18n). */
public final class AiStrategyHandler {
    private static final int RECENT_TREND_ROWS = 5;
    private static final DateTimeFormatter TREND_TIME_FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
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
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.status.title"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        Map<String, AiStrategyLearningOrchestrator.StrategyPerformance> report = rt.getStrategyPerformanceReport();
        if (report.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.strategy.no_data"), false);
        } else {
            List<AiStrategyLearningOrchestrator.StrategyPerformance> sorted = sortByReward(report);
            displaySummary(source, sorted);
            displayRecentTrend(source, rt);
            displayStrategyPerformances(source, sorted);
        }
        displayBestStrategy(source, rt);
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.hint.weights_reset"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeStrategyWeights(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.weights.title"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        displayWeights(source, rt.getRewardWeights());
        source.sendFeedback(() -> Text.literal(""), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.weights.formula"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.weights.preset_hint"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeStrategyPreset(CommandContext<ServerCommandSource> ctx, String presetName) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        RewardPreset preset = resolvePreset(presetName);
        if (preset == null) {
            source.sendFeedback(() -> Text.translatable("ai.strategy.preset.unknown", presetName), false);
            source.sendFeedback(() -> Text.translatable("ai.strategy.preset.valid"), false);
            return 0;
        }
        rt.setRewardWeights(preset.successWeight, preset.qualityWeight,
                preset.satisfactionWeight, preset.latencyWeight);
        double[] w = rt.getRewardWeights();
        source.sendFeedback(() -> Text.translatable("ai.strategy.preset.applied", preset.name, preset.description), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.preset.weights",
                String.format("%.1f", w[0] * 100.0),
                String.format("%.1f", w[1] * 100.0),
                String.format("%.1f", w[2] * 100.0),
                String.format("%.1f", w[3] * 100.0)), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeStrategyReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        rt.resetRewardWeights();
        source.sendFeedback(() -> Text.translatable("ai.strategy.reset.done"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.reset.default"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeStrategyCompare(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.compare.title"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        Map<String, AiStrategyLearningOrchestrator.StrategyPerformance> report = rt.getStrategyPerformanceReport();
        if (report.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.strategy.no_data"), false);
        } else {
            List<AiStrategyLearningOrchestrator.StrategyPerformance> sorted = sortByReward(report);
            source.sendFeedback(() -> Text.translatable("ai.strategy.compare.header"), false);
            source.sendFeedback(() -> Text.translatable("ai.strategy.compare.divider"), false);
            int rank = 1;
            for (AiStrategyLearningOrchestrator.StrategyPerformance perf : sorted) {
                final int r = rank++;
                String rankPrefix = r == 1 ? "[best]" : r == sorted.size() ? "[last]" : "      ";
                source.sendFeedback(() -> Text.translatable("ai.strategy.compare.row",
                        rankPrefix,
                        String.format("%-12s", perf.strategyId),
                        String.format("%6d", perf.impressions),
                        String.format("%6.1f", perf.successRate * 100.0),
                        String.format("%8.3f", perf.averageReward),
                        r), false);
            }
            source.sendFeedback(() -> Text.literal(""), false);
            double[] w = rt.getRewardWeights();
            source.sendFeedback(() -> Text.translatable("ai.strategy.compare.current_weights",
                    String.format("%.0f", w[0] * 100),
                    String.format("%.0f", w[1] * 100),
                    String.format("%.0f", w[2] * 100),
                    String.format("%.0f", w[3] * 100)), false);
            source.sendFeedback(() -> Text.translatable("ai.strategy.compare.preset_line"), false);
        }
        source.sendFeedback(() -> Text.translatable("ai.strategy.compare.hint"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeStrategyCircuit(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.circuit.title"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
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
            source.sendFeedback(() -> Text.translatable("ai.strategy.circuit.entry",
                    String.format("%-10s", strategyId), label), false);
        }
        if (anyOpen) {
            source.sendFeedback(() -> Text.literal(""), false);
            source.sendFeedback(() -> Text.translatable("ai.strategy.circuit.warn"), false);
            source.sendFeedback(() -> Text.translatable("ai.strategy.circuit.reset_hint"), false);
        } else {
            source.sendFeedback(() -> Text.literal(""), false);
            source.sendFeedback(() -> Text.translatable("ai.strategy.circuit.all_normal"), false);
        }
        source.sendFeedback(() -> Text.translatable("ai.strategy.separator"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeStrategyCircuitReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        AiRuntime rt = getRuntime();
        rt.resetCircuitBreaker();
        source.sendFeedback(() -> Text.translatable("ai.strategy.circuit.reset_done"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.circuit.reset_state"), false);
        return Command.SINGLE_SUCCESS;
    }

    // ---- private helpers ----
    private static void displayStrategyPerformances(
            ServerCommandSource source,
            List<AiStrategyLearningOrchestrator.StrategyPerformance> sortedReport) {
        source.sendFeedback(() -> Text.translatable("ai.strategy.details.title"), false);
        int rank = 1;
        for (var perf : sortedReport) {
            final int currentRank = rank++;
            source.sendFeedback(() -> Text.translatable("ai.strategy.details.row",
                    currentRank, perf.strategyId, perf.impressions,
                    String.format("%.1f", perf.successRate * 100),
                    String.format("%.3f", perf.averageReward)), false);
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
        source.sendFeedback(() -> Text.translatable("ai.strategy.summary.title"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.summary.row",
                strategyCount, finalTotalImpressions,
                String.format("%.1f", finalSuccessRate * 100.0),
                String.format("%.3f", finalWeightedReward)), false);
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
            source.sendFeedback(() -> Text.translatable("ai.strategy.trend.no_data"), false);
            return;
        }
        String lastTime = TREND_TIME_FORMAT.format(
                Instant.ofEpochMilli(trend.lastTimestampMs)
                        .atZone(ZoneId.systemDefault()));
        source.sendFeedback(() -> Text.translatable("ai.strategy.trend.row",
                trend.rows,
                String.format("%.1f", trend.averageSuccessRate * 100.0),
                formatTrendDirection(trend.successRateDelta, true),
                String.format("%.3f", trend.averageReward),
                formatTrendDirection(trend.averageRewardDelta, true),
                String.format("%.1f", trend.averageP95LatencyMs),
                formatTrendDirection(trend.p95LatencyDelta, false),
                lastTime), false);
    }

    private static String formatTrendDirection(double delta, boolean higherIsBetter) {
        final double epsilon = 1.0e-9;
        if (Math.abs(delta) < epsilon) return "~";
        if (higherIsBetter) return delta > 0.0 ? "+" : "-";
        return delta < 0.0 ? "+" : "-";
    }

    private static RewardPreset resolvePreset(String rawName) {
        if (rawName == null) return null;
        String name = rawName.trim().toLowerCase(Locale.ROOT);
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
            source.sendFeedback(() -> Text.translatable("ai.strategy.best.title"), false);
            source.sendFeedback(() -> Text.translatable("ai.strategy.best.row",
                    best.strategyId,
                    String.format("%.3f", best.averageReward),
                    String.format("%.1f", best.successRate * 100)), false);
        }
    }

    private static void displayWeights(ServerCommandSource source, double[] weights) {
        source.sendFeedback(() -> Text.translatable("ai.strategy.weights.header"), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.weights.success", String.format("%5.1f", weights[0] * 100)), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.weights.quality", String.format("%5.1f", weights[1] * 100)), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.weights.satisfaction", String.format("%5.1f", weights[2] * 100)), false);
        source.sendFeedback(() -> Text.translatable("ai.strategy.weights.latency", String.format("%5.1f", weights[3] * 100)), false);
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

