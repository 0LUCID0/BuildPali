package dev.buildpali.core.platform.fabric.v1_21_1.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether a player's edits set off scheduled physics — gravity (sand, gravel, anvils),
 * fluid flow, redstone and survival checks that run as scheduled ticks.
 *
 * <p>Off by default, like Axiom: pasted water stays put and floating sand stays
 * floating until something in the world disturbs it. Neighbor and shape updates still
 * run, so fences connect and stairs form corners. {@code /bp util physics on} restores
 * WorldEdit-style placement.</p>
 *
 * <p>Suppression is scoped to one placement call on the calling thread (see
 * {@code ScheduledTickSuppressionMixin}), never global across ticks, so other players'
 * physics are unaffected.</p>
 */
public final class PlacementPhysics {

    private static final Map<String, Boolean> ENABLED = new ConcurrentHashMap<>();
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private PlacementPhysics() {}

    public static boolean isEnabled(String playerId) {
        return playerId != null && ENABLED.getOrDefault(playerId, false);
    }

    public static void setEnabled(String playerId, boolean enabled) {
        if (playerId != null) ENABLED.put(playerId, enabled);
    }

    /** Runs {@code placement} with scheduled ticks suppressed on this thread. */
    public static void withoutScheduledTicks(Runnable placement) {
        int[] depth = DEPTH.get();
        depth[0]++;
        try {
            placement.run();
        } finally {
            depth[0]--;
        }
    }

    /** True inside {@link #withoutScheduledTicks} on the current thread. */
    public static boolean suppressing() {
        return DEPTH.get()[0] > 0;
    }
}
