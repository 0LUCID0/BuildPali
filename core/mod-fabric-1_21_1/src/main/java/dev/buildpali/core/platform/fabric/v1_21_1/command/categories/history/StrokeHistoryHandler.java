package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * {@code /bp history stroke begin|end} — groups every block edit performed
 * between {@code begin} and {@code end} into a single undo entry
 * (AXIOM-style brush stroke).
 *
 * <p>Shape / brush edits run asynchronously, so {@code end} does not close
 * the compound immediately: it polls until the player's work queue has been
 * idle for a couple of consecutive checks (or a hard timeout elapses), then
 * closes the compound exactly once. A missed {@code end} therefore
 * self-heals after {@link #HARD_TIMEOUT_MS}.</p>
 */
public final class StrokeHistoryHandler {
    private StrokeHistoryHandler() {}

    private static final long HARD_TIMEOUT_MS = 20_000L;
    private static final long POLL_MS = 120L;
    /** Consecutive idle polls required before closing (guards async record() lag). */
    private static final int IDLE_CONFIRM = 2;

    private static final Map<String, Stroke> ACTIVE = new ConcurrentHashMap<>();

    private static final class Stroke {
        final long startMs = System.currentTimeMillis();
        volatile boolean endRequested = false;
        volatile int idleStreak = 0;
    }

    public static int begin(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();

        // A leaked previous stroke would otherwise swallow this one — close it first.
        forceClose(id);

        HistoryService h = CommandServices.getHistoryService();
        if (h == null) return 0;
        h.startCompound(id, "Brush stroke");
        ACTIVE.put(id, new Stroke());
        return 1;
    }

    public static int end(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();

        Stroke s = ACTIVE.get(id);
        if (s == null) return 0;
        s.endRequested = true;
        s.idleStreak = 0;
        schedulePoll(id);
        return 1;
    }

    private static void schedulePoll(String id) {
        ScheduledExecutorService sch = CommandServices.getSharedScheduler();
        if (sch == null) {
            forceClose(id);
            return;
        }
        sch.schedule(() -> poll(id), POLL_MS, TimeUnit.MILLISECONDS);
    }

    private static void poll(String id) {
        Stroke s = ACTIVE.get(id);
        if (s == null) return;

        boolean expired = System.currentTimeMillis() - s.startMs > HARD_TIMEOUT_MS;
        PlayerWorkQueue wq = PlayerWorkQueue.get(id);
        boolean idle = wq == null || (wq.getActiveCount() == 0 && wq.getQueuedCount() == 0);

        s.idleStreak = idle ? s.idleStreak + 1 : 0;

        if (expired || (s.endRequested && s.idleStreak >= IDLE_CONFIRM)) {
            forceClose(id);
        } else {
            schedulePoll(id);
        }
    }

    private static void forceClose(String id) {
        if (ACTIVE.remove(id) == null) return;
        HistoryService h = CommandServices.getHistoryService();
        if (h != null && h.isCompoundActive(id)) {
            h.endCompound(id);
        }
    }
}
