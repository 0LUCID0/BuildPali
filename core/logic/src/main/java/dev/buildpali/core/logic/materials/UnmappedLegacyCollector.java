package dev.buildpali.core.logic.materials;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Collects unknown legacy mapping keys seen at runtime so server operators can
 * review and add missing mappings incrementally.
 */
public final class UnmappedLegacyCollector {
    private static final Logger LOGGER = Logger.getLogger(UnmappedLegacyCollector.class.getName());
    private static final Set<String> unknown = ConcurrentHashMap.newKeySet();

    private UnmappedLegacyCollector() {}

    /**
     * Register a previously-unseen legacy key. Returns true if it was newly added.
     */
    public static boolean registerUnknown(String legacyKey) {
        if (legacyKey == null) return false;
        String k = legacyKey.trim();
        if (k.isEmpty()) return false;
        boolean added = unknown.add(k);
        if (added) LOGGER.log(Level.WARNING, "Unmapped legacy key observed: {0}", k);
        return added;
    }

    /**
     * Get an immutable snapshot of currently known unknown keys.
     */
    public static SortedSet<String> snapshotUnknown() {
        SortedSet<String> s = new TreeSet<>();
        s.addAll(unknown);
        return s;
    }

    /**
     * Write the current set of unknown keys to the given file path (one per line).
     * Creates parent directories if necessary. Returns the number of keys written.
     */
    public static int dumpToFile(Path file) throws IOException {
        SortedSet<String> s = snapshotUnknown();
        if (s.isEmpty()) return 0;
        Files.createDirectories(file.getParent());
        Files.write(file, s, StandardCharsets.UTF_8);
        LOGGER.log(Level.INFO, "Wrote {0} unmapped legacy keys to {1}", new Object[]{s.size(), file});
        return s.size();
    }

    /**
     * Clear the collected unknown keys (useful for tests or after dumping).
     */
    public static void clear() {
        unknown.clear();
    }
}

