package dev.buildpali.core.platform.fabric.v1_21_1.ui;

import dev.buildpali.api.ui.ProgressDisplay;
import dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard.ScoreboardObjectiveRenderer;
import dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard.ScoreboardOperationQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard.ScoreboardProgressFormatter;
import net.minecraft.server.MinecraftServer;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Scoreboard-based progress display for multiple concurrent jobs.
 * Uses the sidebar scoreboard which is available in all MC versions (1.7.x+).
 */
public class ScoreboardProgressDisplay implements ProgressDisplay {

    private final Map<String, Map<String, JobProgress>> playerJobs = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Long>> playerJobEta = new ConcurrentHashMap<>();
    private final Map<String, Map<String, String>> playerJobExtras = new ConcurrentHashMap<>();

    private final ScoreboardOperationQueue operationQueue;
    private final ScoreboardObjectiveRenderer renderer;

    public ScoreboardProgressDisplay(MinecraftServer server) {
        this.operationQueue = new ScoreboardOperationQueue(server);
        this.renderer = new ScoreboardObjectiveRenderer(server);
    }

    private Map<String, Long> getOrCreateEtaMap(String playerId) {
        return playerJobEta.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
    }

    private Map<String, String> getOrCreateExtraMap(String playerId) {
        return playerJobExtras.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
    }

    @Override
    public void showProgress(String playerId, List<JobProgress> jobs) {
        Map<String, JobProgress> jobMap = playerJobs.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
        jobMap.clear();
        for (JobProgress job : jobs) {
            jobMap.put(job.getJobId(), job);
        }

        operationQueue.queueScoreboardOperation(playerId, () -> {
            try {
                Map<String, JobProgress> currentMap = playerJobs.get(playerId);
                if (currentMap != null) {
                    renderer.updateScoreboardSafe(playerId, new ArrayList<>(currentMap.values()), playerJobEta, playerJobExtras);
                }
            } catch (Exception ignored) {}
        });
    }

    @Override
    public void updateJob(String playerId, String jobId, double progress, int completed, int total) {
        Map<String, JobProgress> jobMap = playerJobs.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());

        JobProgress job = jobMap.get(jobId);
        if (job == null) {
            String shortName = ScoreboardProgressFormatter.extractShortName(jobId);
            job = new JobProgress(jobId, shortName);
            jobMap.put(jobId, job);
        }
        job.update(progress, completed, total);

        operationQueue.queueScoreboardOperation(playerId, () -> {
            try {
                Map<String, JobProgress> currentMap = playerJobs.get(playerId);
                if (currentMap != null && !currentMap.isEmpty()) {
                    renderer.updateScoreboardSafe(playerId, new ArrayList<>(currentMap.values()), playerJobEta, playerJobExtras);
                }
            } catch (Exception ignored) {}
        });
    }

    @SuppressWarnings("unused")
    public void updateJobWithETA(String playerId, String jobId, double progress, int completed, int total, long etaSecs) {
        updateJob(playerId, jobId, progress, completed, total);
        getOrCreateEtaMap(playerId).put(jobId, etaSecs);
        operationQueue.queueScoreboardOperation(playerId, () ->
            renderer.updateScoreboardSafe(playerId, new ArrayList<>(playerJobs.getOrDefault(playerId, Collections.emptyMap()).values()), playerJobEta, playerJobExtras));
    }

    @SuppressWarnings("unused")
    public void updateJobETA(String playerId, String jobId, long etaSecs) {
        getOrCreateEtaMap(playerId).put(jobId, etaSecs);
        operationQueue.queueScoreboardOperation(playerId, () ->
            renderer.updateScoreboardSafe(playerId, new ArrayList<>(playerJobs.getOrDefault(playerId, Collections.emptyMap()).values()), playerJobEta, playerJobExtras));
    }

    @SuppressWarnings("unused")
    public void updateJobExtra(String playerId, String jobId, String extra) {
        getOrCreateExtraMap(playerId).put(jobId, extra);
        operationQueue.queueScoreboardOperation(playerId, () ->
            renderer.updateScoreboardSafe(playerId, new ArrayList<>(playerJobs.getOrDefault(playerId, Collections.emptyMap()).values()), playerJobEta, playerJobExtras));
    }

    @SuppressWarnings("unused")
    public void updateJobMessage(String playerId, String jobId, String message) {
        getOrCreateExtraMap(playerId).put(jobId, message);
        operationQueue.queueScoreboardOperation(playerId, () ->
            renderer.updateScoreboardSafe(playerId, new ArrayList<>(playerJobs.getOrDefault(playerId, Collections.emptyMap()).values()), playerJobEta, playerJobExtras));
    }

    @Override
    public void removeJob(String playerId, String jobId) {
        try {
            Map<String, JobProgress> jobMap = playerJobs.get(playerId);
            if (jobMap != null) {
                jobMap.remove(jobId);
            }

            Map<String, Long> etaMap = playerJobEta.get(playerId);
            if (etaMap != null) etaMap.remove(jobId);
            Map<String, String> extraMap = playerJobExtras.get(playerId);
            if (extraMap != null) extraMap.remove(jobId);

            operationQueue.queueScoreboardOperation(playerId, () -> {
                try {
                    removeJobInternal(playerId);
                } catch (Exception ignored) {}
            });
        } catch (Exception ignored) {}
    }

    private void removeJobInternal(String playerId) {
        Map<String, JobProgress> jobMap = playerJobs.get(playerId);
        if (jobMap == null || jobMap.isEmpty()) {
            renderer.clearProgressInternal(playerId, playerJobEta, playerJobExtras);
        } else {
            renderer.updateScoreboardSafe(playerId, new ArrayList<>(jobMap.values()), playerJobEta, playerJobExtras);
        }
    }

    @Override
    public void clearProgress(String playerId) {
        playerJobs.remove(playerId);

        operationQueue.queueScoreboardOperation(playerId, () -> {
            try {
                renderer.clearProgressInternal(playerId, playerJobEta, playerJobExtras);
            } catch (Exception ignored) {}
        });
    }

    public void onPlayerDisconnect(String playerId) {
        playerJobs.remove(playerId);
        operationQueue.removePlayer(playerId);
        renderer.onPlayerDisconnect(playerId);
    }

    public void shutdown() {
        for (String playerId : new ArrayList<>(playerJobs.keySet())) {
            clearProgress(playerId);
        }
        playerJobs.clear();
        operationQueue.clear();
        renderer.clearAll();
    }
}