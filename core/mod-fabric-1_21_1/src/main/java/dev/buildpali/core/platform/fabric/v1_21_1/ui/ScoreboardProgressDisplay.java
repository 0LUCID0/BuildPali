package dev.buildpali.core.platform.fabric.v1_21_1.ui;

import dev.buildpali.api.ui.ProgressDisplay;
import net.minecraft.scoreboard.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Scoreboard-based progress display for multiple concurrent jobs.
 * Uses the sidebar scoreboard which is available in all MC versions (1.7.x+).
 *
 * <p>Display format (on right side of screen):
 * <pre>
 * ═══ BuildPali ═══
 * sphere  ████░░ 67%
 * cyl     ██░░░░ 33%
 * pyramid █░░░░░ 15%
 * </pre>
 */
public class ScoreboardProgressDisplay implements ProgressDisplay {

    private static final String OBJECTIVE_NAME = "bp_progress";
    private static final String DISPLAY_NAME = "§e§lBuildPali";
    private static final int MAX_DISPLAY_JOBS = 3;  // Match MAX_CONCURRENT_JOBS_PER_PLAYER
    private static final int BAR_LENGTH = 6;

    private final MinecraftServer server;

    // Track active jobs per player
    private final Map<String, Map<String, JobProgress>> playerJobs = new ConcurrentHashMap<>();

    // Track if player has scoreboard initialized
    private final Set<String> initializedPlayers = ConcurrentHashMap.newKeySet();

    // Lock for scoreboard operations to prevent concurrent modification
    private final Map<String, ReentrantLock> playerLocks = new ConcurrentHashMap<>();

    // Track previous score lines per player for efficient cleanup (thread-safe sets)
    private final Map<String, Set<String>> playerPreviousLines = new ConcurrentHashMap<>();

    // Queue of pending scoreboard operations per player - ensures sequential execution
    private final Map<String, ConcurrentLinkedQueue<Runnable>> playerOperationQueues = new ConcurrentHashMap<>();

    // Flag to track if we're currently processing operations for a player
    private final Map<String, AtomicBoolean> playerProcessingFlags = new ConcurrentHashMap<>();

    // Extra maps to store ETA and extra messages sent by core
    private final Map<String, Map<String, Long>> playerJobEta = new ConcurrentHashMap<>();
    private final Map<String, Map<String, String>> playerJobExtras = new ConcurrentHashMap<>();

    private Map<String, Long> getOrCreateEtaMap(String playerId) {
        return playerJobEta.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
    }

    private Map<String, String> getOrCreateExtraMap(String playerId) {
        return playerJobExtras.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
    }

    private Set<String> getOrCreatePreviousLines(String playerId) {
        return playerPreviousLines.computeIfAbsent(playerId, k -> ConcurrentHashMap.newKeySet());
    }

    private ReentrantLock getPlayerLock(String playerId) {
        return playerLocks.computeIfAbsent(playerId, k -> new ReentrantLock());
    }

    /**
     * Queue a scoreboard operation to run on the main thread.
     * Operations for the same player are executed sequentially.
     */
    private void queueScoreboardOperation(String playerId, Runnable operation) {
        ConcurrentLinkedQueue<Runnable> queue = playerOperationQueues.computeIfAbsent(
            playerId, k -> new ConcurrentLinkedQueue<>()
        );
        AtomicBoolean processing = playerProcessingFlags.computeIfAbsent(
            playerId, k -> new AtomicBoolean(false)
        );

        queue.offer(operation);

        // If not already processing, start processing
        if (processing.compareAndSet(false, true)) {
            processNextOperation(playerId);
        }
    }

    /**
     * Process the next operation in the queue for a player.
     * Must be called from the main server thread.
     */
    private void processNextOperation(String playerId) {
        server.execute(() -> {
            ConcurrentLinkedQueue<Runnable> queue = playerOperationQueues.get(playerId);
            AtomicBoolean processing = playerProcessingFlags.get(playerId);

            if (queue == null || processing == null) return;

            Runnable operation = queue.poll();
            if (operation != null) {
                try {
                    operation.run();
                } catch (Exception e) {
                    // Suppress exceptions during scoreboard operations
                }

                // Process next operation if any
                if (!queue.isEmpty()) {
                    processNextOperation(playerId);
                } else {
                    processing.set(false);
                }
            } else {
                processing.set(false);
            }
        });
    }


    public ScoreboardProgressDisplay(MinecraftServer server) {
        this.server = server;
    }

    @Override
    public void showProgress(String playerId, List<JobProgress> jobs) {
        // Update job data first (thread-safe)
        Map<String, JobProgress> jobMap = playerJobs.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
        jobMap.clear();
        for (JobProgress job : jobs) {
            jobMap.put(job.getJobId(), job);
        }

        // Queue scoreboard operation - ensures sequential execution on main thread
        queueScoreboardOperation(playerId, () -> {
            try {
                Map<String, JobProgress> currentMap = playerJobs.get(playerId);
                if (currentMap != null) {
                    updateScoreboardInternal(playerId, new ArrayList<>(currentMap.values()));
                }
            } catch (Exception e) {
                // Suppress any exceptions to prevent disrupting the calling code
            }
        });
    }

    @Override
    public void updateJob(String playerId, String jobId, double progress, int completed, int total) {
        // Update job data first (thread-safe ConcurrentHashMap operations)
        Map<String, JobProgress> jobMap = playerJobs.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());

        JobProgress job = jobMap.get(jobId);
        if (job == null) {
            // Create new job with short name from jobId
            String shortName = extractShortName(jobId);
            job = new JobProgress(jobId, shortName);
            jobMap.put(jobId, job);
        }
        job.update(progress, completed, total);

        // Queue scoreboard operation - ensures sequential execution on main thread
        queueScoreboardOperation(playerId, () -> {
            try {
                Map<String, JobProgress> currentMap = playerJobs.get(playerId);
                if (currentMap != null && !currentMap.isEmpty()) {
                    updateScoreboardInternal(playerId, new ArrayList<>(currentMap.values()));
                }
            } catch (Exception e) {
                // Suppress any exceptions to prevent disrupting the calling code
            }
        });
    }

    // Optional methods called reflectively by core to provide ETA or extra messages
    @SuppressWarnings("unused")
    public void updateJobWithETA(String playerId, String jobId, double progress, int completed, int total, long etaSecs) {
        // Update job data and store ETA
        updateJob(playerId, jobId, progress, completed, total);
        getOrCreateEtaMap(playerId).put(jobId, etaSecs);
        queueScoreboardOperation(playerId, () -> updateScoreboardInternal(playerId, new ArrayList<>(playerJobs.getOrDefault(playerId, Collections.emptyMap()).values())));
    }

    @SuppressWarnings("unused")
    public void updateJobETA(String playerId, String jobId, long etaSecs) {
        getOrCreateEtaMap(playerId).put(jobId, etaSecs);
        queueScoreboardOperation(playerId, () -> updateScoreboardInternal(playerId, new ArrayList<>(playerJobs.getOrDefault(playerId, Collections.emptyMap()).values())));
    }

    @SuppressWarnings("unused")
    public void updateJobExtra(String playerId, String jobId, String extra) {
        getOrCreateExtraMap(playerId).put(jobId, extra);
        queueScoreboardOperation(playerId, () -> updateScoreboardInternal(playerId, new ArrayList<>(playerJobs.getOrDefault(playerId, Collections.emptyMap()).values())));
    }

    @SuppressWarnings("unused")
    public void updateJobMessage(String playerId, String jobId, String message) {
        getOrCreateExtraMap(playerId).put(jobId, message);
        queueScoreboardOperation(playerId, () -> updateScoreboardInternal(playerId, new ArrayList<>(playerJobs.getOrDefault(playerId, Collections.emptyMap()).values())));
    }

    @Override
    public void removeJob(String playerId, String jobId) {
        try {
            // Remove job data first (thread-safe ConcurrentHashMap operations)
            Map<String, JobProgress> jobMap = playerJobs.get(playerId);
            if (jobMap != null) {
                jobMap.remove(jobId);
            }

            // Also clear any ETA/extra data for this job
            Map<String, Long> etaMap = playerJobEta.get(playerId);
            if (etaMap != null) etaMap.remove(jobId);
            Map<String, String> extraMap = playerJobExtras.get(playerId);
            if (extraMap != null) extraMap.remove(jobId);

            // Queue scoreboard operation - ensures sequential execution on main thread
            queueScoreboardOperation(playerId, () -> {
                try {
                    removeJobInternal(playerId);
                } catch (Exception e) {
                    // Suppress any exceptions to prevent disrupting the calling code
                }
            });
        } catch (Exception e) {
            // Suppress any exceptions to prevent disrupting the calling code
        }
    }

    private void removeJobInternal(String playerId) {
        try {
            Map<String, JobProgress> jobMap = playerJobs.get(playerId);
            if (jobMap == null || jobMap.isEmpty()) {
                clearProgressInternal(playerId);
            } else {
                updateScoreboardInternal(playerId, new ArrayList<>(jobMap.values()));
            }
        } catch (Exception e) {
            // Suppress any exceptions to prevent disrupting the calling code
        }
    }

    @Override
    public void clearProgress(String playerId) {
        playerJobs.remove(playerId);
        initializedPlayers.remove(playerId);
        playerPreviousLines.remove(playerId);

        // Queue scoreboard operation - ensures sequential execution on main thread
        queueScoreboardOperation(playerId, () -> {
            try {
                clearProgressInternal(playerId);
            } catch (Exception e) {
                // Suppress any exceptions to prevent disrupting the calling code
            }
        });
    }

    /**
     * Alias for clearProgressInternal for backward compatibility.
     */
    private void clearProgressSafe(String playerId) {
        clearProgressInternal(playerId);
    }

    /**
     * Alias for updateScoreboardSafe - used internally.
     */
    private void updateScoreboardInternal(String playerId, List<JobProgress> jobList) {
        updateScoreboardSafe(playerId, jobList);
    }

    /**
     * Internal method to clear progress - runs on the main server thread via queue.
     * Properly removes the scoreboard objective to ensure sidebar is cleared.
     */
    private void clearProgressInternal(String playerId) {
        ServerPlayerEntity player = getPlayer(playerId);
        if (player == null) return;

        ReentrantLock lock = getPlayerLock(playerId);
        if (!lock.tryLock()) {
            // Retry on next tick if locked
            server.execute(() -> clearProgressInternal(playerId));
            return;
        }

        try {
            Scoreboard scoreboard = player.getScoreboard();
            if (scoreboard == null) return;

            ScoreboardObjective objective = scoreboard.getNullableObjective(OBJECTIVE_NAME);
            if (objective != null) {
                // First clear the display slot - this hides the scoreboard immediately
                try {
                    scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, null);
                } catch (Exception ignored) {}

                // Remove scores using our tracked lines
                Set<String> previousLines = playerPreviousLines.get(playerId);
                if (previousLines != null) {
                    List<String> snapshot = new ArrayList<>(previousLines);
                    for (String line : snapshot) {
                        try {
                            scoreboard.removeScore(ScoreHolder.fromName(line), objective);
                        } catch (Exception ignored) {}
                    }
                }

                // Schedule objective removal for next tick to avoid ConcurrentModificationException
                final ScoreboardObjective objToRemove = objective;
                server.execute(() -> {
                    try {
                        // Double check it's still our objective
                        ScoreboardObjective check = scoreboard.getNullableObjective(OBJECTIVE_NAME);
                        if (check != null && check == objToRemove) {
                            scoreboard.removeObjective(objToRemove);
                        }
                    } catch (Exception e) {
                        // If removal fails, at least the display slot is cleared
                        // so the scoreboard won't show
                    }
                });
            }

            // Clean up tracking data
            playerPreviousLines.remove(playerId);
            initializedPlayers.remove(playerId);
            playerJobEta.remove(playerId);
            playerJobExtras.remove(playerId);

        } catch (Exception e) {
            // Suppress exceptions during scoreboard cleanup to prevent crashes
            System.err.println("[ScoreboardProgressDisplay] Error clearing progress: " + e.getMessage());
        } finally {
            lock.unlock();
        }
    }

    /**
     * Schedule objective removal with tick delay to avoid concurrent modification.
     * Instead of removing the objective directly (which causes iterator issues),
     * we just clear the display slot and leave the objective in place.
     * The objective will be reused on next progress display.
     */
    @SuppressWarnings("unused")
    private void scheduleObjectiveRemoval(Scoreboard scoreboard, ScoreboardObjective objective, int ticksRemaining) {
        if (ticksRemaining <= 0) {
            // Don't remove the objective - just ensure display is cleared
            // Removing objectives causes ConcurrentModificationException in fastutil maps
            try {
                // Double-check display is cleared
                if (scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR) == objective) {
                    scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, null);
                }
            } catch (Exception ignored) {
                // May fail if scoreboard was modified concurrently - that's OK
            }
            return;
        }
        server.execute(() -> scheduleObjectiveRemoval(scoreboard, objective, ticksRemaining - 1));
    }

    /**
     * Safely update scoreboard on the main server thread.
     * Avoids removeObjective to prevent iterator issues - instead clears scores individually.
     */
    private void updateScoreboardSafe(String playerId, List<JobProgress> jobList) {
        if (jobList.isEmpty()) {
            clearProgressSafe(playerId);
            return;
        }

        // Ensure we're on main thread
        if (!server.isOnThread()) {
            final List<JobProgress> snapshot = new ArrayList<>(jobList);
            server.execute(() -> updateScoreboardSafe(playerId, snapshot));
            return;
        }

        ServerPlayerEntity player = getPlayer(playerId);
        if (player == null) return;

        ReentrantLock lock = getPlayerLock(playerId);
        if (!lock.tryLock()) {
            // Another operation is in progress, schedule for next tick
            final List<JobProgress> snapshot = new ArrayList<>(jobList);
            server.execute(() -> updateScoreboardSafe(playerId, snapshot));
            return;
        }
        try {
            Scoreboard scoreboard = player.getScoreboard();
            if (scoreboard == null) return;

            // Get or create objective
            ScoreboardObjective objective = scoreboard.getNullableObjective(OBJECTIVE_NAME);
            if (objective == null) {
                try {
                    objective = scoreboard.addObjective(
                        OBJECTIVE_NAME,
                        ScoreboardCriterion.DUMMY,
                        Text.literal(DISPLAY_NAME),
                        ScoreboardCriterion.RenderType.INTEGER,
                        true,  // display auto update
                        null   // number format
                    );
                } catch (Exception e) {
                    // Objective might already exist in edge cases
                    objective = scoreboard.getNullableObjective(OBJECTIVE_NAME);
                    if (objective == null) return;
                }
            }

            initializedPlayers.add(playerId);

            // Set as sidebar display
            scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);

            // Build new score lines
            Set<String> newLines = new HashSet<>();
            int displayCount = Math.min(jobList.size(), MAX_DISPLAY_JOBS);

            for (int i = 0; i < displayCount; i++) {
                JobProgress job = jobList.get(i);
                String line = formatProgressLine(playerId, job);
                newLines.add(line);

                // Score determines order (higher = higher on screen)
                ScoreHolder holder = ScoreHolder.fromName(line);
                ScoreAccess score = scoreboard.getOrCreateScore(holder, objective);
                score.setScore(displayCount - i);
            }

            // Show queued count if more than MAX_DISPLAY_JOBS
            if (jobList.size() > MAX_DISPLAY_JOBS) {
                int remaining = jobList.size() - MAX_DISPLAY_JOBS;
                String queueLine = "§7+" + remaining + " more...";
                newLines.add(queueLine);
                ScoreHolder holder = ScoreHolder.fromName(queueLine);
                ScoreAccess score = scoreboard.getOrCreateScore(holder, objective);
                score.setScore(0);
            }

            // Remove old scores that are no longer needed using tracked previous lines
            final ScoreboardObjective objFinal = objective;
            Set<String> previousLinesSet = getOrCreatePreviousLines(playerId);
            // Create snapshot using ArrayList to avoid concurrent modification
            List<String> previousSnapshot = new ArrayList<>(previousLinesSet);
            for (String prevLine : previousSnapshot) {
                if (!newLines.contains(prevLine)) {
                    try {
                        scoreboard.removeScore(ScoreHolder.fromName(prevLine), objFinal);
                    } catch (Exception ignored) {
                        // Individual score removal failed - that's OK
                    }
                }
            }

            // Update tracked lines for next update (clear and re-add atomically)
            previousLinesSet.clear();
            previousLinesSet.addAll(newLines);
        } catch (Exception e) {
            // Suppress exceptions during scoreboard update to prevent crashes
        } finally {
            lock.unlock();
        }
    }


    /**
     * Format a single progress line.
     * Format: "name ████░░ 67%"
     */
    private String formatProgressLine(String playerId, JobProgress job) {
        // Truncate job name to 8 chars
        String name = job.getJobName();
        if (name.length() > 8) {
            name = name.substring(0, 7) + "…";
        }

        // Create progress bar
        int filled = (int) (BAR_LENGTH * job.getProgress() / 100);
        StringBuilder bar = new StringBuilder();

        // Color based on status
        String filledColor = job.isPaused() ? "§6" : "§a";  // Orange if paused, green otherwise
        String emptyColor = "§8";

        bar.append(filledColor);
        for (int i = 0; i < BAR_LENGTH; i++) {
            if (i < filled) {
                bar.append("█");
            } else {
                if (i == filled) bar.append(emptyColor);
                bar.append("░");
            }
        }

        // Prefer ETA provided by core (via reflection update methods). Otherwise fall back to BPT-based ETA.
        String etaSuffix = "";
        try {
            Map<String, Long> etaMap = playerJobEta.get(playerId);
            Long eta = etaMap != null ? etaMap.get(job.getJobId()) : null;
            if (eta != null && eta >= 0) {
                long etaSecs = eta;
                if (etaSecs >= 3600) {
                    etaSuffix = String.format(" §7(ETA:%dh)", etaSecs / 3600);
                } else if (etaSecs >= 60) {
                    etaSuffix = String.format(" §7(ETA:%dm)", etaSecs / 60);
                } else {
                    etaSuffix = String.format(" §7(ETA:%ds)", etaSecs);
                }
            } else {
                int total = job.getTotalBlocks();
                int completed = job.getCompletedBlocks();
                // We no longer rely on blocks-per-tick in the API. Prefer ETA values
                // supplied by core via updateJobWithETA/updateJobETA. If not available,
                // show a placeholder when we have a total but no completed progress yet.
                Map<String, Long> etaMapFallback = playerJobEta.get(playerId);
                Long etaProvided = etaMapFallback != null ? etaMapFallback.get(job.getJobId()) : null;
                if (etaProvided != null && etaProvided >= 0) {
                    long etaSecs = etaProvided;
                    if (etaSecs >= 3600) {
                        etaSuffix = String.format(" §7(ETA:%dh)", etaSecs / 3600);
                    } else if (etaSecs >= 60) {
                        etaSuffix = String.format(" §7(ETA:%dm)", etaSecs / 60);
                    } else {
                        etaSuffix = String.format(" §7(ETA:%ds)", etaSecs);
                    }
                } else {
                    if (total > 0 && completed == 0) {
                        // No ETA info and nothing completed yet - show unknown ETA
                        etaSuffix = " §7(ETA:--s)";
                    }
                }
            }
        } catch (Throwable ignored) {}

        // Append any extra/core message if present
        String extra = "";
        try {
            Map<String, String> extraMap = playerJobExtras.get(playerId);
            if (extraMap != null) {
                String v = extraMap.get(job.getJobId());
                if (v != null && !v.isEmpty()) extra = " §7" + v;
            }
        } catch (Throwable ignored) {}

        String pauseIndicator = job.isPaused() ? "§6⏸" : "";
        return String.format("§f%-8s %s §f%3.0f%%%s",
            name, bar, job.getProgress(), pauseIndicator) + etaSuffix + extra;
    }


    /**
     * Extract short name from job ID.
     * e.g., "sphere-1234567890" -> "sphere"
     */
    private String extractShortName(String jobId) {
        int dashIndex = jobId.indexOf('-');
        if (dashIndex > 0) {
            return jobId.substring(0, dashIndex);
        }
        return jobId.length() > 8 ? jobId.substring(0, 8) : jobId;
    }

    /**
     * Get player entity by UUID string.
     */
    private ServerPlayerEntity getPlayer(String playerId) {
        try {
            UUID uuid = UUID.fromString(playerId);
            return server.getPlayerManager().getPlayer(uuid);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Called when a player disconnects.
     */
    public void onPlayerDisconnect(String playerId) {
        playerJobs.remove(playerId);
        initializedPlayers.remove(playerId);
        playerLocks.remove(playerId);
        playerPreviousLines.remove(playerId);
    }

    /**
     * Called when server is stopping.
     */
    public void shutdown() {
        for (String playerId : new ArrayList<>(playerJobs.keySet())) {
            clearProgress(playerId);
        }
        playerJobs.clear();
        initializedPlayers.clear();
        playerLocks.clear();
        playerPreviousLines.clear();
    }
}

