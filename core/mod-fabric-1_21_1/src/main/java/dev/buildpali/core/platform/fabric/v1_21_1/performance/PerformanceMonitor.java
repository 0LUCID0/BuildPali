package dev.buildpali.core.platform.fabric.v1_21_1.performance;

import dev.buildpali.core.logic.edit.operation.EditTickBudget;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Monitors server performance (TPS/Memory) and automatically adjusts BuildPali speed.
 */
@SuppressWarnings({"unused","BusyWait"})
public final class PerformanceMonitor {
    // Note: This monitor runs a dedicated background thread and intentionally uses Thread.sleep
    // to schedule periodic checks. This is safe and preferred here to avoid creating additional
    // scheduler dependencies. Suppress warnings about busy-wait and unused methods which are
    // part of the public API used reflectively or from command handlers.

    private final MinecraftServer server;
    private final BuildPaliConfig config;
    private final AtomicBoolean running = new AtomicBoolean(false);
    // volatile to ensure thread visibility across start/stop
    private volatile Thread monitorThread;
    private static final Logger LOGGER = LoggerFactory.getLogger(PerformanceMonitor.class);
    // Interval between monitor cycles (ms)
    private static final long MONITOR_INTERVAL_MS = 500L;

    // Performance thresholds
    private static final double TPS_CRITICAL = 14.0;
    private static final double TPS_WARNING = 17.0;
    private static final double TPS_GOOD = 19.5;

    private static final double MEMORY_CRITICAL = 85.0; // percent
    private static final double MEMORY_WARNING = 70.0; // percent

    // Speed adjustment bounds (expressed as tick budget ms)
    private static final int MIN_SPEED_MS = EditTickBudget.MIN_MS;
    private static final int MAX_SPEED_MS = EditTickBudget.MAX_MS;
    /** Budget for a server under moderate stress (TPS or memory warning); not the config default. */
    private static final int STRESSED_SPEED_MS = 25;
    private static final int GRADUAL_STEP_MS = 1; // change per adjustment cycle in ms

    // Gradual adjustment state
    private volatile boolean autoAdjustmentActive = false; // True when /bp speed auto is running

    public PerformanceMonitor(MinecraftServer server, BuildPaliConfig config) {
        this.server = server;
        this.config = config;
    }

    /**
     * Start monitoring in background thread.
     */
    public void start() {
        synchronized (this) {
            if (running.compareAndSet(false, true)) {
                monitorThread = new Thread(this::monitorLoop, "BuildPali-PerformanceMonitor");
                monitorThread.setDaemon(true);
                monitorThread.start();
            }
        }
    }

    /**
     * Stop monitoring.
     */
    public void stop() {
        synchronized (this) {
            if (running.compareAndSet(true, false)) {
                Thread t = monitorThread;
                if (t != null) {
                    t.interrupt();
                    try {
                        t.join(1000); // wait briefly for thread to stop
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
                monitorThread = null;
            }
        }
    }

    /**
     * Start continuous auto-adjustment that adapts to server conditions.
     * Adjusts speed gradually until server is stable at optimal speed.
     * Now accepts tick budget in ms directly.
     */
    public void startGradualAdjustment(int initialTickBudgetMs) {
        if (initialTickBudgetMs <= 0) return;
        // Immediately apply the provided tick budget
        int clamped = Math.clamp(initialTickBudgetMs, MIN_SPEED_MS, MAX_SPEED_MS);
        try {
            config.setTickTimeBudgetMs(clamped);
        } catch (Exception ignored) {}
        // Existing auto-adjustment thread will pick up this value on next cycle
        startAutoAdjustmentIfNeeded();
    }
    private void startAutoAdjustmentIfNeeded() {
        // Ensure monitor thread is running and enable auto-adjustment
        if (!autoAdjustThreadRunning()) {
            // Ensure the monitoring thread is started so auto-adjustment can run
            if (!running.get()) start();
        }
        // Activate auto-adjustment mode
        startAutoAdjustment();
    }

    // Start the auto-adjustment mode. This ensures the monitor is running and sets the
    // flag that triggers gradual adjustment behavior inside monitorLoop().
    private void startAutoAdjustment() {
        if (!running.get()) {
            start();
        }
        this.autoAdjustmentActive = true;
    }

    // Returns true if the monitor thread is running (so auto-adjustment can operate)
    private boolean autoAdjustThreadRunning() { return running.get(); }

    /**
     * Stop auto-adjustment (called when user sets manual speed).
     */
    public void stopAutoAdjustment() {
        this.autoAdjustmentActive = false;
    }

    /**
     * Check if auto-adjustment is active.
     */
    public boolean isAutoAdjustmentActive() {
        return autoAdjustmentActive;
    }

    /**
     * Get optimal speed based on current server performance (without applying).
     * Returns tick budget in ms.
     */
    public int getOptimalSpeed() {
        double tps = getCurrentTPS();
        double memoryPercent = getMemoryUsagePercent();
        return calculateOptimalSpeedMs(tps, memoryPercent);
    }

    /**
     * Calculate and apply optimal speed based on current server performance.
     * Called when user runs /bp speed auto.
     *
     * @return the new tick budget (ms) that was applied
     */
    public int applyOptimalSpeed() {
        double tps = getCurrentTPS();
        double memoryPercent = getMemoryUsagePercent();
        int optimalMs = calculateOptimalSpeedMs(tps, memoryPercent);

        // Apply directly
        config.setTickTimeBudgetMs(optimalMs);

        return optimalMs;
    }

    /**
     * Get current TPS for display purposes.
     */
    public double getTPS() {
        return getCurrentTPS();
    }

    /**
     * Get current memory usage for display purposes.
     */
    public double getMemoryPercent() {
        return getMemoryUsagePercent();
    }

    private void monitorLoop() {
        while (running.get() && !Thread.currentThread().isInterrupted()) {
            try {
                // Sleep for configured interval between checks
                Thread.sleep(MONITOR_INTERVAL_MS);

                if (!running.get()) break;

                // Get current performance metrics
                double tps = getCurrentTPS();
                double memoryPercent = getMemoryUsagePercent();
                // Use configured tick budget value
                int currentTickMs = config.getTickTimeBudgetMs();

                // Handle auto-adjustment mode (from /bp speed auto)
                // Continuously adjusts towards optimal tick budget based on current server state
                if (autoAdjustmentActive) {
                    int optimalMs = calculateOptimalSpeedMs(tps, memoryPercent);

                    if (currentTickMs != optimalMs) {
                        int newMs;
                        if (currentTickMs < optimalMs) {
                            // Increase tick budget (allow more time) gradually
                            newMs = Math.min(currentTickMs + GRADUAL_STEP_MS, optimalMs);
                        } else {
                            // Decrease tick budget gradually (reduce time for safety)
                            newMs = Math.max(currentTickMs - GRADUAL_STEP_MS * 2, optimalMs);
                        }
                        // Apply
                        config.setTickTimeBudgetMs(newMs);
                    }
                    // Keep auto-adjustment active - it will continue adapting
                    continue;
                }

                // Only reduce speed if server is under stress
                int maxAllowedMs = calculateMaxAllowedSpeedMs(tps, memoryPercent);

                // Only adjust if current tick budget is less permissive than allowed (i.e., currentTickMs < maxAllowedMs)
                // Note: smaller tick ms = less time; larger ms = more time. We limit to not exceed allowed budget.
                if (currentTickMs > maxAllowedMs) {
                    config.setTickTimeBudgetMs(maxAllowedMs);
                    String msg = String.format("[BuildPali] Auto-reduced tick budget ms: %d -> %d (TPS: %.1f, Memory: %.1f%%)",
                        currentTickMs, maxAllowedMs, tps, memoryPercent);
                    LOGGER.warn(msg);
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                // Continue monitoring even if error occurs
                LOGGER.warn("Error in PerformanceMonitor monitor loop", e);
            }
        }
    }

    private double getCurrentTPS() {
        try {
            double avgTickTime = server.getAverageTickTime();
            if (avgTickTime <= 0.0) return 20.0;
            return Math.min(20.0, 1000.0 / avgTickTime);
        } catch (Exception e) {
            return 20.0; // Assume good TPS if error
        }
    }

    private double getMemoryUsagePercent() {
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        if (maxMemory <= 0L) return 0.0;
        return (usedMemory * 100.0) / (double) maxMemory;
    }

    /**
     * Calculate maximum allowed tick budget (ms) based on server performance.
     * This only limits budget when server is under stress.
     */
    private int calculateMaxAllowedSpeedMs(double tps, double memoryPercent) {
        // If critical, force minimum time budget
        if (tps < TPS_CRITICAL || memoryPercent > MEMORY_CRITICAL) {
            return MIN_SPEED_MS;
        }

        if (tps < TPS_WARNING || memoryPercent > MEMORY_WARNING) {
            return STRESSED_SPEED_MS;
        }

        return MAX_SPEED_MS;
    }

    /**
     * Calculate optimal tick budget (ms) based on server performance.
     */
    private int calculateOptimalSpeedMs(double tps, double memoryPercent) {
        if (tps < TPS_CRITICAL || memoryPercent > MEMORY_CRITICAL) {
            return MIN_SPEED_MS;
        }

        if (tps < TPS_WARNING || memoryPercent > MEMORY_WARNING) {
            return (STRESSED_SPEED_MS + MIN_SPEED_MS) / 2; // mid of min and default
        }

        if (tps >= TPS_GOOD && memoryPercent > 50.0) {
            return STRESSED_SPEED_MS;
        }

        if (tps >= TPS_GOOD && memoryPercent < 50.0) {
            return MAX_SPEED_MS;
        }

        return STRESSED_SPEED_MS;
    }
}
