package dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard;

import dev.buildpali.api.ui.ProgressDisplay.JobProgress;

import java.util.Map;

/**
 * Formats job progress into Minecraft scoreboard sidebar text lines.
 */
public final class ScoreboardProgressFormatter {
    private static final int BAR_LENGTH = 6;

    private ScoreboardProgressFormatter() {}

    /**
     * Format a single progress line.
     * Format: "name ████░░ 67%"
     */
    public static String formatProgressLine(String playerId, JobProgress job,
                                            Map<String, Map<String, Long>> playerJobEta,
                                            Map<String, Map<String, String>> playerJobExtras) {
        String name = job.getJobName();
        if (name.length() > 8) {
            name = name.substring(0, 7) + "…";
        }

        int filled = (int) (BAR_LENGTH * job.getProgress() / 100);
        StringBuilder bar = new StringBuilder();

        String filledColor = job.isPaused() ? "§6" : "§a";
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
                } else if (total > 0 && completed == 0) {
                    etaSuffix = " §7(ETA:--s)";
                }
            }
        } catch (Throwable ignored) {}

        String extra = "";
        try {
            Map<String, String> extraMap = playerJobExtras.get(playerId);
            if (extraMap != null) {
                String v = extraMap.get(job.getJobId());
                if (v != null && !v.isEmpty()) extra = " §7" + v;
            }
        } catch (Throwable ignored) {}

        String pauseIndicator = job.isPaused() ? " §6[PAUSED]" : "";
        return String.format("§f%-8s %s §f%3.0f%%%s",
            name, bar, job.getProgress(), pauseIndicator) + etaSuffix + extra;
    }

    /**
     * Extract short name from job ID.
     * e.g., "sphere-1234567890" -> "sphere"
     */
    public static String extractShortName(String jobId) {
        int dashIndex = jobId.indexOf('-');
        if (dashIndex > 0) {
            return jobId.substring(0, dashIndex);
        }
        return jobId.length() > 8 ? jobId.substring(0, 8) : jobId;
    }
}