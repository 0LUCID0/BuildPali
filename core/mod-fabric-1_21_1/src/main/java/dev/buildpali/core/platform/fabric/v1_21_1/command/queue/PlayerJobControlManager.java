package dev.buildpali.core.platform.fabric.v1_21_1.command.queue;

import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;

import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.concurrent.TimeUnit;

/**
 * Handles pause, resume, cancel, and stop controls for a player's active and waiting jobs.
 */
public final class PlayerJobControlManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-jobs");
    private static final long FORCE_RELEASE_MS = 15_000L;

    public static class JobRecord {
        public AtomicBoolean cancel;
        public AtomicBoolean pause;
        public BatchQueue bq;
    }

    private final String playerId;
    private final Map<String, JobRecord> jobRecords = new ConcurrentHashMap<>();

    public PlayerJobControlManager(String playerId) {
        this.playerId = playerId;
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

    public boolean isJobPaused(String jobId) {
        JobRecord r = jobRecords.get(jobId);
        return r != null && r.pause != null && r.pause.get();
    }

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
            if (r.pause != null && !r.pause.get()) {
                r.pause.set(true);
                paused++;
            }
        }
        return paused;
    }

    public int resumeCurrentJob() {
        for (JobRecord r : jobRecords.values()) {
            if (r.pause != null && r.pause.get()) {
                r.pause.set(false);
                return 1;
            }
        }
        return 0;
    }

    public int resumeAllJobs() {
        int resumed = 0;
        for (JobRecord r : jobRecords.values()) {
            if (r.pause != null && r.pause.get()) {
                r.pause.set(false);
                resumed++;
            }
        }
        return resumed;
    }

    public boolean setPaused(String jobId, boolean paused) {
        JobRecord r = jobRecords.get(jobId);
        if (r == null || r.pause == null || r.pause.get() == paused) return false;
        r.pause.set(paused);
        return true;
    }

    public int cancelCurrentJob(Set<PlayerWorkQueue.Slot> runningSlots) {
        forceReleaseLater(runningSlots);
        for (Map.Entry<String, JobRecord> entry : jobRecords.entrySet()) {
            String jobId = entry.getKey();
            JobRecord r = entry.getValue();
            if (r.cancel != null) r.cancel.set(true);
            if (r.bq != null) r.bq.cancelAllForSource(jobId);
            return 1;
        }
        return 0;
    }

    public int cancelAllJobs(Set<PlayerWorkQueue.Slot> runningSlots, Queue<Runnable> waitingQueue) {
        forceReleaseLater(runningSlots);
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

    public PlayerWorkQueue.StopResult stopCurrentJob(Set<PlayerWorkQueue.Slot> runningSlots) {
        forceReleaseLater(runningSlots);
        for (Map.Entry<String, JobRecord> entry : jobRecords.entrySet()) {
            String jobId = entry.getKey();
            JobRecord r = entry.getValue();
            if (r.cancel != null) r.cancel.set(true);
            int blocksChanged = 0;
            if (r.bq != null) {
                r.bq.stopAllForSource(jobId);
                if (r.bq instanceof HistoryAwareBatchQueue h) {
                    blocksChanged = h.getLastStoppedBlockCount(jobId);
                }
            }
            return new PlayerWorkQueue.StopResult(1, blocksChanged);
        }
        return new PlayerWorkQueue.StopResult(0, 0);
    }

    public PlayerWorkQueue.StopResult stopAllJobs(Set<PlayerWorkQueue.Slot> runningSlots, Queue<Runnable> waitingQueue) {
        forceReleaseLater(runningSlots);
        int stopped = 0;
        int totalBlocksChanged = 0;
        for (Map.Entry<String, JobRecord> entry : jobRecords.entrySet()) {
            String jobId = entry.getKey();
            JobRecord r = entry.getValue();
            if (r.cancel != null) r.cancel.set(true);
            if (r.bq != null) {
                r.bq.stopAllForSource(jobId);
                if (r.bq instanceof HistoryAwareBatchQueue h) {
                    totalBlocksChanged += h.getLastStoppedBlockCount(jobId);
                }
            }
            stopped++;
        }
        int queuedCount = waitingQueue.size();
        waitingQueue.clear();
        stopped += queuedCount;
        return new PlayerWorkQueue.StopResult(stopped, totalBlocksChanged);
    }

    public PlayerWorkQueue.StopResult end(String jobId, boolean keep, Set<PlayerWorkQueue.Slot> runningSlots) {
        JobRecord r = jobRecords.get(jobId);
        if (r == null) return new PlayerWorkQueue.StopResult(0, 0);
        forceReleaseLater(runningSlots);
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
        return new PlayerWorkQueue.StopResult(1, blocksChanged);
    }

    public void forceReleaseLater(Set<PlayerWorkQueue.Slot> runningSlots) {
        Set<PlayerWorkQueue.Slot> stuck = Set.copyOf(runningSlots);
        var scheduler = CommandServices.getSharedScheduler();
        if (stuck.isEmpty() || scheduler == null) return;
        scheduler.schedule(() -> {
            for (PlayerWorkQueue.Slot slot : stuck) {
                if (runningSlots.contains(slot)) {
                    LOGGER.warn("Job for " + playerId + " did not end after cancel/stop; releasing its slot");
                    slot.release();
                }
            }
        }, FORCE_RELEASE_MS, TimeUnit.MILLISECONDS);
    }
}
