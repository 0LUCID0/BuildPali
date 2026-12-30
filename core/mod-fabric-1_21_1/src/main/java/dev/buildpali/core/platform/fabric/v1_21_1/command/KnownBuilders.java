package dev.buildpali.core.platform.fabric.v1_21_1.command;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which {@link OwnedBuilder}s the server knows, who owns each and where it may write now; kept apart from the stand-in
 * player so that it can be asked without a game.
 */
public final class KnownBuilders {

    /** Where a builder may write, land claims aside. */
    public enum Reach { NOWHERE, OWNERS_SELECTION, EVERYWHERE }

    /** One builder: {@code name} is a single command word, unique on the server. */
    public record Known(UUID id, String name, UUID owner, Reach reach) {}

    private static final Map<UUID, Known> KNOWN = new ConcurrentHashMap<>();
    /** Builders doing something their owner approved: they reach everywhere until that work is done. */
    private static final Set<UUID> APPROVED = ConcurrentHashMap.newKeySet();

    private KnownBuilders() {}

    /** Adds the builder, or replaces what was known under its id. */
    public static void register(Known known) {
        KNOWN.put(known.id(), known);
    }

    public static void forget(UUID id) {
        KNOWN.remove(id);
        APPROVED.remove(id);
    }

    public static Known known(UUID id) {
        return id == null ? null : KNOWN.get(id);
    }

    public static Known named(String name) {
        for (Known k : KNOWN.values()) if (k.name().equalsIgnoreCase(name)) return k;
        return null;
    }

    /** As it is now: the owner may have changed it, or shut the builder out, while its work was running. */
    public static Reach reach(UUID id) {
        Known now = known(id);
        if (now == null) return Reach.NOWHERE;
        return APPROVED.contains(id) ? Reach.EVERYWHERE : now.reach();
    }

    /** Lets the builder {@code id} reach everywhere for work its owner approved, until {@link #settle}. */
    public static void approve(UUID id) {
        APPROVED.add(id);
    }

    /** Whether no work of the builder runs or waits; an approval given for that work ends with it. */
    public static boolean settle(UUID id) {
        PlayerWorkQueue queue = PlayerWorkQueue.get(id.toString());
        if (queue != null && queue.getActiveCount() + queue.getQueuedCount() > 0) return false;
        APPROVED.remove(id);
        return true;
    }

    /** Whether work the owner approved is still running. */
    public static boolean runsApproved(UUID id) {
        return APPROVED.contains(id) && !settle(id);
    }
}
