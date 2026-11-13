package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Manages atomic compound history recording for multi-step edits, macros, or AI jobs.
 * Groups all block changes recorded between {@link #begin} and {@link #end} into a
 * single compound ChangeSet. Handles async queue settling before closing the compound.
 */
public final class HistoryCompoundSession {
    private HistoryCompoundSession() {}

    private static final long HARD_TIMEOUT_MS = 60_000L;
    private static final long CLOSE_GRACE_MS = 600L;
    private static final long POLL_MS = 150L;

    private static final Map<String, ActiveCompound> ACTIVE = new ConcurrentHashMap<>();

    private static final class ActiveCompound {
        final String description;
        final long startMs = System.currentTimeMillis();
        volatile long endMs = 0L;

        ActiveCompound(String description) {
            this.description = description != null ? description : "Compound Job";
        }
    }

    public static void begin(ServerPlayerEntity player, String description) {
        if (player == null) return;
        String id = player.getUuidAsString();
        forceClose(id);

        HistoryService h = CommandServices.getHistoryService();
        if (h == null) return;
        h.startCompound(id, description);
        ACTIVE.put(id, new ActiveCompound(description));
    }

    public static void end(ServerPlayerEntity player) {
        if (player == null) return;
        String id = player.getUuidAsString();
        ActiveCompound ac = ACTIVE.get(id);
        if (ac == null) {
            forceClose(id);
            return;
        }
        ac.endMs = System.currentTimeMillis();
        schedulePoll(id);
    }

    public static boolean isActive(String playerId) {
        if (playerId == null) return false;
        HistoryService h = CommandServices.getHistoryService();
        return (h != null && h.isCompoundActive(playerId)) || ACTIVE.containsKey(playerId);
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
        ActiveCompound ac = ACTIVE.get(id);
        if (ac == null) return;

        long now = System.currentTimeMillis();
        boolean expired = now - ac.startMs > HARD_TIMEOUT_MS;

        PlayerWorkQueue queue = PlayerWorkQueue.get(id);
        boolean queueBusy = queue != null && (queue.getActiveCount() > 0 || queue.getQueuedCount() > 0);
        boolean graced = ac.endMs > 0 && (now - ac.endMs >= CLOSE_GRACE_MS) && !queueBusy;

        if (expired || graced) {
            forceClose(id);
        } else {
            schedulePoll(id);
        }
    }

    public static void forceClose(String id) {
        if (id == null) return;
        ACTIVE.remove(id);
        HistoryService h = CommandServices.getHistoryService();
        if (h != null && h.isCompoundActive(id)) {
            h.endCompound(id);
        }
    }
}
