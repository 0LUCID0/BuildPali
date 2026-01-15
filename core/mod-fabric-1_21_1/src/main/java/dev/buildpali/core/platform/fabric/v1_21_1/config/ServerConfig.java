package dev.buildpali.core.platform.fabric.v1_21_1.config;

/**
 * Server-wide configuration for BuildPali.
 * These settings affect all players and require admin privileges to modify.
 * Saved to: config/buildpali-server.json
 */
public class ServerConfig {

    public enum HistoryPersistenceMode {
        MEMORY,
        DISK,
        HYBRID
    }

    // Performance settings - replace blocksPerTick with tickTimeBudgetMs
    private int tickTimeBudgetMs = 25; // default 25ms per tick (5-45ms)
    private int maxConcurrentJobs = 3;

    // History settings
    private HistoryPersistenceMode historyPersistenceMode = HistoryPersistenceMode.HYBRID;
    private int historyMaxSize = 512;
    private int historyMaxInMemory = 256;
    private String historyDiskPath = "buildpali/history";
    private int historyMaxUndoCount = 100;

    // Server limits
    private int maxSelectionSize = 10000000;  // 10 million blocks max
    private int maxUndoHistoryPerPlayer = 50;

    // Auto-adjustment
    private boolean autoSpeedAdjustment = true;
    private int autoSpeedMin = 500;   // min BPT for display/limits (kept as BPT semantics if used externally)
    private int autoSpeedMax = 5000;  // max BPT
    private double targetTps = 19.0;

    // Getters and Setters

    public int getTickTimeBudgetMs() {
        return tickTimeBudgetMs;
    }

    public void setTickTimeBudgetMs(int tickTimeBudgetMs) {
        this.tickTimeBudgetMs = Math.max(5, Math.min(45, tickTimeBudgetMs));
    }

    public int getMaxConcurrentJobs() {
        return maxConcurrentJobs;
    }

    public void setMaxConcurrentJobs(int maxConcurrentJobs) {
        this.maxConcurrentJobs = Math.max(1, Math.min(10, maxConcurrentJobs));
    }

    public HistoryPersistenceMode getHistoryPersistenceMode() {
        return historyPersistenceMode;
    }

    public void setHistoryPersistenceMode(HistoryPersistenceMode mode) {
        this.historyPersistenceMode = mode != null ? mode : HistoryPersistenceMode.HYBRID;
    }

    public int getHistoryMaxSize() {
        return historyMaxSize;
    }

    public void setHistoryMaxSize(int historyMaxSize) {
        this.historyMaxSize = Math.max(1, historyMaxSize);
    }

    public int getHistoryMaxInMemory() {
        return historyMaxInMemory > 0 ? historyMaxInMemory : historyMaxSize;
    }

    public void setHistoryMaxInMemory(int historyMaxInMemory) {
        this.historyMaxInMemory = Math.max(1, historyMaxInMemory);
    }

    public String getHistoryDiskPath() {
        return historyDiskPath;
    }

    public void setHistoryDiskPath(String historyDiskPath) {
        if (historyDiskPath != null && !historyDiskPath.isBlank()) {
            this.historyDiskPath = historyDiskPath;
        }
    }

    public int getHistoryMaxUndoCount() {
        return historyMaxUndoCount > 0 ? historyMaxUndoCount : 100;
    }

    public void setHistoryMaxUndoCount(int historyMaxUndoCount) {
        this.historyMaxUndoCount = Math.max(1, historyMaxUndoCount);
    }

    public int getMaxSelectionSize() {
        return maxSelectionSize;
    }

    public void setMaxSelectionSize(int maxSelectionSize) {
        this.maxSelectionSize = Math.max(1000, maxSelectionSize);
    }

    public int getMaxUndoHistoryPerPlayer() {
        return maxUndoHistoryPerPlayer;
    }

    public void setMaxUndoHistoryPerPlayer(int maxUndoHistoryPerPlayer) {
        this.maxUndoHistoryPerPlayer = Math.max(1, maxUndoHistoryPerPlayer);
    }

    public boolean isAutoSpeedAdjustment() {
        return autoSpeedAdjustment;
    }

    public void setAutoSpeedAdjustment(boolean autoSpeedAdjustment) {
        this.autoSpeedAdjustment = autoSpeedAdjustment;
    }

    public int getAutoSpeedMin() {
        return autoSpeedMin;
    }

    public void setAutoSpeedMin(int autoSpeedMin) {
        this.autoSpeedMin = Math.max(100, autoSpeedMin);
    }

    public int getAutoSpeedMax() {
        return autoSpeedMax;
    }

    public void setAutoSpeedMax(int autoSpeedMax) {
        this.autoSpeedMax = Math.max(autoSpeedMin, autoSpeedMax);
    }

    public double getTargetTps() {
        return targetTps;
    }

    public void setTargetTps(double targetTps) {
        this.targetTps = Math.max(10.0, Math.min(20.0, targetTps));
    }
}

