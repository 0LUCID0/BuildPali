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
     * Run a task on the main thread at the end of the current tick (the next one, if this one's end has passed), however
     * busy the server is: a task handed to the server's queue in a tick with no time to spare waits up to 3 ticks. For
     * work that paces itself tick by tick. Default: {@link #runLater(Runnable, int)} one tick on.
     */
    default CompletableFuture<Void> runAtTickEnd(Runnable task) {
        return runLater(task, 1);
    }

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

    /**
     * Remaining edit budget in nanoseconds for the current tick, capped at {@code capMs}, or {@code < 0} when this
     * scheduler does not track tick timing.
     */
    default long availableEditBudgetNanos(int capMs) {
        return -1L;
    }

    /** Records edit time spent on the server thread during the current tick. */
    default void recordEditTimeSpent(long nanos) {}
}

