package dev.buildpali.api.concurrency;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Scheduler for running tasks asynchronously or on the main thread.
 */
public interface Scheduler {
    /**
     * Run a task asynchronously.
     */
    CompletableFuture<Void> runAsync(Runnable task);

    /**
     * Run a CPU-intensive task asynchronously.
     */
    default <T> CompletableFuture<T> runAsyncCpu(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task);
    }

    /**
     * Run a CPU-intensive task asynchronously (void version).
     */
    default CompletableFuture<Void> runAsyncCpu(Runnable task) {
        return CompletableFuture.runAsync(task);
    }

    /**
     * Run a task on the main/server thread.
     */
    CompletableFuture<Void> runSync(Runnable task);

    /**
     * Run a task after a delay (in ticks).
     */
    CompletableFuture<Void> runLater(Runnable task, int delayTicks);

    /**
     * Run a task repeatedly with a fixed delay.
     */
    void runRepeating(Runnable task, int intervalTicks);

    /**
     * Get the current server tick count.
     * Used for rate limiting across multiple operations.
     */
    default int getCurrentTick() {
        return 0;
    }
}

