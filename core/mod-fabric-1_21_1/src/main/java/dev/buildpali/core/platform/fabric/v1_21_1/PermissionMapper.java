package dev.buildpali.core.platform.fabric.v1_21_1;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * @deprecated Adapter that preserves the old platform-specific permission CSV format
 * and delegates permission logic to the core permission mapper. New code should use
 * `dev.buildpali.core.logic.permission.PermissionMapper` directly.
 */
@Deprecated
public final class PermissionMapper {
    private static final Logger LOGGER = Logger.getLogger(PermissionMapper.class.getName());
    private static final Map<String, String> MAPPINGS = new ConcurrentHashMap<>();
    private static volatile dev.buildpali.core.logic.permission.PermissionMapper delegate = null;

    private PermissionMapper() {}

    public static void init(Path configDir) {
        if (configDir == null) return;
        try {
            Path f = configDir.resolve("buildpali").resolve("permission_nodes.csv");
            if (!Files.exists(f)) {
                LOGGER.fine(() -> "Permission mapping file not found: " + f.toString());
                // ensure delegate exists (empty) to avoid NPEs
                delegate = new dev.buildpali.core.logic.permission.PermissionMapper(MAPPINGS);
                return;
            }
            try (BufferedReader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                String line;
                int added = 0;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    String[] parts = line.split(",", 2);
                    if (parts.length != 2) continue;
                    String k = parts[0].trim();
                    String v = parts[1].trim();
                    if (!k.isEmpty() && !v.isEmpty()) { MAPPINGS.put(k, v); added++; }
                }
                LOGGER.info("Loaded " + added + " permission mappings from " + f.toString());
                delegate = new dev.buildpali.core.logic.permission.PermissionMapper(MAPPINGS);
            }
        } catch (Throwable t) {
            LOGGER.warning("Failed to load permission mappings: " + t.getMessage());
            delegate = new dev.buildpali.core.logic.permission.PermissionMapper(MAPPINGS);
        }
    }

    public static String map(String node) {
        if (node == null) return null;
        dev.buildpali.core.logic.permission.PermissionMapper d = delegate;
        if (d != null) {
            return d.getPermission(node).orElse(node);
        }
        return MAPPINGS.getOrDefault(node, node);
    }
}
