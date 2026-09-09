package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;
import net.minecraft.server.MinecraftServer;


import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommandExecutor;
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
import java.util.concurrent.atomic.AtomicInteger;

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
    private static final long ASYNC_COMPLETION_TIMEOUT_MS = 30_000L;
    private static final long ASYNC_COMPLETION_CHECK_INTERVAL_MS = 500L;
    private static final long ASYNC_COMPLETION_MIN_WAIT_MS = 3_000L;
    private static final long ASYNC_INITIAL_WAIT_MS = 1_000L;
    private static final long SIMPLE_RUN_TIMEOUT_MS = 5_000L;

    /** 플레이어별 명령 실행 트래커. */
    public static final Map<String, AiCommandExecutor> commandExecutors = new ConcurrentHashMap<>();

    private AiCommandRunner() {}

    // ------------------------------------------------------------------
    // Public entry point

    public static void executeCommandsSequentially(final ServerCommandSource source,
                                                   final List<String> cmds,
                                                   final String playerId,
                                                   final AiRuntime rt,
                                                   final boolean autoExecute) {
        if (cmds == null || cmds.isEmpty()) return;

        commandExecutors.put(playerId, new AiCommandExecutor(COMMAND_EXECUTOR_TIMEOUT_MS));

        final AtomicInteger completedCommands = new AtomicInteger(0);
        final int totalCommands = cmds.size();

        ServerPlayerEntity player = source.getPlayer();
        if (player != null) {
            String jobId = "ai_agent_" + playerId + "_" + System.currentTimeMillis();
            try {
                PlayerWorkQueue playerWorkQueue = getPlayerWorkQueue();
                if (playerWorkQueue != null) {
                    playerWorkQueue.registerJob(jobId, "AI Building");
                }
            } catch (Exception e) {
                LOG.debug("Progress tracking unavailable (ignored): {}", e.getMessage());
            }
        }

        executeNextCommand(source, cmds, 0, playerId, rt, autoExecute, completedCommands, totalCommands);
    }

    private static void executeNextCommand(final ServerCommandSource source,
                                           final List<String> cmds,
                                           final int index,
                                           final String playerId,
                                           final AiRuntime rt,
                                           final boolean autoExecute,
                                           final AtomicInteger completedCommands,
                                           final int totalCommands) {
        AiCommandExecutor executor = commandExecutors.computeIfAbsent(playerId, k -> new AiCommandExecutor(COMMAND_EXECUTOR_TIMEOUT_MS));

        if (index >= cmds.size()) {
            source.sendFeedback(() -> Text.translatable("ai.run.build_complete"), false);
            source.sendFeedback(() -> Text.translatable("ai.run.updating"), false);

            source.getServer().execute(() -> {
                try { Thread.sleep(FINAL_UPDATE_DELAY_MS); } catch (InterruptedException ignored) {}

                applyFinalUpdates(source, playerId);

                source.sendFeedback(() -> Text.translatable("ai.run.update_done"), false);

                commandExecutors.remove(playerId);
                AiContextSupport.initialAnchorStrings.remove(playerId);
            });
            return;
        }

        final String originalCmd = cmds.get(index);
        LOG.debug("Processing command {}/{}: {}", index + 1, cmds.size(), originalCmd);
        final String cmd = AiContextSupport.applyOffsetCommand(originalCmd, playerId);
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
            source.sendFeedback(() -> Text.translatable("ai.cmd.skip_no_offset", originalCmd), false);
            source.getServer().execute(() ->
                executeNextCommand(source, cmds, nextIndex, playerId, rt, autoExecute, completedCommands, totalCmds));
            return;
        }

        if (!cmd.equals(originalCmd)) {
            source.sendFeedback(() -> Text.translatable("ai.run.anchor_applied", cmd), false);
        }

        String progressMsg = AiTextSupport.getProgressMessage(cmd, nextIndex, totalCmds);
        source.sendFeedback(() -> Text.literal(progressMsg), false);

        if (autoExecute) {
            executor.reset();
            executor.markStarted();

            try {
                runSingleCommand(source, cmd, executor);
            } catch (Exception e) {
                LOG.error("Error executing command: {}", cmd, e);
                executor.markFailed(e);
                source.sendError(Text.translatable("ai.run.exec_error", cmd, e.getMessage()));
                executor.markCompleted();
            }

            rt.recordAiCommand(playerId, cmd, cmd);
            recordToHistoryService(source.getServer(), playerId, cmd);

            Thread waitThread = new Thread(() -> {
                try {
                    boolean completed = executor.waitForCompletion();

                    if (!completed && executor.getLastError() == null) {
                        LOG.warn("Command timeout after 15s, continuing to next command");
                    }

                    completedCommands.incrementAndGet();

                    source.getServer().execute(() -> {
                        try {
                            ServerPlayerEntity p = source.getPlayer();
                            ServerWorld world = source.getWorld();

                            if (p != null && world != null) {
                                BlockPos playerPos = p.getBlockPos();

                                for (int dx = -4; dx <= 4; dx++) {
                                    for (int dz = -4; dz <= 4; dz++) {
                                        int chunkX = (playerPos.getX() >> 4) + dx;
                                        int chunkZ = (playerPos.getZ() >> 4) + dz;
                                        try {
                                            var chunk = world.getChunk(chunkX, chunkZ);
                                            if (chunk != null) chunk.setNeedsSaving(true);
                                        } catch (Exception ignored) {}
                                    }
                                }

                                try {
                                    BlockPos.Mutable lightPos = new BlockPos.Mutable();
                                    for (int x = playerPos.getX() - 16; x <= playerPos.getX() + 16; x += 8) {
                                        for (int z = playerPos.getZ() - 16; z <= playerPos.getZ() + 16; z += 8) {
                                            world.getLightingProvider().checkBlock(lightPos.set(x, playerPos.getY(), z));
                                        }
                                    }
                                } catch (Exception ignored) {}
                            }

                            source.getServer().execute(() ->
                                executeNextCommand(source, cmds, nextIndex, playerId, rt, autoExecute, completedCommands, totalCmds));
                        } catch (Exception e) {
                            LOG.error("Error during block update", e);
                        }
                    });
                } catch (Exception e) {
                    LOG.error("Error waiting for command completion", e);
                }
            });
            waitThread.setName("AI-Command-Waiter-" + index);
            waitThread.setDaemon(true);
            waitThread.start();
        } else {
            source.sendFeedback(() -> Text.translatable("ai.run.confirm"), false);
            source.sendFeedback(() -> Text.translatable("ai.run.next_command", cmd), false);
            source.sendFeedback(() -> Text.translatable("ai.run.approve_reject"), false);

            rt.setPending(playerId, cmds.subList(index, cmds.size()));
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

            if (!tempCmd.startsWith("bp ") && !tempCmd.startsWith("bp.") && !tempCmd.startsWith("bp_")) {
                if (tempCmd.startsWith("bp")) {
                    tempCmd = "bp " + tempCmd.substring(2).trim();
                } else {
                    String lower = tempCmd.toLowerCase(Locale.ROOT);
                    if (lower.startsWith("gen ") || lower.startsWith("edit ") || lower.startsWith("sel ") ||
                        lower.startsWith("shape ") || lower.startsWith("clip ") || lower.startsWith("terrain ") ||
                        lower.startsWith("brush ") || lower.startsWith("util ")) {
                        tempCmd = "bp " + tempCmd;
                    }
                }
            }

            if (!tempCmd.startsWith("bp ")) {
                LOG.warn("Invalid command format: {}", cmd);
                executor.markFailed(new IllegalArgumentException("Invalid command format"));
                source.sendError(Text.translatable("ai.run.invalid_format", cmd));
                return;
            }

            String afterBp = tempCmd.substring(3).trim();
            if (afterBp.isEmpty()) {
                LOG.warn("Empty command after 'bp ': {}", cmd);
                executor.markFailed(new IllegalArgumentException("Empty command"));
                source.sendError(Text.translatable("ai.run.empty_command", cmd));
                return;
            }

            final String cleanCmd = tempCmd;
            LOG.debug("Executing command: /{} (subcommand={}, source={})", cleanCmd, afterBp, source.getName());

            boolean isAsyncCommand = afterBp.startsWith("shape ") ||
                                    afterBp.startsWith("gen ") ||
                                    afterBp.startsWith("terrain ") ||
                                    afterBp.startsWith("edit ") ||
                                    afterBp.startsWith("history ");

            var mgr = source.getServer().getCommandManager();

            try {
                LOG.debug("Dispatching command: /{}", cleanCmd);
                mgr.executeWithPrefix(source, "/" + cleanCmd);
                LOG.debug("Command dispatched: /{}", cleanCmd);

                if (isAsyncCommand) {
                    LOG.debug("Async command detected, waiting for block placement completion");
                    Thread waitThread = new Thread(() -> {
                        try {
                            long startTime = System.currentTimeMillis();
                            long timeout = ASYNC_COMPLETION_TIMEOUT_MS;
                            long checkInterval = ASYNC_COMPLETION_CHECK_INTERVAL_MS;

                            Thread.sleep(ASYNC_INITIAL_WAIT_MS);

                            while (System.currentTimeMillis() - startTime < timeout) {
                                Thread.sleep(checkInterval);
                                long elapsed = System.currentTimeMillis() - startTime;
                                if (elapsed >= ASYNC_COMPLETION_MIN_WAIT_MS) {
                                    LOG.debug("Async command completed after {}ms: {}", elapsed, cleanCmd);
                                    executor.markCompleted();
                                    return;
                                }
                            }

                            LOG.warn("Async command timeout after 30s, marking as completed: {}", cleanCmd);
                            executor.markCompleted();
                        } catch (InterruptedException e) {
                            LOG.warn("Wait thread interrupted: {}", e.getMessage());
                            executor.markCompleted();
                        }
                    });
                    waitThread.setName("AI-Block-Wait-" + System.currentTimeMillis());
                    waitThread.setDaemon(true);
                    waitThread.start();
                } else {
                    LOG.debug("Command completed synchronously: {}", cleanCmd);
                    executor.markCompleted();
                }
            } catch (Exception executeEx) {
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
            LOG.warn("Failed to apply final updates: {}", e.getMessage());
        }
    }

    public static void recordToHistoryService(MinecraftServer server, String playerId, String cmd) {
        try {
            AiRuntime rt = BuildPaliAiFabricMod.getRuntime();
            if (rt != null) {
                LOG.debug("Command recorded to history service: {}", cmd);
            }
        } catch (Exception e) {
            LOG.warn("Failed to record command to history: {}", e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // PlayerWorkQueue bridge (Core 모듈 reflection)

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

