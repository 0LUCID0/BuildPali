package dev.buildpali.api.history;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Announces when an edit starts and how it ends, by edit ID, so a caller such as the AI runner can tell its edit is done.
 *
 * <p>A queued job announces {@link Listener#started} when it starts writing. Every edit that reaches history announces
 * {@link Status#RECORDED}; a cancelled job announces {@link Status#REVERTED}, and one that changed nothing
 * {@link Status#EMPTY}. Listeners run on the thread that finished the edit and must return quickly.
 */
public final class EditEvents {

    /** How an edit ended. */
    public enum Status { RECORDED, REVERTED, EMPTY }

    /** Receives edit events; every method defaults to doing nothing. */
    public interface Listener {
        default void started(String sourceId, String editId) {}

        default void finished(String sourceId, String editId, Status status, int changed) {}

        /** The seed random patterns of the source's current command use; a result keeps it so {@code seed=} can repeat it. */
        default void seeded(String sourceId, long seed) {}

        /** The source's command was refused or failed after its dispatch returned (inside its job), with why. */
        default void refused(String sourceId, String message) {}

        /** A whole 16x16x16 section was replaced directly instead of per-block placement (for external logging/tracking mods). */
        default void sectionReplaced(String worldName, int sectionX, int sectionY, int sectionZ, int changedBlocks) {}
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private EditEvents() {}

    public static void addListener(Listener listener) {
        LISTENERS.add(listener);
    }

    public static void removeListener(Listener listener) {
        LISTENERS.remove(listener);
    }

    public static void started(String sourceId, String editId) {
        for (Listener l : LISTENERS) {
            l.started(sourceId, editId);
        }
    }

    public static void finished(String sourceId, String editId, Status status, int changed) {
        for (Listener l : LISTENERS) {
            l.finished(sourceId, editId, status, changed);
        }
    }

    public static void seeded(String sourceId, long seed) {
        for (Listener l : LISTENERS) {
            l.seeded(sourceId, seed);
        }
    }

    public static void refused(String sourceId, String message) {
        for (Listener l : LISTENERS) {
            l.refused(sourceId, message);
        }
    }

    public static void sectionReplaced(String worldName, int sectionX, int sectionY, int sectionZ, int changedBlocks) {
        for (Listener l : LISTENERS) {
            l.sectionReplaced(worldName, sectionX, sectionY, sectionZ, changedBlocks);
        }
    }
}
