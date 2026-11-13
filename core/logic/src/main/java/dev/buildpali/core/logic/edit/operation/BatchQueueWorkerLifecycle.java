package dev.buildpali.core.logic.edit.operation;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Manages the worker thread lifecycle and queue polling loop for BatchQueueImpl.
 */
class BatchQueueWorkerLifecycle {

    private static final long IDLE_EXIT_MS = 10_000L;
    private static final Logger LOG = LoggerFactory.getLogger("buildpali-edit");

    private final BlockingQueue<QueuedBatch> queue;
    private final AtomicInteger activeCount;
    private final AtomicInteger maxConcurrent;
    private final Object workerLock;
    private final Consumer<QueuedBatch> batchProcessor;
    private final Runnable shutdownCallback;

    private final AtomicBoolean running = new AtomicBoolean(true);
    private final Object lifecycle = new Object();
    private Thread workerThread;
    private Thread shutdownHook;

    BatchQueueWorkerLifecycle(BlockingQueue<QueuedBatch> queue,
                              AtomicInteger activeCount,
                              AtomicInteger maxConcurrent,
                              Object workerLock,
                              Consumer<QueuedBatch> batchProcessor,
                              Runnable shutdownCallback) {
        this.queue = queue;
        this.activeCount = activeCount;
        this.maxConcurrent = maxConcurrent;
        this.workerLock = workerLock;
        this.batchProcessor = batchProcessor;
        this.shutdownCallback = shutdownCallback;
    }

    void ensureWorker() {
        synchronized (lifecycle) {
            if (!running.get() || workerThread != null) {
                return;
            }
            Thread worker = new Thread(this::processQueue, "BatchQueue-Worker");
            worker.setDaemon(true);
            workerThread = worker;
            Thread hook = new Thread(() -> {
                try {
                    shutdown();
                } catch (Throwable ignored) {}
            });
            try {
                Runtime.getRuntime().addShutdownHook(hook);
                shutdownHook = hook;
            } catch (Throwable ignored) {}   // the JVM is already stopping
            worker.start();
        }
    }

    void workerGone() {
        workerThread = null;
        Thread hook = shutdownHook;
        shutdownHook = null;
        if (hook != null && Thread.currentThread() != hook) {
            try {
                Runtime.getRuntime().removeShutdownHook(hook);
            } catch (Throwable ignored) {}   // the JVM is already stopping
        }
    }

    void shutdown() {
        running.set(false);
        synchronized (lifecycle) {
            Thread worker = workerThread;
            if (worker != null) {
                worker.interrupt();
            }
            workerGone();
        }
        if (shutdownCallback != null) {
            shutdownCallback.run();
        }
    }

    boolean hasWorker() {
        synchronized (lifecycle) {
            return workerThread != null;
        }
    }

    private void processQueue() {
        long idleSince = System.currentTimeMillis();
        while (running.get()) {
            try {
                if (activeCount.get() >= maxConcurrent.get()) {
                    synchronized (workerLock) {
                        try {
                            workerLock.wait(20);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                    idleSince = System.currentTimeMillis();
                    continue;
                }

                QueuedBatch qb = queue.poll(50, TimeUnit.MILLISECONDS);
                if (qb == null) {
                    if (activeCount.get() > 0) {
                        idleSince = System.currentTimeMillis();
                    } else if (System.currentTimeMillis() - idleSince > IDLE_EXIT_MS) {
                        synchronized (lifecycle) {
                            if (queue.isEmpty()) {
                                if (workerThread == Thread.currentThread()) {
                                    workerGone();
                                }
                                return;
                            }
                        }
                    }
                    continue;
                }
                idleSince = System.currentTimeMillis();
                if (qb.batch.isCancelled()) {
                    qb.complete(true, 0, 0, 0);
                    continue;
                }
                batchProcessor.accept(qb);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                LOG.error("Error processing batch", e);
            }
        }
        synchronized (lifecycle) {
            if (workerThread == Thread.currentThread()) {
                workerGone();
            }
        }
    }
}
