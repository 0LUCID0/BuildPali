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

/**
 * Manages work queue for a player's concurrent jobs.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public class PlayerWorkQueue {
    private static final Logger LOGGER = Logger.getLogger(PlayerWorkQueue.class.getName());

    public static final int MAX_CONCURRENT_JOBS_PER_PLAYER = 3;
    public static final int MAX_CONCURRENT_JOBS_SERVER = 10;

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

    public void startJob(Runnable job) {
        if (canStartJob()) {
            activeJobs.incrementAndGet();
            serverActiveJobs.incrementAndGet();
            job.run();
        } else {
            waitingQueue.offer(job);
            serverWaitingQueue.offer(() -> {
                if (canStartJob()) {
                    Runnable playerJob = waitingQueue.poll();
                    if (playerJob != null) {
                        activeJobs.incrementAndGet();
                        serverActiveJobs.incrementAndGet();
                        playerJob.run();
                    }
                }
            });
        }
    }

    public void finishJob() {
        activeJobs.decrementAndGet();
        serverActiveJobs.decrementAndGet();
        processNextInQueue();
        processServerQueue();
    }

    private void processNextInQueue() {
        if (canStartJob()) {
            Runnable nextJob = waitingQueue.poll();
            if (nextJob != null) {
                activeJobs.incrementAndGet();
                serverActiveJobs.incrementAndGet();
                nextJob.run();
            }
        }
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
        if (jp != null) {
            jp.progress = progress;
            jp.completed = completed;
            jp.total = total;
        }
        try {
            var progressDisplay = BuildPaliCoreFabricMod.getProgressDisplay();
            if (progressDisplay != null) {
                progressDisplay.updateJob(playerId, jobId, progress, completed, total);
            }
        } catch (Exception ignored) {}
    }

    public void removeJob(String jobId) {
        activeJobProgress.remove(jobId);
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

    // ========== Inner Classes ==========

    public record StopResult(int jobsStopped, int blocksChanged) {}

    private static class JobProgress {
         final String jobName;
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
