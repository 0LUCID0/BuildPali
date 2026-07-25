package dev.buildpali.core.platform.fabric.v1_21_1.concurrency;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;


import dev.buildpali.api.concurrency.Scheduler;
import net.minecraft.server.MinecraftServer;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fabric implementation of Scheduler.
 * Bridges between thread pools and Minecraft's main thread.
 */
public class FabricScheduler implements Scheduler {

    private final MinecraftServer server;
    private final ForkJoinPool cpuExecutor;

    // Scheduled executor for delayed tasks (more reliable than tick events)
    private static final ScheduledExecutorService delayedExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "FabricScheduler-Delayed");
        t.setDaemon(true);
        return t;
    });

    // Tick counter for getCurrentTick()
    private static final AtomicInteger currentTick = new AtomicInteger(0);
    private static volatile boolean tickHandlerRegistered = false;
    private static final Object registrationLock = new Object();

    // One tick = 50ms (20 TPS)
    private static final long TICK_MS = 50;

    public FabricScheduler(MinecraftServer server) {
        this.server = Objects.requireNonNull(server, "server cannot be null");
        this.cpuExecutor = ForkJoinPool.commonPool();
        registerTickHandler();
    }

    /**
     * Reset state for server restart
     */
    public static void reset() {
        synchronized (registrationLock) {
            currentTick.set(0);
            tickHandlerRegistered = false;
        }
    }

    private void registerTickHandler() {
        synchronized (registrationLock) {
            if (tickHandlerRegistered) {
                return;
            }
            tickHandlerRegistered = true;

            // Register tick event just to track tick count
            ServerTickEvents.END_SERVER_TICK.register(s -> {
                currentTick.incrementAndGet();
            });
        }
    }

    @Override
    public CompletableFuture<Void> runAsync(Runnable task) {
        return CompletableFuture.runAsync(task, cpuExecutor);
    }

    @Override
    public CompletableFuture<Void> runSync(Runnable task) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        server.execute(() -> {
            try {
                task.run();
                future.complete(null);
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future;
    }

    @Override
    public CompletableFuture<Void> runLater(Runnable task, int delayTicks) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        if (delayTicks <= 0) {
            // Run immediately on main thread
            server.execute(() -> {
                try {
                    task.run();
                    future.complete(null);
                } catch (Throwable t) {
                    future.completeExceptionally(t);
                }
            });
        } else {
            // Schedule with time-based delay, then execute on main thread
            long delayMs = delayTicks * TICK_MS;
            delayedExecutor.schedule(() -> {
                server.execute(() -> {
                    try {
                        task.run();
                        future.complete(null);
                    } catch (Throwable t) {
                        System.err.println("[FabricScheduler] Error executing delayed task: " + t.getMessage());
                        t.printStackTrace();
                        future.completeExceptionally(t);
                    }
                });
            }, delayMs, TimeUnit.MILLISECONDS);
        }

        return future;
    }

    @Override
    public void runRepeating(Runnable task, int intervalTicks) {
        long intervalMs = intervalTicks * TICK_MS;
        delayedExecutor.scheduleAtFixedRate(() -> {
            server.execute(task);
        }, intervalMs, intervalMs, TimeUnit.MILLISECONDS);
    }

    @Override
    public int getCurrentTick() {
        return currentTick.get();
    }
}
