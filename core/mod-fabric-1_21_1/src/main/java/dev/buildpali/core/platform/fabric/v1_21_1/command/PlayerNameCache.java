package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.File;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Simple persistent cache mapping lowercase player names to UUID strings and metadata.
 * Stored as JSON in the server config directory.
 */
public final class PlayerNameCache {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, PlayerEntry>>(){}.getType();

    private final Map<String, PlayerEntry> map = new HashMap<>();
    private final File storageFile;

    public PlayerNameCache(Path configDir) {
        this.storageFile = configDir.resolve("buildpali_player_names.json").toFile();
        load();
        // prune entries older than default retention (90 days) on load to avoid stale entries
        try {
            pruneOldEntries(90);
        } catch (Exception ignored) {}
    }

    public synchronized void put(String name, String uuid, String displayName) {
        if (name == null || uuid == null) return;
        String key = name.toLowerCase(Locale.ROOT);
        PlayerEntry e = new PlayerEntry(uuid, displayName == null ? name : displayName, System.currentTimeMillis());
        map.put(key, e);
        // prune occasionally to keep size bounded
        try { pruneOldEntries(90); } catch (Exception ignored) {}
        // save synchronously for durability; can be optimized later
        save();
    }

    public synchronized String getUuidForName(String name) {
        if (name == null) return null;
        PlayerEntry e = map.get(name.toLowerCase(Locale.ROOT));
        return e == null ? null : e.uuid;
    }

    public synchronized Map<String, PlayerEntry> getAllEntries() {
        return Collections.unmodifiableMap(map);
    }

    /**
     * Remove entries not seen in the last `days` days.
     */
    public synchronized void pruneOldEntries(int days) {
        if (days <= 0) return;
        long cutoff = System.currentTimeMillis() - (long) days * 24L * 60L * 60L * 1000L;
        boolean changed = false;
        Iterator<Map.Entry<String, PlayerEntry>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, PlayerEntry> en = it.next();
            PlayerEntry pe = en.getValue();
            if (pe == null) continue;
            if (pe.lastSeen < cutoff) {
                it.remove();
                changed = true;
            }
        }
        if (changed) save();
    }

    private synchronized void load() {
        try {
            if (!storageFile.exists()) return;
            try (Reader fr = Files.newBufferedReader(storageFile.toPath(), StandardCharsets.UTF_8)) {
                Map<String, PlayerEntry> loaded = GSON.fromJson(fr, MAP_TYPE);
                if (loaded != null) {
                    map.clear();
                    map.putAll(loaded);
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not read the player name cache {}", storageFile, e);
        }
    }

    private synchronized void save() {
        try {
            File parent = storageFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (Writer fw = Files.newBufferedWriter(storageFile.toPath(), StandardCharsets.UTF_8)) {
                GSON.toJson(map, MAP_TYPE, fw);
            }
        } catch (Exception e) {
            LOG.warn("Could not save the player name cache {}", storageFile, e);
        }
    }

    public static final class PlayerEntry {
        public String uuid;
        public String lastSeenName;
        public long lastSeen;

        // for gson
        public PlayerEntry() {}

        public PlayerEntry(String uuid, String lastSeenName, long lastSeen) {
            this.uuid = uuid;
            this.lastSeenName = lastSeenName;
            this.lastSeen = lastSeen;
        }
    }
}

