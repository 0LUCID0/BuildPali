package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import dev.buildpali.ai.logic.strategy.AiOutcomeEvent;
import dev.buildpali.ai.logic.strategy.AiStrategyLearningOrchestrator;
import dev.buildpali.ai.logic.strategy.AiPerformanceAnomalyDetector;
import dev.buildpali.ai.logic.strategy.AiStrategyCircuitBreaker;
import dev.buildpali.ai.logic.strategy.PolicyBanditOptimizer;
import dev.buildpali.ai.platform.fabric.v1_21_1.mcp.FabricMcpService;
import net.minecraft.server.world.ServerWorld;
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
    private static final String STRATEGY_SNAPSHOT_FILE_NAME = "strategy-snapshots.jsonl";

    private static final long STRATEGY_SNAPSHOT_LOG_INTERVAL = 25L;

    private final AiConfigLoader loader;
    private volatile AiConfig config;
    private final Map<String, AiSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, List<String>> pendingCommands = new ConcurrentHashMap<>();
    private final Map<String, String> pendingTurnIds = new ConcurrentHashMap<>();
    private final Map<String, Boolean> joinGuideShown = new ConcurrentHashMap<>();
    private final AiService service = new AiService();
    private final AiCommandHistory commandHistory = new AiCommandHistory();
    private final AiStrategyLearningOrchestrator strategyLearning;
    private final AiStrategySnapshotWriter snapshotWriter;
    private final AiPerformanceAnomalyDetector anomalyDetector = new AiPerformanceAnomalyDetector();
    private AiPerformanceAnomalyDetector.SnapshotPoint lastSnapshotBaseline = null;
    private long strategyOutcomeCounter = 0L;
    private final FabricMcpService mcpService;

    public AiRuntime(Path configRoot) {
        this.loader = new AiConfigLoader(configRoot);
        this.config = loader.load();
        PolicyBanditOptimizer optimizer = new PolicyBanditOptimizer(DEFAULT_BANDIT_EPSILON, DEFAULT_BANDIT_SEED);
        optimizer.registerStrategy(STRATEGY_BASELINE);
        optimizer.registerStrategy(STRATEGY_COT);
        optimizer.registerStrategy(STRATEGY_FEWSHOT);
        this.strategyLearning = new AiStrategyLearningOrchestrator(optimizer, DEFAULT_RECENT_EVENTS_WINDOW);
        Path snapshotPath = configRoot
                .resolve(DIR_BUILDPALI)
                .resolve(DIR_AI)
                .resolve(DIR_LOGS)
                .resolve(STRATEGY_SNAPSHOT_FILE_NAME);
        this.snapshotWriter = new AiStrategySnapshotWriter(snapshotPath);
        LOG.debug("[Strategy] Snapshot sink initialized: {}", snapshotPath);
        this.mcpService = new FabricMcpService(configRoot);
    }

    public FabricMcpService getMcpService() {
        return mcpService;
    }

    public void setActiveWorld(ServerWorld world) {
        mcpService.setActiveWorld(world);
    }

    public void shutdown() {
        mcpService.stop();
        mcpService.setActiveWorld(null);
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

    public Path getStrategySnapshotFile() {
        return snapshotWriter.getOutputFile();
    }

    public AiSession getSession(String playerId) {
        return sessions.computeIfAbsent(playerId, id -> new AiSession());
    }

    public void resetSession(String playerId) {
        AiSession session = sessions.get(playerId);
        if (session != null) session.clear();
        pendingCommands.remove(playerId);
        pendingTurnIds.remove(playerId);
    }

    public void setPending(String playerId, List<String> commands) {
        setPending(playerId, commands, null);
    }

    public void setPending(String playerId, List<String> commands, String turnId) {
        if (commands == null || commands.isEmpty()) {
            pendingCommands.remove(playerId);
            pendingTurnIds.remove(playerId);
            return;
        }
        pendingCommands.put(playerId, List.copyOf(commands));
        if (turnId != null && !turnId.isBlank()) {
            pendingTurnIds.put(playerId, turnId);
        } else {
            pendingTurnIds.remove(playerId);
        }
    }

    public List<String> consumePending(String playerId) {
        return pendingCommands.remove(playerId);
    }

    public String consumePendingTurnId(String playerId) {
        return pendingTurnIds.remove(playerId);
    }

    public List<String> peekPending(String playerId) {
        return pendingCommands.get(playerId);
    }

    public AiService getService() {
        return service;
    }

    public AiCommandHistory getHistory() {
        return commandHistory;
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
        synchronized (strategyLearning) {
            return strategyLearning.recommendNextStrategy();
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
        synchronized (strategyLearning) {
            double reward = strategyLearning.ingestOutcome(event);
            maybeLogStrategySnapshotLocked(strategyId, reward, true);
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
        synchronized (strategyLearning) {
            double reward = strategyLearning.ingestOutcome(event);
            maybeLogStrategySnapshotLocked(strategyId, reward, false);
            return reward;
        }
    }

    /**
     * N회 성과마다 전략 스냅샷을 로그에 기록한다.
     * strategyLearning lock 안에서 호출해야 한다.
     */
    private void maybeLogStrategySnapshotLocked(String lastStrategyId, double lastReward, boolean lastSuccess) {
        strategyOutcomeCounter++;
        if (strategyOutcomeCounter % STRATEGY_SNAPSHOT_LOG_INTERVAL != 0L) {
            return;
        }

        Map<String, AiStrategyLearningOrchestrator.StrategyPerformance> report = strategyLearning.getStrategyPerformanceReport();
        AiStrategyLearningOrchestrator.StrategyPerformance best = strategyLearning.getBestStrategy();

        long totalImpressions = 0L;
        long totalSuccess = 0L;
        double weightedRewardSum = 0.0;

        for (AiStrategyLearningOrchestrator.StrategyPerformance perf : report.values()) {
            totalImpressions += perf.impressions;
            totalSuccess += perf.successCount;
            weightedRewardSum += perf.averageReward * perf.impressions;
        }

        double successRate = totalImpressions == 0 ? 0.0 : (double) totalSuccess / totalImpressions;
        double averageReward = totalImpressions == 0 ? 0.0 : weightedRewardSum / totalImpressions;
        double p95LatencyMs = strategyLearning.rollingLatencyP95Ms();
        String bestId = best == null ? "n/a" : best.strategyId;
        double bestReward = best == null ? 0.0 : best.averageReward;

        LOG.debug(String.format(
                "[Strategy][Snapshot] outcomes=%d strategies=%d success=%.1f%% avgReward=%.3f p95=%.1fms best=%s(%.3f) last=%s reward=%.3f success=%s",
                strategyOutcomeCounter,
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

        snapshotWriter.appendSnapshot(
                strategyOutcomeCounter,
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

        // 이상 감지: 이전 스냅샷과 현재 비교
        AiPerformanceAnomalyDetector.SnapshotPoint currentPoint =
                new AiPerformanceAnomalyDetector.SnapshotPoint(successRate, averageReward, p95LatencyMs, System.currentTimeMillis());
        if (lastSnapshotBaseline != null) {
            List<AiPerformanceAnomalyDetector.AnomalyReport> anomalies =
                    anomalyDetector.detect(lastSnapshotBaseline, currentPoint);
            for (AiPerformanceAnomalyDetector.AnomalyReport anomaly : anomalies) {
                if (anomaly.severity == AiPerformanceAnomalyDetector.Severity.HIGH) {
                    LOG.warn("[Strategy][Anomaly] {}", anomaly);
                } else {
                    LOG.debug("[Strategy][Anomaly] {}", anomaly);
                }
            }
        }
        lastSnapshotBaseline = currentPoint;
    }

    public double getStrategyRollingSuccessRate() {
        synchronized (strategyLearning) {
            return strategyLearning.rollingSuccessRate();
        }
    }

    /**
     * Get performance report for all strategies.
     * @return map of strategy ID -> performance metrics
     */
    public Map<String, AiStrategyLearningOrchestrator.StrategyPerformance> getStrategyPerformanceReport() {
        synchronized (strategyLearning) {
            return strategyLearning.getStrategyPerformanceReport();
        }
    }

    /**
     * Get the best-performing strategy so far.
     * @return performance metrics of the best strategy, or null if no data
     */
    public AiStrategyLearningOrchestrator.StrategyPerformance getBestStrategy() {
        synchronized (strategyLearning) {
            return strategyLearning.getBestStrategy();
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
        synchronized (strategyLearning) {
            strategyLearning.getOptimizer().setRewardWeights(successWeight, qualityWeight, satisfactionWeight, latencyWeight);
        }
    }

    /**
     * Reset reward weights to defaults.
     */
    public void resetRewardWeights() {
        synchronized (strategyLearning) {
            strategyLearning.getOptimizer().resetRewardWeightsToDefaults();
        }
    }

    /**
     * Get current reward weights.
     * @return array [successWeight, qualityWeight, satisfactionWeight, latencyWeight]
     */
    public double[] getRewardWeights() {
        synchronized (strategyLearning) {
            return strategyLearning.getOptimizer().getRewardWeights();
        }
    }

    /**
     * Get the circuit breaker state for a specific strategy.
     */
    public AiStrategyCircuitBreaker.State getCircuitBreakerState(String strategyId) {
        synchronized (strategyLearning) {
            return strategyLearning.getCircuitBreaker().getState(strategyId);
        }
    }

    /**
     * Get list of strategies currently blocked by the circuit breaker.
     */
    public List<String> getOpenCircuitStrategies() {
        synchronized (strategyLearning) {
            return strategyLearning.getCircuitBreaker().getOpenStrategies();
        }
    }

    /**
     * Reset circuit breaker for all strategies.
     */
    public void resetCircuitBreaker() {
        synchronized (strategyLearning) {
            strategyLearning.getCircuitBreaker().resetAll();
        }
    }

    private static int estimateQualityScore(AiResponse response, boolean success) {
        if (!success || response == null) {
            return 20;
        }
        int commandCount = response.commands() == null ? 0 : response.commands().size();
        int textLen = response.rawMessage() == null ? 0 : response.rawMessage().length();
        int score = 45 + Math.min(35, commandCount * 7) + Math.min(20, textLen / 80);
        return Math.clamp(score, 0, 100);
    }
}
