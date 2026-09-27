package dev.buildpali.core.platform.fabric.v1_21_1.command.queue;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Tracks job progress, scoreboard notifications, and multi-line progress formatting.
 */
public final class PlayerJobProgressTracker {
    private static final Logger LOGGER = Logger.getLogger(PlayerJobProgressTracker.class.getName());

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

    public static class JobProgress {
        public final String jobName;
        public final long started = System.nanoTime();
        public double progress;
        public int completed;
        public int total;

        public JobProgress(String jobName) {
            this.jobName = jobName;
        }
    }

    private final String playerId;
    private final Map<String, JobProgress> activeJobProgress = new ConcurrentHashMap<>();
    private final Set<String> endedBeforeRegistered = ConcurrentHashMap.newKeySet();

    public PlayerJobProgressTracker(String playerId) {
        this.playerId = playerId;
    }

    public void registerJob(String jobId, String jobName) {
        if (endedBeforeRegistered.remove(jobId)) return;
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
        if (jp == null) return;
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
            if (endedBeforeRegistered.size() > 256) endedBeforeRegistered.clear();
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

    public List<PlayerWorkQueue.JobView> buildJobViews(Predicate<String> isPausedPredicate) {
        List<Map.Entry<String, JobProgress>> entries = new ArrayList<>(activeJobProgress.entrySet());
        entries.sort(Comparator.comparingLong(e -> e.getValue().started));
        List<PlayerWorkQueue.JobView> out = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            Map.Entry<String, JobProgress> e = entries.get(i);
            JobProgress jp = e.getValue();
            boolean paused = isPausedPredicate.test(e.getKey());
            out.add(new PlayerWorkQueue.JobView(i + 1, e.getKey(), jp.jobName, jp.progress, jp.completed, jp.total,
                paused, (System.nanoTime() - jp.started) / 1_000_000L));
        }
        return out;
    }
}
