package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.logic.command.RateEstimator;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.HeldResult;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBiomes;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PlayerOutput;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * One running edit of a player's work queue, worked out off the server thread: its world, batch queue, progress, pause
 * and cancel, from its start to the one way it ends.
 */
public final class EditJob {

    private static final AtomicLong SEQUENCE = new AtomicLong();

    public final FabricWorldAccess world;
    public final BatchQueue queue;
    final Scheduler scheduler;
    final AtomicBoolean isRunning = new AtomicBoolean(true);
    final AtomicBoolean isCancelled = new AtomicBoolean(false);
    /** The blocks it will change, as far as known; those it changed once it is done. */
    final AtomicInteger total = new AtomicInteger(0);
    final AtomicReference<ScheduledFuture<?>> speed = new AtomicReference<>();
    private final ServerCommandSource source;
    private final ServerPlayerEntity player;
    private final PlayerWorkQueue jobs;
    private final PlayerWorkQueue.Slot slot;
    private final String id;
    private final String name;
    private final HeldResult held;
    private final long started = System.currentTimeMillis();

    /** A job's id: numbered, as two quick jobs started in the same millisecond had one id (and one entry in the job list). */
    public static String newId(ServerPlayerEntity player) {
        return "shape-" + SEQUENCE.incrementAndGet() + "-" + System.currentTimeMillis() + "-" + player.getName().getString();
    }

    private EditJob(ServerCommandSource source, ServerPlayerEntity player, ServerWorld world, PlayerWorkQueue jobs,
                    PlayerWorkQueue.Slot slot, String id, HeldResult held, String name) {
        this.source = source;
        this.player = player;
        this.jobs = jobs;
        this.slot = slot;
        this.id = id;
        this.held = held;
        this.name = name;
        this.scheduler = new FabricScheduler(source.getServer());
        this.world = FabricWorldAccess.forPlayer(world, player.getUuidAsString());
        HistoryService history = CommandServices.getHistoryService();
        this.queue = ShapeCommandExecutor.withTickBudget(history != null
            ? new HistoryAwareBatchQueue(scheduler, this.world, history, true)
            : new BatchQueueImpl(scheduler, this.world));
    }

    /** Starts the job {@code name} in the player's job list, with its progress shown, in {@code slot}; {@code held} (may be null) takes its result. */
    public static EditJob start(ServerCommandSource source, ServerPlayerEntity player, ServerWorld world, PlayerWorkQueue jobs,
                                PlayerWorkQueue.Slot slot, String id, HeldResult held, String name) {
        EditJob job = new EditJob(source, player, world, jobs, slot, id, held, name);
        int budget = BuildPaliConfig.tickTimeBudgetMs(CommandServices.getConfigSupplier());
        int startRate = Math.max(1, budget * 40000);
        job.queue.setRateLimit(startRate);
        job.scheduler.runSync(() -> jobs.registerJob(id, name));
        AtomicBoolean isPaused = new AtomicBoolean(false);
        jobs.register(id, slot, job.isCancelled, isPaused, job.queue);
        // now, not as a server task: a quick job's end (run at a tick's end) came before it, "started" after "done"
        PlayerOutput.progress(player, BuildPaliCoreFabricMod.msg("actionbar.start", "job", name), false);
        job.speed.set(ShapeProgressCoordinator.scheduleSpeedFuture(CommandServices.getSharedScheduler(), job.queue,
            job.world::placedCount, job.isRunning, job.isCancelled, isPaused, new AtomicBoolean(false), new RateEstimator(),
            budget, startRate, job.scheduler, player, jobs, id, name, job.total));
        return job;
    }

    public boolean cancelled() {
        return isCancelled.get();
    }

    /**
     * To ask when the job's work is over, before its result is used: of an edit the player cancelled or stopped that is
     * nothing to report. The job then ends, a cancelled one when its blocks are as before, and says how many those were.
     *
     * @param after told whether what it wrote stays
     * @return false when the job ran to its end
     */
    boolean endedEarly(Consumer<Boolean> after) {
        CompletableFuture<Integer> back = cancelled() ? queue.takenBack() : null;   // else one that gave up by itself says why
        if (back == null) {
            if (!queue.isStopped()) return false;
            ShapeProgressCoordinator.end(player, jobs, slot::release, id, isRunning, speed, scheduler, null);
            after.accept(true);
            return true;
        }
        back.whenComplete((blocks, e) -> {
            PatternBiomes.jobStarted(player.getUuidAsString());   // the biomes it noted are not painted
            ShapeProgressCoordinator.end(player, jobs, slot::release, id, isRunning, speed, scheduler,
                e != null ? BuildPaliCoreFabricMod.msg("job.cancel_failed")
                    : BuildPaliCoreFabricMod.msg("job.canceled", "job", name, "blocks", String.valueOf(blocks)));
            after.accept(false);
        });
        return true;
    }

    /** Throws {@link CancellationException} once the player has cancelled the job. */
    public void stopIfCancelled() {
        if (isCancelled.get()) throw new CancellationException();
    }

    /** Tells the progress shown that {@code count} blocks are to change. */
    public void expect(int count) {
        total.set(count);
    }

    /** Ends the job with {@code count} blocks changed; {@code said} is what the player reads, null for "done: N blocks". */
    public void done(int count, Text said) {
        if (endedEarly(this::giveEndedEarly)) return;
        total.set(count);
        ShapeProgressCoordinator.handleSuccess(source, player, jobs, slot::release, id, isRunning, speed, scheduler,
            name, total, started, world.getProtectionSkippedCount(), null, said);
        give(true, world.placedCount());
    }

    /** Ends the job, which was refused: {@code why} is the whole message. */
    public void refused(Text why) {
        if (endedEarly(this::giveEndedEarly)) return;
        ShapeProgressCoordinator.handleFailure(source, player, jobs, slot::release, id, isRunning, speed, scheduler, why);
        give(false, 0);
    }

    public void failed(Throwable error) {
        if (endedEarly(this::giveEndedEarly)) return;
        ShapeProgressCoordinator.handleError(source, player, jobs, slot::release, id, isRunning, speed, scheduler, error);
        give(false, 0);
    }

    private void giveEndedEarly(boolean kept) {
        give(kept, kept ? world.placedCount() : 0);
    }

    private void give(boolean ok, long count) {
        if (held != null) source.getServer().execute(() -> held.ended(ok, count));
    }
}
