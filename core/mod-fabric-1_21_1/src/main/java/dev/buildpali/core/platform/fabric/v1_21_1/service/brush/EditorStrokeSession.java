package dev.buildpali.core.platform.fabric.v1_21_1.service.brush;

import net.minecraft.util.math.BlockPos;
import java.util.Set;
import java.util.HashSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Groups every block edit a player makes between {@link #begin} and {@link #end}
 * into a single undo entry (AXIOM-style brush stroke). Driven by the editor GUI
 * via {@code EditorActionPayload} — not a chat command.
 *
 * <p>Shape / brush edits finish asynchronously, so {@link #end} does not close
 * the history compound immediately: it waits a short grace window (long enough
 * for the last small edit's batches to land and record) before closing it
 * exactly once. A missed {@link #end} self-heals after {@link #HARD_TIMEOUT_MS},
 * and a fresh {@link #begin} force-closes any leaked prior stroke.</p>
 */
public final class EditorStrokeSession {
    private EditorStrokeSession() {}

    private static final long HARD_TIMEOUT_MS = 20_000L;
    private static final long CLOSE_GRACE_MS = 1_000L;
    private static final long POLL_MS = 150L;

    private static final Map<String, Stroke> ACTIVE = new ConcurrentHashMap<>();

    private static final class Stroke {
        final long startMs = System.currentTimeMillis();
        volatile long endMs = 0L;
        final Set<BlockPos> corners = new HashSet<>();
    }

    public static void begin(ServerPlayerEntity player) {
        if (player == null) return;
        String id = player.getUuidAsString();

        forceClose(id); // a leaked previous stroke would otherwise swallow this one

        HistoryService h = CommandServices.getHistoryService();
        if (h == null) return;
        h.startCompound(id, "Brush stroke");
        ACTIVE.put(id, new Stroke());
    }

    /** The corner stairs a symmetry's slices made in the stroke so far (a set of its own outside a stroke): later dabs can shape them. */
    public static Set<BlockPos> corners(ServerPlayerEntity player) {
        Stroke s = ACTIVE.get(player.getUuidAsString());
        return s == null ? new HashSet<>() : s.corners;
    }

    public static void end(ServerPlayerEntity player) {
        if (player == null) return;
        Stroke s = ACTIVE.get(player.getUuidAsString());
        if (s == null) return;
        s.endMs = System.currentTimeMillis();
        schedulePoll(player.getUuidAsString());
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
