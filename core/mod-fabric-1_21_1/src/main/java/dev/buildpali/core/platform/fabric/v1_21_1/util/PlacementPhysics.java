package dev.buildpali.core.platform.fabric.v1_21_1.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether a player's edits set off physics — gravity (sand, gravel, anvils), fluid flow,
 * and block updates (a torch popping off when its wall goes, fences reconnecting).
 *
 * <p>Off by default, like Axiom: every block keeps exactly the state it was placed with,
 * pasted water stays put and floating sand stays floating. It also keeps edits
 * reversible — an update ripples into cells the edit never wrote, so history can't put
 * them back, and a popped block leaves its item on the ground. {@code /bp util physics on}
 * restores WorldEdit-style placement.</p>
 *
 * <p>Suppression is scoped to one placement call on the calling thread (see
 * {@code ScheduledTickSuppressionMixin} and {@code NeighborUpdateSuppressionMixin}),
 * never global across ticks, so other players' physics are unaffected.</p>
 */
public final class PlacementPhysics {

    /** setBlockState flags with physics off: sync to clients, no neighbor or shape updates. */
    public static final int QUIET_FLAGS = net.minecraft.block.Block.NOTIFY_LISTENERS
            | net.minecraft.block.Block.FORCE_STATE;

    private static final Map<String, Boolean> ENABLED = new ConcurrentHashMap<>();
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private PlacementPhysics() {}

    public static boolean isEnabled(String playerId) {
        return playerId != null && ENABLED.getOrDefault(playerId, false);
    }

    public static void setEnabled(String playerId, boolean enabled) {
        if (playerId != null) ENABLED.put(playerId, enabled);
    }

    /** Runs {@code placement} with scheduled ticks and neighbor updates suppressed on this thread. */
    public static void withoutPhysics(Runnable placement) {
        int[] depth = DEPTH.get();
        depth[0]++;
        try {
            placement.run();
        } finally {
            depth[0]--;
        }
    }

    /** Opens a suppression scope that {@link #exit()} closes — for mixins, which can't wrap a call. */
    public static void enter() {
        DEPTH.get()[0]++;
    }

    public static void exit() {
        int[] depth = DEPTH.get();
        if (depth[0] > 0) depth[0]--;
    }

    /** Closes scopes left open on this thread (an exception between enter and exit). */
    public static void resetThread() {
        DEPTH.get()[0] = 0;
    }

    /** True inside {@link #withoutPhysics} on the current thread. */
    public static boolean suppressing() {
        return DEPTH.get()[0] > 0;
    }
}
