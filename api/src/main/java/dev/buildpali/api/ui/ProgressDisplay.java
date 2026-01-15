package dev.buildpali.api.ui;

import java.util.List;

/**
 * Interface for displaying multiple job progress to a player.
 * Implementations may use scoreboard sidebar, boss bar, action bar, etc.
 *
 * <p>This interface is designed to be version-agnostic, allowing
 * consistent UX across all Minecraft versions (1.7.x+).</p>
 *
 * <p>Recommended implementation: Scoreboard Sidebar (available since 1.7.x)</p>
 */
public interface ProgressDisplay {

    /**
     * Represents the progress of a single job.
     */
    class JobProgress {
        private final String jobId;
        private final String jobName;
        private double progress;      // 0-100
        private int completedBlocks;
        private int totalBlocks;
        private boolean paused;

        public JobProgress(String jobId, String jobName) {
            this.jobId = jobId;
            this.jobName = jobName;
            this.progress = 0;
            this.completedBlocks = 0;
            this.totalBlocks = 0;
            this.paused = false;
        }

        public String getJobId() { return jobId; }
        public String getJobName() { return jobName; }
        public double getProgress() { return progress; }
        public int getCompletedBlocks() { return completedBlocks; }
        public int getTotalBlocks() { return totalBlocks; }
        public boolean isPaused() { return paused; }

        public void update(double progress, int completed, int total) {
            this.progress = progress;
            this.completedBlocks = completed;
            this.totalBlocks = total;
        }

        public void setPaused(boolean paused) {
            this.paused = paused;
        }
    }

    /**
     * Show or update progress for multiple jobs.
     *
     * @param playerId the player's UUID string
     * @param jobs list of job progress to display
     */
    void showProgress(String playerId, List<JobProgress> jobs);

    /**
     * Update a single job's progress.
     *
     * @param playerId the player's UUID string
     * @param jobId the job's unique ID
     * @param progress progress percentage (0-100)
     * @param completed completed blocks
     * @param total total blocks
     */
    void updateJob(String playerId, String jobId, double progress, int completed, int total);

    /**
     * Remove a completed/cancelled job from display.
     *
     * @param playerId the player's UUID string
     * @param jobId the job's unique ID
     */
    void removeJob(String playerId, String jobId);

    /**
     * Clear all progress display for a player.
     * Called when all jobs are complete or player disconnects.
     *
     * @param playerId the player's UUID string
     */
    void clearProgress(String playerId);

    /**
     * Check if this implementation is available on the current platform.
     *
     * @return true if this display method can be used
     */
    default boolean isAvailable() {
        return true;
    }
}
