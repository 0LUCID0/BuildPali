package dev.buildpali.core.logic.blockentity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Marks the stretches in which block-entity writes change actor: a player's AI run (its edits are the AI's) and a
 * history restore (undo puts back world data as it was), so the world-access layer can ask once per write.
 */
public final class BlockEntityWriteScope {

    private static final Map<String, Integer> AI_RUNS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Integer> RESTORING = ThreadLocal.withInitial(() -> 0);

    private BlockEntityWriteScope() {}

    /**
     * Starts an AI run for {@code playerId}: until the matching {@link #exitAi}, that player's edits are the AI's
     * (also a command the player types meanwhile: the stricter actor). Runs nest.
     */
    public static void enterAi(String playerId) {
        if (playerId != null) AI_RUNS.merge(playerId, 1, Integer::sum);
    }

    /** Ends one {@link #enterAi} for {@code playerId}. */
    public static void exitAi(String playerId) {
        if (playerId != null) AI_RUNS.computeIfPresent(playerId, (k, n) -> n <= 1 ? null : n - 1);
    }

    /** True while an AI run is going for {@code playerId}. */
    public static boolean aiRunning(String playerId) {
        return playerId != null && AI_RUNS.containsKey(playerId);
    }

    /** Runs {@code body} as a history restore on this thread: writes it makes keep their data as recorded. */
    public static <T> T restoring(Supplier<T> body) {
        RESTORING.set(RESTORING.get() + 1);
        try {
            return body.get();
        } finally {
            RESTORING.set(RESTORING.get() - 1);
        }
    }

    /** True inside {@link #restoring} on this thread. */
    public static boolean isRestoring() {
        return RESTORING.get() > 0;
    }

    /** The actor for a write made now: a restore, else the AI during a run of the player's, else {@code base}. */
    public static BlockEntityActor actorFor(String playerId, BlockEntityActor base) {
        if (isRestoring()) return BlockEntityActor.RESTORE;
        if (aiRunning(playerId)) return BlockEntityActor.AI;
        return base;
    }
}
