package dev.buildpali.core.logic.permission;

// ...existing code...

import dev.buildpali.api.identity.Player;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Simple permission mapper that loads key->permission mappings from a CSV file.
 * Expected file format: each non-empty, non-comment line contains `key,permission`.
 * Lines starting with '#' are ignored. Malformed lines are ignored with no exception.
 */
public final class PermissionMapper {
    private final Map<String, String> map;

    public PermissionMapper(Map<String, String> map) {
        this.map = Collections.unmodifiableMap(new HashMap<>(Objects.requireNonNull(map)));
    }

    /**
     * Load mappings from a file under the provided configDir. For backward compatibility
     * this method first looks for 'permission_nodes.csv' (legacy name) and if missing
     * falls back to 'permissions.csv'. Returns an empty mapper if neither exists or
     * cannot be read.
     */
    public static PermissionMapper loadFrom(Path configDir) {
        Path legacy = configDir.resolve("buildpali").resolve("permission_nodes.csv");
        Path modern = configDir.resolve("buildpali").resolve("permissions.csv");
        Path file = null;
        if (Files.exists(legacy) && Files.isRegularFile(legacy)) {
            file = legacy;
        } else if (Files.exists(modern) && Files.isRegularFile(modern)) {
            file = modern;
        }

        Map<String, String> collected = new HashMap<>();
        if (file != null) {
            try (BufferedReader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    int commaIdx = line.indexOf(',');
                    if (commaIdx == -1) continue;
                    String key = line.substring(0, commaIdx).trim();
                    String perm = line.substring(commaIdx + 1).trim();
                    if (!key.isEmpty() && !perm.isEmpty()) {
                        collected.put(key, perm);
                    }
                }
            } catch (IOException e) {
                // Swallow and return empty mapper — logging can be added by caller
            }
        }
        return new PermissionMapper(collected);
    }

    /**
     * Return the mapped permission node for a given command path, if present.
     */
    public Optional<String> getPermission(String path) {
        return Optional.ofNullable(map.get(path));
    }

    /**
     * Return a predicate that tests whether a Player has permission for the given path.
     * If no mapping exists for the path, the predicate returns true (no restriction).
     * Note: opLevel parameter is currently unused here; platform-specific checks should
     * provide adapters if they require op-level logic.
     */
    public Predicate<Player> requires(String path, int opLevel) {
        String node = map.get(path);
        if (node == null) return player -> true;
        return player -> {
            try {
                return player.hasPermission(node);
            } catch (Throwable t) {
                return false;
            }
        };
    }

    /**
     * Return an immutable view of the mapping.
     */
    public Map<String, String> asMap() {
        return map;
    }
}
