package dev.buildpali.core.logic.history;


import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    /** playerId → the snapshot a restore without a name uses (WorldEdit's /snap use, sel, before, after) */
    private static final Map<String, String> SELECTED = new ConcurrentHashMap<>();
    /** playerId → the time zone snapshot times are read and shown in (WorldEdit's /tz) */
    private static final Map<String, java.time.ZoneId> ZONES = new ConcurrentHashMap<>();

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
        String key = normalize(name);
        if (key.equals(SELECTED.get(playerId))) SELECTED.remove(playerId);
        return ps.remove(key) != null;
    }

    /** The player's snapshots, newest first (WorldEdit's /snap list order). */
    public static List<SnapshotData> byTime(String playerId) {
        Map<String, SnapshotData> ps = STORE.get(playerId);
        if (ps == null || ps.isEmpty()) return Collections.emptyList();
        List<SnapshotData> all = new ArrayList<>(ps.values());
        all.sort((a, b) -> Long.compare(b.timestamp, a.timestamp));
        return all;
    }

    /** Makes {@code name} the snapshot a nameless restore uses; false if there is none by that name. */
    public static boolean select(String playerId, String name) {
        if (get(playerId, name) == null) return false;
        SELECTED.put(playerId, normalize(name));
        return true;
    }

    /** The snapshot a nameless restore uses: the chosen one while it exists, else the newest. */
    public static String restoreName(String playerId) {
        String chosen = SELECTED.get(playerId);
        if (chosen != null && get(playerId, chosen) != null) return chosen;
        return latestName(playerId);
    }

    /** The newest snapshot taken before {@code millis}, or null. */
    public static SnapshotData newestBefore(String playerId, long millis) {
        for (SnapshotData s : byTime(playerId)) if (s.timestamp < millis) return s;
        return null;
    }

    /** The oldest snapshot taken after {@code millis}, or null. */
    public static SnapshotData oldestAfter(String playerId, long millis) {
        SnapshotData best = null;
        for (SnapshotData s : byTime(playerId)) if (s.timestamp > millis) best = s;
        return best;
    }

    public static java.time.ZoneId zone(String playerId) {
        java.time.ZoneId z = ZONES.get(playerId);
        return z != null ? z : java.time.ZoneId.systemDefault();
    }

    public static void setZone(String playerId, java.time.ZoneId zone) {
        ZONES.put(playerId, zone);
    }

    /**
     * A time as a player types it for /snap before and after, in {@code zone}: "30s", "5m",
     * "2h", "1d" (that long ago), "14:30" (today), "2026-09-12", "2026-09-12 14:30[:05]".
     *
     * @return epoch millis, or -1 when it can't be read
     */
    public static long parseTime(String text, java.time.ZoneId zone, long now) {
        if (text == null) return -1;
        String t = text.trim().toLowerCase(Locale.ROOT);
        Matcher ago = Pattern.compile("(\\d+)\\s*(s|m|h|d)(?:\\s*ago)?").matcher(t);
        if (ago.matches()) {
            long n = Long.parseLong(ago.group(1));
            long unit = "s".equals(ago.group(2)) ? 1000L : "m".equals(ago.group(2)) ? 60_000L
                : "h".equals(ago.group(2)) ? 3_600_000L : 86_400_000L;
            return now - n * unit;
        }
        try {
            if (t.matches("\\d{1,2}:\\d{2}(:\\d{2})?")) {
                java.time.LocalTime time = java.time.LocalTime.parse(t.length() == 4 || t.length() == 7 ? "0" + t : t);
                java.time.LocalDate today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
                return today.atTime(time).atZone(zone).toInstant().toEpochMilli();
            }
            if (t.matches("\\d{4}-\\d{2}-\\d{2}")) {
                return java.time.LocalDate.parse(t).atStartOfDay(zone).toInstant().toEpochMilli();
            }
            if (t.matches("\\d{4}-\\d{2}-\\d{2}[ t]\\d{1,2}:\\d{2}(:\\d{2})?")) {
                String date = t.substring(0, 10), time = t.substring(11);
                if (time.indexOf(':') == 1) time = "0" + time;
                return java.time.LocalDateTime.parse(date + "T" + time).atZone(zone).toInstant().toEpochMilli();
            }
        } catch (java.time.DateTimeException e) {
            return -1;
        }
        return -1;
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
        private static final java.time.format.DateTimeFormatter DATE_TIME =
                java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        public String formattedTime() {
            return TIME_FORMATTER.format(java.time.Instant.ofEpochMilli(timestamp));
        }

        /** Date and time in {@code zone} (a player's /tz). */
        public String formattedTime(java.time.ZoneId zone) {
            return DATE_TIME.format(java.time.Instant.ofEpochMilli(timestamp).atZone(zone));
        }
    }
}

