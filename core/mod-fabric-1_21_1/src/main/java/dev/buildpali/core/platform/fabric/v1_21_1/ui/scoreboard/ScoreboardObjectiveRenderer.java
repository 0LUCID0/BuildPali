package dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard;

import dev.buildpali.api.ui.ProgressDisplay.JobProgress;
import net.minecraft.scoreboard.ScoreAccess;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles rendering and clearing Minecraft scoreboard objectives for build progress.
 */
public final class ScoreboardObjectiveRenderer {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-progress");
    public static final String OBJECTIVE_NAME = "bp_progress";
    public static final String DISPLAY_NAME = "§e§lBuildPali";
    public static final int MAX_DISPLAY_JOBS = 3;

    private final MinecraftServer server;
    private final Map<String, ReentrantLock> playerLocks = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> playerPreviousLines = new ConcurrentHashMap<>();
    private final Set<String> initializedPlayers = ConcurrentHashMap.newKeySet();

    public ScoreboardObjectiveRenderer(MinecraftServer server) {
        this.server = server;
    }

    private ReentrantLock getPlayerLock(String playerId) {
        return playerLocks.computeIfAbsent(playerId, k -> new ReentrantLock());
    }

    private Set<String> getOrCreatePreviousLines(String playerId) {
        return playerPreviousLines.computeIfAbsent(playerId, k -> ConcurrentHashMap.newKeySet());
    }

    public void updateScoreboardSafe(String playerId, List<JobProgress> jobList,
                                    Map<String, Map<String, Long>> playerJobEta,
                                    Map<String, Map<String, String>> playerJobExtras) {
        if (jobList.isEmpty()) {
            clearProgressInternal(playerId, playerJobEta, playerJobExtras);
            return;
        }

        if (!server.isOnThread()) {
            final List<JobProgress> snapshot = new ArrayList<>(jobList);
            server.execute(() -> updateScoreboardSafe(playerId, snapshot, playerJobEta, playerJobExtras));
            return;
        }

        ServerPlayerEntity player = getPlayer(playerId);
        if (player == null) return;

        ReentrantLock lock = getPlayerLock(playerId);
        if (!lock.tryLock()) {
            final List<JobProgress> snapshot = new ArrayList<>(jobList);
            server.execute(() -> updateScoreboardSafe(playerId, snapshot, playerJobEta, playerJobExtras));
            return;
        }

        try {
            Scoreboard scoreboard = player.getScoreboard();
            if (scoreboard == null) return;

            ScoreboardObjective objective = scoreboard.getNullableObjective(OBJECTIVE_NAME);
            if (objective == null) {
                try {
                    objective = scoreboard.addObjective(
                        OBJECTIVE_NAME,
                        ScoreboardCriterion.DUMMY,
                        Text.literal(DISPLAY_NAME),
                        ScoreboardCriterion.RenderType.INTEGER,
                        true,
                        null
                    );
                } catch (Exception e) {
                    objective = scoreboard.getNullableObjective(OBJECTIVE_NAME);
                    if (objective == null) return;
                }
            }

            initializedPlayers.add(playerId);
            scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);

            Set<String> newLines = new HashSet<>();
            int displayCount = Math.min(jobList.size(), MAX_DISPLAY_JOBS);

            for (int i = 0; i < displayCount; i++) {
                JobProgress job = jobList.get(i);
                String line = ScoreboardProgressFormatter.formatProgressLine(playerId, job, playerJobEta, playerJobExtras);
                newLines.add(line);

                ScoreHolder holder = ScoreHolder.fromName(line);
                ScoreAccess score = scoreboard.getOrCreateScore(holder, objective);
                score.setScore(displayCount - i);
            }

            if (jobList.size() > MAX_DISPLAY_JOBS) {
                int remaining = jobList.size() - MAX_DISPLAY_JOBS;
                String queueLine = "§7+" + remaining + " more...";
                newLines.add(queueLine);
                ScoreHolder holder = ScoreHolder.fromName(queueLine);
                ScoreAccess score = scoreboard.getOrCreateScore(holder, objective);
                score.setScore(0);
            }

            final ScoreboardObjective objFinal = objective;
            Set<String> previousLinesSet = getOrCreatePreviousLines(playerId);
            List<String> previousSnapshot = new ArrayList<>(previousLinesSet);
            for (String prevLine : previousSnapshot) {
                if (!newLines.contains(prevLine)) {
                    try {
                        scoreboard.removeScore(ScoreHolder.fromName(prevLine), objFinal);
                    } catch (Exception ignored) {}
                }
            }

            previousLinesSet.clear();
            previousLinesSet.addAll(newLines);
        } catch (Exception ignored) {
        } finally {
            lock.unlock();
        }
    }

    public void clearProgressInternal(String playerId,
                                     Map<String, Map<String, Long>> playerJobEta,
                                     Map<String, Map<String, String>> playerJobExtras) {
        ServerPlayerEntity player = getPlayer(playerId);
        if (player == null) return;

        ReentrantLock lock = getPlayerLock(playerId);
        if (!lock.tryLock()) {
            server.execute(() -> clearProgressInternal(playerId, playerJobEta, playerJobExtras));
            return;
        }

        try {
            Scoreboard scoreboard = player.getScoreboard();
            if (scoreboard == null) return;

            ScoreboardObjective objective = scoreboard.getNullableObjective(OBJECTIVE_NAME);
            if (objective != null) {
                try {
                    scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, null);
                } catch (Exception ignored) {}

                Set<String> previousLines = playerPreviousLines.get(playerId);
                if (previousLines != null) {
                    List<String> snapshot = new ArrayList<>(previousLines);
                    for (String line : snapshot) {
                        try {
                            scoreboard.removeScore(ScoreHolder.fromName(line), objective);
                        } catch (Exception ignored) {}
                    }
                }

                final ScoreboardObjective objToRemove = objective;
                server.execute(() -> {
                    try {
                        ScoreboardObjective check = scoreboard.getNullableObjective(OBJECTIVE_NAME);
                        if (check != null && check == objToRemove) {
                            scoreboard.removeObjective(objToRemove);
                        }
                    } catch (Exception ignored) {}
                });
            }

            playerPreviousLines.remove(playerId);
            initializedPlayers.remove(playerId);
            playerJobEta.remove(playerId);
            playerJobExtras.remove(playerId);

        } catch (Exception e) {
            LOG.warn("Could not clear the progress display", e);
        } finally {
            lock.unlock();
        }
    }

    public ServerPlayerEntity getPlayer(String playerId) {
        try {
            UUID uuid = UUID.fromString(playerId);
            return server.getPlayerManager().getPlayer(uuid);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void onPlayerDisconnect(String playerId) {
        initializedPlayers.remove(playerId);
        playerLocks.remove(playerId);
        playerPreviousLines.remove(playerId);
    }

    public void clearAll() {
        initializedPlayers.clear();
        playerLocks.clear();
        playerPreviousLines.clear();
    }
}