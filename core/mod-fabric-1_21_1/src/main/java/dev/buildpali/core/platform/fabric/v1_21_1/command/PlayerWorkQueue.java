package dev.buildpali.core.platform.fabric.v1_21_1.command;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.queue.PlayerJobControlManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.queue.PlayerJobProgressTracker;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBiomes;

import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.ArrayList;
import java.util.HashSet;

/**
 * A player's edits in the order issued: which may run now beside everyone else's, and how a running one is ended.
 *
 * <p>Parts: one edit made of several jobs ({@link OneEdit}) · a running job's place ({@link Slot}) · cancel and stop ·
 * admission across players · progress for the job list
 */
public class PlayerWorkQueue {

    /**
     * One job at a time per player, run in the order issued — as WorldEdit applies commands.
     * With three at once, overlapping edits interleaved (a big set finishing after a small
     * one issued later overwrote it) and history recorded them in completion order.
     */
    public static final int MAX_CONCURRENT_JOBS_PER_PLAYER = 1;
    public static final int MAX_CONCURRENT_JOBS_SERVER = 10;

    // Global state
    private static final Map<String, PlayerWorkQueue> playerQueues = new ConcurrentHashMap<>();
    private static final AtomicInteger serverActiveJobs = new AtomicInteger(0);

    /**
     * Admission, server-wide. Every waiting job of every player, in the order issued; a job starts when its player
     * has nothing running or waiting before it, the server has a slot, and its footprint overlaps no running job and
     * no job issued before it that still waits. So jobs that may touch the same blocks run one after the other in
     * issue order (the result doesn't depend on how their writes would interleave, and each one's undo is its own),
     * and jobs that can't touch the same blocks run together.
     */
    private static final Object ADMISSION = new Object();
    private static final List<Waiting> WAITING = new ArrayList<>();
    private static final Set<Slot> RUNNING_ALL = ConcurrentHashMap.newKeySet();

    /** A job not started yet: whose, where it may write, what it is and how big (for the job list), and the job. */
    public record Waiting(PlayerWorkQueue queue, JobFootprint footprint, String label, long estimatedBlocks,
                          long issuedAt, Runnable marker, OneEdit edit, boolean atOnce, Consumer<Slot> job) {
        /** A cancellation has already removed its history step. Its compensation must still run. */
        private boolean mayDiscard() {
            return !"cancel".equals(label);
        }
    }

    /** The edit the jobs this thread issues now belong to, or null: each is its own. */
    private static final ThreadLocal<OneEdit> ISSUING = new ThreadLocal<>();

    /**
     * Several jobs with one undo step. The step is open in the history from the first job's start until the last one has
     * ended or was taken off the queue, so nothing is open while they wait and nothing stays open when they are cancelled.
     */
    public final class OneEdit implements AutoCloseable {
        private final ServerPlayerEntity by;
        private final String description;
        /** An edit around this one, which its jobs belong to. */
        private final OneEdit outer = ISSUING.get();
        private boolean issued;
        private boolean open;
        /** Its jobs that had ended already are taken back once the last one has. */
        private volatile boolean cancelled;

        private OneEdit(ServerPlayerEntity by, String description) {
            this.by = by;
            this.description = description;
            if (outer == null) ISSUING.set(this);
        }

        /** All its jobs are issued. */
        @Override
        public void close() {
            if (outer != null) return;
            ISSUING.remove();
            synchronized (ADMISSION) {
                issued = true;
            }
            endIfDone();
        }

        private PlayerWorkQueue owner() {
            return PlayerWorkQueue.this;
        }

        private void begin() {
            synchronized (ADMISSION) {
                if (open) return;
                open = true;
            }
            HistoryService history = CommandServices.getHistoryService();
            if (history != null) history.startCompound(playerId, description);
        }

        private void endIfDone() {
            synchronized (ADMISSION) {
                if (!open || !issued || running.stream().anyMatch(s -> s.edit == this)
                    || WAITING.stream().anyMatch(w -> w.edit == this && w.queue.waitingQueue.contains(w.marker))) return;
                open = false;
            }
            HistoryService history = CommandServices.getHistoryService();
            if (history == null) return;
            if (cancelled && history instanceof HistoryServiceImpl kept) {
                HistoryServiceImpl.Dropped done = kept.dropCompound(playerId);
                if (done != null) takeBack(kept, done, by);
            } else {
                history.endCompound(playerId);
            }
        }
    }

    /**
     * Undoes what the jobs of a cancelled edit had written before it was cancelled, as the player's next job: others may
     * have built there since those ended, and their cells stay.
     */
    private void takeBack(HistoryServiceImpl history, HistoryServiceImpl.Dropped done, ServerPlayerEntity by) {
        MinecraftServer server = BuildPaliCoreFabricMod.getServer();
        if (server == null) return;
        var world = FabricWorldAccess.forPlayer(server.getOverworld(), by);   // each step goes to the world it was made in
        issue(JobFootprint.UNKNOWN, "cancel", -1, slot -> CompletableFuture
            .supplyAsync(() -> history.takeBack(playerId, done, world))
            .whenComplete((blocks, e) -> {
                if (e != null) BuildPaliCoreFabricMod.LOGGER.error("Could not take back a cancelled edit of {}", playerId, e);
                tell(e != null ? BuildPaliCoreFabricMod.msg("job.cancel_failed")
                    : BuildPaliCoreFabricMod.msg("job.canceled.earlier", "blocks", String.valueOf(blocks)));
                slot.release();
            }), true, true);
    }

    /** Says {@code what} to the player, when they are there. */
    public void tell(Text what) {
        MinecraftServer server = BuildPaliCoreFabricMod.getServer();
        if (server == null) return;
        server.execute(() -> {
            try {
                var player = server.getPlayerManager().getPlayer(UUID.fromString(playerId));
                if (player != null) player.sendMessage(what, false);
            } catch (IllegalArgumentException notAPlayer) {
                // nobody to tell
            }
        });
    }

    /** Until it is closed, the jobs this thread issues for {@code player} are one edit to undo. */
    public static OneEdit oneEdit(ServerPlayerEntity player, String description) {
        return getOrCreate(player.getUuidAsString()).new OneEdit(player, description);
    }

    // Instance state
    private final String playerId;
    private final AtomicInteger activeJobs = new AtomicInteger(0);
    private final Queue<Runnable> waitingQueue = new ConcurrentLinkedQueue<>();
    private final Set<Slot> running = ConcurrentHashMap.newKeySet();
    /** The edit of the job started last (null: that job is an edit of its own). */
    private volatile OneEdit current;

    private final PlayerJobControlManager controlManager;
    private final PlayerJobProgressTracker progressTracker;

    /**
     * A running job's place in the queue. Every way a job can end calls {@link #release()};
     * only the first call counts, so a job can never free a slot twice (and let the next
     * job overlap it) or be forgotten by an early return.
     */
    public final class Slot {
        private final AtomicBoolean released = new AtomicBoolean(false);
        private final JobFootprint footprint;
        private final String label;
        private final long estimatedBlocks;
        private final OneEdit edit;
        private final long startedAt = System.currentTimeMillis();
        /** It never registers: over before the player can say anything, or taking an edit back. */
        private final boolean atOnce;
        /** What it writes through is known ({@link #register}): from there on a cancel goes there. */
        private boolean registered;
        /** Ended by the player, keeping what it wrote (true) or not; a job that has only begun hears it when it registers. */
        private Boolean ending;

        Slot(JobFootprint footprint, String label, long estimatedBlocks, OneEdit edit, boolean atOnce) {
            this.footprint = footprint;
            this.label = label;
            this.estimatedBlocks = estimatedBlocks;
            this.edit = edit;
            this.atOnce = atOnce;
        }

        /** An undo, redo or compensation must finish once started. */
        private boolean runsToItsEnd() {
            return label.equals("undo") || label.equals("redo") || label.equals("cancel");
        }

        private synchronized Boolean registered() {
            registered = true;
            return ending;
        }

        /** True when the job has not registered yet: it ends as soon as it does, before it writes anything. */
        private synchronized boolean endWhenRegistered(boolean keep) {
            if (atOnce) return false;
            if (ending == null) ending = keep;
            return !registered;
        }

        public JobFootprint footprint() { return footprint; }
        public String label() { return label; }
        public long estimatedBlocks() { return estimatedBlocks; }
        public long startedAt() { return startedAt; }
        public String playerId() { return playerId; }
        public boolean isReleased() { return released.get(); }

        /** Gives the slot back and starts the player's next job. */
        public void release() {
            if (!released.compareAndSet(false, true)) return;
            running.remove(this);
            RUNNING_ALL.remove(this);
            JobEta.finished(this);
            // biomes the job's $biome patterns noted are painted now, as their own undo step
            PatternBiomes.jobEnded(playerId);
            if (edit != null) edit.endIfDone();   // before the next job starts: that one may be another edit
            finishJob();
        }
    }

    public PlayerWorkQueue(String playerId) {
        this.playerId = playerId;
        this.controlManager = new PlayerJobControlManager(playerId);
        this.progressTracker = new PlayerJobProgressTracker(playerId);
    }

    public String playerId() {
        return playerId;
    }

    // ========== Static Factory Methods ==========

    public static PlayerWorkQueue getOrCreate(String playerId) {
        return playerQueues.computeIfAbsent(playerId, PlayerWorkQueue::new);
    }

    public static PlayerWorkQueue get(String playerId) {
        return playerQueues.get(playerId);
    }

    public static AtomicInteger getServerActiveJobs() {
        return serverActiveJobs;
    }

    /** Every player's jobs not started yet, in the order issued. */
    public static List<Waiting> waitingJobs() {
        synchronized (ADMISSION) {
            WAITING.removeIf(w -> !w.queue.waitingQueue.contains(w.marker));
            return List.copyOf(WAITING);
        }
    }

    /** Every player's running jobs. */
    public static List<Slot> runningJobs() {
        return List.copyOf(RUNNING_ALL);
    }

    // ========== Job Control ==========

    /** A running edit in {@code slot} that can be ended through {@code queue}, and paused when {@code pause} isn't null. */
    public void register(String jobId, Slot slot, AtomicBoolean ended, AtomicBoolean pause, BatchQueue queue) {
        PlayerJobControlManager.JobRecord job = controlManager.register(jobId, slot, ended, pause, queue);
        Boolean keep = slot == null ? null : slot.registered();
        if (keep == null) return;
        if (keep) controlManager.stop(job);
        else controlManager.cancel(job);
    }

    public void unregister(String jobId) {
        controlManager.unregister(jobId);
    }

    // ========== Pause/Resume ==========

    public int pauseCurrentJob() {
        return controlManager.setPaused(true, false);
    }

    public int pauseAllJobs() {
        return controlManager.setPaused(true, true);
    }

    public int resumeCurrentJob() {
        return controlManager.setPaused(false, false);
    }

    public int resumeAllJobs() {
        return controlManager.setPaused(false, true);
    }

    public boolean setPaused(String jobId, boolean paused) {
        return controlManager.setPaused(jobId, paused);
    }

    // ========== Cancel and stop ==========

    /**
     * What a cancel or a stop did.
     *
     * @param running jobs that were running: a cancelled one says what it took back once it has
     * @param waiting jobs taken off the queue, which had written nothing
     * @param whole   undos, redos and compensations that must finish
     * @param blocks  blocks the stopped jobs had changed, which stay
     */
    public record Ended(int running, int waiting, int whole, int blocks) {}

    /**
     * Ends the edit that runs: {@code keep} leaves what it wrote, else that is taken back. A repeated line is one edit:
     * its jobs still waiting go with it, also between two of them, when none is running, and a cancel takes back what
     * the earlier ones wrote. On the server thread.
     */
    public Ended endCurrent(boolean keep) {
        List<PlayerJobControlManager.JobRecord> jobs = controlManager.running();
        Slot first = !jobs.isEmpty() ? jobs.get(0).slot : running.stream().filter(s -> !s.atOnce).findFirst().orElse(null);
        return end(first, keep);
    }

    /** {@link #endCurrent} for the job {@code jobId} of the job list. */
    public Ended end(String jobId, boolean keep) {
        PlayerJobControlManager.JobRecord job = controlManager.find(jobId);
        return job == null ? new Ended(0, 0, 0, 0) : end(job.slot, keep);
    }

    /** {@link #endCurrent} for every edit of the player, those waiting too. */
    public Ended endAll(boolean keep) {
        Set<OneEdit> edits = new HashSet<>();
        int waiting = 0, protectedJobs = 0;
        synchronized (ADMISSION) {
            for (Waiting w : WAITING) {
                if (w.queue != this) continue;
                if (!w.mayDiscard()) {
                    protectedJobs++;
                    continue;
                }
                if (!waitingQueue.remove(w.marker)) continue;
                waiting++;
                if (w.edit != null) edits.add(w.edit);
            }
            for (Slot s : running) if (s.edit != null) edits.add(s.edit);
        }
        if (current != null) edits.add(current);
        Ended ended = end(List.copyOf(running), edits, waiting, keep);
        return new Ended(ended.running, ended.waiting, ended.whole + protectedJobs, ended.blocks);
    }

    private Ended end(Slot slot, boolean keep) {
        OneEdit edit = slot == null ? current : slot.edit;
        int waiting = 0;
        if (edit != null) {
            synchronized (ADMISSION) {
                for (Waiting w : WAITING) if (w.edit == edit && w.mayDiscard() && waitingQueue.remove(w.marker)) waiting++;
            }
        }
        List<Slot> slots = slot == null ? List.of() : edit == null ? List.of(slot) : running.stream().filter(s -> s.edit == edit).toList();
        return end(slots, edit == null ? Set.of() : Set.of(edit), waiting, keep);
    }

    private Ended end(List<Slot> slots, Set<OneEdit> edits, int waiting, boolean keep) {
        // first: the last job of an edit may end while it is being cancelled
        if (!keep) for (OneEdit edit : edits) edit.cancelled = true;
        int ended = 0, whole = 0, blocks = 0;
        for (Slot slot : slots) {
            if (slot.isReleased()) continue;
            if (slot.runsToItsEnd()) {
                whole++;
                continue;
            }
            if (slot.endWhenRegistered(keep)) {
                ended++;
                continue;
            }
            for (PlayerJobControlManager.JobRecord job : controlManager.running()) {
                if (job.slot != slot) continue;
                if (keep) {
                    int kept = controlManager.stop(job);
                    if (kept < 0) continue;
                    ended++;
                    blocks += kept;
                } else if (controlManager.cancel(job)) {
                    ended++;
                }
            }
        }
        for (OneEdit edit : edits) edit.endIfDone();   // no job may be left that would end it
        return new Ended(ended, waiting, whole, blocks);
    }

    /**
     * What this player's jobs, running or waiting, still bring to the history once each has had its turn: {@code edits}
     * that no undo behind them takes back, and how many of them an undo does ({@code undone}), for a redo.
     */
    public record Ahead(int edits, int undone) {}

    public Ahead ahead() {
        List<String> labels = new ArrayList<>();
        synchronized (ADMISSION) {
            for (Slot s : running) labels.add(s.label);
            for (Waiting w : WAITING) if (w.queue == this && waitingQueue.contains(w.marker)) labels.add(w.label);
        }
        return ahead(labels);
    }

    /** {@link #ahead()} of jobs with these labels, in their order. */
    static Ahead ahead(List<String> labels) {
        int edits = 0, undone = 0;
        for (String label : labels) {
            if ("cancel".equals(label)) continue;
            if ("undo".equals(label)) {
                if (edits == 0) continue;   // it takes back an edit already in the history
                edits--;
                undone++;
            } else if ("redo".equals(label)) {
                if (undone == 0) continue;
                undone--;
                edits++;
            } else {
                edits++;
                undone = 0;
            }
        }
        return new Ahead(edits, undone);
    }

    /** This player's jobs running or waiting, without those of the edit this thread is issuing (it is one). */
    public int jobsAhead() {
        OneEdit issuing = ISSUING.get();
        if (issuing == null || issuing.owner() != this) return running.size() + waitingQueue.size();
        long ahead = running.stream().filter(s -> s.edit != issuing).count();
        synchronized (ADMISSION) {
            ahead += WAITING.stream().filter(w -> w.queue == this && w.edit != issuing && waitingQueue.contains(w.marker)).count();
        }
        return (int) ahead;
    }

    // ========== Job Lifecycle ==========

    /**
     * Queues {@code job} behind the player's earlier jobs and starts it when its turn comes.
     * The job receives its {@link Slot} and must {@link Slot#release()} it however it ends;
     * starting it must not block (edit jobs hand their work to another thread).
     */
    public void startJob(Consumer<Slot> job) {
        startJob(JobFootprint.UNKNOWN, "edit", -1, job);
    }

    /**
     * {@link #startJob(Consumer)} for a job whose writes stay in {@code footprint} ({@link JobFootprint#UNKNOWN} if
     * that isn't known: it then waits for every job issued before it, and every later one waits for it).
     * {@code label} and {@code estimatedBlocks} (-1: unknown) are what the job list shows while it waits.
     */
    public void startJob(JobFootprint footprint, String label, long estimatedBlocks, Consumer<Slot> job) {
        issue(footprint, label, estimatedBlocks, job, false, false);
    }

    /** {@link #startJob}; {@code atOnce}: it never registers, as it is over at once or takes an edit back; {@code first}: ahead of every job that waits. */
    private void issue(JobFootprint footprint, String label, long estimatedBlocks, Consumer<Slot> job, boolean atOnce, boolean first) {
        OneEdit issuing = ISSUING.get();
        synchronized (ADMISSION) {
            Runnable marker = new Runnable() {   // an object of its own: a lambda without captures is the same one each time
                @Override
                public void run() { }
            };   // its place in the player's queue (cancel/stop clear that queue)
            waitingQueue.offer(marker);
            WAITING.add(first ? 0 : WAITING.size(), new Waiting(this, footprint == null ? JobFootprint.UNKNOWN : footprint, label, estimatedBlocks,
                System.currentTimeMillis(), marker, issuing != null && issuing.owner() == this ? issuing : null, atOnce, job));
        }
        admit();
        if (serverActiveJobs.get() == 0) {
            dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter.wakeIfIdle();
            dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter.wakeIfIdle();
        }
    }

    /**
     * Runs {@code edit} on the server thread behind the player's earlier jobs, as a job that is over when it returns:
     * at once when none is running or waiting. Its result, 0 when it runs later.
     */
    public int runInTurn(MinecraftServer server, JobFootprint footprint, String label, IntSupplier edit) {
        int[] result = {0};
        // undoing it goes back to the selection of now; without this, to the one of an edit before it
        var selection = UnifiedHistoryService.snapshot(playerId);
        issue(footprint, label, -1, slot -> {
            Runnable apply = () -> {
                try {
                    UnifiedHistoryService.jobStarting(playerId, selection);
                    result[0] = edit.getAsInt();
                } finally {
                    slot.release();
                }
            };
            Runnable run = () -> {
                var ready = EntityHistory.whenSettled(playerId);
                if (ready.isDone()) {
                    apply.run();
                    return;
                }
                ready.whenComplete((ignored, failure) -> {
                    if (failure != null) {
                        slot.release();
                        return;
                    }
                    try {
                        apply.run();
                    } catch (RuntimeException ex) {
                        BuildPaliCoreFabricMod.LOGGER.error("Entity edit failed after loading history chunks", ex);
                    }
                });
            };
            if (server.isOnThread()) run.run();
            else server.execute(run);
        }, true, false);
        return result[0];
    }

    /** Starts every waiting job that may start now (see {@link #ADMISSION}); the jobs run outside the lock. */
    private static void admit() {
        List<Runnable> toStart = new ArrayList<>();
        synchronized (ADMISSION) {
            WAITING.removeIf(w -> !w.queue.waitingQueue.contains(w.marker));   // cancelled or stopped
            List<JobFootprint> earlier = new ArrayList<>();
            Set<PlayerWorkQueue> playerHasEarlier = new HashSet<>();
            for (var it = WAITING.iterator(); it.hasNext(); ) {
                Waiting w = it.next();
                boolean blocked = playerHasEarlier.contains(w.queue)
                    || w.queue.activeJobs.get() >= MAX_CONCURRENT_JOBS_PER_PLAYER
                    || serverActiveJobs.get() >= MAX_CONCURRENT_JOBS_SERVER
                    || earlier.stream().anyMatch(w.footprint::overlaps)
                    || RUNNING_ALL.stream().anyMatch(s -> w.footprint.overlaps(s.footprint));
                if (blocked) {
                    earlier.add(w.footprint);
                    playerHasEarlier.add(w.queue);
                    continue;
                }
                it.remove();
                w.queue.waitingQueue.remove(w.marker);
                w.queue.activeJobs.incrementAndGet();
                serverActiveJobs.incrementAndGet();
                Slot slot = w.queue.new Slot(w.footprint, w.label, w.estimatedBlocks, w.edit, w.atOnce);
                w.queue.running.add(slot);
                w.queue.current = w.edit;
                RUNNING_ALL.add(slot);   // now, so later jobs in this pass see it
                String pid = w.queue.playerId;
                toStart.add(() -> {
                    PatternBiomes.jobStarted(pid);
                    if (w.edit != null) w.edit.begin();
                    w.job.accept(slot);
                });
            }
        }
        for (Runnable r : toStart) r.run();
    }

    /** Only through {@link Slot#release()}. */
    private void finishJob() {
        synchronized (ADMISSION) {
            activeJobs.updateAndGet(v -> v > 0 ? v - 1 : 0);
            serverActiveJobs.updateAndGet(v -> v > 0 ? v - 1 : 0);
        }
        admit();
        if (serverActiveJobs.get() == 0) {
            dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter.wakeIfIdle();
            dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter.wakeIfIdle();
        }
    }

    // ========== Progress Tracking ==========

    public void registerJob(String jobId, String jobName) {
        progressTracker.registerJob(jobId, jobName);
    }

    public void updateJobProgress(String jobId, double progress, int completed, int total) {
        progressTracker.updateJobProgress(jobId, progress, completed, total);
    }

    public void removeJob(String jobId) {
        progressTracker.removeJob(jobId);
    }

    public String getMultiLineProgress() {
        return progressTracker.getMultiLineProgress();
    }

    /** Nothing of this player's runs or waits: an edit issued now starts at once. */
    public boolean isIdle() {
        return activeJobs.get() == 0 && waitingQueue.isEmpty();
    }

    public int getActiveCount() {
        return activeJobs.get();
    }

    public int getQueuedCount() {
        return waitingQueue.size();
    }

    // ========== One job, by number ==========

    /** A running job as /bp system job list shows it; {@code number} is what the by-id job commands take. */
    public record JobView(int number, String id, String name, double progress, int completed, int total, boolean paused,
                          long elapsedMs) {}

    /** The player's running jobs, oldest first, numbered from 1. */
    public List<JobView> jobs() {
        return progressTracker.buildJobViews(controlManager::isJobPaused);
    }

}
