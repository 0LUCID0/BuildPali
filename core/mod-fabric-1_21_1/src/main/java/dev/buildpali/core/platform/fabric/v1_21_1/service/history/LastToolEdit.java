package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.api.history.BranchHistoryService;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ServerEditorActionHandler;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs the player's last edit with an editor tool again with other values: undone first, one step in the history, and put back when it cannot run.
 *
 * <p>The editor marks where a tool's edit begins and ends ({@code begin}, {@code end}), and here it is found out which
 * history step that became. To change it the editor sends what the tool would send now between {@code start} and
 * {@code run}; those actions are kept until {@code run} and then done by {@link ServerEditorActionHandler} with the same
 * checks as any other. Typed commands are never marked.</p>
 *
 * <p>Parts: the marks of an edit ({@link #handle}) · whether it can still be changed ({@link #answer}) · the run itself
 * ({@code undo}, {@code runAgain}, {@code check})</p>
 */
public final class LastToolEdit {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-history");

    /** The editor's name for these actions, in {@link EditorActionPayload#tool()}. */
    public static final String TOOL = "again";
    /** The list the editor asks for: the edit's number and how often it was changed, or nothing when it cannot be. */
    public static final String ANSWER = "last_edit";

    /** What one tool sends for one edit at most (a stroke sends one action for all its places). */
    private static final int MAX_ACTIONS = 64;
    /** The places of one stroke kept; a longer stroke cannot be changed. */
    private static final int MAX_DABS = 2000;
    private static final long POLL_MS = 100L;

    private static final Map<UUID, LastToolEdit> PLAYERS = new ConcurrentHashMap<>();

    static {
        EditEvents.addListener(new EditEvents.Listener() {
            @Override
            public void finished(String sourceId, String editId, EditEvents.Status status, int changed) {
                if (status != EditEvents.Status.RECORDED) return;
                for (LastToolEdit p : PLAYERS.values()) {
                    if (p.id.equals(sourceId)) p.recorded.incrementAndGet();
                }
            }
        });
    }

    /** One edit of a tool, from its mark on. */
    private static final class Edit {
        final int number;
        final boolean stroke;
        final String world;
        final UnifiedHistoryService.SelSnapshot before;
        final List<BlockPos> dabs = new ArrayList<>();
        UnifiedHistoryService.SelSnapshot after;
        int from = -1, to = -1, changes;
        /** Something else went into the same history step. */
        boolean shared;
        /** The history step it became; null until known. */
        String step;

        Edit(int number, boolean stroke, String world, UnifiedHistoryService.SelSnapshot before) {
            this.number = number;
            this.stroke = stroke;
            this.world = world;
            this.before = before;
        }
    }

    private final String id;
    private final AtomicInteger recorded = new AtomicInteger();
    private Edit last;
    private boolean open, running;
    private List<EditorActionPayload> actions;

    private LastToolEdit(String id) {
        this.id = id;
    }

    public static void forget(UUID player) {
        PLAYERS.remove(player);
    }

    /** Whether the actions done now are an edit being run again: they come all at once and are not held back for it. */
    public static boolean runningFor(ServerPlayerEntity player) {
        LastToolEdit p = PLAYERS.get(player.getUuid());
        return p != null && p.issuing;
    }

    private boolean issuing;

    /** Takes an action of the editor: true when it is kept for {@code run} and not to be done now. */
    public static boolean keeps(ServerPlayerEntity player, EditorActionPayload action) {
        LastToolEdit p = PLAYERS.get(player.getUuid());
        if (p == null || p.issuing) return false;
        if (p.actions != null) {
            if (p.actions.size() < MAX_ACTIONS) p.actions.add(action);
            return true;
        }
        return false;
    }

    /** A dab of a stroke that is being done, for the places of its next run. */
    public static void dabbed(ServerPlayerEntity player, EditorActionPayload action) {
        LastToolEdit p = PLAYERS.get(player.getUuid());
        if (p == null || p.issuing || !p.open || p.last == null || !p.last.stroke || action.center() == null) return;
        if (p.last.dabs.size() < MAX_DABS) p.last.dabs.add(action.center());
        else p.last.shared = true;
    }

    /** One of the editor's marks; {@code amount} is the edit's number, {@code radius} 1 for a stroke. */
    public static void handle(ServerPlayerEntity player, EditorActionPayload p) {
        LastToolEdit own = PLAYERS.computeIfAbsent(player.getUuid(), k -> new LastToolEdit(player.getUuidAsString()));
        switch (p.action() == null ? "" : p.action()) {
            case "begin" -> own.begin(player, p.amount(), p.radius() == 1);
            case "end" -> own.end(player, p.amount());
            case "start" -> own.actions = new ArrayList<>();
            case "run" -> {
                List<EditorActionPayload> kept = own.actions;
                own.actions = null;
                if (kept != null && !kept.isEmpty()) own.run(player, p.amount(), kept);
            }
            default -> { }
        }
    }

    // ---- the marks ----

    private void begin(ServerPlayerEntity player, int number, boolean stroke) {
        actions = null;
        if (running) return;   // the edit asked for meanwhile joins the step being made: that one is not followed
        Edit e = new Edit(number, stroke, world(player), UnifiedHistoryService.snapshot(id));
        // a stroke has just opened its own step; any other open step (a stroke that is closing, /bp history stroke) takes
        // this edit in with what it has already
        e.shared = !stroke && stepOpen();
        int now = recorded.get();
        last = e;
        open = true;
        SessionEditRunner.uncounted(player, () -> {
            e.from = recorded.get();
            if (stroke && e.from != now) e.shared = true;   // an earlier edit ended after this stroke had opened its step
            return null;
        });
    }

    private void end(ServerPlayerEntity player, int number) {
        Edit e = last;
        if (!open || e == null || e.number != number) return;
        open = false;
        SessionEditRunner.uncounted(player, () -> {
            e.to = recorded.get();
            e.after = UnifiedHistoryService.snapshot(id);
            return null;
        });
        whenSettled(player, () -> {
            if (last != e) return;
            if (!e.shared && e.from >= 0 && e.to > e.from && recorded.get() == e.to) e.step = top();
            answer(player);
        });
    }

    // ---- whether it can still be changed ----

    /** Tells the editor whether the last edit can be changed now: an undo, another edit or another dimension ends that. */
    public static void answer(ServerPlayerEntity player) {
        LastToolEdit p = PLAYERS.get(player.getUuid());
        Edit e = p == null || p.running || !p.canChange(player) ? null : p.last;
        List<String> lines = e == null ? List.of() : List.of(String.valueOf(e.number), String.valueOf(e.changes));
        if (!player.isDisconnected()) ServerPlayNetworking.send(player, new SelectionCustomPayloads.RegistryIdsPayload(ANSWER, lines));
    }

    private boolean canChange(ServerPlayerEntity player) {
        return last != null && last.step != null && last.step.equals(top()) && last.world.equals(world(player));
    }

    // ---- the run ----

    private void run(ServerPlayerEntity player, int number, List<EditorActionPayload> kept) {
        if (running) return;
        running = true;
        whenSettled(player, () -> {
            if (last == null || last.number != number || !canChange(player)) {
                over(player, "msg.again.gone");
                return;
            }
            for (EditorActionPayload p : kept) {
                if (ServerEditorActionHandler.canDo(player, p)) continue;
                over(player, "msg.again.kept");   // refused as it is: nothing is undone for it
                return;
            }
            undo(player, kept);
        });
    }

    private void undo(ServerPlayerEntity player, List<EditorActionPayload> kept) {
        var selection = UnifiedHistoryService.snapshot(id);
        Runnable putBackEntry = UnifiedHistoryService.takeLastBlockEdit(id);
        HistoryService history = CommandServices.getHistoryService();
        FabricWorldAccess access = FabricWorldAccess.forPlayer(player.getServerWorld(), id);
        job(player, () -> history.undo(id, 1, access) == 1, undone -> {
            if (Boolean.TRUE.equals(undone)) {
                runAgain(player, kept, selection, putBackEntry);
                return;
            }
            putBackEntry.run();
            over(player, "msg.again.gone");
        });
    }

    private void runAgain(ServerPlayerEntity player, List<EditorActionPayload> kept,
                          UnifiedHistoryService.SelSnapshot selection, Runnable putBackEntry) {
        Edit e = last;
        int from = recorded.get();
        if (!player.isDisconnected()) {
            UnifiedHistoryService.restore(id, e.before);   // on what it was made on, whatever is selected by now
            issuing = true;
            // one step, closed as its last job ends: an undo asked for right after takes it back whole
            try (var step = PlayerWorkQueue.getOrCreate(id).oneEdit(e.stroke ? "Brush stroke" : "Tool edit")) {
                // in place of the edit just undone, whose job may not have ended yet: no second one for the group's limit
                SessionEditRunner.click(() -> {
                    for (EditorActionPayload p : kept) {
                        if (e.stroke && "apply".equals(p.action())) {
                            for (BlockPos at : e.dabs) ServerEditorActionHandler.handle(player, at(p, at));
                        } else {
                            ServerEditorActionHandler.handle(player, p);
                        }
                    }
                });
            } finally {
                issuing = false;
            }
        }
        check(player, from, selection, putBackEntry);
    }

    /** What the run came to. */
    private enum End { CHANGED, NOTHING, LOST }

    /**
     * The job right after the run's own, before anything the player asks for next: a run that was refused or wrote only
     * what was there is taken out of the history, and the edit it was to replace comes back.
     */
    private void check(ServerPlayerEntity player, int from, UnifiedHistoryService.SelSnapshot selection, Runnable putBackEntry) {
        HistoryService history = CommandServices.getHistoryService();
        FabricWorldAccess access = FabricWorldAccess.forPlayer(player.getServerWorld(), id);
        String[] step = {null};
        job(player, () -> {
            boolean nothing = recorded.get() == from || history instanceof BranchHistoryService tree && tree.dropUnchanged(id, access);
            try {
                if (nothing) return history.redo(id, 1, access) == 1 ? End.NOTHING : End.LOST;
            } catch (RuntimeException failed) {
                LOGGER.warn("Could not redo the last edit of {}", id, failed);
                return End.LOST;
            }
            step[0] = top();
            return End.CHANGED;
        }, end -> {
            if (end == null && !player.isDisconnected()) check(player, from, selection, putBackEntry);   // it was cancelled: still needed
            else finish(player, end, step[0], selection, putBackEntry);
        });
    }

    private void finish(ServerPlayerEntity player, End end, String step, UnifiedHistoryService.SelSnapshot selection, Runnable putBackEntry) {
        Edit e = last;
        if (end == End.CHANGED) {
            boolean moved = selection != null && !selection.equals(e.after);   // selected something else since: that stays
            e.step = step;
            e.changes++;
            e.after = UnifiedHistoryService.snapshot(id);
            if (moved) UnifiedHistoryService.restore(id, selection);
            over(player, "msg.again.done");
            return;
        }
        if (end == End.NOTHING) putBackEntry.run();
        else LOGGER.error("The last edit of {} could not be put back after its new values changed nothing", id);
        UnifiedHistoryService.restore(id, selection);
        over(player, end == End.NOTHING ? "msg.again.nothing" : "msg.again.lost");
    }

    /** {@code work} off the server thread as the player's next job; {@code then} on it, with null when the job was cancelled or failed. */
    private <T> void job(ServerPlayerEntity player, Supplier<T> work, Consumer<T> then) {
        var server = player.getServer();
        boolean[] told = {false};
        SessionEditRunner.uncounted(player, () -> CompletableFuture.supplyAsync(() -> {
            try {
                return work.get();
            } catch (InputException refused) {
                LOGGER.debug("The last edit of {} could not be changed: {}", id, refused.getMessage());
                return null;
            }
        }).handle((out, err) -> {
            if (err != null) LOGGER.error("The last edit of {} could not be changed", id, err);
            server.execute(() -> {
                told[0] = true;
                then.accept(out);
            });
            return null;
        }));
        whenSettled(player, () -> server.execute(() -> {
            if (!told[0]) then.accept(null);   // taken off the queue (/bp system job cancel) before it ran
        }));
    }

    private void over(ServerPlayerEntity player, String message) {
        running = false;
        if (player.isDisconnected()) return;
        player.sendMessage(BuildPaliCoreFabricMod.msg(message), true);
        answer(player);
    }

    // ---- the player's history and queue ----

    private String top() {
        List<ChangeSet> steps = CommandServices.getHistoryService().undoList(id, 1);
        return steps.isEmpty() ? null : steps.get(0).getId();
    }

    private boolean stepOpen() {
        return CommandServices.getHistoryService().isCompoundActive(id);
    }

    private static String world(ServerPlayerEntity player) {
        return player.getServerWorld().getRegistryKey().getValue().toString();
    }

    private static EditorActionPayload at(EditorActionPayload p, BlockPos at) {
        return new EditorActionPayload(p.tool(), p.action(), p.brushType(), p.block(), p.radius(), p.amount(), at, p.mask());
    }

    /** Runs {@code then} on the server thread once the player's edits have ended and their history step is closed. */
    private void whenSettled(ServerPlayerEntity player, Runnable then) {
        var server = player.getServer();
        CommandServices.getSharedScheduler().schedule(() -> server.execute(() -> {
            PlayerWorkQueue queue = PlayerWorkQueue.get(id);
            boolean busy = queue != null && (queue.getActiveCount() > 0 || queue.getQueuedCount() > 0);
            if (busy || stepOpen()) whenSettled(player, then);
            else then.run();
        }), POLL_MS, TimeUnit.MILLISECONDS);
    }
}
