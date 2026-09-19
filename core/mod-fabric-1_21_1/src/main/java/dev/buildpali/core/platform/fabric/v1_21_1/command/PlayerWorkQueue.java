package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBiomes;

/**
 * Manages work queue for a player's concurrent jobs.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public class PlayerWorkQueue {
    private static final Logger LOGGER = Logger.getLogger(PlayerWorkQueue.class.getName());

    /**
     * One job at a time per player, run in the order issued — as WorldEdit applies commands.
     * With three at once, overlapping edits interleaved (a big set finishing after a small
     * one issued later overwrote it) and history recorded them in completion order.
     */
    public static final int MAX_CONCURRENT_JOBS_PER_PLAYER = 1;
    public static final int MAX_CONCURRENT_JOBS_SERVER = 10;

    /** A cancelled or stopped job that hasn't ended after this long gives its slot back anyway. */
    private static final long FORCE_RELEASE_MS = 15_000L;

    // Global state
    private static final Map<String, PlayerWorkQueue> playerQueues = new ConcurrentHashMap<>();
    private static final AtomicInteger serverActiveJobs = new AtomicInteger(0);
    private static final Queue<Runnable> serverWaitingQueue = new ConcurrentLinkedQueue<>();

    private static final String[] PROGRESS_BARS = new String[11];
    static {
        for (int filled = 0; filled <= 10; filled++) {
            StringBuilder b = new StringBuilder("§a");
            for (int i = 0; i < 10; i++) {
                if (i == filled) b.append("§7");
                b.append('|');
            }
            PROGRESS_BARS[filled] = b.toString();
        }
    }

    // Instance state
    private final String playerId;
    private final AtomicInteger activeJobs = new AtomicInteger(0);
    private final Queue<Runnable> waitingQueue = new ConcurrentLinkedQueue<>();
    private final Map<String, JobProgress> activeJobProgress = new ConcurrentHashMap<>();
    // Consolidated job records (contains cancel/pause flags and optional BatchQueue)
    private final Map<String, JobRecord> jobRecords = new ConcurrentHashMap<>();
    /** Slots of the jobs running now. */
    private final java.util.Set<Slot> running = ConcurrentHashMap.newKeySet();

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
        jobRecords.compute(jobId, (k, r) -> {
            if (r == null) r = new JobRecord();
            r.cancel = flag;
            return r;
        });
    }

    public void registerPauseFlag(String jobId, AtomicBoolean flag) {
        jobRecords.compute(jobId, (k, r) -> {
            if (r == null) r = new JobRecord();
            r.pause = flag;
            return r;
        });
    }

    public void registerBatchQueue(String jobId, BatchQueue batchQueue) {
        jobRecords.compute(jobId, (k, r) -> {
            if (r == null) r = new JobRecord();
            r.bq = batchQueue;
            return r;
        });
    }

    public void unregisterCancellationFlag(String jobId) {
        jobRecords.remove(jobId);
    }

    // ========== Pause/Resume ==========

    public int pauseCurrentJob() {
        for (JobRecord r : jobRecords.values()) {
            if (r.pause != null && !r.pause.get()) {
                r.pause.set(true);
                return 1;
            }
        }
        return 0;
    }

    public int pauseAllJobs() {
        int paused = 0;
        for (JobRecord r : jobRecords.values()) {
            if (r.pause != null && !r.pause.get()) { r.pause.set(true); paused++; }
        }
        return paused;
    }

    public int resumeCurrentJob() {
        for (JobRecord r : jobRecords.values()) {
            if (r.pause != null && r.pause.get()) { r.pause.set(false); return 1; }
        }
        return 0;
    }

    public int resumeAllJobs() {
        int resumed = 0;
        for (JobRecord r : jobRecords.values()) { if (r.pause != null && r.pause.get()) { r.pause.set(false); resumed++; } }
        return resumed;
    }

    // ========== Cancel ==========

    public int cancelCurrentJob() {
        forceReleaseLater();
        for (Map.Entry<String, JobRecord> entry : jobRecords.entrySet()) {
            String jobId = entry.getKey();
            JobRecord r = entry.getValue();
            if (r.cancel != null) r.cancel.set(true);
            if (r.bq != null) r.bq.cancelAllForSource(jobId);
            return 1;
        }
        return 0;
    }

    public int cancelAllJobs() {
        forceReleaseLater();
        int cancelled = 0;
        for (Map.Entry<String, JobRecord> entry : jobRecords.entrySet()) {
            String jobId = entry.getKey();
            JobRecord r = entry.getValue();
            if (r.cancel != null) r.cancel.set(true);
            if (r.bq != null) r.bq.cancelAllForSource(jobId);
            cancelled++;
        }
        int queuedCount = waitingQueue.size();
        waitingQueue.clear();
        cancelled += queuedCount;
        return cancelled;
    }

    // ========== Stop (keep changes) ==========

    public StopResult stopCurrentJob() {
        forceReleaseLater();
        for (Map.Entry<String, JobRecord> entry : jobRecords.entrySet()) {
            String jobId = entry.getKey();
            JobRecord r = entry.getValue();
            if (r.cancel != null) r.cancel.set(true);
            int blocksChanged = 0;
            if (r.bq != null) {
                r.bq.stopAllForSource(jobId);
                if (r.bq instanceof HistoryAwareBatchQueue) {
                    blocksChanged = ((HistoryAwareBatchQueue) r.bq).getLastStoppedBlockCount(jobId);
                }
            }
            return new StopResult(1, blocksChanged);
        }
        return new StopResult(0, 0);
    }

    public StopResult stopAllJobs() {
        forceReleaseLater();
        int stopped = 0;
        int totalBlocksChanged = 0;
        for (Map.Entry<String, JobRecord> entry : jobRecords.entrySet()) {
            String jobId = entry.getKey();
            JobRecord r = entry.getValue();
            if (r.cancel != null) r.cancel.set(true);
            if (r.bq != null) {
                r.bq.stopAllForSource(jobId);
                if (r.bq instanceof HistoryAwareBatchQueue) {
                    totalBlocksChanged += ((HistoryAwareBatchQueue) r.bq).getLastStoppedBlockCount(jobId);
                }
            }
            stopped++;
        }
        int queuedCount = waitingQueue.size();
        waitingQueue.clear();
        stopped += queuedCount;
        return new StopResult(stopped, totalBlocksChanged);
    }

    // ========== Job Lifecycle ==========

    /**
     * Queues {@code job} behind the player's earlier jobs and starts it when its turn comes.
     * The job receives its {@link Slot} and must {@link Slot#release()} it however it ends;
     * starting it must not block (edit jobs hand their work to another thread).
     */
    public void startJob(java.util.function.Consumer<Slot> job) {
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

    /**
     * After a cancel or stop, a job that still hasn't ended (its edit never completes) would
     * hold the player's only slot forever and queue every later edit behind it; give the slot
     * back after {@link #FORCE_RELEASE_MS}. A job that ends normally meanwhile has already
     * released it, which makes this a no-op.
     */
    private void forceReleaseLater() {
        java.util.Set<Slot> stuck = java.util.Set.copyOf(running);
        var scheduler = CommandServices.getSharedScheduler();
        if (stuck.isEmpty() || scheduler == null) return;
        scheduler.schedule(() -> {
            for (Slot slot : stuck) {
                if (running.contains(slot)) {
                    LOGGER.warning("Job for " + playerId + " did not end after cancel/stop; releasing its slot");
                    slot.release();
                }
            }
        }, FORCE_RELEASE_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    // ========== Progress Tracking ==========

    /**
     * Jobs whose end came before their registration. A job registers through a server task queued as it starts, which a
     * busy server runs up to 3 ticks later; an edit's batches run at a tick's end, outside the task queue, so a quick
     * job could end (and remove itself) first, and the late registration left a "set 0% (0/0)" job listed for good.
     */
    private final java.util.Set<String> endedBeforeRegistered = ConcurrentHashMap.newKeySet();

    public void registerJob(String jobId, String jobName) {
        if (endedBeforeRegistered.remove(jobId)) return;   // it has already ended
        activeJobProgress.put(jobId, new JobProgress(jobName));
        try {
            var progressDisplay = BuildPaliCoreFabricMod.getProgressDisplay();
            if (progressDisplay != null) {
                progressDisplay.updateJob(playerId, jobId, 0, 0, 0);
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Error registering job on scoreboard: " + e.getMessage(), e);
        }
    }

    public void updateJobProgress(String jobId, double progress, int completed, int total) {
        JobProgress jp = activeJobProgress.get(jobId);
        if (jp == null) return;   // not registered yet, or ended: an update then would list it again
        jp.progress = progress;
        jp.completed = completed;
        jp.total = total;
        try {
            var progressDisplay = BuildPaliCoreFabricMod.getProgressDisplay();
            if (progressDisplay != null) {
                progressDisplay.updateJob(playerId, jobId, progress, completed, total);
            }
        } catch (Exception ignored) {}
    }

    public void removeJob(String jobId) {
        if (activeJobProgress.remove(jobId) == null) {
            if (endedBeforeRegistered.size() > 256) endedBeforeRegistered.clear();   // ids of jobs that never registered
            endedBeforeRegistered.add(jobId);
        }
        try {
            var progressDisplay = BuildPaliCoreFabricMod.getProgressDisplay();
            if (progressDisplay != null) {
                progressDisplay.removeJob(playerId, jobId);
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Error removing job from scoreboard: " + e.getMessage(), e);
        }
    }

    public String getMultiLineProgress() {
        if (activeJobProgress.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        int index = 1;
        for (Map.Entry<String, JobProgress> entry : activeJobProgress.entrySet()) {
            JobProgress jp = entry.getValue();
            if (index > 1) sb.append('\n');

            int filled = Math.max(0, Math.min(10, (int) (10 * jp.progress / 100)));
            String bar = PROGRESS_BARS[filled];

            sb.append("§e").append(index).append(". §r").append(jp.jobName).append(' ').append(bar)
              .append(" §f").append((int) jp.progress).append("% §7(").append(jp.completed).append('/').append(jp.total).append(')');
            index++;
        }
        return sb.toString();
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
    public java.util.List<JobView> jobs() {
        java.util.List<Map.Entry<String, JobProgress>> entries = new java.util.ArrayList<>(activeJobProgress.entrySet());
        entries.sort(java.util.Comparator.comparingLong(e -> e.getValue().started));
        java.util.List<JobView> out = new java.util.ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            Map.Entry<String, JobProgress> e = entries.get(i);
            JobProgress jp = e.getValue();
            JobRecord r = jobRecords.get(e.getKey());
            out.add(new JobView(i + 1, e.getKey(), jp.jobName, jp.progress, jp.completed, jp.total,
                r != null && r.pause != null && r.pause.get(), (System.nanoTime() - jp.started) / 1_000_000L));
        }
        return out;
    }

    /** Pauses or resumes the running job {@code jobId}; false if it isn't running, or already is so. */
    public boolean setPaused(String jobId, boolean paused) {
        JobRecord r = jobRecords.get(jobId);
        if (r == null || r.pause == null || r.pause.get() == paused) return false;
        r.pause.set(paused);
        return true;
    }

    /** Ends the running job {@code jobId}: {@code keep} stops it with what it has done, else cancels it. */
    public StopResult end(String jobId, boolean keep) {
        JobRecord r = jobRecords.get(jobId);
        if (r == null) return new StopResult(0, 0);
        forceReleaseLater();
        if (r.cancel != null) r.cancel.set(true);
        int blocksChanged = 0;
        if (r.bq != null) {
            if (keep) {
                r.bq.stopAllForSource(jobId);
                if (r.bq instanceof HistoryAwareBatchQueue h) blocksChanged = h.getLastStoppedBlockCount(jobId);
            } else {
                r.bq.cancelAllForSource(jobId);
            }
        }
        return new StopResult(1, blocksChanged);
    }

    // ========== Inner Classes ==========

    public record StopResult(int jobsStopped, int blocksChanged) {}

    private static class JobProgress {
         final String jobName;
         final long started = System.nanoTime();
         double progress;
         int completed;
         int total;

         JobProgress(String jobName) {
             this.jobName = jobName;
         }
     }

    // Small holder to consolidate job related flags and batch queue reference
    private static class JobRecord {
        AtomicBoolean cancel;
        AtomicBoolean pause;
        BatchQueue bq;
        JobRecord() {}
    }
 }
