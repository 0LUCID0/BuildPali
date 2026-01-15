package dev.buildpali.core.logic.materials;

import dev.buildpali.api.materials.MaterialMapper;
import dev.buildpali.api.materials.MappingException;
import dev.buildpali.api.materials.UnknownMappingPolicy;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Simple legacy id:meta -> canonical mapper template for older platforms (e.g., MC 1.7)
 * This provides a small example mapping and demonstrates three failure policies:
 * REJECT, FALLBACK_TO_AIR, WARN_AND_FALLBACK.
 *
 * In real use, this should be replaced by platform-specific mappers that load mappings
 * from JSON or other authoritative sources.
 */
public class LegacyIdMetaMapper implements MaterialMapper {
    private static final Logger LOGGER = Logger.getLogger(LegacyIdMetaMapper.class.getName());

    private final Map<String, String> table = new HashMap<>();
    private final UnknownMappingPolicy policy;
    private final String fallback;

    public LegacyIdMetaMapper(UnknownMappingPolicy policy, String fallback) {
        this.policy = policy == null ? UnknownMappingPolicy.REJECT : policy;
        this.fallback = fallback == null ? "minecraft:air" : fallback;
        // 1) Attempt to load mappings from external directory specified by system property
        String dirPath = null;
        try { dirPath = System.getProperty("bp.legacy.mappings.dir"); } catch (Throwable ignored) {}
        if (dirPath != null && !dirPath.trim().isEmpty()) {
            try {
                java.nio.file.Path dir = java.nio.file.Paths.get(dirPath);
                if (java.nio.file.Files.isDirectory(dir)) {
                    try (java.nio.file.DirectoryStream<java.nio.file.Path> ds = java.nio.file.Files.newDirectoryStream(dir, "*.json")) {
                        for (java.nio.file.Path p : ds) {
                            try (java.io.Reader r = java.nio.file.Files.newBufferedReader(p)) {
                                com.google.gson.Gson g = new com.google.gson.Gson();
                                java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<java.util.Map<String,String>>(){}.getType();
                                java.util.Map<String,String> loaded = g.fromJson(r, type);
                                if (loaded != null) table.putAll(loaded);
                            } catch (Throwable ignored) {}
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
        // If no external directory population, proceed to ServiceLoader and classpath as before
        // First, try service providers (LegacyMappingStore implementations)
        try {
            java.util.ServiceLoader<dev.buildpali.api.materials.LegacyMappingStore> loaders = java.util.ServiceLoader.load(dev.buildpali.api.materials.LegacyMappingStore.class);
            for (dev.buildpali.api.materials.LegacyMappingStore s : loaders) {
                try {
                    java.util.Map<String,String> m = s.loadLegacyMappings();
                    if (m != null && !m.isEmpty()) { table.putAll(m); break; }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        // If still empty, fallback to classpath resource
        if (table.isEmpty()) {
            try {
                java.io.InputStream is = LegacyIdMetaMapper.class.getClassLoader().getResourceAsStream("legacy-mappings/legacy_1_7.json");
                if (is != null) {
                    try (java.io.Reader r = new java.io.InputStreamReader(is)) {
                        com.google.gson.Gson g = new com.google.gson.Gson();
                        java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<java.util.Map<String, String>>(){}.getType();
                        java.util.Map<String, String> loaded = g.fromJson(r, type);
                        if (loaded != null) table.putAll(loaded);
                    }
                }
            } catch (Throwable t) {
                // ignore and fall back to built-in minimal table
            }
        }
        if (table.isEmpty()) {
            // Minimal fallback table
            table.put("1:0", "minecraft:stone");
            table.put("2:0", "minecraft:grass_block");
            table.put("5:0", "minecraft:oak_planks");
            table.put("5:1", "minecraft:spruce_planks");
            table.put("5:2", "minecraft:birch_planks");
        }
    }

    /**
     * Convenience factory that creates a mapper using provided config policy/fallback
     * and attempts to load built-in resource mappings.
     */
    public static LegacyIdMetaMapper createFromConfig(UnknownMappingPolicy policy, String fallback) {
        return new LegacyIdMetaMapper(policy, fallback);
    }

    @Override
    public String mapLegacyToCanonical(String legacy) throws MappingException {
        if (legacy == null) throw new MappingException("legacy value is null");
        String norm = legacy.trim();
        if (norm.isEmpty()) throw new MappingException("legacy value is empty");

        String mapped = table.get(norm);
        if (mapped != null) return mapped;

        // If numeric legacy pattern (id:meta) and policy allows fallback, generate on-demand placeholder
        try {
            if (norm.matches("\\d+:\\d+")) {
                if (policy != UnknownMappingPolicy.REJECT) {
                    String placeholder = "legacy:" + norm.replace(':', '_');
                    table.put(norm, placeholder);
                    // register for admin visibility
                    try { UnmappedLegacyCollector.registerUnknown(norm); } catch (Throwable ignored) {}
                    return placeholder;
                }
            }
        } catch (Throwable ignored) {}

        // No mapping found -> apply policy
        switch (policy) {
            case REJECT:
                throw new MappingException("Unknown legacy material: " + legacy);
            case FALLBACK_TO_AIR:
                // record for later analysis
                try { UnmappedLegacyCollector.registerUnknown(norm); } catch (Throwable ignored) {}
                return "minecraft:air";
            case WARN_AND_FALLBACK:
            default:
                LOGGER.log(Level.WARNING, "Unknown legacy material '{0}', falling back to {1}", new Object[]{legacy, fallback});
                try { UnmappedLegacyCollector.registerUnknown(norm); } catch (Throwable ignored) {}
                return fallback;
        }
    }
}
