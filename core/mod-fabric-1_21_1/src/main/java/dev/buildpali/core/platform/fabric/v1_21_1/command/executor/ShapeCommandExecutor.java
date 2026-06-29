package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommands;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.BlockCountEstimator;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SpeedEstimator;
import dev.buildpali.core.platform.fabric.v1_21_1.command.parser.BlockArgumentParser;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Executes shape commands asynchronously with progress tracking.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public final class ShapeCommandExecutor {
    private static final Logger LOGGER = Logger.getLogger(ShapeCommandExecutor.class.getName());

    private ShapeCommandExecutor() {}

    /**
     * Execute shape command using player position.
     */
    public static int execute(CommandContext<ServerCommandSource> ctx, String command) {
        return execute(ctx, command, null, null);
    }

    /**
     * Execute shape command with optional custom coordinates.
     */
    public static int execute(CommandContext<ServerCommandSource> ctx, String command, int[] coords) {
        return execute(ctx, command, coords, null);
    }

    /**
     * Execute shape command with optional custom coordinates and completion callback.
     * @param onComplete callback to invoke when command execution completes (success or failure)
     */
    public static int execute(CommandContext<ServerCommandSource> ctx, String command, int[] coords, Runnable onComplete) {
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            ServerWorld world = source.getWorld();
            String playerId = player.getUuidAsString();

            // ✅ 명령어 문자열에서 좌표 자동 추출 (Shape 명령어의 경우)
            String cmd = command.trim();
            int[] extractedCoords = null;

            if (coords == null && cmd.contains(" ")) {
                String[] parts = cmd.split("\\s+");
                if (parts.length >= 3) {
                    try {
                        // 마지막 3개 숫자를 좌표로 추출
                        int x = Integer.parseInt(parts[parts.length - 3]);
                        int y = Integer.parseInt(parts[parts.length - 2]);
                        int z = Integer.parseInt(parts[parts.length - 1]);
                        // 명령어에서 좌표 제거
                        cmd = String.join(" ", java.util.Arrays.copyOfRange(parts, 0, parts.length - 3));
                        extractedCoords = new int[]{x, y, z};  // ✅ 추출한 좌표 저장
                    } catch (NumberFormatException e) {
                        // 좌표가 아니면 무시
                    }
                }
            } else if (coords != null) {
                extractedCoords = coords;  // ✅ 전달된 좌표 사용
            }

            final String finalCmd = cmd;
            final int[] finalCoords = extractedCoords;  // ✅ 최종 좌표
            PlayerWorkQueue workQueue = PlayerWorkQueue.getOrCreate(playerId);
            workQueue.startJob(() -> executeAsync(source, player, world, playerId, finalCmd, finalCoords, workQueue, onComplete));

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error: " + e.getMessage());
            if (onComplete != null) onComplete.run();
            return 0;
        }
    }

    private static void executeAsync(
            ServerCommandSource source,
            ServerPlayerEntity player,
            ServerWorld world,
            String playerId,
            String command,
            int[] coords,  // ✅ 좌표 파라미터 추가
            PlayerWorkQueue workQueue,
            Runnable onComplete) {

        CompletableFuture.runAsync(() -> {
            final long startTime = System.currentTimeMillis();
            String sessionId = "shape-" + System.currentTimeMillis() + "-" + player.getName().getString();

            LOGGER.log(Level.INFO, "=== Shape Command Started ===");
            LOGGER.log(Level.INFO, "Command: " + command);
            LOGGER.log(Level.INFO, "Player: " + player.getName().getString());

            try {
                Scheduler scheduler = new FabricScheduler(source.getServer());
                WorldAccess worldAccess = new FabricWorldAccess(world);

                HistoryService historyService = CommandServices.getHistoryService();
                BatchQueue batchQueue = createBatchQueue(scheduler, worldAccess, historyService);

                Supplier<BuildPaliConfig> configSupplier = CommandServices.getConfigSupplier();
                BuildPaliConfig initialConfig = configSupplier != null ? configSupplier.get() : null;
                int tickBudgetInitial = initialConfig != null ? initialConfig.getTickTimeBudgetMs() : 5;
                int fallbackBpsInit = Math.max(1, tickBudgetInitial * 40000);

                final SpeedEstimator jobEstimator = new SpeedEstimator(0.2, fallbackBpsInit);
                batchQueue.setRateLimit(fallbackBpsInit);

                String jobName = command.split(" ")[0];
                scheduler.runSync(() -> workQueue.registerJob(sessionId, jobName));

                final AtomicBoolean isRunning = new AtomicBoolean(true);
                final AtomicBoolean isCancelled = new AtomicBoolean(false);
                final AtomicBoolean isPaused = new AtomicBoolean(false);
                final AtomicInteger totalBlocksRef = new AtomicInteger(0);

                workQueue.registerCancellationFlag(sessionId, isCancelled);
                workQueue.registerPauseFlag(sessionId, isPaused);
                workQueue.registerBatchQueue(sessionId, batchQueue);

                scheduler.runSync(() -> player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.start", "job", jobName), true));

                final AtomicInteger lastCompletedRef = new AtomicInteger(-1);
                final AtomicBoolean wasPausedRef = new AtomicBoolean(false);
                final AtomicReference<ScheduledFuture<?>> speedFutureRef = new AtomicReference<>();

                ScheduledExecutorService sharedScheduler = CommandServices.getSharedScheduler();
                speedFutureRef.set(scheduleSpeedFuture(sharedScheduler, batchQueue, isRunning, isCancelled, isPaused,
                        lastCompletedRef, wasPausedRef, jobEstimator, tickBudgetInitial, fallbackBpsInit,
                        scheduler, player, playerId, workQueue, sessionId, jobName, totalBlocksRef));

                AsyncEditSession session = new AsyncEditSession(playerId, batchQueue);

                BlockProvider blockProvider = blockName -> {
                    LOGGER.log(Level.INFO, "BlockProvider.getBlock called with: " + blockName);
                    try {
                        Block result = createBlockProvider(blockName);
                        LOGGER.log(Level.INFO, "BlockProvider.getBlock success: " + blockName + " -> " + result.getId());
                        return result;
                    } catch (Exception e) {
                        LOGGER.log(Level.SEVERE, "BlockProvider.getBlock failed for: " + blockName + " - " + e.getMessage());
                        throw e;
                    }
                };

                // Get history service for undo/redo
                HistoryService histSvc = CommandServices.getHistoryService();
                LOGGER.log(Level.INFO, "HistoryService retrieved: " + (histSvc != null ? "AVAILABLE" : "NULL"));
                if (histSvc == null) {
                    LOGGER.log(Level.WARNING, "HistoryService is null! CommandServices.getHistoryService() returned null");
                }

                // Create WorldEditCommands with sourceId and historyService
                WorldEditCommands commands = new WorldEditCommands(session, blockProvider, worldAccess, playerId, histSvc);
                LOGGER.log(Level.INFO, "WorldEditCommands created with historyService: " + (histSvc != null ? "AVAILABLE" : "NULL"));

                // ── Set player position so commands without explicit coords use player foot ──
                commands.setPosition(dev.buildpali.api.world.BlockPos3i.of(
                        (int) player.getX(), (int) player.getY(), (int) player.getZ()));


                SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (sel != null && sel.isComplete()) {
                    commands.setSelection(sel.getPos1(), sel.getPos2());
                } else if (sel != null && sel.getHPos1() != null && sel.getHPos2() != null) {
                    // Fallback for wand-based long-range selection
                    commands.setSelection(sel.getHPos1(), sel.getHPos2());
                }

                // ── Pass per-player mask state to WorldEditCommands ──
                if (sel != null) {
                    String maskExpr = sel.getMaskExpression();
                    if (maskExpr != null && !maskExpr.isEmpty()) {
                        try {
                            commands.setActiveMask(dev.buildpali.core.logic.edit.mask.MaskParser.parse(maskExpr));
                        } catch (Exception ignored) {}
                    }
                    String gmaskExpr = sel.getGlobalMaskExpression();
                    if (gmaskExpr != null && !gmaskExpr.isEmpty()) {
                        try {
                            commands.setGlobalMask(dev.buildpali.core.logic.edit.mask.MaskParser.parse(gmaskExpr));
                        } catch (Exception ignored) {}
                    }
                }

                // ── Resolve "me" direction to player's actual facing ──
                String resolvedCommand = command;
                if ((resolvedCommand.startsWith("move ") || resolvedCommand.startsWith("stack "))
                        && resolvedCommand.contains("me")) {
                    net.minecraft.util.math.Direction facing = player.getHorizontalFacing();
                    String dirName;
                    switch (facing) {
                        case NORTH: dirName = "north"; break;
                        case EAST:  dirName = "east";  break;
                        case WEST:  dirName = "west";  break;
                        default:    dirName = "south"; break;
                    }
                    resolvedCommand = resolvedCommand.replaceAll("\\bme\\b", dirName);
                }

                int estimatedBlocks = BlockCountEstimator.estimate(resolvedCommand, sel);
                totalBlocksRef.set(estimatedBlocks);

                // ✅ 좌표를 명령어에 추가
                String cmdWithCoords = resolvedCommand;
                if (coords != null && coords.length >= 3) {
                    cmdWithCoords = resolvedCommand + " " + coords[0] + " " + coords[1] + " " + coords[2];
                }

                // ── Minecraft-specific commands: intercept before WorldEditCommands ──
                if (resolvedCommand.startsWith("generatebiome ")) {
                    String biomeName = resolvedCommand.substring("generatebiome ".length()).trim();
                    handleGenerateBiome(source, player, world, biomeName, sel, scheduler,
                            workQueue, sessionId, isRunning, isCancelled, speedFutureRef,
                            totalBlocksRef, startTime, onComplete);
                    return;
                }

                LOGGER.log(Level.INFO, "Executing WorldEditCommands: /bp " + cmdWithCoords);
                // Take a final snapshot of resolvedCommand for use in the thenAccept lambda
                final String resolvedCmdSnapshot = resolvedCommand;
                @SuppressWarnings("deprecation")
                CompletableFuture<dev.buildpali.core.logic.command.worldedit.CommandResult> executionFuture = commands.execute("/bp " + cmdWithCoords);
                executionFuture
                    .thenAccept(result -> {
                        LOGGER.log(Level.INFO, "Command execution result: success=" + result.isSuccess() + ", message=" + result.getMessage());

                        // ── Handle -s flag: update selection if result contains new positions ──
                        if (result.hasSelectionUpdate() && sel != null) {
                            int[] np1 = result.getNewPos1();
                            int[] np2 = result.getNewPos2();
                            sel.setPos1(dev.buildpali.api.world.BlockPos3i.of(np1[0], np1[1], np1[2]));
                            sel.setPos2(dev.buildpali.api.world.BlockPos3i.of(np2[0], np2[1], np2[2]));
                        }

                        // ── Handle mask/gmask commands: persist expression to SelectionService ──
                        if (sel != null && result.isSuccess()) {
                            String msg = result.getMessage();
                            if (msg.startsWith("Mask set: ")) {
                                sel.setMaskExpression(msg.substring("Mask set: ".length()));
                            } else if (msg.equals("Mask cleared")) {
                                sel.setMaskExpression(null);
                            } else if (msg.startsWith("Global mask set: ")) {
                                sel.setGlobalMaskExpression(msg.substring("Global mask set: ".length()));
                            } else if (msg.equals("Global mask cleared")) {
                                sel.setGlobalMaskExpression(null);
                            }
                        }

                        // ── Clipboard copy: send ghost block map to client for paste preview ──
                        if (result.isSuccess() && resolvedCmdSnapshot.equals("copy") && sel != null && sel.isComplete()) {
                            sendClipboardGhostMap(player, world, sel);
                        }
                        handleSuccess(source, player, workQueue, sessionId,
                            isRunning, isCancelled, speedFutureRef, scheduler, jobName,
                            totalBlocksRef, startTime);

                        // Invoke completion callback
                        if (onComplete != null) {
                            onComplete.run();
                        }
                    })
                    .exceptionally(ex -> {
                        LOGGER.log(Level.SEVERE, "Command execution exception: " + ex.getMessage(), ex);
                        handleError(source, player, workQueue, sessionId, isRunning,
                            isCancelled, speedFutureRef, scheduler, ex);

                        // Invoke completion callback even on error
                        if (onComplete != null) {
                            onComplete.run();
                        }
                        return null;
                    });

            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Error executing command (outer)", e);
                source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
                workQueue.unregisterCancellationFlag(sessionId);
                source.getServer().execute(() -> workQueue.removeJob(sessionId));
                workQueue.finishJob();

                // Invoke completion callback on exception
                if (onComplete != null) {
                    onComplete.run();
                }
            }
        });
    }

    // Helper: create appropriate BatchQueue depending on historyService availability
    private static BatchQueue createBatchQueue(Scheduler scheduler, WorldAccess worldAccess, HistoryService historyService) {
        if (historyService != null) {
            return new HistoryAwareBatchQueue(scheduler, worldAccess, historyService, true);
        }
        return new BatchQueueImpl(scheduler, worldAccess);
    }

    // Helper: block provider lookup helpers
    private static net.minecraft.util.Identifier tryParseIdentifier(String blockName) {
        try { return BlockArgumentParser.parse(blockName); } catch (IllegalArgumentException e) { return null; }
    }

    private static FabricBlockImpl createBlockProvider(String blockName) {
        if (blockName == null || blockName.isEmpty()) {
            throw new IllegalArgumentException("Block name cannot be null or empty");
        }

        // 첫 번째 시도: 정확한 이름으로 찾기 (네임스페이스 포함)
        net.minecraft.util.Identifier id = tryParseIdentifier(blockName);
        if (id != null) {
            if (net.minecraft.registry.Registries.BLOCK.containsId(id)) {
                return new FabricBlockImpl(id.toString());
            } else {
                throw new IllegalArgumentException("Block not found in registry: " + id);
            }
        }

        // 두 번째 시도: 기본 네임스페이스(minecraft:) 추가
        if (!blockName.contains(":")) {
            try {
                net.minecraft.util.Identifier minecraftId = net.minecraft.util.Identifier.of("minecraft", blockName);
                if (net.minecraft.registry.Registries.BLOCK.containsId(minecraftId)) {
                    LOGGER.log(java.util.logging.Level.FINE, "Resolved block: " + blockName + " -> " + minecraftId);
                    return new FabricBlockImpl(minecraftId.toString());
                } else {
                    throw new IllegalArgumentException("Block not found: minecraft:" + blockName);
                }
            } catch (IllegalArgumentException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalArgumentException("Invalid block name: " + blockName + " (" + e.getMessage() + ")");
            }
        }

        // 세 번째 시도: 레거시 id:meta 매핑 (e.g., "5:2")
        try {
            if (blockName.matches("\\d+:\\d+")) {
                dev.buildpali.api.materials.UnknownMappingPolicy policy = dev.buildpali.api.materials.UnknownMappingPolicy.WARN_AND_FALLBACK;
                String fallback = "minecraft:air";
                try {
                    Supplier<BuildPaliConfig> cfgSup = CommandServices.getConfigSupplier();
                    if (cfgSup != null) {
                        BuildPaliConfig cfg = cfgSup.get();
                        if (cfg != null) {
                            policy = cfg.getUnknownMappingPolicy();
                            fallback = cfg.getUnknownMappingFallback();
                        }
                    }
                } catch (Throwable ignored) {}

                var mapper = dev.buildpali.core.logic.materials.LegacyIdMetaMapper.createFromConfig(policy, fallback);
                try {
                    String mapped = mapper.mapLegacyToCanonical(blockName);
                    if (mapped != null) {
                        LOGGER.log(java.util.logging.Level.FINE, "Resolved legacy ID: " + blockName + " -> " + mapped);
                        return new FabricBlockImpl(mapped);
                    } else {
                        throw new IllegalArgumentException("Cannot map legacy block ID: " + blockName);
                    }
                } catch (dev.buildpali.api.materials.MappingException me) {
                    throw new IllegalArgumentException("Failed to map legacy block ID: " + blockName + " (" + me.getMessage() + ")");
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalArgumentException("Error mapping legacy block: " + blockName);
        }

        // ❌ 모든 시도 실패: 명확한 에러 메시지
        throw new IllegalArgumentException("Unknown block type: " + blockName + ". " +
            "Use format 'blockname' (will use minecraft:blockname) or 'namespace:blockname'");
    }

    private static ScheduledFuture<?> scheduleSpeedFuture(ScheduledExecutorService sharedScheduler,
                                                          BatchQueue batchQueue,
                                                          AtomicBoolean isRunning,
                                                          AtomicBoolean isCancelled,
                                                          AtomicBoolean isPaused,
                                                          AtomicInteger lastCompletedRef,
                                                          AtomicBoolean wasPausedRef,
                                                          SpeedEstimator jobEstimator,
                                                          int tickBudgetInitial,
                                                          int fallbackBpsInit,
                                                          Scheduler scheduler,
                                                          ServerPlayerEntity player,
                                                          String playerId,
                                                          PlayerWorkQueue workQueue,
                                                          String sessionId,
                                                          String jobName,
                                                          AtomicInteger totalBlocksRef) {
        try {
            return sharedScheduler.scheduleAtFixedRate(() -> {
                try {
                    if (!isRunning.get() || isCancelled.get() || Thread.currentThread().isInterrupted()) return;

                    if (isPaused.get()) {
                        batchQueue.setRateLimit(0);
                        if (!wasPausedRef.get()) {
                            wasPausedRef.set(true);
                            int pausedAt = lastCompletedRef.get();
                            int pausedTotal = totalBlocksRef.get();
                            scheduler.runSync(() -> player.sendMessage(
                                BuildPaliCoreFabricMod.msg("actionbar.paused", "job", jobName,
                                    "completed", String.valueOf(Math.max(0, pausedAt)),
                                    "total", String.valueOf(pausedTotal)), true));
                        }
                        return;
                    } else if (wasPausedRef.getAndSet(false)) {
                        scheduler.runSync(() -> player.sendMessage(
                            BuildPaliCoreFabricMod.msg("actionbar.resumed", "job", jobName), true));
                    }

                    BatchQueue.BatchStats stats = batchQueue.getStatsForSource(playerId);
                    int completed = stats.getCompletedBlocks();
                    double ema = jobEstimator.updateAndGet(completed);
                    double desiredBpsNow = SpeedEstimator.computeDesiredBps(ema, tickBudgetInitial, fallbackBpsInit);
                    try { batchQueue.setRateLimit((int) Math.max(1, Math.round(desiredBpsNow))); } catch (Exception ignored) {}

                    int total = totalBlocksRef.get();
                    int last = lastCompletedRef.get();

                    if (total > 0 && isRunning.get() && completed != last) {
                        lastCompletedRef.set(completed);
                        double progress = Math.min(100.0, (completed * 100.0) / total);
                        final int finalCompleted = Math.min(completed, total);
                        final int finalTotal = total;
                        final double finalProgress = progress;
                        final String eta = SpeedEstimator.formatEta(total - completed, ema);
                        scheduler.runSync(() -> {
                            workQueue.updateJobProgress(sessionId, finalProgress, finalCompleted, finalTotal);
                            if (isRunning.get()) {
                                player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.progress",
                                    "job", jobName,
                                    "progress", String.format("%.0f", finalProgress),
                                    "completed", String.valueOf(finalCompleted),
                                    "total", String.valueOf(finalTotal))
                                    .append(net.minecraft.text.Text.literal(" ETA:" + eta)), true);
                            }
                        });
                    }
                } catch (Exception ignored) {}
            }, 100, 100, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    private static void handleSuccess(
            ServerCommandSource source,
            ServerPlayerEntity player,
            PlayerWorkQueue workQueue,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            Scheduler scheduler,
            String jobName,
            AtomicInteger totalBlocksRef,
            long startTime) {

        LOGGER.log(Level.INFO, "[IDLE] ========== COMPLETION START ==========");
        LOGGER.log(Level.INFO, "[IDLE] Job: " + jobName);
        LOGGER.log(Level.INFO, "[IDLE] isRunning.set(false)");
        isRunning.set(false);
        cancelSpeedFuture(speedFutureRef);
        workQueue.unregisterCancellationFlag(sessionId);

        if (isCancelled.get()) {
            LOGGER.log(Level.INFO, "[IDLE] Job was cancelled");
            scheduler.runSync(() -> {
                workQueue.removeJob(sessionId);
                player.sendMessage(BuildPaliCoreFabricMod.msg("job.cancelled"), true);
            });
            scheduler.runLater(() -> {
                if (workQueue.getActiveCount() == 0) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.clear"), true);
                }
            }, 40);
            LOGGER.log(Level.INFO, "[IDLE] Calling workQueue.finishJob() for cancelled job");
            workQueue.finishJob();
            LOGGER.log(Level.INFO, "[IDLE] ========== COMPLETION END (CANCELLED) ==========");
            return;
        }

        int finalTotal = totalBlocksRef.get();
        LOGGER.log(Level.INFO, "[IDLE] Total blocks placed: " + finalTotal);
        if (finalTotal > 0) {
            scheduler.runSync(() -> player.sendMessage(
                BuildPaliCoreFabricMod.msg("actionbar.complete", "job", jobName,
                    "completed", String.valueOf(finalTotal),
                    "total", String.valueOf(finalTotal)), true));
        }

        scheduler.runSync(() -> {
            try {
                LOGGER.log(Level.INFO, "[IDLE] Removing job from work queue: " + sessionId);
                workQueue.removeJob(sessionId);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Scoreboard error (ignored): " + e.getMessage(), e);
            }
        });

        scheduler.runLater(() -> {
            int activeCount = workQueue.getActiveCount();
            LOGGER.log(Level.INFO, "[IDLE] Active jobs remaining: " + activeCount);
            if (activeCount == 0) {
                LOGGER.log(Level.INFO, "[IDLE] Clearing action bar - SYSTEM IDLE");
                player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.clear"), true);
            }
        }, 40);

        long elapsedMs = System.currentTimeMillis() - startTime;
        double elapsedSeconds = elapsedMs / 1000.0;
        int totalBlocks = totalBlocksRef.get();
        LOGGER.log(Level.INFO, "[IDLE] Elapsed time: " + String.format("%.2f", elapsedSeconds) + "s");

        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.set.complete",
            "count", String.valueOf(totalBlocks),
            "time", String.format("%.2f", elapsedSeconds)), false);

        LOGGER.log(Level.INFO, "[IDLE] Calling workQueue.finishJob()");
        workQueue.finishJob();
        LOGGER.log(Level.INFO, "[IDLE] workQueue.finishJob() completed - JOB MARKED AS FINISHED");

        int remainingQueued = workQueue.getQueuedCount();
        LOGGER.log(Level.INFO, "[IDLE] Queued jobs remaining: " + remainingQueued);
        if (remainingQueued > 0) {
            LOGGER.log(Level.INFO, "[IDLE] Processing next queued job");
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.next_from_queue",
                "remaining", String.valueOf(remainingQueued)), false);
        } else {
            LOGGER.log(Level.INFO, "[IDLE] ========== COMPLETION END - SYSTEM IDLE ==========");
        }
    }

    private static void handleError(
            ServerCommandSource source,
            ServerPlayerEntity player,
            PlayerWorkQueue workQueue,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            Scheduler scheduler,
            Throwable ex) {

        LOGGER.log(Level.INFO, "[IDLE] ========== ERROR HANDLING START ==========");
        LOGGER.log(Level.INFO, "[IDLE] Error: " + ex.getMessage());
        isRunning.set(false);
        cancelSpeedFuture(speedFutureRef);
        workQueue.unregisterCancellationFlag(sessionId);

        scheduler.runSync(() -> {
            LOGGER.log(Level.INFO, "[IDLE] Removing job from work queue due to error");
            workQueue.removeJob(sessionId);
            int activeCount = workQueue.getActiveCount();
            LOGGER.log(Level.INFO, "[IDLE] Active jobs remaining: " + activeCount);
            if (activeCount == 0) {
                LOGGER.log(Level.INFO, "[IDLE] Clearing action bar - SYSTEM IDLE (ERROR)");
                player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.clear"), true);
            }
        });

        if (!isCancelled.get()) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", ex.getMessage()));
            LOGGER.log(Level.SEVERE, "Error during command execution (async)", ex);
        }

        LOGGER.log(Level.INFO, "[IDLE] Calling workQueue.finishJob() for error");
        workQueue.finishJob();
        LOGGER.log(Level.INFO, "[IDLE] ========== ERROR HANDLING END - SYSTEM IDLE ==========");
    }

    /**
     * Reads the selection's block states and sends them to the client as a ghost-block map
     * so that the client can render a live paste preview.
     * Capped at MAX_GHOST_BLOCKS to avoid bandwidth issues on large selections.
     */
    private static final int MAX_GHOST_BLOCKS = 5000;

    private static void sendClipboardGhostMap(
            net.minecraft.server.network.ServerPlayerEntity player,
            net.minecraft.server.world.ServerWorld world,
            dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService sel) {
        try {
            dev.buildpali.api.world.BlockPos3i min = sel.getMin();
            dev.buildpali.api.world.BlockPos3i max = sel.getMax();
            if (min == null || max == null) return;

            java.util.Map<net.minecraft.util.math.BlockPos, Integer> ghostMap = new java.util.LinkedHashMap<>();
            int originX = min.getX(), originY = min.getY(), originZ = min.getZ();
            outer:
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        net.minecraft.util.math.BlockPos wp = new net.minecraft.util.math.BlockPos(x, y, z);
                        net.minecraft.block.BlockState state = world.getBlockState(wp);
                        if (state.isAir()) continue;
                        // Store as relative offset from selection origin
                        net.minecraft.util.math.BlockPos rel = new net.minecraft.util.math.BlockPos(
                            x - originX, y - originY, z - originZ);
                        int rawId = net.minecraft.block.Block.STATE_IDS.getRawId(state);
                        ghostMap.put(rel, rawId);
                        if (ghostMap.size() >= MAX_GHOST_BLOCKS) break outer;
                    }
                }
            }
            dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler.sendGhostBlockMap(player, ghostMap);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "sendClipboardGhostMap failed: " + e.getMessage());
        }
    }

    /** Find a 4-arg set(int,int,int,T) method on a class or its supertypes. */
    private static java.lang.reflect.Method findSetMethod(Class<?> cls) {        for (java.lang.reflect.Method m : cls.getMethods()) {
            if ("set".equals(m.getName()) && m.getParameterCount() == 4) {
                m.setAccessible(true);
                return m;
            }
        }
        return null;
    }

    private static void cancelSpeedFuture(AtomicReference<ScheduledFuture<?>> speedFutureRef) {
        try {
            ScheduledFuture<?> ref = speedFutureRef.getAndSet(null);
            if (ref != null) ref.cancel(true);
        } catch (Exception ignored) {}
    }

    // ──────────────────────────────────────────────────────────────────
    //  Minecraft-specific handlers (cannot live in WorldEditCommands)
    // ──────────────────────────────────────────────────────────────────

    /**
     * generatebiome <biome> — sets biome for every column in the player's selection.
     * Minecraft stores biomes at 4×4×4 granularity; we iterate and modify chunk sections.
     */
    private static void handleGenerateBiome(
            ServerCommandSource source,
            net.minecraft.server.network.ServerPlayerEntity player,
            net.minecraft.server.world.ServerWorld world,
            String biomeName,
            dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService sel,
            dev.buildpali.api.concurrency.Scheduler scheduler,
            PlayerWorkQueue workQueue,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            AtomicInteger totalBlocksRef,
            long startTime,
            Runnable onComplete) {

        CompletableFuture.runAsync(() -> {
            try {
                if (sel == null || !sel.isComplete()) {
                    scheduler.runSync(() -> source.sendError(
                            BuildPaliCoreFabricMod.msg("msg.error", "message", "No selection! Set pos1/pos2 first.")));
                    return;
                }

                // Resolve biome registry entry
                var biomeReg = world.getRegistryManager().get(net.minecraft.registry.RegistryKeys.BIOME);
                net.minecraft.util.Identifier biomeId;
                try {
                    biomeId = net.minecraft.util.Identifier.of(biomeName.contains(":") ? biomeName : "minecraft:" + biomeName);
                } catch (Exception e) {
                    scheduler.runSync(() -> source.sendError(
                            BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid biome: " + biomeName)));
                    return;
                }
                var biomeEntry = biomeReg.getEntry(biomeId);
                if (biomeEntry.isEmpty()) {
                    scheduler.runSync(() -> source.sendError(
                            BuildPaliCoreFabricMod.msg("msg.error", "message", "Unknown biome: " + biomeName)));
                    return;
                }
                var biome = biomeEntry.get();

                dev.buildpali.api.world.BlockPos3i min = sel.getMin();
                dev.buildpali.api.world.BlockPos3i max = sel.getMax();
                int modified = 0;

                // Biomes are stored per-biome-column (4x4x4 cells).
                // We iterate columns and set biome using world chunk data.
                for (int x = min.getX(); x <= max.getX(); x++) {
                        for (int z = min.getZ(); z <= max.getZ(); z++) {
                            for (int y = min.getY(); y <= max.getY(); y++) {
                                net.minecraft.util.math.BlockPos bp = new net.minecraft.util.math.BlockPos(x, y, z);
                                net.minecraft.world.chunk.WorldChunk chunk = world.getWorldChunk(bp);
                                int sectionIdx = chunk.getSectionIndex(y);
                                if (sectionIdx < 0 || sectionIdx >= chunk.countVerticalSections()) continue;
                                var section = chunk.getSection(sectionIdx);
                                int bx = (x & 3), by2 = (y & 3), bz = (z & 3);
                                try {
                                    // ReadableContainer actual runtime type is PalettedContainer — use reflection
                                    var container = section.getBiomeContainer();
                                    java.lang.reflect.Method setMethod = findSetMethod(container.getClass());
                                    if (setMethod != null) {
                                        setMethod.invoke(container, bx, by2, bz, biome);
                                        modified++;
                                    }
                                } catch (Exception ignored) {}
                            }
                            // Mark chunk dirty for each column
                            world.getChunk(x >> 4, z >> 4).setNeedsSaving(true);
                        }
                }

                final int total = modified;
                final String bName = biomeName;
                scheduler.runSync(() -> {
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.success",
                            "message", "Biome set to '" + bName + "' (" + total + " cells)"), false);
                    workQueue.removeJob(sessionId);
                    workQueue.finishJob();
                    if (onComplete != null) onComplete.run();
                });

            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "handleGenerateBiome error: " + e.getMessage(), e);
                scheduler.runSync(() -> {
                    source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
                    workQueue.removeJob(sessionId);
                    workQueue.finishJob();
                    if (onComplete != null) onComplete.run();
                });
            }
        });
    }

}
