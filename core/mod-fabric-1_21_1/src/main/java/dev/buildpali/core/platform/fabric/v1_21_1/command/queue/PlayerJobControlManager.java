package dev.buildpali.core.platform.fabric.v1_21_1.command.queue;

import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A player's running edits as far as pausing, cancelling and stopping go: each with its slot and its own batch queue,
 * which is what ends it.
 */
public final class PlayerJobControlManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-jobs");
    private static final long FORCE_RELEASE_MS = 15_000L;

    /** One running edit. */
    public static final class JobRecord {
        final String id;
        public final PlayerWorkQueue.Slot slot;
        /** Tells the work it was cancelled or stopped, so that it need not go on; what counts is {@link #queue}. */
        final AtomicBoolean ended;
        /** Null: it can't be paused. */
        final AtomicBoolean pause;
        final BatchQueue queue;

        JobRecord(String id, PlayerWorkQueue.Slot slot, AtomicBoolean ended, AtomicBoolean pause, BatchQueue queue) {
            this.id = id;
            this.slot = slot;
            this.ended = ended;
            this.pause = pause;
            this.queue = queue;
        }
    }

    private final String playerId;
    /** In the order they started. */
    private final Map<String, JobRecord> records = Collections.synchronizedMap(new LinkedHashMap<>());

    public PlayerJobControlManager(String playerId) {
        this.playerId = playerId;
    }

    public JobRecord register(String jobId, PlayerWorkQueue.Slot slot, AtomicBoolean ended, AtomicBoolean pause, BatchQueue queue) {
        JobRecord job = new JobRecord(jobId, slot, ended, pause, queue);
        records.put(jobId, job);
        return job;
    }

    public void unregister(String jobId) {
        records.remove(jobId);
    }

    /** The running edits, the one started first at the front. */
    public List<JobRecord> running() {
        synchronized (records) {
            return new ArrayList<>(records.values());
        }
    }

    /** The edit {@code jobId}, or null. */
    public JobRecord find(String jobId) {
        return records.get(jobId);
    }

    public boolean isJobPaused(String jobId) {
        JobRecord r = records.get(jobId);
        return r != null && r.pause != null && r.pause.get();
    }

    /** Pauses or resumes the first edit that is not so yet, or all of them; how many that were. */
    public int setPaused(boolean paused, boolean all) {
        int changed = 0;
        for (JobRecord r : running()) {
            if (r.pause == null || r.pause.get() == paused) continue;
            r.pause.set(paused);
            changed++;
            if (!all) break;
        }
        return changed;
    }

    public boolean setPaused(String jobId, boolean paused) {
        JobRecord r = records.get(jobId);
        if (r == null || r.pause == null || r.pause.get() == paused) return false;
        r.pause.set(paused);
        return true;
    }

    /** Ends {@code r} and has what it wrote taken back; false when it was over already. On the server thread, or before it has written. */
    public boolean cancel(JobRecord r) {
        r.ended.set(true);   // first: the job may end at once, and asks it
        if (!r.queue.cancel()) {
            r.ended.set(false);
            return false;
        }
        forceReleaseLater(r);
        return true;
    }

    /** Ends {@code r}, keeping what it wrote: how many blocks, or -1 when it was over already. On the server thread, or before it has written. */
    public int stop(JobRecord r) {
        int blocks = r.queue.stop();
        if (blocks < 0) return -1;
        r.ended.set(true);
        forceReleaseLater(r);
        return blocks;
    }

    /** An edit whose work never ends (it writes nothing any more) gives its place free; not while its blocks are being taken back. */
    private void forceReleaseLater(JobRecord r) {
        var scheduler = CommandServices.getSharedScheduler();
        if (scheduler == null || r.slot == null) return;
        scheduler.schedule(() -> {
            if (r.slot.isReleased()) return;
            var back = r.queue.takenBack();
            if (back != null && !back.isDone()) {
                forceReleaseLater(r);
                return;
            }
            LOGGER.warn("Job for " + playerId + " did not end after cancel/stop; releasing its slot");
            r.slot.release();
        }, FORCE_RELEASE_MS, TimeUnit.MILLISECONDS);
    }
}
