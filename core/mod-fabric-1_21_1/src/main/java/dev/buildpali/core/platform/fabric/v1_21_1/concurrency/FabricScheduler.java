package dev.buildpali.core.platform.fabric.v1_21_1.concurrency;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;


import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.core.logic.edit.operation.TickBudgetTracker;
import net.minecraft.server.MinecraftServer;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs core tasks on a CPU worker pool or on the server thread, now, after a delay, at tick end or repeating.
 * Bridges between thread pools and Minecraft's main thread.
 */
public class FabricScheduler implements Scheduler {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-scheduler");

    private final MinecraftServer server;
    private final ForkJoinPool cpuExecutor;

    // Scheduled executor for delayed tasks (more reliable than tick events)
    private static final ScheduledExecutorService delayedExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "FabricScheduler-Delayed");
        t.setDaemon(true);
        return t;
    });

    // Tick counter and remaining-tick-time edit budget tracker
    private static final AtomicInteger currentTick = new AtomicInteger(0);
    private static final TickBudgetTracker TICK_BUDGET = new TickBudgetTracker();
    private static volatile MinecraftServer activeServer;
    private static volatile boolean tickHandlerRegistered = false;
    private static final Object registrationLock = new Object();
    private static final Set<ScheduledFuture<?>> SCHEDULED_FUTURES = ConcurrentHashMap.newKeySet();

    // One tick = 50ms (20 TPS)
    private static final long TICK_MS = 50;

    public FabricScheduler(MinecraftServer server) {
        this.server = Objects.requireNonNull(server, "server cannot be null");
        this.cpuExecutor = ForkJoinPool.commonPool();
        registerTickHandler();
    }

    /**
     * Reset per-server state for server restart without re-registering Fabric global tick callbacks.
     */
    public static void reset() {
        synchronized (registrationLock) {
            currentTick.set(0);
            TICK_BUDGET.reset();
            activeServer = null;
            cancelScheduledFutures();
        }
    }

    private static void cancelScheduledFutures() {
        for (ScheduledFuture<?> f : SCHEDULED_FUTURES) {
            f.cancel(false);
        }
        SCHEDULED_FUTURES.clear();
    }

    private void registerTickHandler() {
        synchronized (registrationLock) {
            if (tickHandlerRegistered) {
                return;
            }
            tickHandlerRegistered = true;

            ServerTickEvents.START_SERVER_TICK.register(s -> {
                activeServer = s;
                TICK_BUDGET.onTickStart(System.nanoTime());
            });
            // the tick count, and the tasks due at this tick's end
            ServerTickEvents.END_SERVER_TICK.register(s -> {
                currentTick.incrementAndGet();
                // only those already queued: a task queueing another runs it next tick
                for (int n = TICK_END.size(); n > 0; n--) {
                    Runnable r = TICK_END.poll();
                    if (r == null) break;
                    r.run();
                }
            });
            // a stopped server's are dropped, not run in the next one
            net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
                TICK_END.clear();
                TICK_BUDGET.reset();
                activeServer = null;
                cancelScheduledFutures();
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
            final ScheduledFuture<?>[] holder = new ScheduledFuture<?>[1];
            holder[0] = delayedExecutor.schedule(() -> {
                if (holder[0] != null) SCHEDULED_FUTURES.remove(holder[0]);
                if (!server.isRunning()) {
                    future.cancel(false);
                    return;
                }
                server.execute(() -> {
                    if (!server.isRunning()) {
                        future.cancel(false);
                        return;
                    }
                    try {
                        task.run();
                        future.complete(null);
                    } catch (Throwable t) {
                        LOG.error("A delayed task failed", t);
                        future.completeExceptionally(t);
                    }
                });
            }, delayMs, TimeUnit.MILLISECONDS);
            SCHEDULED_FUTURES.add(holder[0]);
        }

        return future;
    }

    /**
     * Tasks run at the end of the tick they were queued in (see {@link #runAtTickEnd}). server.execute() lets a task
     * queued in a busy tick wait 3 ticks (MinecraftServer.canExecute): an edit handed the server one batch per task
     * moved at that pace, a few batches every 3 ticks, with the server thread mostly idle for it.
     */
    private static final ConcurrentLinkedQueue<Runnable> TICK_END = new ConcurrentLinkedQueue<>();

    @Override
    public CompletableFuture<Void> runAtTickEnd(Runnable task) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        TICK_END.add(() -> {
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
    public void runRepeating(Runnable task, int intervalTicks) {
        long intervalMs = Math.max(1L, intervalTicks) * TICK_MS;
        final ScheduledFuture<?>[] holder = new ScheduledFuture<?>[1];
        holder[0] = delayedExecutor.scheduleAtFixedRate(() -> {
            if (!server.isRunning()) {
                if (holder[0] != null) {
                    holder[0].cancel(false);
                    SCHEDULED_FUTURES.remove(holder[0]);
                }
                return;
            }
            server.execute(() -> {
                if (server.isRunning()) {
                    task.run();
                }
            });
        }, intervalMs, intervalMs, TimeUnit.MILLISECONDS);
        SCHEDULED_FUTURES.add(holder[0]);
    }

    @Override
    public int getCurrentTick() {
        return currentTick.get();
    }

    public static long currentAvailableEditBudgetNanos(int capMs) {
        MinecraftServer s = activeServer;
        int pendingTasks = s != null ? s.getTaskCount() : 0;
        boolean integrated = s != null && !s.isDedicated();
        return TICK_BUDGET.availableBudgetNanos(System.nanoTime(), capMs, pendingTasks, integrated);
    }

    public static void recordCurrentEditTimeSpent(long nanos) {
        TICK_BUDGET.recordEditSpent(nanos);
    }

    @Override
    public long availableEditBudgetNanos(int capMs) {
        return currentAvailableEditBudgetNanos(capMs);
    }

    @Override
    public void recordEditTimeSpent(long nanos) {
        recordCurrentEditTimeSpent(nanos);
    }
}
