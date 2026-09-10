package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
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
 * <p>Shape / brush edits finish asynchronously, so {@code end} does not close
 * the history compound immediately: it waits a short grace period (long enough
 * for the last small edit's batches to land and record) before closing it
 * exactly once. A missed {@code end} self-heals after {@link #HARD_TIMEOUT_MS},
 * and a fresh {@code begin} force-closes any leaked prior stroke.</p>
 */
public final class StrokeHistoryHandler {
    private StrokeHistoryHandler() {}

    private static final long HARD_TIMEOUT_MS = 20_000L;
    private static final long CLOSE_GRACE_MS = 1_000L;
    private static final long POLL_MS = 150L;

    private static final Map<String, Stroke> ACTIVE = new ConcurrentHashMap<>();

    private static final class Stroke {
        final long startMs = System.currentTimeMillis();
        volatile long endMs = 0L;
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
        s.endMs = System.currentTimeMillis();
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

        long now = System.currentTimeMillis();
        boolean expired = now - s.startMs > HARD_TIMEOUT_MS;
        boolean graced = s.endMs > 0 && now - s.endMs >= CLOSE_GRACE_MS;

        if (expired || graced) {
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
