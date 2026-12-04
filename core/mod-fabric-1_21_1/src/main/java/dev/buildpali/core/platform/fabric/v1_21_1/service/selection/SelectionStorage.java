package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;


import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.api.world.BlockPos3i;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Reads and writes the saved selections file as JSON, atomically, and converts entries to and from a selection service.
 */
public final class SelectionStorage {
    private static final Gson GSON = new Gson();
    private static final Type MAP_TYPE = new TypeToken<Map<String, PersistedSelection>>() { }.getType();
    private static final Logger LOGGER = LoggerFactory.getLogger(SelectionStorage.class);

    private SelectionStorage() {}

    public static Map<String, PersistedSelection> load(Path file) {
        if (!Files.exists(file)) return new HashMap<>();
        try (Reader reader = Files.newBufferedReader(file)) {
            Map<String, PersistedSelection> parsed = GSON.fromJson(reader, MAP_TYPE);
            return parsed != null ? parsed : new HashMap<>();
        } catch (IOException ex) {
            LOGGER.warn("Failed to load selection storage {}", file, ex);
            return new HashMap<>();
        }
    }

    public static void save(Path file, Map<String, PersistedSelection> data) {
        // keep existing API but call atomic variant
        saveAtomic(file, data);
    }

    // Atomic save (void): delegates to boolean-returning implementation
    public static void saveAtomic(Path file, Map<String, PersistedSelection> data) {
        saveAtomicWithResult(file, data);
    }

    // Atomic save with result: write to temp, fsync, optionally backup current file, then move into place
    public static boolean saveAtomicWithResult(Path file, Map<String, PersistedSelection> data) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");

            // Write JSON to tmp using FileOutputStream so we can fsync
            try (FileOutputStream fos = new FileOutputStream(tmp.toFile());
                 OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
                GSON.toJson(data, MAP_TYPE, osw);
                osw.flush();
                // Ensure data is flushed to disk
                try {
                    fos.getFD().sync();
                } catch (IOException syncEx) {
                    LOGGER.warn("Failed to fsync temp selection file {}", tmp, syncEx);
                }
            }

            // Backup existing file if present
            Path backup = null;
            try {
                if (Files.exists(file)) {
                    backup = file.resolveSibling(file.getFileName().toString() + ".bak");
                    Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException copyEx) {
                LOGGER.warn("Failed to create backup of selection file {}", file, copyEx);
            }

            // Try atomic move first
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return true;
            } catch (IOException atomErr) {
                // Fallback to non-atomic move
                try {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                    return true;
                } catch (IOException moveErr) {
                    LOGGER.error("Failed to move temp selection file {} -> {}", tmp, file, moveErr);
                    // Attempt to restore backup if available
                    if (backup != null && Files.exists(backup)) {
                        try {
                            Files.copy(backup, file, StandardCopyOption.REPLACE_EXISTING);
                            LOGGER.warn("Restored selection file from backup {}", backup);
                        } catch (IOException restoreEx) {
                            LOGGER.error("Failed to restore selection file from backup {}", backup, restoreEx);
                        }
                    }
                    // Cleanup tmp if still exists
                    try { Files.deleteIfExists(tmp); } catch (Throwable ignored) {}
                    return false;
                }
            }
        } catch (IOException ex) {
            LOGGER.error("Failed to save selection storage {}", file, ex);
            return false;
        }
    }

    public static PersistedSelection fromService(SelectionService service) {
        return new PersistedSelection(service.getPos1(), service.getPos2(), service.getHPos1(), service.getHPos2(), System.currentTimeMillis());
    }

    /**
     * The saved selection back on {@code playerId} (its corners went to a made-up "__storage__" player: a joining
     * player got none of theirs back, and that entry was saved and sent to as if a player).
     */
    public static void applyToService(PersistedSelection persisted, String playerId, SelectionService service) {
        if (persisted.pos1 != null) BuildPaliCoreFabricMod.setPlayerPos1(playerId, persisted.pos1);
        if (persisted.pos2 != null) BuildPaliCoreFabricMod.setPlayerPos2(playerId, persisted.pos2);
        if (persisted.hPos1 != null) service.setHPos1(persisted.hPos1);
        if (persisted.hPos2 != null) service.setHPos2(persisted.hPos2);
    }

    public static final class PersistedSelection {
        private final BlockPos3i pos1, pos2, hPos1, hPos2;
        private final long timestampMs;

        // Gson requires a constructor; we provide both with and without timestamp
        public PersistedSelection(BlockPos3i pos1, BlockPos3i pos2, BlockPos3i hPos1, BlockPos3i hPos2) {
            this(pos1, pos2, hPos1, hPos2, System.currentTimeMillis());
        }

        public PersistedSelection(BlockPos3i pos1, BlockPos3i pos2, BlockPos3i hPos1, BlockPos3i hPos2, long timestampMs) {
            this.pos1 = pos1; this.pos2 = pos2; this.hPos1 = hPos1; this.hPos2 = hPos2; this.timestampMs = timestampMs;
        }

        public BlockPos3i getPos1() { return pos1; }
        public BlockPos3i getPos2() { return pos2; }
        public BlockPos3i getHPos1() { return hPos1; }
        public BlockPos3i getHPos2() { return hPos2; }
        public long getTimestampMs() { return timestampMs; }
    }
}


