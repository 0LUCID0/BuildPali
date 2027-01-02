package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.Ended;

/**
 * Service facilitating player job control (stopping, pausing, resuming, cancelling).
 */
public final class JobControlService {

    private JobControlService() {}

    /** See {@link PlayerWorkQueue#endAll}. */
    public static Ended endAllJobs(String playerId, boolean keep) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.endAll(keep) : new Ended(0, 0, 0, 0);
    }

    /** See {@link PlayerWorkQueue#endCurrent}. */
    public static Ended endCurrentJob(String playerId, boolean keep) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.endCurrent(keep) : new Ended(0, 0, 0, 0);
    }

    public static int resumeAllJobs(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.resumeAllJobs() : 0;
    }

    public static int resumeCurrentJob(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.resumeCurrentJob() : 0;
    }

    public static int pauseAllJobs(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.pauseAllJobs() : 0;
    }

    public static int pauseCurrentJob(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.pauseCurrentJob() : 0;
    }

    public static PlayerWorkQueue getOrCreatePlayerWorkQueue(String playerId) {
        return PlayerWorkQueue.getOrCreate(playerId);
    }
}
