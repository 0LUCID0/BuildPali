package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.queue.PlayerJobControlManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.queue.PlayerJobProgressTracker;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBiomes;

import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Manages work queue for a player's concurrent jobs.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public class PlayerWorkQueue {

    /**
     * One job at a time per player, run in the order issued — as WorldEdit applies commands.
     * With three at once, overlapping edits interleaved (a big set finishing after a small
     * one issued later overwrote it) and history recorded them in completion order.
     */
    public static final int MAX_CONCURRENT_JOBS_PER_PLAYER = 1;
    public static final int MAX_CONCURRENT_JOBS_SERVER = 10;

    // Global state
    private static final Map<String, PlayerWorkQueue> playerQueues = new ConcurrentHashMap<>();
    private static final AtomicInteger serverActiveJobs = new AtomicInteger(0);
    private static final Queue<Runnable> serverWaitingQueue = new ConcurrentLinkedQueue<>();

    // Instance state
    private final String playerId;
    private final AtomicInteger activeJobs = new AtomicInteger(0);
    private final Queue<Runnable> waitingQueue = new ConcurrentLinkedQueue<>();
    private final Set<Slot> running = ConcurrentHashMap.newKeySet();

    private final PlayerJobControlManager controlManager;
    private final PlayerJobProgressTracker progressTracker;

    /**
     * A running job's place in the queue. Every way a job can end calls {@link #release()};
     * only the first call counts, so a job can never free a slot twice (and let the next
     * job overlap it) or be forgotten by an early return.
     */
    public final class Slot {
        private final AtomicBoolean released = new AtomicBoolean(false);

        /** Gives the slot back and starts the player's next job. */
        public void release() {
            if (!released.compareAndSet(false, true)) return;
            running.remove(this);
            // biomes the job's $biome patterns noted are painted now, as their own undo step
            PatternBiomes.jobEnded(playerId);
            finishJob();
        }
    }

    public PlayerWorkQueue(String playerId) {
        this.playerId = playerId;
        this.controlManager = new PlayerJobControlManager(playerId);
        this.progressTracker = new PlayerJobProgressTracker(playerId);
    }

    // ========== Static Factory Methods ==========

    public static PlayerWorkQueue getOrCreate(String playerId) {
        return playerQueues.computeIfAbsent(playerId, PlayerWorkQueue::new);
    }

    public static PlayerWorkQueue get(String playerId) {
        return playerQueues.get(playerId);
    }

    public static AtomicInteger getServerActiveJobs() {
        return serverActiveJobs;
    }

    public static Queue<Runnable> getServerWaitingQueue() {
        return serverWaitingQueue;
    }

    // ========== Job Control ==========

    public boolean canStartJob() {
        return activeJobs.get() < MAX_CONCURRENT_JOBS_PER_PLAYER
            && serverActiveJobs.get() < MAX_CONCURRENT_JOBS_SERVER;
    }

    public void registerCancellationFlag(String jobId, AtomicBoolean flag) {
        controlManager.registerCancellationFlag(jobId, flag);
    }

    public void registerPauseFlag(String jobId, AtomicBoolean flag) {
        controlManager.registerPauseFlag(jobId, flag);
    }

    public void registerBatchQueue(String jobId, BatchQueue batchQueue) {
        controlManager.registerBatchQueue(jobId, batchQueue);
    }

    public void unregisterCancellationFlag(String jobId) {
        controlManager.unregisterCancellationFlag(jobId);
    }

    // ========== Pause/Resume ==========

    public int pauseCurrentJob() {
        return controlManager.pauseCurrentJob();
    }

    public int pauseAllJobs() {
        return controlManager.pauseAllJobs();
    }

    public int resumeCurrentJob() {
        return controlManager.resumeCurrentJob();
    }

    public int resumeAllJobs() {
        return controlManager.resumeAllJobs();
    }

    public boolean setPaused(String jobId, boolean paused) {
        return controlManager.setPaused(jobId, paused);
    }

    // ========== Cancel ==========

    public int cancelCurrentJob() {
        return controlManager.cancelCurrentJob(running);
    }

    public int cancelAllJobs() {
        return controlManager.cancelAllJobs(running, waitingQueue);
    }

    // ========== Stop (keep changes) ==========

    public StopResult stopCurrentJob() {
        return controlManager.stopCurrentJob(running);
    }

    public StopResult stopAllJobs() {
        return controlManager.stopAllJobs(running, waitingQueue);
    }

    public StopResult end(String jobId, boolean keep) {
        return controlManager.end(jobId, keep, running);
    }

    // ========== Job Lifecycle ==========

    /**
     * Queues {@code job} behind the player's earlier jobs and starts it when its turn comes.
     * The job receives its {@link Slot} and must {@link Slot#release()} it however it ends;
     * starting it must not block (edit jobs hand their work to another thread).
     */
    public void startJob(Consumer<Slot> job) {
        synchronized (this) {
            waitingQueue.offer(() -> {
                Slot slot = new Slot();
                running.add(slot);
                PatternBiomes.jobStarted(playerId);
                job.accept(slot);
            });
            // in case the server-wide limit is what holds it back
            serverWaitingQueue.offer(this::tryStartNext);
            tryStartNextLocked();
        }
    }

    /** Starts the next waiting job if the player's slot and the server allow it. */
    private void tryStartNext() {
        synchronized (this) {
            tryStartNextLocked();
        }
    }

    private void tryStartNextLocked() {
        if (!canStartJob()) return;
        Runnable next = waitingQueue.poll();
        if (next == null) return;
        activeJobs.incrementAndGet();
        serverActiveJobs.incrementAndGet();
        next.run();
    }

    /** Only through {@link Slot#release()}. */
    private void finishJob() {
        synchronized (this) {
            activeJobs.updateAndGet(v -> v > 0 ? v - 1 : 0);
            serverActiveJobs.updateAndGet(v -> v > 0 ? v - 1 : 0);
            tryStartNextLocked();
        }
        processServerQueue();   // outside this lock: it takes other players' queues
    }

    private static void processServerQueue() {
        while (serverActiveJobs.get() < MAX_CONCURRENT_JOBS_SERVER) {
            Runnable nextJob = serverWaitingQueue.poll();
            if (nextJob == null) break;
            nextJob.run();
        }
    }

    // ========== Progress Tracking ==========

    public void registerJob(String jobId, String jobName) {
        progressTracker.registerJob(jobId, jobName);
    }

    public void updateJobProgress(String jobId, double progress, int completed, int total) {
        progressTracker.updateJobProgress(jobId, progress, completed, total);
    }

    public void removeJob(String jobId) {
        progressTracker.removeJob(jobId);
    }

    public String getMultiLineProgress() {
        return progressTracker.getMultiLineProgress();
    }

    public int getActiveCount() {
        return activeJobs.get();
    }

    public int getQueuedCount() {
        return waitingQueue.size();
    }

    // ========== One job, by number ==========

    /** A running job as /bp sys job list shows it; {@code number} is what the by-id job commands take. */
    public record JobView(int number, String id, String name, double progress, int completed, int total, boolean paused,
                          long elapsedMs) {}

    /** The player's running jobs, oldest first, numbered from 1. */
    public List<JobView> jobs() {
        return progressTracker.buildJobViews(controlManager::isJobPaused);
    }

    // ========== Inner Classes ==========

    public record StopResult(int jobsStopped, int blocksChanged) {}
}
