package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.io.WorldAccess;

import java.lang.reflect.Method;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles actionbar and scoreboard progress reporting via reflection for BatchQueue.
 */
public final class BatchProgressFeedbackHelper {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private static volatile boolean progressDisplayResolved;
    private static volatile Method progressDisplayMethod;
    private static volatile Class<?> cachedActionBarClass;
    private static volatile Method cachedActionBarMethod;
    private static volatile Class<?> cachedDisplayClass;
    private static volatile Method cachedUpdateJobMethod;
    private static volatile Method cachedUpdateJobMessageMethod;
    private static volatile Method cachedRemoveJobMethod;

    private BatchProgressFeedbackHelper() {}

    public static void sendActionBar(WorldAccess worldAccess, String msg) {
        if (msg == null || worldAccess == null) return;
        try {
            Class<?> cls = worldAccess.getClass();
            Method m = cachedActionBarMethod;
            if (cls != cachedActionBarClass) {
                try {
                    m = cls.getMethod("sendActionBar", String.class);
                } catch (NoSuchMethodException e) {
                    m = null;
                }
                cachedActionBarMethod = m;
                cachedActionBarClass = cls;
            }
            if (m != null) m.invoke(worldAccess, msg);
        } catch (Throwable ignored) {}
    }

    public static String formatProgressMessage(int percent, double etaSeconds) {
        return String.format("BuildPali: %d%% (ETA: %s)", percent, formatEta(etaSeconds));
    }

    public static String formatEta(double eta) {
        if (eta < 0) return "--s";
        if (eta < 1.0) return String.format("%.2fs", eta);
        return String.format("%.1fs", eta);
    }

    public static void updateScoreboardProgress(String playerId, String jobId, double progress,
                                                int completed, int total, int speedBps, long fallbackBps) {
        if (playerId == null || jobId == null) return;

        String effectivePlayerId = extractUuid(playerId);
        double eta = calculateEta(completed, total, speedBps, fallbackBps);

        try {
            Object display = getProgressDisplay();
            if (display == null) return;

            invokeProgressUpdate(display, effectivePlayerId, jobId, progress, completed, total, eta);
        } catch (Exception ignored) {}
    }

    public static String extractUuid(String playerId) {
        if (playerId == null) return null;
        Matcher m = UUID_PATTERN.matcher(playerId);
        return m.find() ? m.group(0) : playerId;
    }

    public static double calculateEta(int completed, int total, int speedBps, long fallbackBps) {
        if (total <= 0) return -1.0;
        double speed = speedBps > 0 ? speedBps : fallbackBps;
        if (speed <= 0) return -1.0;
        long remaining = Math.max(0, total - completed);
        return remaining / Math.max(1.0, speed);
    }

    public static Object getProgressDisplay() throws Exception {
        if (!progressDisplayResolved) {
            try {
                Class<?> modClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
                progressDisplayMethod = modClass.getMethod("getProgressDisplay");
            } catch (ClassNotFoundException | NoSuchMethodException ignored) {
                progressDisplayMethod = null;
            } finally {
                progressDisplayResolved = true;
            }
        }
        Method m = progressDisplayMethod;
        return m != null ? m.invoke(null) : null;
    }

    private static void ensureDisplayMethods(Object display) {
        Class<?> cls = display.getClass();
        if (cls == cachedDisplayClass) return;
        Method update = null, updateMsg = null, remove = null;
        try {
            update = cls.getMethod("updateJob", String.class, String.class, double.class, int.class, int.class, int.class);
        } catch (NoSuchMethodException ignored) {}
        try {
            updateMsg = cls.getMethod("updateJobMessage", String.class, String.class, String.class);
        } catch (NoSuchMethodException ignored) {}
        try {
            remove = cls.getMethod("removeJob", String.class, String.class);
        } catch (NoSuchMethodException ignored) {}
        cachedUpdateJobMethod = update;
        cachedUpdateJobMessageMethod = updateMsg;
        cachedRemoveJobMethod = remove;
        cachedDisplayClass = cls;
    }

    public static void invokeProgressUpdate(Object display, String playerId, String jobId,
                                            double progress, int completed, int total, double eta) {
        ensureDisplayMethods(display);
        Method m = cachedUpdateJobMethod;
        if (m != null) {
            try {
                m.invoke(display, playerId, jobId, progress, completed, total, 0);
            } catch (Exception ignored) {}
        }

        if (eta >= 0) {
            tryUpdateEta(display, playerId, jobId, progress, eta);
        }
    }

    public static void tryUpdateEta(Object display, String playerId, String jobId, double progress, double eta) {
        ensureDisplayMethods(display);
        Method m = cachedUpdateJobMessageMethod;
        if (m == null) return;
        String msg = formatProgressMessage((int) Math.round(progress), eta);
        try {
            m.invoke(display, playerId, jobId, msg);
        } catch (Exception ignored) {}
    }

    public static void removeScoreboardJob(String playerId, String jobId) {
        if (playerId == null || jobId == null) return;
        try {
            Object display = getProgressDisplay();
            if (display == null) return;
            ensureDisplayMethods(display);
            Method m = cachedRemoveJobMethod;
            if (m != null) m.invoke(display, playerId, jobId);
        } catch (Exception ignored) {}
    }

    private static final long PROGRESS_UPDATE_INTERVAL_MS = 200L;
    private static final double EMA_ALPHA = 0.25;
    private static final int WARMUP_TICKS = 3;

    public static void updateProgressDisplay(WorldAccess worldAccess, QueuedBatch qb, int processed) {
        long now = System.currentTimeMillis();
        if (now - qb.lastDisplayMillis < PROGRESS_UPDATE_INTERVAL_MS) return;

        qb.lastDisplayMillis = now;
        if (!qb.warmupDone && qb.ticksElapsed.get() >= WARMUP_TICKS) {
            qb.warmupDone = true;
        }

        int percent = qb.totalBlocks > 0 ? (int)((processed * 100L) / qb.totalBlocks) : 0;
        String msg = buildProgressMessage(qb, processed, percent);
        sendActionBar(worldAccess, msg);

        try {
            int speedBps = qb.warmupDone ? (int) Math.round(qb.emaBps.get()) : 0;
            updateScoreboardProgress(
                    qb.batch.getSourceId(), qb.batch.getBatchId(), percent, processed, qb.totalBlocks,
                    speedBps, BatchStatsTracker.getGlobalAverageBps());
        } catch (Throwable ignored) {}
    }

    private static String buildProgressMessage(QueuedBatch qb, int processed, int percent) {
        if (!qb.warmupDone) {
            return String.format("BuildPali: Initializing... (%d%%)", percent);
        }

        long elapsedMs = Math.max(1L, System.currentTimeMillis() - qb.progressStartMillis);
        double instantBps = processed * 1000.0 / (double) elapsedMs;
        double prev = qb.emaBps.get();
        double next = prev <= 0 ? instantBps : prev * (1.0 - EMA_ALPHA) + instantBps * EMA_ALPHA;
        qb.emaBps.set(next);

        double remaining = Math.max(0, qb.totalBlocks - processed);
        double eta = next > 0 ? remaining / next : -1.0;

        return formatProgressMessage(percent, eta);
    }
}