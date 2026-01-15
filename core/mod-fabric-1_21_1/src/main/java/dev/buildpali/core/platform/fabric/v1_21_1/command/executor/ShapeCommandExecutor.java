package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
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
import net.minecraft.util.math.BlockPos;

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
        return execute(ctx, command, null);
    }

    /**
     * Execute shape command with optional custom coordinates.
     */
    public static int execute(CommandContext<ServerCommandSource> ctx, String command, int[] coords) {
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            ServerWorld world = source.getWorld();

            BlockPos pos;
            if (coords != null && coords.length >= 3) {
                pos = new BlockPos(coords[0], coords[1], coords[2]);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.using_coords",
                    "x", String.valueOf(coords[0]),
                    "y", String.valueOf(coords[1]),
                    "z", String.valueOf(coords[2])), false);
            } else {
                pos = BlockPos.ofFloored(player.getPos());
            }

            String playerId = player.getUuidAsString();
            PlayerWorkQueue workQueue = PlayerWorkQueue.getOrCreate(playerId);

            int activeJobs = workQueue.getActiveCount();
            int queuedJobs = workQueue.getQueuedCount();

            if (!workQueue.canStartJob()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.queue.added",
                    "job", command,
                    "active", String.valueOf(activeJobs),
                    "max", String.valueOf(PlayerWorkQueue.MAX_CONCURRENT_JOBS_PER_PLAYER),
                    "position", String.valueOf(queuedJobs + 1)), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.starting",
                    "job", command,
                    "active", String.valueOf(activeJobs + 1),
                    "max", String.valueOf(PlayerWorkQueue.MAX_CONCURRENT_JOBS_PER_PLAYER)), false);
            }

            workQueue.startJob(() -> executeAsync(source, player, world, pos, playerId, command, workQueue));

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeShapeCommand outer", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    private static void executeAsync(
            ServerCommandSource source,
            ServerPlayerEntity player,
            ServerWorld world,
            BlockPos pos,
            String playerId,
            String command,
            PlayerWorkQueue workQueue) {

        CompletableFuture.runAsync(() -> {
            final long startTime = System.currentTimeMillis();
            String sessionId = "shape-" + System.currentTimeMillis() + "-" + player.getName().getString();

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

                WorldEditCommands.BlockProvider blockProvider = blockName -> {
                    return createBlockProvider(blockName);
                };

                WorldEditCommands commands = new WorldEditCommands(session, blockProvider, worldAccess);
                commands.setPosition(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()));

                SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (sel != null && sel.isComplete()) {
                    commands.setSelection(sel.getPos1(), sel.getPos2());
                }

                int estimatedBlocks = BlockCountEstimator.estimate(command, sel);
                totalBlocksRef.set(estimatedBlocks);

                commands.execute("/bp " + command)
                    .thenAccept(result -> handleSuccess(source, player, workQueue, sessionId,
                        isRunning, isCancelled, speedFutureRef, scheduler, jobName,
                        totalBlocksRef, startTime))
                    .exceptionally(ex -> {
                        handleError(source, player, workQueue, sessionId, isRunning,
                            isCancelled, speedFutureRef, scheduler, ex);
                        return null;
                    });

            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Error executing command (outer)", e);
                source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
                workQueue.unregisterCancellationFlag(sessionId);
                source.getServer().execute(() -> workQueue.removeJob(sessionId));
                workQueue.finishJob();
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
        net.minecraft.util.Identifier id = tryParseIdentifier(blockName);
        if (id != null) return new FabricBlockImpl(id.toString());
        // Try legacy numeric id:meta mapping (e.g., "5:2") using a simple mapper template
        try {
            if (blockName != null && blockName.matches("\\d+:\\d+")) {
                // Obtain configured mapping policy/fallback from CommandServices' config supplier if available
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
                    if (mapped != null) return new FabricBlockImpl(mapped);
                } catch (dev.buildpali.api.materials.MappingException me) {
                    // mapping failed - fall through to other resolution methods
                }
            }
        } catch (Throwable ignored) {}

        try {
            if (blockName != null && !blockName.contains(":")) {
                net.minecraft.util.Identifier fallbackId = net.minecraft.util.Identifier.of("minecraft", blockName);
                if (net.minecraft.registry.Registries.BLOCK.containsId(fallbackId)) {
                    return new FabricBlockImpl(fallbackId.toString());
                }
            }
        } catch (Exception ignored) {}
        return null;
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

        isRunning.set(false);
        cancelSpeedFuture(speedFutureRef);
        workQueue.unregisterCancellationFlag(sessionId);

        if (isCancelled.get()) {
            scheduler.runSync(() -> {
                workQueue.removeJob(sessionId);
                player.sendMessage(BuildPaliCoreFabricMod.msg("job.cancelled"), true);
            });
            scheduler.runLater(() -> {
                if (workQueue.getActiveCount() == 0) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.clear"), true);
                }
            }, 40);
            workQueue.finishJob();
            return;
        }

        int finalTotal = totalBlocksRef.get();
        if (finalTotal > 0) {
            scheduler.runSync(() -> player.sendMessage(
                BuildPaliCoreFabricMod.msg("actionbar.complete", "job", jobName,
                    "completed", String.valueOf(finalTotal),
                    "total", String.valueOf(finalTotal)), true));
        }

        scheduler.runSync(() -> {
            try {
                workQueue.removeJob(sessionId);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Scoreboard error (ignored): " + e.getMessage(), e);
            }
        });

        scheduler.runLater(() -> {
            if (workQueue.getActiveCount() == 0) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.clear"), true);
            }
        }, 40);

        long elapsedMs = System.currentTimeMillis() - startTime;
        double elapsedSeconds = elapsedMs / 1000.0;
        int totalBlocks = totalBlocksRef.get();

        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.set.complete",
            "count", String.valueOf(totalBlocks),
            "time", String.format("%.2f", elapsedSeconds)), false);

        workQueue.finishJob();

        int remainingQueued = workQueue.getQueuedCount();
        if (remainingQueued > 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.next_from_queue",
                "remaining", String.valueOf(remainingQueued)), false);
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

        isRunning.set(false);
        cancelSpeedFuture(speedFutureRef);
        workQueue.unregisterCancellationFlag(sessionId);

        scheduler.runSync(() -> {
            workQueue.removeJob(sessionId);
            if (workQueue.getActiveCount() == 0) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.clear"), true);
            }
        });

        if (!isCancelled.get()) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", ex.getMessage()));
            LOGGER.log(Level.SEVERE, "Error during command execution (async)", ex);
        }

        workQueue.finishJob();
    }

    private static void cancelSpeedFuture(AtomicReference<ScheduledFuture<?>> speedFutureRef) {
        try {
            ScheduledFuture<?> ref = speedFutureRef.getAndSet(null);
            if (ref != null) ref.cancel(true);
        } catch (Exception ignored) {}
    }

}
