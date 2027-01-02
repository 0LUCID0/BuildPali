package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.logic.command.RateEstimator;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PlayerOutput;
import java.util.function.LongSupplier;

/**
 * Coordinates asynchronous job progress, rate-limiting adaptation, actionbar updates, and completion/cancellation lifecycle.
 */
public final class ShapeProgressCoordinator {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private ShapeProgressCoordinator() {}

    /**
     * Every 100 ms while the job runs: its progress on the action bar and the scoreboard, and its ETA.
     * <p>
     * Progress is the blocks the job has put in the world ({@code placed}: its world access counts them, batches and
     * an undo's writes alike). It was the batch queue's count for the player, which an undo never touches (a 19 s undo
     * sat at 0% with a 3 s ETA the whole time) and which started again at 0 whenever the queue ran dry between two of
     * the edit's 50k-block handovers.
     */
    public static ScheduledFuture<?> scheduleSpeedFuture(ScheduledExecutorService sharedScheduler,
                                                          BatchQueue batchQueue,
                                                          LongSupplier placed,
                                                          AtomicBoolean isRunning,
                                                          AtomicBoolean isCancelled,
                                                          AtomicBoolean isPaused,
                                                          AtomicBoolean wasPausedRef,
                                                          RateEstimator jobEstimator,
                                                          int tickBudgetInitial,
                                                          int fallbackBpsInit,
                                                          Scheduler scheduler,
                                                          ServerPlayerEntity player,
                                                          PlayerWorkQueue workQueue,
                                                          String sessionId,
                                                          String jobName,
                                                          AtomicInteger totalBlocksRef) {
        final double[] shownProgress = {0};   // never goes back: a later phase of an edit can raise its total
        final String[] shownText = {""};
        try {
            return sharedScheduler.scheduleAtFixedRate(() -> {
                try {
                    if (!isRunning.get() || isCancelled.get() || Thread.currentThread().isInterrupted()) return;

                    if (isPaused.get()) {
                        batchQueue.setRateLimit(0);
                        if (!wasPausedRef.get()) {
                            wasPausedRef.set(true);
                            // the job monitor shows where it stopped, even when that was before the first report
                            long done = placed.getAsLong();
                            long all = jobTotal(batchQueue, totalBlocksRef.get(), done);
                            if (all > 0) {
                                shownProgress[0] = Math.max(shownProgress[0], Math.min(100.0, done * 100.0 / all));
                                final double pct = shownProgress[0];
                                final int doneNow = (int) Math.min(Integer.MAX_VALUE, done);
                                final int allNow = (int) Math.min(Integer.MAX_VALUE, all);
                                scheduler.runSync(() -> workQueue.updateJobProgress(sessionId, pct, doneNow, allNow));
                            }
                            String pausedAt = String.format("%.0f", shownProgress[0]);
                            scheduler.runSync(() -> PlayerOutput.progress(player,
                                BuildPaliCoreFabricMod.msg("actionbar.paused", "job", jobName, "progress", pausedAt), true));
                        }
                        return;
                    } else if (wasPausedRef.getAndSet(false)) {
                        shownText[0] = "";
                        scheduler.runSync(() -> PlayerOutput.progress(player,
                            BuildPaliCoreFabricMod.msg("actionbar.resumed", "job", jobName), true));
                    }

                    long completed = placed.getAsLong();
                    double bps = jobEstimator.updateAndGet(completed);
                    double desiredBpsNow = RateEstimator.computeDesiredBps(bps, tickBudgetInitial, fallbackBpsInit);
                    try { batchQueue.setRateLimit((int) Math.max(1, Math.round(desiredBpsNow))); } catch (Exception ignored) {}

                    long total = jobTotal(batchQueue, totalBlocksRef.get(), completed);
                    if (total <= 0 || !isRunning.get()) return;
                    shownProgress[0] = Math.max(shownProgress[0], Math.min(100.0, completed * 100.0 / total));
                    final double finalProgress = shownProgress[0];
                    final int finalCompleted = (int) Math.min(Integer.MAX_VALUE, completed);
                    final int finalTotal = (int) Math.min(Integer.MAX_VALUE, total);
                    final String eta = RateEstimator.formatEta(total - completed, bps);
                    final String text = String.format("%.0f", finalProgress) + "|" + finalCompleted + "|" + finalTotal + "|"
                        + RateEstimator.formatRate(bps) + "|" + eta;
                    if (text.equals(shownText[0])) return;   // nothing new to say
                    shownText[0] = text;
                    scheduler.runSync(() -> {
                        workQueue.updateJobProgress(sessionId, finalProgress, finalCompleted, finalTotal);
                        if (isRunning.get()) {
                            PlayerOutput.progressTick(player, sessionId, finalProgress,
                                BuildPaliCoreFabricMod.msg("actionbar.progress",
                                    "job", jobName,
                                    "progress", String.format("%.0f", finalProgress),
                                    "completed", String.valueOf(finalCompleted),
                                    "total", String.valueOf(finalTotal),
                                    "rate", RateEstimator.formatRate(bps))
                                    .append(BuildPaliCoreFabricMod.msg("msg.shape.eta", "eta", eta)));
                        }
                    });
                } catch (Exception ignored) {}
            }, 100, 100, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * How many blocks the job will place: the command's estimate until its edit has handed the queue all it has,
     * then what it handed (a replace writes what matched, not the whole box); never less than it has placed.
     */
    static long jobTotal(BatchQueue batchQueue, long estimate, long placed) {
        long total = estimate;
        if (batchQueue instanceof BatchQueueImpl q) {
            long submitted = q.getBlocksSubmitted();
            total = q.isSubmissionComplete() ? submitted : Math.max(estimate, submitted);
        }
        return Math.max(total, placed);
    }

    public static void handleSuccess(
            ServerCommandSource source,
            ServerPlayerEntity player,
            PlayerWorkQueue workQueue,
            Runnable releaseSlot,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            Scheduler scheduler,
            String jobName,
            AtomicInteger totalBlocksRef,
            long startTime) {
        handleSuccess(source, player, workQueue, releaseSlot, sessionId, isRunning, isCancelled, speedFutureRef,
            scheduler, jobName, totalBlocksRef, startTime, 0L, null, null);
    }

    public static void handleSuccess(
            ServerCommandSource source,
            ServerPlayerEntity player,
            PlayerWorkQueue workQueue,
            Runnable releaseSlot,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            Scheduler scheduler,
            String jobName,
            AtomicInteger totalBlocksRef,
            long startTime,
            long skippedBlocks, Long generatedSeed, Text said) {

        LOGGER.trace("[IDLE] ========== COMPLETION START ==========");
        LOGGER.trace("[IDLE] Job: " + jobName);
        LOGGER.trace("[IDLE] isRunning.set(false)");
        isRunning.set(false);
        cancelSpeedFuture(speedFutureRef);
        workQueue.unregisterCancellationFlag(sessionId);

        if (isCancelled.get()) {
            LOGGER.trace("[IDLE] Job was cancelled");
            scheduler.runSync(() -> {
                workQueue.removeJob(sessionId);
                PlayerOutput.progress(player, BuildPaliCoreFabricMod.msg("job.canceled", "count", "1"), false);
            });
            scheduler.runLater(() -> {
                if (workQueue.getActiveCount() == 0) {
                    PlayerOutput.clearProgress(player, sessionId);
                }
            }, 40);
            LOGGER.trace("[IDLE] Releasing the job's slot (cancelled)");
            releaseSlot.run();
            LOGGER.trace("[IDLE] ========== COMPLETION END (CANCELLED) ==========");
            return;
        }

        int finalTotal = totalBlocksRef.get();
        LOGGER.debug("[IDLE] Total blocks placed: " + finalTotal);
        if (finalTotal > 0) {
            scheduler.runSync(() -> PlayerOutput.progress(player,
                BuildPaliCoreFabricMod.msg("actionbar.complete", "job", jobName,
                    "completed", String.valueOf(finalTotal),
                    "total", String.valueOf(finalTotal)), false));
        }

        scheduler.runSync(() -> {
            try {
                LOGGER.trace("[IDLE] Removing job from work queue: " + sessionId);
                workQueue.removeJob(sessionId);
            } catch (Exception e) {
                LOGGER.warn("Scoreboard error (ignored)", e);
            }
        });

        scheduler.runLater(() -> {
            int activeCount = workQueue.getActiveCount();
            LOGGER.trace("[IDLE] Active jobs remaining: " + activeCount);
            if (activeCount == 0) {
                LOGGER.trace("[IDLE] Clearing action bar - SYSTEM IDLE");
                PlayerOutput.clearProgress(player, sessionId);
            }
        }, 40);

        long elapsedMs = System.currentTimeMillis() - startTime;
        double elapsedSeconds = elapsedMs / 1000.0;
        int totalBlocks = totalBlocksRef.get();
        LOGGER.debug("[IDLE] Elapsed time: " + String.format("%.2f", elapsedSeconds) + "s");

        // every job said "set N": a replace, a walls, an undo (an undo's end read like a set)
        CompassService.flushHeld(player);   // a click made meanwhile first
        String rate = RateEstimator.formatRate(elapsedSeconds > 0.001 ? totalBlocks / elapsedSeconds : totalBlocks) + "/s";
        PlayerOutput.result(source, "job." + jobName,
            said != null ? said : BuildPaliCoreFabricMod.msg("msg.set.complete",
                "job", jobName,
                "count", String.valueOf(totalBlocks),
                "time", String.format("%.2f", elapsedSeconds)).append(generatedSeed == null ? "" : "  seed=" + generatedSeed),
            BuildPaliCoreFabricMod.msg("msg.output.verbose_detail", "detail", rate));
        if (skippedBlocks > 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.protection.skipped_blocks",
                "count", String.valueOf(skippedBlocks)), false);
        }

        LOGGER.trace("[IDLE] Releasing the job's slot");
        releaseSlot.run();
        LOGGER.trace("[IDLE] Slot released - JOB MARKED AS FINISHED");

        int remainingQueued = workQueue.getQueuedCount();
        LOGGER.trace("[IDLE] Queued jobs remaining: " + remainingQueued);
        if (remainingQueued > 0) {
            LOGGER.trace("[IDLE] Processing next queued job");
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.next_from_queue",
                "remaining", String.valueOf(remainingQueued)), false);
        } else {
            LOGGER.trace("[IDLE] ========== COMPLETION END - SYSTEM IDLE ==========");
        }
    }

    public static void handleError(
            ServerCommandSource source,
            ServerPlayerEntity player,
            PlayerWorkQueue workQueue,
            Runnable releaseSlot,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            Scheduler scheduler,
            Throwable ex) {

        LOGGER.trace("[IDLE] ========== ERROR HANDLING START ==========");
        LOGGER.debug("[IDLE] Error: " + ex.getMessage());
        endFailed(source, player, workQueue, releaseSlot, sessionId, isRunning, isCancelled, speedFutureRef, scheduler,
            String.valueOf(ex.getMessage()), BuildPaliCoreFabricMod.msg("msg.error", "message", ex.getMessage()));
        if (!isCancelled.get()) LOGGER.error("Error during command execution (async)", ex);
    }

    /**
     * The engine answered but refused: bad syntax, no selection, an unknown block, a pattern
     * that doesn't parse. The player reads why; before, the job ended as if it had worked.
     */
    public static void handleFailure(
            ServerCommandSource source,
            ServerPlayerEntity player,
            PlayerWorkQueue workQueue,
            Runnable releaseSlot,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            Scheduler scheduler,
            String message) {
        handleFailure(source, player, workQueue, releaseSlot, sessionId, isRunning, isCancelled, speedFutureRef, scheduler,
            BuildPaliCoreFabricMod.msg("msg.error", "message", message));
    }

    /** {@link #handleFailure} with {@code why} as the whole message. */
    static void handleFailure(ServerCommandSource source, ServerPlayerEntity player, PlayerWorkQueue workQueue,
                              Runnable releaseSlot, String sessionId, AtomicBoolean isRunning, AtomicBoolean isCancelled,
                              AtomicReference<ScheduledFuture<?>> speedFutureRef, Scheduler scheduler, Text why) {
        LOGGER.debug("[IDLE] Command refused: " + why.getString());
        endFailed(source, player, workQueue, releaseSlot, sessionId, isRunning, isCancelled, speedFutureRef, scheduler,
            why.getString(), why);
    }

    private static void endFailed(
            ServerCommandSource source,
            ServerPlayerEntity player,
            PlayerWorkQueue workQueue,
            Runnable releaseSlot,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            Scheduler scheduler,
            String message,
            Text shown) {
        // before the job leaves the queue, so whoever waits for the queue to empty has heard why
        if (player != null) EditEvents.refused(player.getUuidAsString(), message);
        isRunning.set(false);
        cancelSpeedFuture(speedFutureRef);
        workQueue.unregisterCancellationFlag(sessionId);

        scheduler.runSync(() -> {
            LOGGER.trace("[IDLE] Removing job from work queue due to error");
            workQueue.removeJob(sessionId);
            int activeCount = workQueue.getActiveCount();
            LOGGER.trace("[IDLE] Active jobs remaining: " + activeCount);
            if (activeCount == 0) {
                LOGGER.trace("[IDLE] Clearing action bar - SYSTEM IDLE (ERROR)");
                PlayerOutput.clearProgress(player, sessionId);
            }
        });

        if (!isCancelled.get()) {
            CompassService.flushHeld(player);
            PlayerOutput.error(source, shown, null);
        }

        LOGGER.trace("[IDLE] Releasing the job's slot (error)");
        releaseSlot.run();
        LOGGER.trace("[IDLE] ========== ERROR HANDLING END - SYSTEM IDLE ==========");
    }

    public static void cancelSpeedFuture(AtomicReference<ScheduledFuture<?>> speedFutureRef) {
        try {
            ScheduledFuture<?> ref = speedFutureRef.getAndSet(null);
            if (ref != null) ref.cancel(true);
        } catch (Exception ignored) {}
    }
}