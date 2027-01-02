package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommands;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.BlockCountEstimator;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandExecutionHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.logic.command.RateEstimator;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.api.region.Region;
import dev.buildpali.core.platform.fabric.v1_21_1.command.HeldResult;
import dev.buildpali.core.logic.expression.ExpressionBudget;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBindings;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ServerPreflightManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PlayerOutput;
import dev.buildpali.core.logic.edit.PlayerEditState;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

/**
 * Executes shape commands asynchronously with progress tracking.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public final class ShapeCommandExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    /** Trailing shape words ({@code height=}, {@code dir=}, {@code scale=}) that come after the x y z of a shape line. */
    private static final Pattern SHAPE_WORDS_TAIL = Pattern.compile("(\\s+(?:height|dir|scale|seed)=\\S+)+$");

    private static final AtomicLong SESSION_SEQUENCE = new AtomicLong();

    private ShapeCommandExecutor() {}

    /** An edit worked out by code instead of an engine command line. It runs on the job's own thread, not the server's. */
    @FunctionalInterface
    public interface Work {
        /**
         * @param cancelled whether the job was cancelled: nothing may be handed over any more
         * @param total     told how many blocks it will write, for the progress shown
         * @return its result once the session is committed
         */
        CompletableFuture<CommandResult> run(AsyncEditSession session, WorldAccess world, BooleanSupplier cancelled,
                                             IntConsumer total);
    }

    /**
     * Takes earlier edits back by {@code work} as the player's next job, like an undo: after every edit asked for
     * before it and before any asked for later, with its progress, cancelling and land protection, and without the
     * limits of a group. {@code name} is what the job is called.
     */
    public static int takeBack(ServerCommandSource source, String name, Work work) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        IssuedSelection issued = IssuedSelection.capture(BuildPaliCoreFabricMod.getPlayerSelection(playerId), null);
        var selectionBefore = UnifiedHistoryService.snapshot(playerId);
        BlockPos3i issuedPos = Placement.resolve(player);
        ServerWorld world = source.getWorld();
        PlayerWorkQueue workQueue = PlayerWorkQueue.getOrCreate(playerId);
        HeldResult held = HeldResult.startOf(source);
        workQueue.startJob(JobFootprint.UNKNOWN, name, -1, slot -> {
            UnifiedHistoryService.jobStarting(playerId, selectionBefore);
            executeAsync(source, player, world, playerId, name, null, work, slot, issued, issuedPos, workQueue, null, held);
        });
        return Command.SINGLE_SUCCESS;
    }

    public static int execute(CommandContext<ServerCommandSource> ctx, String command) {
        return executePrepared(ctx, command, null, null, null);
    }

    public static int execute(CommandContext<ServerCommandSource> ctx, String command, int[] coords) {
        return executePrepared(ctx, command, coords, null, null);
    }

    public static int execute(CommandContext<ServerCommandSource> ctx, String command, int[] coords, Runnable onComplete) {
        return executePrepared(ctx, command, coords, null, onComplete);
    }

    public static int execute(CommandContext<ServerCommandSource> ctx, String command, int[] coords,
                              String commandMask, Runnable onComplete) {
        String preparedMask = null;
        if (commandMask != null && !commandMask.trim().isEmpty()) {
            preparedMask = CommandExecutionHelper.prepareMask(ctx.getSource(), commandMask);
            if (preparedMask == null) {
                if (onComplete != null) onComplete.run();
                return 0;
            }
        }
        return executePrepared(ctx, command, coords, preparedMask, onComplete);
    }

    public static int executePrepared(CommandContext<ServerCommandSource> ctx, String command, int[] coords,
                                      String preparedMask, Runnable onComplete) {
        return executePrepared(ctx, command, coords, null, preparedMask, onComplete);
    }

    public static int executePrepared(CommandContext<ServerCommandSource> ctx, String command, int[] coords,
                                      BlockPos3i[] boxOverride, String preparedMask, Runnable onComplete) {
        ServerCommandSource source = ctx.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            ServerWorld world = source.getWorld();
            String playerId = player.getUuidAsString();

            String cmd = command.trim();
            int[] extractedCoords = null;

            // generatebiome carries "<biome> <x> <y> <z> [radius]" — a 4th trailing int
            // would break the generic "last 3 ints = coords" heuristic, so let the
            // generatebiome branch parse its own coords/radius from the string.
            if (coords == null && cmd.contains(" ") && !cmd.startsWith("generatebiome ")) {
                String[] parts = WHITESPACE_PATTERN.split(cmd);
                if (parts.length >= 3) {
                    try {
                        int x = Integer.parseInt(parts[parts.length - 3]);
                        int y = Integer.parseInt(parts[parts.length - 2]);
                        int z = Integer.parseInt(parts[parts.length - 1]);
                        cmd = String.join(" ", Arrays.copyOfRange(parts, 0, parts.length - 3));
                        extractedCoords = new int[]{x, y, z};
                    } catch (NumberFormatException ignored) {}
                }
            } else if (coords != null) {
                extractedCoords = coords;
            }

            final String finalCmd = cmd;
            if (ServerPreflightManager.overGroupLimit(source, finalCmd, boxOverride)) return 0;
            final int[] finalCoords = extractedCoords;
            // Read the selection now, on the server thread: the job may start later (queued
            // behind others, or just a cold start) and by then the player may already have
            // moved the selection for the next edit. Like WorldEdit, each command applies to
            // the selection it was issued on.
            final IssuedSelection issued = (boxOverride != null && boxOverride.length == 2)
                ? IssuedSelection.overrideBox(boxOverride[0], boxOverride[1],
                    BuildPaliCoreFabricMod.getPlayerSelection(playerId), preparedMask)
                : IssuedSelection.capture(
                    BuildPaliCoreFabricMod.getPlayerSelection(playerId), preparedMask);
            // and as a whole, to put back when the edit is undone (a move -s, an extrude moves it with the blocks)
            final var selectionBefore = UnifiedHistoryService.snapshot(playerId);
            // where a command without coordinates places: the player, or //placement's choice
            final BlockPos3i issuedPos = Placement.resolve(player);
            PlayerWorkQueue workQueue = PlayerWorkQueue.getOrCreate(playerId);
            int sp = finalCmd.indexOf(' ');
            String word = sp >= 0 ? finalCmd.substring(0, sp) : finalCmd;
            JobFootprint footprint = footprint(word, finalCoords, issued, world, playerId);
            long volume = footprint.known() ? issued.volume() : -1;
            HeldResult held = HeldResult.startOf(source);   // /execute store gets the blocks changed, once they are
            workQueue.startJob(footprint, word, volume, slot -> {
                UnifiedHistoryService.jobStarting(playerId, selectionBefore);
                executeAsync(source, player, world, playerId, finalCmd, finalCoords, null, slot,
                    issued, issuedPos, workQueue, onComplete, held);
            });

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error", e);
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
            int[] coords,
            Work work,
            PlayerWorkQueue.Slot slot,
            IssuedSelection issued,
            BlockPos3i issuedPos,
            PlayerWorkQueue workQueue,
            Runnable onComplete,
            HeldResult held) {

        CompletableFuture.runAsync(() -> {
            final long startTime = System.currentTimeMillis();
            // numbered: two quick jobs started in the same millisecond had one id (and one entry in the job list)
            String sessionId = "shape-" + SESSION_SEQUENCE.incrementAndGet() + "-" + System.currentTimeMillis() + "-" + player.getName().getString();

            LOGGER.debug("Command: " + command);
            LOGGER.debug("Player: " + player.getName().getString());

            try {
                Scheduler scheduler = new FabricScheduler(source.getServer());
                WorldAccess worldAccess = FabricWorldAccess.forPlayer(world, player.getUuidAsString());

                HistoryService historyService = CommandServices.getHistoryService();
                BatchQueue batchQueue = createBatchQueue(scheduler, worldAccess, historyService);

                int tickBudgetInitial = BuildPaliConfig.tickTimeBudgetMs(CommandServices.getConfigSupplier());
                int fallbackBpsInit = Math.max(1, tickBudgetInitial * 40000);

                final RateEstimator jobEstimator = new RateEstimator();
                batchQueue.setRateLimit(fallbackBpsInit);
                // what the job has put in the world, whichever way (batches, or an undo's writes)
                final LongSupplier placed = worldAccess instanceof FabricWorldAccess fwa ? fwa::placedCount
                    : () -> batchQueue instanceof BatchQueueImpl q ? q.getBlocksWritten() : 0L;

                int sp = command.indexOf(' ');
                String jobName = sp >= 0 ? command.substring(0, sp) : command;
                scheduler.runSync(() -> workQueue.registerJob(sessionId, jobName));

                final AtomicBoolean isRunning = new AtomicBoolean(true);
                final AtomicBoolean isCancelled = new AtomicBoolean(false);
                final AtomicBoolean isPaused = new AtomicBoolean(false);
                final AtomicInteger totalBlocksRef = new AtomicInteger(0);

                workQueue.registerCancellationFlag(sessionId, isCancelled);
                workQueue.registerPauseFlag(sessionId, isPaused);
                workQueue.registerBatchQueue(sessionId, batchQueue);

                // now, not as a server task: a quick job's end (run at a tick's end) came before it, "started" after "done"
                PlayerOutput.progress(player, BuildPaliCoreFabricMod.msg("actionbar.start", "job", jobName), false);

                final AtomicBoolean wasPausedRef = new AtomicBoolean(false);
                final AtomicReference<ScheduledFuture<?>> speedFutureRef = new AtomicReference<>();

                ScheduledExecutorService sharedScheduler = CommandServices.getSharedScheduler();
                speedFutureRef.set(ShapeProgressCoordinator.scheduleSpeedFuture(sharedScheduler, batchQueue, placed, isRunning,
                        isCancelled, isPaused, wasPausedRef, jobEstimator, tickBudgetInitial, fallbackBpsInit,
                        scheduler, player, workQueue, sessionId, jobName, totalBlocksRef));

                AsyncEditSession session = new AsyncEditSession(playerId, batchQueue)
                    .setBlockLimit(work != null ? Integer.MAX_VALUE : EditLimits.of(source).maxBlocksPerEdit());
                // FastAsyncWorldEdit's //gtransform: each write moved (about where the command places)
                var gtransform = work != null ? null : BrushExtras.globalTransform(playerId);
                if (gtransform != null) {
                    Random random = new Random();
                    session.setWriteTransform(p -> gtransform.apply(issuedPos, p, random));
                }
                BlockProvider blockProvider = ShapeBlockResolver::resolveBlock;
                // hand / #clipboard read these (WorldEditCommands gives the session the rest)
                PatternBindings.bindFor(player, issued.pos1());
                // #gradient runs across the selection the command was issued with, not whatever is
                // selected by the time this queued job starts
                if (issued.pos1() != null && issued.pos2() != null) {
                    PlayerEditState.bindSelection(playerId, issued.pos1(), issued.pos2());
                }

                HistoryService histSvc = CommandServices.getHistoryService();
                WorldEditCommands commands = new WorldEditCommands(session, blockProvider, worldAccess, playerId, histSvc);

                commands.setPosition(issuedPos);
                issued.applyTo(commands);

                // the live selection: results (expand, mask...) are written back to it
                SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

                String resolvedCommand = command;

                // the box it was issued on (the live one may be the next command's by now); an undo or redo: the
                // blocks of the edits it goes over, which were counted as the selection's volume
                int estimatedBlocks = work != null ? 0 : historyBlocks(histSvc, playerId, resolvedCommand);
                if (estimatedBlocks < 0) estimatedBlocks = BlockCountEstimator.estimate(resolvedCommand, issued.pos1(), issued.pos2());
                totalBlocksRef.set(estimatedBlocks);

                String cmdWithCoords = appendCoords(resolvedCommand, coords);

                if (resolvedCommand.startsWith("generatebiome ")) {
                    String rest = resolvedCommand.substring("generatebiome ".length()).trim();
                    String[] biomeParts = rest.split("\\s+");
                    String biomeName = biomeParts.length > 0 ? biomeParts[0] : rest;
                    // GUI biome tool: "generatebiome <biome> <x> <y> <z> [radius]" — a clicked
                    // point ± radius, no WE selection needed (AXIOM-style positional apply).
                    BlockPos3i biomeMin = null, biomeMax = null;
                    if (biomeParts.length >= 4) {
                        try {
                            int cx = Integer.parseInt(biomeParts[1]);
                            int cy = Integer.parseInt(biomeParts[2]);
                            int cz = Integer.parseInt(biomeParts[3]);
                            int rad = biomeParts.length >= 5 ? Math.max(0, Integer.parseInt(biomeParts[4])) : 3;
                            biomeMin = BlockPos3i.of(cx - rad, cy - rad, cz - rad);
                            biomeMax = BlockPos3i.of(cx + rad, cy + rad, cz + rad);
                        } catch (NumberFormatException ignored) { /* fall back to selection */ }
                    }
                    if (biomeMin == null && issued.pos1() != null && issued.pos2() != null) {
                        // the selection it was issued on, like every other edit: read when the job ran,
                        // a queued biome landed on whatever was selected next (1 cell instead of 18)
                        biomeMin = issued.pos1();
                        biomeMax = issued.pos2();
                    }
                    ShapeBiomeGhostHelper.handleGenerateBiome(source, player, world, biomeName, sel,
                            biomeMin, biomeMax, scheduler,
                            workQueue, slot::release, sessionId, isRunning, isCancelled, speedFutureRef,
                            totalBlocksRef, startTime, onComplete);
                    return;
                }

                LOGGER.debug("Executing WorldEditCommands: /bp " + cmdWithCoords);
                final String resolvedCmdSnapshot = resolvedCommand;
                // generate / deform stop when they run past the player's //timeout
                ExpressionBudget.begin(
                    Placement.timeout(playerId));
                @SuppressWarnings("deprecation")
                CompletableFuture<CommandResult> executionFuture;
                try {
                    executionFuture = work != null ? work.run(session, worldAccess, isCancelled::get, totalBlocksRef::set)
                        : commands.execute("/bp " + cmdWithCoords);
                } finally {
                    ExpressionBudget.end();
                }
                executionFuture
                    .thenAccept(result -> {
                        LOGGER.debug("Command execution result: success=" + result.isSuccess() + ", message=" + result.getMessage());

                        if (result.hasSelectionUpdate() && sel != null) {
                            int[] np1 = result.getNewPos1();
                            int[] np2 = result.getNewPos2();
                            // a selection moved with what it held (move -s, stack -s) keeps its shape, moved by as much;
                            // new corners alone made it a box
                            var shape = sel.getActiveRegion();
                            BlockPos3i o1 = sel.getPos1(), o2 = sel.getPos2();
                            sel.setPos1(BlockPos3i.of(np1[0], np1[1], np1[2]));
                            sel.setPos2(BlockPos3i.of(np2[0], np2[1], np2[2]));
                            if (shape != null && o1 != null && o2 != null) {
                                int dx = Math.min(np1[0], np2[0]) - Math.min(o1.getX(), o2.getX());
                                int dy = Math.min(np1[1], np2[1]) - Math.min(o1.getY(), o2.getY());
                                int dz = Math.min(np1[2], np2[2]) - Math.min(o1.getZ(), o2.getZ());
                                boolean sameSize = Math.abs(np1[0] - np2[0]) == Math.abs(o1.getX() - o2.getX())
                                    && Math.abs(np1[1] - np2[1]) == Math.abs(o1.getY() - o2.getY())
                                    && Math.abs(np1[2] - np2[2]) == Math.abs(o1.getZ() - o2.getZ());
                                if (sameSize) {
                                    BlockPos3i sMin = shape.getMinimumPoint(), sMax = shape.getMaximumPoint();
                                    sel.setActiveRegion(dev.buildpali.api.region.FittedRegion.fit(shape,
                                        BlockPos3i.of(sMin.getX() + dx, sMin.getY() + dy, sMin.getZ() + dz),
                                        BlockPos3i.of(sMax.getX() + dx, sMax.getY() + dy, sMax.getZ() + dz)));
                                }
                            }
                        }

                        if (sel != null && result.isSuccess()) {
                            String msg = result.getMessage();
                            if (msg.startsWith("Global mask set: ")) {
                                sel.setGlobalMaskExpression(msg.substring("Global mask set: ".length()));
                            } else if (msg.equals("Global mask cleared")) {
                                sel.setGlobalMaskExpression(null);
                            }
                        }

                        if (result.isSuccess() && resolvedCmdSnapshot.equals("copy") && sel != null && sel.isComplete()) {
                            ShapeBiomeGhostHelper.sendClipboardGhostMap(player, world, sel);
                        }
                        if (result.isSuccess()) {
                            // "done: N blocks" said the estimate — the live selection's volume, which
                            // by now may be the next command's (flora on 40 columns said 550). The job
                            // counts what it put in the world (an undo's writes too: it said the box's size).
                            long wrote = placed.getAsLong();
                            long skipped = worldAccess instanceof FabricWorldAccess fwa ? fwa.getProtectionSkippedCount() : 0L;
                            if (wrote > 0) totalBlocksRef.set((int) Math.min(Integer.MAX_VALUE, wrote));
                            else if (histSvc instanceof HistoryServiceImpl kept && isHistoryMove(resolvedCommand)) {
                                // the entities or biome cells of the step, or nothing: it said the edit's size
                                totalBlocksRef.set((int) Math.max(0L, kept.lastChanged(playerId) - skipped));
                            }
                            ShapeProgressCoordinator.handleSuccess(source, player, workQueue, slot::release, sessionId,
                                isRunning, isCancelled, speedFutureRef, scheduler, jobName,
                                totalBlocksRef, startTime, skipped, commands.generatedSeedUsed());
                            // a note on what the command did (an undo that left other players' blocks)
                            for (var note = result; note != null && note.getKey() != null && player != null; note = note.getAlso()) {
                                player.sendMessage(BuildPaliCoreFabricMod.msg(note.getKey(), note.getArgs()), false);
                            }
                        } else {
                            // a refusal (bad syntax, no selection, a route to no engine command) used to
                            // end like a success: "complete, 0 blocks", and never why
                            ShapeProgressCoordinator.handleFailure(source, player, workQueue, slot::release, sessionId,
                                isRunning, isCancelled, speedFutureRef, scheduler,
                                result.getKey() != null
                                    ? BuildPaliCoreFabricMod.getLocalizedString(result.getKey(), result.getArgs())
                                    : String.valueOf(result.getMessage()));
                        }

                        give(source, held, result.isSuccess(), result.isSuccess() ? placed.getAsLong() : 0);
                        runQuietly(onComplete);   // the job has ended: nothing here may end it again
                    })
                    .exceptionally(ex -> {
                        LOGGER.error("Command execution exception", ex);
                        ShapeProgressCoordinator.handleError(source, player, workQueue, slot::release, sessionId, isRunning,
                            isCancelled, speedFutureRef, scheduler, ex);

                        give(source, held, false, 0);
                        runQuietly(onComplete);
                        return null;
                    });

            } catch (Throwable e) {   // an Error too: a job that never released its slot froze the queue
                LOGGER.error("Error executing command (outer)", e);
                source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
                workQueue.unregisterCancellationFlag(sessionId);
                source.getServer().execute(() -> workQueue.removeJob(sessionId));
                slot.release();
                give(source, held, false, 0);
                runQuietly(onComplete);
            }
        });
    }

    private static void give(ServerCommandSource source, HeldResult held, boolean ok, long count) {
        if (held != null) source.getServer().execute(() -> held.ended(ok, count));
    }

    private static boolean isHistoryMove(String command) {
        String word = WHITESPACE_PATTERN.split(command.trim())[0];
        return word.equals("undo") || word.equals("redo");
    }

    /** The blocks an "undo [n]" or "redo [n]" goes over, from the player's history; -1 for any other command. */
    private static int historyBlocks(HistoryService history, String playerId, String command) {
        String[] parts = WHITESPACE_PATTERN.split(command.trim());
        boolean undo = parts[0].equals("undo");
        if (history == null || !undo && !parts[0].equals("redo")) return -1;
        int times = 1;
        if (parts.length > 1) {
            try {
                times = Math.max(1, Integer.parseInt(parts[1]));
            } catch (NumberFormatException ignored) {}
        }
        long blocks = 0;
        for (var changes : undo ? history.undoList(playerId, times) : history.redoList(playerId, times)) blocks += changes.size();
        return (int) Math.min(Integer.MAX_VALUE, blocks);
    }

    private static void runQuietly(Runnable r) {
        if (r == null) return;
        try {
            r.run();
        } catch (Throwable t) {
            LOGGER.warn("onComplete failed", t);
        }
    }

    /** Commands that write only inside the selection (overlay: one block above its top). */
    private static final Set<String> IN_SELECTION = Set.of(
        "set", "replace", "walls", "faces", "outline", "hollow", "naturalize", "smooth", "center", "overlay");

    /**
     * Where the job may write, for {@link PlayerWorkQueue}'s admission: the issued selection's box plus a block for
     * commands that stay in it; {@link JobFootprint#UNKNOWN} for everything else (shapes at a position, generators,
     * a //gtransform moving the writes).
     */
    private static JobFootprint footprint(String word, int[] coords, IssuedSelection issued, ServerWorld world,
                                          String playerId) {
        if (coords != null || !IN_SELECTION.contains(word) || issued.pos1() == null || issued.pos2() == null
            || BrushExtras.globalTransform(playerId) != null) return JobFootprint.UNKNOWN;
        BlockPos3i a = issued.pos1(), b = issued.pos2();
        int x1 = Math.min(a.getX(), b.getX()), y1 = Math.min(a.getY(), b.getY()), z1 = Math.min(a.getZ(), b.getZ());
        int x2 = Math.max(a.getX(), b.getX()), y2 = Math.max(a.getY(), b.getY()), z2 = Math.max(a.getZ(), b.getZ());
        if (issued.region() != null) {   // union and the like: pos1/pos2 should bound it, but take both to be sure
            BlockPos3i lo = issued.region().getMinimumPoint(), hi = issued.region().getMaximumPoint();
            x1 = Math.min(x1, lo.getX()); y1 = Math.min(y1, lo.getY()); z1 = Math.min(z1, lo.getZ());
            x2 = Math.max(x2, hi.getX()); y2 = Math.max(y2, hi.getY()); z2 = Math.max(z2, hi.getZ());
        }
        return JobFootprint.box(world.getRegistryKey().getValue().toString(), x1, y1, z1, x2, y2, z2, 1);
    }

    /** The selection and masks as they were when the command was issued. */
    private record IssuedSelection(BlockPos3i pos1, BlockPos3i pos2, Region region,
                                   String mask, String globalMask) {

        /** Blocks in the selection's box, for a waiting job's size; -1 without a selection. */
        long volume() {
            if (pos1 == null || pos2 == null) return -1;
            return (long) (Math.abs(pos1.getX() - pos2.getX()) + 1) * (Math.abs(pos1.getY() - pos2.getY()) + 1)
                * (Math.abs(pos1.getZ() - pos2.getZ()) + 1);
        }

        static IssuedSelection overrideBox(BlockPos3i p1, BlockPos3i p2, SelectionService sel, String commandMask) {
            String gmask = sel == null ? null : sel.getGlobalMaskExpression();
            return new IssuedSelection(p1, p2, null, commandMask, gmask);
        }

        static IssuedSelection capture(SelectionService sel, String commandMask) {
            if (sel == null) return new IssuedSelection(null, null, null, commandMask, null);
            BlockPos3i p1 = null, p2 = null;
            Region region = null;
            if (sel.isComplete()) {
                p1 = sel.getPos1();
                p2 = sel.getPos2();
                // union/intersect/subtract: pos1/pos2 are only the bounding box. The service
                // replaces its region object rather than changing it, so holding it is a snapshot.
                region = sel.getActiveRegion();
            } else if (sel.getHPos1() != null && sel.getHPos2() != null) {
                p1 = sel.getHPos1();
                p2 = sel.getHPos2();
            }
            return new IssuedSelection(p1, p2, region, commandMask, sel.getGlobalMaskExpression());
        }

        void applyTo(WorldEditCommands commands) {
            if (pos1 != null && pos2 != null) {
                commands.setSelection(pos1, pos2);
                if (region != null) commands.setSelectionRegion(region::contains);
            }
            if (mask != null && !mask.isEmpty()) {
                try {
                    commands.setActiveMask(MaskParser.parse(mask));
                } catch (Exception ignored) {}
            }
            if (globalMask != null && !globalMask.isEmpty()) {
                try {
                    commands.setGlobalMask(MaskParser.parse(globalMask));
                } catch (Exception ignored) {}
            }
        }
    }

    private static BatchQueue createBatchQueue(Scheduler scheduler, WorldAccess worldAccess, HistoryService historyService) {
        BatchQueueImpl queue = historyService != null
            ? new HistoryAwareBatchQueue(scheduler, worldAccess, historyService, true)
            : new BatchQueueImpl(scheduler, worldAccess);
        return withTickBudget(queue);
    }

    /** Appends {@code x y z} coordinates to a prepared shape command while keeping {@code maze} options ahead of its aim point. */
    public static String appendCoords(String resolvedCommand, int[] coords) {
        if (coords == null || coords.length < 3) return resolvedCommand;
        String xyz = " " + coords[0] + " " + coords[1] + " " + coords[2];
        if (resolvedCommand.startsWith("maze ")) {
            return resolvedCommand + xyz;
        }
        // trailing shape words (height=, dir=, scale=) stay after the x y z and the hollow mark
        java.util.regex.Matcher tail = SHAPE_WORDS_TAIL.matcher(resolvedCommand);
        String words = tail.find() ? tail.group() : "";
        String head = resolvedCommand.substring(0, resolvedCommand.length() - words.length());
        if (head.endsWith(" hollow")) {
            return head.substring(0, head.length() - 7) + xyz + " hollow" + words;
        } else if (head.endsWith(" h")) {
            return head.substring(0, head.length() - 2) + xyz + " h" + words;
        }
        return head + xyz + words;
    }

    /** The server-thread time per tick edits may use: the config's tickTimeBudgetMs (it never reached the queue). */
    public static BatchQueueImpl withTickBudget(BatchQueueImpl queue) {
        queue.setMsBudgetPerTick(BuildPaliConfig.tickTimeBudgetMs(CommandServices.getConfigSupplier()));
        return queue;
    }
}