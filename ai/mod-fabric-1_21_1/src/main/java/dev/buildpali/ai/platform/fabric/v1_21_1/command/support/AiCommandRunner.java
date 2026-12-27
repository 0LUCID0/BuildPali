package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;
import net.minecraft.server.MinecraftServer;


import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommandExecutor;
import dev.buildpali.ai.platform.fabric.v1_21_1.network.AiChatEventBridge;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import dev.buildpali.ai.logic.command.CommandAstValidator;
import dev.buildpali.ai.logic.execution.EditWatch;
import dev.buildpali.api.command.syntax.CommandValidation;
import java.lang.reflect.Method;

/**
 * AI 에이전트가 생성한 명령 시퀀스의 실행 파이프라인.
 *
 * <p>{@code AiCommands}에서 분리된 항목:
 * <ul>
 *   <li>{@code commandExecutors} — 플레이어별 진행상태 트래커 맵</li>
 *   <li>{@code executeCommandsSequentially} / {@code executeNextCommand} — 순차 실행 루프</li>
 *   <li>{@code runSingleCommand} (2개 오버로드) — 명령어 실제 실행</li>
 *   <li>{@code applyFinalUpdates} — 모든 명령 종료 후 조명/청크 갱신</li>
 *   <li>{@code recordToHistoryService} — 히스토리 기록 (호환성 stub)</li>
 *   <li>{@code getPlayerWorkQueue} — Core 모듈 진행 표시 브릿지 (reflection)</li>
 * </ul>
 */
public final class AiCommandRunner {
    private static final Logger LOG = LoggerFactory.getLogger(AiCommandRunner.class);

    private static final long COMMAND_EXECUTOR_TIMEOUT_MS = 15_000L;
    private static final long FINAL_UPDATE_DELAY_MS = 2_000L;
    private static final long ASYNC_COMPLETION_MIN_WAIT_MS = 3_000L;
    private static final long SIMPLE_RUN_TIMEOUT_MS = 5_000L;
    private static final int MAX_REPORTED_FAILURES = 10;
    private static final int MAX_FAILURE_TEXT = 200;

    /** Per player: the failures of the command batch now running, reported to the model when it ends. */
    private static final Map<String, List<String>> batchFailures = new ConcurrentHashMap<>();

    /** 플레이어별 명령 실행 트래커. */
    private static final Map<String, AiCommandExecutor> commandExecutors = new ConcurrentHashMap<>();

    /** Shared daemon pools: scheduled settle-delays (async completion + final-update debounce) and blocking completion waiters. */
    private static final ScheduledExecutorService SCHEDULER =
            Executors.newScheduledThreadPool(2, daemonFactory("AI-Command-Sched"));
    private static final ExecutorService WAIT_POOL =
            Executors.newCachedThreadPool(daemonFactory("AI-Command-Waiter"));

    private static ThreadFactory daemonFactory(String name) {
        AtomicInteger n = new AtomicInteger();
        return r -> {
            Thread t = new Thread(r, name + "-" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
    }

    private AiCommandRunner() {}

    // ------------------------------------------------------------------
    // Public entry point

    public static void executeCommandsSequentially(final ServerCommandSource source,
                                                   final List<String> cmds,
                                                   final String playerId,
                                                   final AiRuntime rt,
                                                   final boolean autoExecute) {
        executeCommandsSequentially(source, cmds, playerId, rt, autoExecute, null, null);
    }

    public static void executeCommandsSequentially(final ServerCommandSource source,
                                                   final List<String> cmds,
                                                   final String playerId,
                                                   final AiRuntime rt,
                                                   final boolean autoExecute,
                                                   final String turnId,
                                                   final String jobId) {
        if (cmds == null || cmds.isEmpty()) return;

        commandExecutors.put(playerId, new AiCommandExecutor(COMMAND_EXECUTOR_TIMEOUT_MS));
        batchFailures.remove(playerId);

        final AtomicInteger completedCommands = new AtomicInteger(0);
        final int totalCommands = cmds.size();

        ServerPlayerEntity player = source.getPlayer();
        if (player != null) {
            String resolvedJobId = (jobId != null && !jobId.isBlank())
                    ? jobId
                    : ("ai_agent_" + playerId + "_" + System.currentTimeMillis());
            try {
                PlayerWorkQueue playerWorkQueue = getPlayerWorkQueue();
                if (playerWorkQueue != null) {
                    playerWorkQueue.registerJob(resolvedJobId, "AI Building");
                }
                source.getServer().getCommandManager().executeWithPrefix(source, "/bp history compound start AI Build: " + resolvedJobId);
            } catch (Exception e) {
                LOG.debug("Progress tracking or compound start unavailable (ignored): {}", e.getMessage());
            }
        }

        executeNextCommand(source, cmds, 0, playerId, rt, autoExecute, completedCommands, totalCommands, turnId);
    }

    private static void executeNextCommand(final ServerCommandSource source,
                                           final List<String> cmds,
                                           final int index,
                                           final String playerId,
                                           final AiRuntime rt,
                                           final boolean autoExecute,
                                           final AtomicInteger completedCommands,
                                           final int totalCommands,
                                           final String turnId) {
        if (index >= cmds.size()) {
            final int successCount = completedCommands.get();
            final ServerPlayerEntity player = source.getPlayer();
            final boolean structured = AiChatEventBridge.supportsStructured(player);
            rt.getHistory().recordBuildSession(playerId, "AI Build", cmds);
            List<String> failures = batchFailures.remove(playerId);
            rt.getSession(playerId).noteForNextTurn(resultNote(successCount, totalCommands, failures == null ? List.of() : failures));
            String updatingMsg = Text.translatable("ai.run.updating").getString();
            AiChatEventBridge.sendStatus(player, turnId, updatingMsg);
            if (!structured) {
                source.sendFeedback(() -> Text.translatable("ai.run.finished_summary", successCount, totalCommands), false);
                source.sendFeedback(() -> Text.translatable("ai.run.updating"), false);
            }

            // let the last async edits settle, then apply final updates on the server thread.
            // (never Thread.sleep the server thread: schedule off-thread, hop back on with server.execute)
            SCHEDULER.schedule(() -> source.getServer().execute(() -> {
                applyFinalUpdates(source, playerId);
                try {
                    source.getServer().getCommandManager().executeWithPrefix(source, "/bp history compound end");
                } catch (Exception ignored) {}
                String donePlain = Text.translatable("ai.run.finished_summary_plain", successCount, totalCommands).getString();
                AiChatEventBridge.sendDone(player, turnId, successCount, totalCommands, donePlain);
                if (structured) {
                    source.sendFeedback(() -> Text.translatable("ai.run.finished_summary", successCount, totalCommands), false);
                } else {
                    source.sendFeedback(() -> Text.translatable("ai.run.update_done"), false);
                }
                commandExecutors.remove(playerId);
                AiContextSupport.initialAnchorStrings.remove(playerId);
            }), FINAL_UPDATE_DELAY_MS, TimeUnit.MILLISECONDS);
            return;
        }

        final String originalCmd = cmds.get(index);
        LOG.debug("Processing command {}/{}: {}", index + 1, cmds.size(), originalCmd);
        final String cmd = AiSpatialAnchorHelper.applyOffsetCommand(originalCmd, playerId, AiSpatialAnchorHelper.declaresAt(source));
        final int nextIndex = index + 1;
        final int totalCmds = cmds.size();

        double progress = (index * 100.0) / totalCmds;
        ServerPlayerEntity player = source.getPlayer();
        if (player != null) {
            player.sendMessage(Text.translatable("ai.run.progress_actionbar",
                index + 1, totalCmds, String.format("%.0f", progress)), true);
        }

        if (cmd == null || cmd.isBlank()) {
            LOG.warn("Command is null or blank, skipping");
            if (!AiChatEventBridge.supportsStructured(player)) {
                source.sendFeedback(() -> Text.translatable("ai.cmd.skip_no_offset", originalCmd), false);
            }
            source.getServer().execute(() ->
                executeNextCommand(source, cmds, nextIndex, playerId, rt, autoExecute, completedCommands, totalCmds, turnId));
            return;
        }

        if (!cmd.equals(originalCmd)) {
            LOG.debug("Anchor applied to command: {}", cmd);
        }

        String progressMsg = AiTextSupport.getProgressMessage(cmd, nextIndex, totalCmds);
        LOG.debug("{}", progressMsg);

        if (autoExecute) {
            AiChatEventBridge.sendProgress(player, turnId, nextIndex, totalCmds, AiTextSupport.getActionLabel(cmd));
            // a fresh executor per command: a late scheduled completion can only touch this command's latch, never the next one's
            final AiCommandExecutor executor = new AiCommandExecutor(COMMAND_EXECUTOR_TIMEOUT_MS);
            commandExecutors.put(playerId, executor);
            executor.markStarted();
            // until the command's edits finish, block-entity writes for this player are the AI's (released below)
            BlockEntityWriteScope.enterAi(playerId);

            try {
                runSingleCommand(source, cmd, executor);
            } catch (Exception e) {
                LOG.error("Error executing command: {}", cmd, e);
                executor.markFailed(e);   // preserves the failure; do not markCompleted() after (it would clear the error)
                Text execErr = Text.translatable("ai.run.exec_error", cmd, e.getMessage());
                AiChatEventBridge.sendStatus(player, turnId, execErr.getString());
                if (!AiChatEventBridge.supportsStructured(player)) {
                    source.sendError(execErr);
                }
            }

            rt.recordAiCommand(playerId, cmd, cmd);
            recordToHistoryService(source.getServer(), playerId, cmd);

            WAIT_POOL.execute(() -> {
                boolean completed;
                try {
                    completed = executor.waitForCompletion();
                } finally {
                    BlockEntityWriteScope.exitAi(playerId);
                }
                if (!completed && executor.getLastError() == null) {
                    LOG.warn("Command timeout, continuing to next command");
                }
                if (completed && executor.getLastError() == null) {
                    completedCommands.incrementAndGet();
                    LOG.debug("Command done: {} edits={} changed={} seed={}", cmd, executor.getEditIds(), executor.getChangedBlocks(), executor.getSeed());
                } else {
                    // a timeout is a failure too: the edit may still be running or may never have started
                    String why = executor.getLastError() != null
                            ? String.valueOf(executor.getLastError().getMessage())
                            : "did not finish in " + (COMMAND_EXECUTOR_TIMEOUT_MS / 1000) + " s";
                    LOG.warn("Command failed (skipping increment): {} error: {}", cmd, why);
                    if (why.length() > MAX_FAILURE_TEXT) why = why.substring(0, MAX_FAILURE_TEXT) + "...";
                    batchFailures.computeIfAbsent(playerId, k -> new java.util.concurrent.CopyOnWriteArrayList<>()).add("/" + cmd + " -> " + why);
                }
                // per-command chunk/light refresh was redundant with applyFinalUpdates(); it now runs once at batch end
                source.getServer().execute(() ->
                        executeNextCommand(source, cmds, nextIndex, playerId, rt, autoExecute, completedCommands, totalCmds, turnId));
            });
        } else {
            rt.setPending(playerId, cmds.subList(index, cmds.size()), turnId);
            if (!AiChatEventBridge.supportsStructured(player)) {
                source.sendFeedback(() -> Text.translatable("ai.run.confirm"), false);
                source.sendFeedback(() -> Text.translatable("ai.run.next_command", cmd), false);
                source.sendFeedback(() -> Text.translatable("ai.run.approve_reject"), false);
            }
        }
    }

    // ------------------------------------------------------------------
    // Single command execution

    public static void runSingleCommand(ServerCommandSource source, String cmd, AiCommandExecutor executor) {
        try {
            String tempCmd = cmd;
            tempCmd = tempCmd.trim();
            if (tempCmd.startsWith("/")) {
                tempCmd = tempCmd.substring(1).trim();
            }

            String lower = tempCmd.toLowerCase(Locale.ROOT);
            boolean isVanilla = lower.startsWith("setblock ") ||
                               lower.startsWith("fill ") ||
                               lower.startsWith("clone ") ||
                               lower.startsWith("execute ") ||
                               lower.startsWith("particle ") ||
                               lower.startsWith("playsound ") ||
                               lower.startsWith("summon ") ||
                               lower.startsWith("say ") ||
                               lower.startsWith("tellraw ");

            if (!tempCmd.startsWith("bp ") && !tempCmd.startsWith("bp.") && !tempCmd.startsWith("bp_") && !isVanilla) {
                if (tempCmd.startsWith("bp")) {
                    tempCmd = "bp " + tempCmd.substring(2).trim();
                } else {
                    if (lower.startsWith("generate ") || lower.startsWith("edit ") || lower.startsWith("selection ") ||
                        lower.startsWith("clipboard ") || lower.startsWith("terrain ") ||
                        lower.startsWith("brush ") || lower.startsWith("util ") || lower.startsWith("gen ") || lower.startsWith("clip ")
                        || lower.startsWith("schematic ") || lower.startsWith("near ") || lower.startsWith("navigate ")) {
                        tempCmd = "bp " + tempCmd;
                    }
                }
            }

            String cleanCmd = tempCmd;
            if (cleanCmd.isEmpty()) {
                LOG.warn("Empty command: {}", cmd);
                executor.markFailed(new IllegalArgumentException("Empty command"));
                source.sendError(Text.translatable("ai.run.empty_command", cmd));
                return;

            }

            CommandAstValidator validator = new CommandAstValidator();
            CommandAstValidator.ValidationReport report = validator.validate(cleanCmd, "1.21.1");
            if (!report.isValid()) {
                LOG.warn("Command AST validation issue in /{}: {}", cleanCmd, report.getErrors());
                if (report.getSuggestedCommand() != null && !report.getSuggestedCommand().equals(cleanCmd)) {
                    cleanCmd = report.getSuggestedCommand();
                }
            }

            if (cleanCmd.startsWith("bp ") && CommandValidation.isAvailable() && source.getServer() != null) {
                CommandValidation.Result vr = CommandValidation.validate(
                    source.getServer().getCommandManager().getDispatcher(), source, cleanCmd);
                if (!vr.valid) {
                    String formatted = vr.formatError();
                    source.sendError(Text.literal(formatted));
                    executor.markFailed(new IllegalArgumentException(formatted));
                    return;
                }
            }

            LOG.debug("Executing command: /{} (source={})", cleanCmd, source.getName());

            final String finalCmd = cleanCmd;
            var mgr = source.getServer().getCommandManager();
            CapturedOutput captured = new CapturedOutput(source);
            final String pid = source.getPlayer() != null ? source.getPlayer().getUuidAsString() : "console";
            // opened before dispatch so an edit that starts and finishes inside the dispatch is still seen
            final EditWatch watch = EditWatch.open(pid);

            try {
                LOG.debug("Dispatching command: /{}", cleanCmd);
                // the command's own block-entity writes are the AI's (a run also holds this until its edits finish)
                String aiPlayer = source.getPlayer() != null ? source.getPlayer().getUuidAsString() : null;
                int result;
                BlockEntityWriteScope.enterAi(aiPlayer);
                try {
                    // past CommandManager, so the line is filled here
                    result = mgr.getDispatcher().execute(CommandValidation.fillLine(source, cleanCmd), source.withOutput(captured));
                } finally {
                    BlockEntityWriteScope.exitAi(aiPlayer);
                }
                LOG.debug("Command dispatched: /{} -> {}", cleanCmd, result);

                if (result <= 0) {
                    // the command answered with an error (no selection, unknown block, ...) or did nothing
                    watch.close();
                    String why = captured.lastLine();
                    executor.markFailed(new IllegalStateException(why.isEmpty() ? "the command reported no success" : why));
                } else {
                    // done when every edit that started under the watch has finished (by edit ID) and the player's
                    // job queue is empty; one that did its work in the dispatch is done at the first check.
                    final long startTime = System.currentTimeMillis();
                    final long timeoutMs = COMMAND_EXECUTOR_TIMEOUT_MS;
                    SCHEDULER.schedule(new Runnable() {
                        @Override
                        public void run() {
                            int activeJobs = getActiveJobCount(pid);
                            long elapsed = System.currentTimeMillis() - startTime;
                            if (activeJobs == 0 && !watch.hasPending()) {
                                watch.close();
                                LOG.debug("Command finished in {}ms: {} edits={}", elapsed, finalCmd, watch.editIds());
                                if (watch.refusal() != null) {
                                    executor.markFailed(new IllegalStateException(watch.refusal()));
                                } else if (watch.wasReverted()) {
                                    executor.markFailed(new IllegalStateException("the edit was cancelled and rolled back"));
                                } else {
                                    executor.markCompleted(watch.editIds(), watch.changedBlocks(), watch.seed());
                                }
                            } else if (elapsed >= timeoutMs) {
                                watch.close();
                                executor.markFailed(new java.util.concurrent.TimeoutException(
                                        "the edit did not finish in " + (timeoutMs / 1000) + " s"));
                            } else {
                                SCHEDULER.schedule(this, 100, TimeUnit.MILLISECONDS);
                            }
                        }
                    }, 100, TimeUnit.MILLISECONDS);
                }
            } catch (Exception executeEx) {
                watch.close();
                LOG.error("Exception during command execution: {} - {}",
                        executeEx.getClass().getSimpleName(), executeEx.getMessage(), executeEx);
                executor.markFailed(executeEx);
                throw executeEx;
            }
        } catch (Exception e) {
            LOG.error("Command execution failed: {} ({})", cmd, e.getClass().getName(), e);
            executor.markFailed(e);
            source.sendError(Text.translatable("ai.run.exec_failed", e.getMessage()));
        }
    }

    public static void runSingleCommand(ServerCommandSource source, String cmd) {
        runSingleCommand(source, cmd, new AiCommandExecutor(SIMPLE_RUN_TIMEOUT_MS));
    }

    /**
     * Passes a command's answers on to whoever ran it (the player, or the server console) and keeps them, so a
     * failed command's own message can be reported to the model.
     */
    static final class CapturedOutput implements CommandOutput {
        private final CommandOutput target;
        private final List<String> lines = new java.util.concurrent.CopyOnWriteArrayList<>();

        CapturedOutput(ServerCommandSource source) {
            ServerPlayerEntity player = source.getPlayer();
            this.target = player != null ? player : source.getServer();
        }

        @Override public void sendMessage(Text message) {
            lines.add(message.getString());
            target.sendMessage(message);
        }
        @Override public boolean shouldReceiveFeedback() { return true; }
        @Override public boolean shouldTrackOutput() { return true; }
        @Override public boolean shouldBroadcastConsoleToOps() { return target.shouldBroadcastConsoleToOps(); }

        /** @return the last non-blank line the command sent, or empty. */
        String lastLine() {
            for (int i = lines.size() - 1; i >= 0; i--) {
                String l = lines.get(i).trim();
                if (!l.isEmpty()) return l;
            }
            return "";
        }
    }

    /**
     * The note the model gets in front of the next user message: how many of its commands ran, and each failure with
     * the command's own message, so it can correct them instead of assuming they worked.
     */
    static String resultNote(int succeeded, int total, List<String> failures) {
        if (failures.isEmpty()) return "[Results of your last commands: all " + total + " succeeded.]";
        StringBuilder sb = new StringBuilder("[Results of your last commands: ")
                .append(succeeded).append('/').append(total).append(" succeeded. Failed:");
        int shown = Math.min(failures.size(), MAX_REPORTED_FAILURES);
        for (int i = 0; i < shown; i++) sb.append("\n- ").append(failures.get(i));
        if (failures.size() > shown) sb.append("\n- ... and ").append(failures.size() - shown).append(" more");
        return sb.append(']').toString();
    }

    // ------------------------------------------------------------------
    // Final updates / history

    public static void applyFinalUpdates(ServerCommandSource source, String playerId) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player == null) return;

            ServerWorld world = source.getWorld();
            BlockPos playerPos = player.getBlockPos();

            BlockPos.Mutable lightPos = new BlockPos.Mutable();
            for (int x = playerPos.getX() - 16; x <= playerPos.getX() + 16; x += 8) {
                for (int z = playerPos.getZ() - 16; z <= playerPos.getZ() + 16; z += 8) {
                    try {
                        world.getLightingProvider().checkBlock(lightPos.set(x, playerPos.getY(), z));
                    } catch (Exception ignored) {}
                }
            }

            try {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        int chunkX = (playerPos.getX() >> 4) + dx;
                        int chunkZ = (playerPos.getZ() >> 4) + dz;
                        var chunk = world.getChunk(chunkX, chunkZ);
                        if (chunk != null) chunk.setNeedsSaving(true);
                    }
                }
            } catch (Exception ignored) {}
        } catch (Exception e) {
            LOG.warn("Failed to apply final updates", e);
        }
    }

    public static void recordToHistoryService(MinecraftServer server, String playerId, String cmd) {
        try {
            AiRuntime rt = BuildPaliAiFabricMod.getRuntime();
            if (rt != null) {
                LOG.debug("Command recorded to history service: {}", cmd);
            }
        } catch (Exception e) {
            LOG.warn("Failed to record command to history", e);
        }
    }

    // ------------------------------------------------------------------
    // PlayerWorkQueue bridge (Core 모듈 reflection)

    public static int getActiveJobCount(String playerId) {
        if (playerId == null || playerId.isEmpty() || "console".equals(playerId)) {
            return 0;
        }
        try {
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Method m = coreModClass.getMethod("getOrCreatePlayerWorkQueue", String.class);
            Object queue = m.invoke(null, playerId);
            if (queue != null) {
                Method getActive = queue.getClass().getMethod("getActiveCount");
                return ((Number) getActive.invoke(queue)).intValue();
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    public static PlayerWorkQueue getPlayerWorkQueue() {
        try {
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object workQueueObj = coreModClass.getMethod("getPlayerWorkQueue").invoke(null);
            return (PlayerWorkQueue) workQueueObj;
        } catch (Exception e) {
            return null;
        }
    }

    public interface PlayerWorkQueue {
        void registerJob(String jobId, String jobName) throws Exception;
        void updateJobProgress(String jobId, double progress, int completed, int total) throws Exception;
        void removeJob(String jobId) throws Exception;
        void finishJob();
        int getActiveCount();
    }
}

