package dev.buildpali.core.logic.history;


import dev.buildpali.api.msg.InputException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Per-player named snapshots: kept with the world until their player deletes them.
 *
 * <p>A snapshot captures the block-state of an arbitrary set of positions at a
 * specific point in time.  Unlike the normal undo/redo stack (which tracks
 * individual operations), snapshots are <em>named</em>, and only their player deletes them.</p>
 *
 * <h3>Commands</h3>
 * <pre>
 * /bp history snapshot [name]   — take a snapshot of the current selection
 * /bp history restore [name]    — restore blocks from a snapshot
 * /bp history snapshots         — list all snapshots for the player
 * /bp history snapshot delete   — delete a snapshot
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

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-history");
    /** Where the open world's snapshots are kept; null: in memory only (no world is open). */
    private static volatile Path dir;
    private static volatile long maxDiskBytes = Long.MAX_VALUE;
    private static ExecutorService writer;

    private SnapshotManager() {}

    /** Takes up the snapshots kept in {@code folder}: to call when a world is opened. */
    public static synchronized void open(Path folder, long maxBytes) {
        STORE.clear();
        SELECTED.clear();
        dir = folder;
        maxDiskBytes = maxBytes;
        writer = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "buildpali-snapshot-io");
            t.setDaemon(true);
            return t;
        });
        for (SnapshotFiles.Head h : SnapshotFiles.list(folder)) {
            STORE.computeIfAbsent(h.playerId, k -> new ConcurrentHashMap<>()).put(h.name, new SnapshotData(h));
        }
    }

    /** Finishes writing and forgets the snapshots in memory; the files stay for the next {@link #open}. */
    public static synchronized void close() {
        if (writer != null) {
            writer.shutdown();
            try {
                if (!writer.awaitTermination(60L, TimeUnit.SECONDS)) LOGGER.error("Snapshots were still being written after a minute: the newest are lost");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        writer = null;
        dir = null;
        STORE.clear();
        SELECTED.clear();
    }

    /** How much the snapshots may take on disk; a change applies to the next one. */
    public static void setMaxDiskBytes(long maxBytes) {
        maxDiskBytes = maxBytes;
    }

    /** Whether the snapshots on disk have reached their limit: none is deleted for a new one, since each was named to be kept. */
    public static boolean isFull() {
        long total = 0L;
        for (Map<String, SnapshotData> ofPlayer : STORE.values()) {
            for (SnapshotData s : ofPlayer.values()) total += s.bytes();
        }
        return total >= maxDiskBytes;
    }

    private static synchronized void onWriter(Runnable work) {
        if (writer != null) writer.execute(work);
    }

    // =========================================================================
    // Public API
    // =========================================================================

    /**
     * Saves a snapshot under {@code name} for the given player.
     *
     * @param playerId player UUID string
     * @param name     snapshot name (case-insensitive)
     * @param world    the dimension the blocks were taken in
     * @param blocks   block positions → block-ID map (absolute coords)
     * @return number of blocks stored
     */
    public static int save(String playerId, String name, String world,
                           Map<BlockPos3i, String> blocks) {
        Objects.requireNonNull(playerId);
        Objects.requireNonNull(name);
        Objects.requireNonNull(world);
        String key = normalize(name);
        Map<String, SnapshotData> playerSnaps =
            STORE.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());

        SnapshotData made = new SnapshotData(key, world, new LinkedHashMap<>(blocks), System.currentTimeMillis());
        playerSnaps.put(key, made);
        Path to = dir;
        if (to != null) onWriter(() -> {
            if (playerSnaps.get(key) != made) return;   // deleted or taken again meanwhile
            Path file = SnapshotFiles.file(to, playerId, key);
            try {
                SnapshotFiles.write(file, playerId, key, world, made.timestamp, made.blocks());
                made.written(file);
            } catch (IOException e) {
                LOGGER.error("Could not write the snapshot {}: it is lost at a restart", file, e);
            }
        });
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
        boolean there = ps.remove(key) != null;
        Path from = dir;
        if (there && from != null) onWriter(() -> {
            if (!ps.containsKey(key)) HistoryStore.delete(SnapshotFiles.file(from, playerId, key));
        });
        return there;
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

    /** One snapshot: its blocks in memory until its file is written, then in the file. */
    public static final class SnapshotData {
        public final String name;
        /** The dimension it was taken in: the only one it goes back into. */
        public final String world;
        public final long timestamp;
        private final int count;
        private volatile Map<BlockPos3i, String> blocks;
        private volatile Path file;

        public SnapshotData(String name, String world, Map<BlockPos3i, String> blocks, long ts) {
            this.name      = name;
            this.world     = world;
            this.blocks    = Collections.unmodifiableMap(blocks);
            this.count     = blocks.size();
            this.timestamp = ts;
        }

        SnapshotData(SnapshotFiles.Head head) {
            this.name = head.name;
            this.world = head.world;
            this.count = head.count;
            this.timestamp = head.time;
            this.file = head.file;
        }

        void written(Path to) {
            this.file = to;
            this.blocks = null;
        }

        long bytes() {
            Path f = file;
            try {
                return f == null ? 0L : Files.size(f);
            } catch (IOException gone) {
                return 0L;
            }
        }

        /** Its blocks, read from its file; an {@link InputException} when that cannot be read. */
        public Map<BlockPos3i, String> blocks() {
            Map<BlockPos3i, String> held = blocks;
            if (held != null) return held;
            try {
                return SnapshotFiles.blocks(file);
            } catch (IOException | RuntimeException e) {
                LOGGER.error("Could not read the snapshot {}", file, e);
                throw new InputException("msg.history.unreadable", "The snapshot cannot be read: " + file.getFileName(),
                    "file", file.getFileName().toString());
            }
        }

        public int size() { return count; }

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

