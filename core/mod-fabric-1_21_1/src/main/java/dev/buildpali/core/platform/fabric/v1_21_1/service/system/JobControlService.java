package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.StopResult;

/**
 * Service facilitating player job control (stopping, pausing, resuming, cancelling).
 */
public final class JobControlService {

    private JobControlService() {}

    public static StopResult stopAllJobs(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.stopAllJobs() : new StopResult(0, 0);
    }

    public static StopResult stopCurrentJob(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.stopCurrentJob() : new StopResult(0, 0);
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

    public static int cancelAllJobs(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.cancelAllJobs() : 0;
    }

    public static int cancelCurrentJob(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.cancelCurrentJob() : 0;
    }

    public static PlayerWorkQueue getOrCreatePlayerWorkQueue(String playerId) {
        return PlayerWorkQueue.getOrCreate(playerId);
    }
}
