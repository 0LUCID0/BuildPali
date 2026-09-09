package dev.buildpali.core.logic.history;


import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player named snapshot storage for world-edit undo/restore.
 *
 * <p>A snapshot captures the block-state of an arbitrary set of positions at a
 * specific point in time.  Unlike the normal undo/redo stack (which tracks
 * individual operations), snapshots are <em>named</em> and <em>persistent</em>
 * for the duration of the server session.</p>
 *
 * <h3>Commands</h3>
 * <pre>
 * /bp history snapshot [name]   — take a snapshot of the current selection
 * /bp history restore [name]    — restore blocks from a snapshot
 * /bp history snapshots         — list all snapshots for the player
 * /bp history delsnap [name]    — delete a snapshot
 * </pre>
 *
 * @author BuildPali
 * @since 0.6.0
 */
public final class SnapshotManager {

    /** playerId → (snapshotName → SnapshotData) */
    private static final Map<String, Map<String, SnapshotData>> STORE =
        new ConcurrentHashMap<>();

    private SnapshotManager() {}

    // =========================================================================
    // Public API
    // =========================================================================

    /**
     * Saves a snapshot under {@code name} for the given player.
     *
     * @param playerId player UUID string
     * @param name     snapshot name (case-insensitive)
     * @param blocks   block positions → block-ID map (absolute coords)
     * @return number of blocks stored
     */
    public static int save(String playerId, String name,
                           Map<BlockPos3i, String> blocks) {
        Objects.requireNonNull(playerId);
        Objects.requireNonNull(name);
        String key = normalize(name);
        Map<String, SnapshotData> playerSnaps =
            STORE.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());

        playerSnaps.put(key, new SnapshotData(
            key, new LinkedHashMap<>(blocks), System.currentTimeMillis()));
        return blocks.size();
    }

    /**
     * Returns the snapshot data for a player, or {@code null} if not found.
     */
    public static SnapshotData get(String playerId, String name) {
        Map<String, SnapshotData> ps = STORE.get(playerId);
        return ps != null ? ps.get(normalize(name)) : null;
    }

    /**
     * Returns a sorted list of snapshot names for a player.
     */
    public static List<String> list(String playerId) {
        Map<String, SnapshotData> ps = STORE.get(playerId);
        if (ps == null || ps.isEmpty()) return Collections.emptyList();
        List<String> names = new ArrayList<>(ps.keySet());
        Collections.sort(names);
        return Collections.unmodifiableList(names);
    }

    /**
     * Deletes a named snapshot.  Returns {@code true} if it existed.
     */
    public static boolean delete(String playerId, String name) {
        Map<String, SnapshotData> ps = STORE.get(playerId);
        if (ps == null) return false;
        return ps.remove(normalize(name)) != null;
    }

    /**
     * Returns the most-recently saved snapshot name, or {@code null}.
     */
    public static String latestName(String playerId) {
        Map<String, SnapshotData> ps = STORE.get(playerId);
        if (ps == null || ps.isEmpty()) return null;
        return ps.values().stream()
            .max(Comparator.comparingLong(s -> s.timestamp))
            .map(s -> s.name)
            .orElse(null);
    }

    // =========================================================================

    private static String normalize(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    // =========================================================================
    // Data class
    // =========================================================================

    /** Immutable snapshot record. */
    public static final class SnapshotData {
        public final String name;
        public final Map<BlockPos3i, String> blocks; // immutable view
        public final long timestamp;

        public SnapshotData(String name, Map<BlockPos3i, String> blocks, long ts) {
            this.name      = name;
            this.blocks    = Collections.unmodifiableMap(blocks);
            this.timestamp = ts;
        }

        public int size() { return blocks.size(); }

        private static final java.time.format.DateTimeFormatter TIME_FORMATTER =
                java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss").withZone(java.time.ZoneId.systemDefault());

        public String formattedTime() {
            return TIME_FORMATTER.format(java.time.Instant.ofEpochMilli(timestamp));
        }
    }
}

