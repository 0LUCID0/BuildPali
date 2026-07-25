package dev.buildpali.core.logic.concurrency;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import dev.buildpali.api.math.MathUtil;


/**
 * Smart ThreadPool manager used by logic tasks.
 * Singleton.
 */
public final class ThreadManager {
    private static final Logger LOGGER = Logger.getLogger(ThreadManager.class.getName());

    private static final ThreadManager INSTANCE = new ThreadManager();

    private volatile ForkJoinPool pool;
    private volatile int currentThreads;

    private ThreadManager() {
        int hardware = Runtime.getRuntime().availableProcessors();
        int initThreads = Math.max(1, hardware - 2);
        this.currentThreads = initThreads;
        this.pool = new ForkJoinPool(this.currentThreads);
        LOGGER.log(Level.INFO, "ThreadManager initialized with {0} threads (hardware={1})", new Object[]{this.currentThreads, hardware});
    }

    public static ThreadManager getInstance() {
        return INSTANCE;
    }

    /**
     * Returns the number of active threads allocated to the pool.
     */
    public int getCurrentThreads() {
        return currentThreads;
    }

    /**
     * Submit a Runnable task to the managed pool.
     */
    public void submit(Runnable task) {
        if (task == null) return;
        ForkJoinPool p = this.pool;
        if (p == null) {
            // fallback to common pool
            ForkJoinPool.commonPool().execute(task);
            return;
        }
        p.execute(task);
    }

    /**
     * Resize the pool to a new size. Gracefully shuts down the old pool and creates a new one.
     * This method blocks briefly while waiting for the old pool to terminate (best-effort).
     */
    public synchronized void resizePool(int newSize) {
        if (newSize <= 0) throw new IllegalArgumentException("newSize must be >= 1");
        int hardware = Runtime.getRuntime().availableProcessors();
        int clamped = MathUtil.clamp(newSize, 1, hardware);
        if (clamped == this.currentThreads) {
            LOGGER.log(Level.INFO, "Requested thread count {0} equals current threads; no-op", clamped);
            return;
        }

        ForkJoinPool old = this.pool;
        LOGGER.log(Level.INFO, "Resizing ThreadManager pool: {0} -> {1}", new Object[]{this.currentThreads, clamped});
        // create new pool first to reduce downtime
        ForkJoinPool createdPool = new ForkJoinPool(clamped);
        this.pool = createdPool;
        this.currentThreads = clamped;

        // shutdown old pool gracefully
        if (old != null) {
            try {
                old.shutdown();
                boolean terminated = old.awaitTermination(5, TimeUnit.SECONDS);
                if (!terminated) {
                    // force shutdown
                    try {
                        old.shutdownNow();
                    } catch (Throwable ignored) {}
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                try { old.shutdownNow(); } catch (Throwable ignored) {}
            } catch (Throwable t) {
                LOGGER.log(Level.WARNING, "Error while shutting down old pool: {0}", t.getMessage());
            }
        }

        LOGGER.log(Level.INFO, "ThreadManager pool resized to {0} threads", clamped);
    }
}
