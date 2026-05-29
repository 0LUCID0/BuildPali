package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import dev.buildpali.ai.logic.advanced.AiOutcomeEvent;
import dev.buildpali.ai.logic.advanced.Phase10LearningOrchestrator;
import dev.buildpali.ai.logic.advanced.PolicyBanditOptimizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds AI config, sessions, and pending executions.
 */
public final class AiRuntime {
    private static final Logger LOG = LoggerFactory.getLogger(AiRuntime.class);

    private static final double DEFAULT_BANDIT_EPSILON = 0.15;
    private static final long DEFAULT_BANDIT_SEED = 42L;
    private static final int DEFAULT_RECENT_EVENTS_WINDOW = 500;

    private static final String STRATEGY_BASELINE = "baseline";
    private static final String STRATEGY_COT = "cot";
    private static final String STRATEGY_FEWSHOT = "fewshot";

    private static final String DIR_BUILDPALI = "buildpali";
    private static final String DIR_AI = "ai";
    private static final String DIR_LOGS = "logs";
    private static final String PHASE11_SNAPSHOT_FILE_NAME = "phase11-strategy-snapshots.jsonl";

    private static final long PHASE11_SNAPSHOT_LOG_INTERVAL = 25L;

    private final AiConfigLoader loader;
    private volatile AiConfig config;
    private final Map<String, AiSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, List<String>> pendingCommands = new ConcurrentHashMap<>();
    private final Map<String, Boolean> joinGuideShown = new ConcurrentHashMap<>();
    private final AiService service = new AiService();
    private final AiCommandHistory commandHistory = new AiCommandHistory();
    private final Phase10LearningOrchestrator phase10;
    private final Phase11SnapshotSink phase11SnapshotSink;
    private long phase10OutcomeCounter = 0L;

    public AiRuntime(Path configRoot) {
        this.loader = new AiConfigLoader(configRoot);
        this.config = loader.load();
        PolicyBanditOptimizer optimizer = new PolicyBanditOptimizer(DEFAULT_BANDIT_EPSILON, DEFAULT_BANDIT_SEED);
        optimizer.registerStrategy(STRATEGY_BASELINE);
        optimizer.registerStrategy(STRATEGY_COT);
        optimizer.registerStrategy(STRATEGY_FEWSHOT);
        this.phase10 = new Phase10LearningOrchestrator(optimizer, DEFAULT_RECENT_EVENTS_WINDOW);
        Path snapshotPath = configRoot
                .resolve(DIR_BUILDPALI)
                .resolve(DIR_AI)
                .resolve(DIR_LOGS)
                .resolve(PHASE11_SNAPSHOT_FILE_NAME);
        this.phase11SnapshotSink = new Phase11SnapshotSink(snapshotPath);
        LOG.info("[Phase11] Snapshot sink initialized: {}", snapshotPath);
    }

    public AiConfig getConfig() {
        return config;
    }

    public void reload() {
        this.config = loader.load();
    }

    public void saveConfig() {
        loader.save(config);
    }

    public AiConfigLoader getLoader() {
        return loader;
    }

    public Path getPhase11SnapshotFile() {
        return phase11SnapshotSink.getOutputFile();
    }

    public AiSession getSession(String playerId) {
        return sessions.computeIfAbsent(playerId, id -> new AiSession());
    }

    public void resetSession(String playerId) {
        AiSession session = sessions.get(playerId);
        if (session != null) session.clear();
        pendingCommands.remove(playerId);
    }

    public void setPending(String playerId, List<String> commands) {
        if (commands == null || commands.isEmpty()) {
            pendingCommands.remove(playerId);
            return;
        }
        pendingCommands.put(playerId, List.copyOf(commands));
    }

    public List<String> consumePending(String playerId) {
        return pendingCommands.remove(playerId);
    }

    public List<String> peekPending(String playerId) {
        return pendingCommands.get(playerId);
    }

    public AiService getService() {
        return service;
    }

    public boolean markJoinGuideShown(String playerId) {
        return joinGuideShown.putIfAbsent(playerId, Boolean.TRUE) == null;
    }

    // ========== AI Command History ==========

    /**
     * Record a command that was executed by AI
     */
    public void recordAiCommand(String playerId, String command, String description) {
        commandHistory.record(playerId, command, description);
    }

    /**
     * Get the next command to undo
     */
    public AiCommandHistory.HistoryEntry peekAiUndo(String playerId) {
        return commandHistory.peekUndo(playerId);
    }

    /**
     * Undo the last AI command
     */
    public AiCommandHistory.HistoryEntry undoAiCommand(String playerId) {
        return commandHistory.popUndo(playerId);
    }

    /**
     * Get the next command to redo
     */
    public AiCommandHistory.HistoryEntry peekAiRedo(String playerId) {
        return commandHistory.peekRedo(playerId);
    }

    /**
     * Redo the last undone AI command
     */
    public AiCommandHistory.HistoryEntry redoAiCommand(String playerId) {
        return commandHistory.popRedo(playerId);
    }

    /**
     * Get list of recent AI commands
     */
    public List<AiCommandHistory.HistoryEntry> getAiCommandHistory(String playerId, int limit) {
        return commandHistory.getUndoHistory(playerId, limit);
    }

    /**
     * Clear AI command history for a player
     */
    public void clearAiCommandHistory(String playerId) {
        commandHistory.clear(playerId);
    }

    /**
     * Get history statistics
     */
    public String getAiHistoryStats(String playerId) {
        return commandHistory.getStats(playerId);
    }

    public String chooseGenerationStrategy(String playerId, String prompt) {
        synchronized (phase10) {
            return phase10.recommendNextStrategy();
        }
    }

    public double recordGenerationOutcome(String playerId, String strategyId, AiResponse response, long latencyMs) {
        boolean success = response != null && response.commands() != null && !response.commands().isEmpty();
        int quality = estimateQualityScore(response, success);
        int satisfaction = success ? 4 : 2;
        AiOutcomeEvent event = new AiOutcomeEvent(
                playerId,
                strategyId,
                success,
                (int) Math.max(0L, latencyMs),
                quality,
                satisfaction,
                System.currentTimeMillis()
        );
        synchronized (phase10) {
            double reward = phase10.ingestOutcome(event);
            maybeLogPhase11SnapshotLocked(strategyId, reward, true);
            return reward;
        }
    }

    public double recordGenerationFailure(String playerId, String strategyId, long latencyMs) {
        AiOutcomeEvent event = new AiOutcomeEvent(
                playerId,
                strategyId,
                false,
                (int) Math.max(0L, latencyMs),
                20,
                1,
                System.currentTimeMillis()
        );
        synchronized (phase10) {
            double reward = phase10.ingestOutcome(event);
            maybeLogPhase11SnapshotLocked(strategyId, reward, false);
            return reward;
        }
    }

    /**
     * 운영 관측을 위해 N건마다 전략 스냅샷 로그를 남긴다.
     * phase10 lock 내부에서만 호출된다.
     */
    private void maybeLogPhase11SnapshotLocked(String lastStrategyId, double lastReward, boolean lastSuccess) {
        phase10OutcomeCounter++;
        if (phase10OutcomeCounter % PHASE11_SNAPSHOT_LOG_INTERVAL != 0L) {
            return;
        }

        Map<String, Phase10LearningOrchestrator.StrategyPerformance> report = phase10.getStrategyPerformanceReport();
        Phase10LearningOrchestrator.StrategyPerformance best = phase10.getBestStrategy();

        long totalImpressions = 0L;
        long totalSuccess = 0L;
        double weightedRewardSum = 0.0;

        for (Phase10LearningOrchestrator.StrategyPerformance perf : report.values()) {
            totalImpressions += perf.impressions;
            totalSuccess += perf.successCount;
            weightedRewardSum += perf.averageReward * perf.impressions;
        }

        double successRate = totalImpressions == 0 ? 0.0 : (double) totalSuccess / totalImpressions;
        double averageReward = totalImpressions == 0 ? 0.0 : weightedRewardSum / totalImpressions;
        double p95LatencyMs = phase10.rollingLatencyP95Ms();
        String bestId = best == null ? "n/a" : best.strategyId;
        double bestReward = best == null ? 0.0 : best.averageReward;

        LOG.info(String.format(
                "[Phase11][Snapshot] outcomes=%d strategies=%d success=%.1f%% avgReward=%.3f p95=%.1fms best=%s(%.3f) last=%s reward=%.3f success=%s",
                phase10OutcomeCounter,
                report.size(),
                successRate * 100.0,
                averageReward,
                p95LatencyMs,
                bestId,
                bestReward,
                lastStrategyId,
                lastReward,
                lastSuccess ? "Y" : "N"
        ));

        phase11SnapshotSink.appendSnapshot(
                phase10OutcomeCounter,
                report.size(),
                successRate,
                averageReward,
                p95LatencyMs,
                bestId,
                bestReward,
                lastStrategyId,
                lastReward,
                lastSuccess,
                System.currentTimeMillis()
        );
    }

    public double getPhase10RollingSuccessRate() {
        synchronized (phase10) {
            return phase10.rollingSuccessRate();
        }
    }

    /**
     * Get performance report for all strategies (Phase 10).
     * @return map of strategy ID -> performance metrics
     */
    public Map<String, Phase10LearningOrchestrator.StrategyPerformance> getStrategyPerformanceReport() {
        synchronized (phase10) {
            return phase10.getStrategyPerformanceReport();
        }
    }

    /**
     * Get the best-performing strategy so far.
     * @return performance metrics of the best strategy, or null if no data
     */
    public Phase10LearningOrchestrator.StrategyPerformance getBestStrategy() {
        synchronized (phase10) {
            return phase10.getBestStrategy();
        }
    }

    /**
     * Configure reward weights for the optimizer.
     * @param successWeight weight for success (default 40%)
     * @param qualityWeight weight for quality (default 30%)
     * @param satisfactionWeight weight for satisfaction (default 20%)
     * @param latencyWeight weight for latency (default 10%)
     */
    public void setRewardWeights(double successWeight, double qualityWeight, double satisfactionWeight, double latencyWeight) {
        synchronized (phase10) {
            phase10.getOptimizer().setRewardWeights(successWeight, qualityWeight, satisfactionWeight, latencyWeight);
        }
    }

    /**
     * Reset reward weights to defaults.
     */
    public void resetRewardWeights() {
        synchronized (phase10) {
            phase10.getOptimizer().resetRewardWeightsToDefaults();
        }
    }

    /**
     * Get current reward weights.
     * @return array [successWeight, qualityWeight, satisfactionWeight, latencyWeight]
     */
    public double[] getRewardWeights() {
        synchronized (phase10) {
            return phase10.getOptimizer().getRewardWeights();
        }
    }

    private static int estimateQualityScore(AiResponse response, boolean success) {
        if (!success || response == null) {
            return 20;
        }
        int commandCount = response.commands() == null ? 0 : response.commands().size();
        int textLen = response.rawMessage() == null ? 0 : response.rawMessage().length();
        int score = 45 + Math.min(35, commandCount * 7) + Math.min(20, textLen / 80);
        return Math.max(0, Math.min(100, score));
    }
}
