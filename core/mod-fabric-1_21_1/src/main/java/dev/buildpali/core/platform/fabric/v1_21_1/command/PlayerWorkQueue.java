package dev.buildpali.core.platform.fabric.v1_21_1.command;

import net.minecraft.server.MinecraftServer;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.queue.PlayerJobControlManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.queue.PlayerJobProgressTracker;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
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
import java.util.function.IntSupplier;
import java.util.ArrayList;
import java.util.HashSet;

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

    /**
     * Admission, server-wide. Every waiting job of every player, in the order issued; a job starts when its player
     * has nothing running or waiting before it, the server has a slot, and its footprint overlaps no running job and
     * no job issued before it that still waits. So jobs that may touch the same blocks run one after the other in
     * issue order (the result doesn't depend on how their writes would interleave, and each one's undo is its own),
     * and jobs that can't touch the same blocks run together.
     */
    private static final Object ADMISSION = new Object();
    private static final List<Waiting> WAITING = new ArrayList<>();
    private static final Set<Slot> RUNNING_ALL = ConcurrentHashMap.newKeySet();

    /** A job not started yet: whose, where it may write, what it is and how big (for the job list), and the job. */
    public record Waiting(PlayerWorkQueue queue, JobFootprint footprint, String label, long estimatedBlocks,
                          long issuedAt, Runnable marker, OneEdit edit, Consumer<Slot> job) {}

    /** The edit the jobs this thread issues now belong to, or null: each is its own. */
    private static final ThreadLocal<OneEdit> ISSUING = new ThreadLocal<>();

    /**
     * Several jobs with one undo step. The step is open in the history from the first job's start until the last one has
     * ended or was taken off the queue, so nothing is open while they wait and nothing stays open when they are cancelled.
     */
    public final class OneEdit implements AutoCloseable {
        private final String description;
        /** An edit around this one, which its jobs belong to. */
        private final OneEdit outer = ISSUING.get();
        private boolean issued;
        private boolean open;

        private OneEdit(String description) {
            this.description = description;
            if (outer == null) ISSUING.set(this);
        }

        /** All its jobs are issued. */
        @Override
        public void close() {
            if (outer != null) return;
            ISSUING.remove();
            synchronized (ADMISSION) {
                issued = true;
            }
            endIfDone();
        }

        private PlayerWorkQueue owner() {
            return PlayerWorkQueue.this;
        }

        private void begin() {
            synchronized (ADMISSION) {
                if (open) return;
                open = true;
            }
            HistoryService history = CommandServices.getHistoryService();
            if (history != null) history.startCompound(playerId, description);
        }

        private void endIfDone() {
            synchronized (ADMISSION) {
                if (!open || !issued || running.stream().anyMatch(s -> s.edit == this)
                    || WAITING.stream().anyMatch(w -> w.edit == this && w.queue.waitingQueue.contains(w.marker))) return;
                open = false;
            }
            HistoryService history = CommandServices.getHistoryService();
            if (history != null) history.endCompound(playerId);
        }
    }

    /** Until it is closed, the jobs this thread issues for this player are one edit to undo. */
    public OneEdit oneEdit(String description) {
        return new OneEdit(description);
    }

    // Instance state
    private final String playerId;
    private final AtomicInteger activeJobs = new AtomicInteger(0);
    private final Queue<Runnable> waitingQueue = new ConcurrentLinkedQueue<>();
    private final Set<Slot> running = ConcurrentHashMap.newKeySet();
    /** The edit of the job started last (null: that job is an edit of its own). */
    private volatile OneEdit current;

    private final PlayerJobControlManager controlManager;
    private final PlayerJobProgressTracker progressTracker;

    /**
     * A running job's place in the queue. Every way a job can end calls {@link #release()};
     * only the first call counts, so a job can never free a slot twice (and let the next
     * job overlap it) or be forgotten by an early return.
     */
    public final class Slot {
        private final AtomicBoolean released = new AtomicBoolean(false);
        private final JobFootprint footprint;
        private final String label;
        private final long estimatedBlocks;
        private final OneEdit edit;
        private final long startedAt = System.currentTimeMillis();

        Slot(JobFootprint footprint, String label, long estimatedBlocks, OneEdit edit) {
            this.footprint = footprint;
            this.label = label;
            this.estimatedBlocks = estimatedBlocks;
            this.edit = edit;
        }

        public JobFootprint footprint() { return footprint; }
        public String label() { return label; }
        public long estimatedBlocks() { return estimatedBlocks; }
        public long startedAt() { return startedAt; }
        public String playerId() { return playerId; }

        /** Gives the slot back and starts the player's next job. */
        public void release() {
            if (!released.compareAndSet(false, true)) return;
            running.remove(this);
            RUNNING_ALL.remove(this);
            JobEta.finished(this);
            // biomes the job's $biome patterns noted are painted now, as their own undo step
            PatternBiomes.jobEnded(playerId);
            if (edit != null) edit.endIfDone();   // before the next job starts: that one may be another edit
            finishJob();
        }
    }

    public PlayerWorkQueue(String playerId) {
        this.playerId = playerId;
        this.controlManager = new PlayerJobControlManager(playerId);
        this.progressTracker = new PlayerJobProgressTracker(playerId);
    }

    public String playerId() {
        return playerId;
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

    /** Every player's jobs not started yet, in the order issued. */
    public static List<Waiting> waitingJobs() {
        synchronized (ADMISSION) {
            WAITING.removeIf(w -> !w.queue.waitingQueue.contains(w.marker));
            return List.copyOf(WAITING);
        }
    }

    /** Every player's running jobs. */
    public static List<Slot> runningJobs() {
        return List.copyOf(RUNNING_ALL);
    }

    // ========== Job Control ==========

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
        boolean dropped = dropRestOfEdit();
        int cancelled = controlManager.cancelCurrentJob(running);
        endCurrentIfDone();
        return dropped ? Math.max(1, cancelled) : cancelled;
    }

    public int cancelAllJobs() {
        int cancelled = controlManager.cancelAllJobs(running, waitingQueue);
        endCurrentIfDone();
        return cancelled;
    }

    /**
     * Cancelling or stopping the current job of a repeated line ends the line: its jobs still waiting go with it, also
     * between two of them, when none is running. Returns whether there were any.
     */
    private boolean dropRestOfEdit() {
        boolean dropped = false;
        synchronized (ADMISSION) {
            for (Waiting w : WAITING) {
                if (w.edit != null && w.edit == current) dropped |= waitingQueue.remove(w.marker);
            }
        }
        return dropped;
    }

    /** After jobs were taken off the queue: the edit they belonged to may have no job left that would end it. */
    private void endCurrentIfDone() {
        OneEdit edit = current;
        if (edit != null) edit.endIfDone();
    }

    // ========== Stop (keep changes) ==========

    public StopResult stopCurrentJob() {
        boolean dropped = dropRestOfEdit();
        StopResult stopped = controlManager.stopCurrentJob(running);
        endCurrentIfDone();
        return dropped && stopped.jobsStopped() == 0 ? new StopResult(1, stopped.blocksChanged()) : stopped;
    }

    public StopResult stopAllJobs() {
        StopResult stopped = controlManager.stopAllJobs(running, waitingQueue);
        endCurrentIfDone();
        return stopped;
    }

    public StopResult end(String jobId, boolean keep) {
        return controlManager.end(jobId, keep, running);
    }

    /** This player's jobs running or waiting, without those of the edit this thread is issuing (it is one). */
    public int jobsAhead() {
        OneEdit issuing = ISSUING.get();
        if (issuing == null || issuing.owner() != this) return running.size() + waitingQueue.size();
        long ahead = running.stream().filter(s -> s.edit != issuing).count();
        synchronized (ADMISSION) {
            ahead += WAITING.stream().filter(w -> w.queue == this && w.edit != issuing && waitingQueue.contains(w.marker)).count();
        }
        return (int) ahead;
    }

    // ========== Job Lifecycle ==========

    /**
     * Queues {@code job} behind the player's earlier jobs and starts it when its turn comes.
     * The job receives its {@link Slot} and must {@link Slot#release()} it however it ends;
     * starting it must not block (edit jobs hand their work to another thread).
     */
    public void startJob(Consumer<Slot> job) {
        startJob(JobFootprint.UNKNOWN, "edit", -1, job);
    }

    /**
     * {@link #startJob(Consumer)} for a job whose writes stay in {@code footprint} ({@link JobFootprint#UNKNOWN} if
     * that isn't known: it then waits for every job issued before it, and every later one waits for it).
     * {@code label} and {@code estimatedBlocks} (-1: unknown) are what the job list shows while it waits.
     */
    public void startJob(JobFootprint footprint, String label, long estimatedBlocks, Consumer<Slot> job) {
        OneEdit issuing = ISSUING.get();
        synchronized (ADMISSION) {
            Runnable marker = new Runnable() {   // an object of its own: a lambda without captures is the same one each time
                @Override
                public void run() { }
            };   // its place in the player's queue (cancel/stop clear that queue)
            waitingQueue.offer(marker);
            WAITING.add(new Waiting(this, footprint == null ? JobFootprint.UNKNOWN : footprint, label, estimatedBlocks,
                System.currentTimeMillis(), marker, issuing != null && issuing.owner() == this ? issuing : null, job));
        }
        admit();
        if (serverActiveJobs.get() == 0) {
            dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter.wakeIfIdle();
            dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter.wakeIfIdle();
        }
    }

    /**
     * Runs {@code edit} on the server thread behind the player's earlier jobs, as a job that is over when it returns:
     * at once when none is running or waiting. Its result, 0 when it runs later.
     */
    public int runInTurn(MinecraftServer server, JobFootprint footprint, String label, IntSupplier edit) {
        int[] result = {0};
        // undoing it goes back to the selection of now; without this, to the one of an edit before it
        var selection = UnifiedHistoryService.snapshot(playerId);
        startJob(footprint, label, -1, slot -> {
            Runnable apply = () -> {
                try {
                    UnifiedHistoryService.jobStarting(playerId, selection);
                    result[0] = edit.getAsInt();
                } finally {
                    slot.release();
                }
            };
            Runnable run = () -> {
                var ready = EntityHistory.whenSettled(playerId);
                if (ready.isDone()) {
                    apply.run();
                    return;
                }
                ready.whenComplete((ignored, failure) -> {
                    if (failure != null) {
                        slot.release();
                        return;
                    }
                    try {
                        apply.run();
                    } catch (RuntimeException ex) {
                        BuildPaliCoreFabricMod.LOGGER.error("Entity edit failed after loading history chunks", ex);
                    }
                });
            };
            if (server.isOnThread()) run.run();
            else server.execute(run);
        });
        return result[0];
    }

    /** Starts every waiting job that may start now (see {@link #ADMISSION}); the jobs run outside the lock. */
    private static void admit() {
        List<Runnable> toStart = new ArrayList<>();
        synchronized (ADMISSION) {
            WAITING.removeIf(w -> !w.queue.waitingQueue.contains(w.marker));   // cancelled or stopped
            List<JobFootprint> earlier = new ArrayList<>();
            Set<PlayerWorkQueue> playerHasEarlier = new HashSet<>();
            for (var it = WAITING.iterator(); it.hasNext(); ) {
                Waiting w = it.next();
                boolean blocked = playerHasEarlier.contains(w.queue)
                    || w.queue.activeJobs.get() >= MAX_CONCURRENT_JOBS_PER_PLAYER
                    || serverActiveJobs.get() >= MAX_CONCURRENT_JOBS_SERVER
                    || earlier.stream().anyMatch(w.footprint::overlaps)
                    || RUNNING_ALL.stream().anyMatch(s -> w.footprint.overlaps(s.footprint));
                if (blocked) {
                    earlier.add(w.footprint);
                    playerHasEarlier.add(w.queue);
                    continue;
                }
                it.remove();
                w.queue.waitingQueue.remove(w.marker);
                w.queue.activeJobs.incrementAndGet();
                serverActiveJobs.incrementAndGet();
                Slot slot = w.queue.new Slot(w.footprint, w.label, w.estimatedBlocks, w.edit);
                w.queue.running.add(slot);
                w.queue.current = w.edit;
                RUNNING_ALL.add(slot);   // now, so later jobs in this pass see it
                String pid = w.queue.playerId;
                toStart.add(() -> {
                    PatternBiomes.jobStarted(pid);
                    if (w.edit != null) w.edit.begin();
                    w.job.accept(slot);
                });
            }
        }
        for (Runnable r : toStart) r.run();
    }

    /** Only through {@link Slot#release()}. */
    private void finishJob() {
        synchronized (ADMISSION) {
            activeJobs.updateAndGet(v -> v > 0 ? v - 1 : 0);
            serverActiveJobs.updateAndGet(v -> v > 0 ? v - 1 : 0);
        }
        admit();
        if (serverActiveJobs.get() == 0) {
            dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter.wakeIfIdle();
            dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter.wakeIfIdle();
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

    /** Nothing of this player's runs or waits: an edit issued now starts at once. */
    public boolean isIdle() {
        return activeJobs.get() == 0 && waitingQueue.isEmpty();
    }

    public int getActiveCount() {
        return activeJobs.get();
    }

    public int getQueuedCount() {
        return waitingQueue.size();
    }

    // ========== One job, by number ==========

    /** A running job as /bp system job list shows it; {@code number} is what the by-id job commands take. */
    public record JobView(int number, String id, String name, double progress, int completed, int total, boolean paused,
                          long elapsedMs) {}

    /** The player's running jobs, oldest first, numbered from 1. */
    public List<JobView> jobs() {
        return progressTracker.buildJobViews(controlManager::isJobPaused);
    }

    // ========== Inner Classes ==========

    public record StopResult(int jobsStopped, int blocksChanged) {}
}
