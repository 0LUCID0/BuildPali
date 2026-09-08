package dev.buildpali.core.logic.command.alias;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Generic data-driven loader for command alias presets.
 * Completely decoupled from specific implementations or command sets.
 * Loads mappings from JSON files or classpath resources.
 */
public final class PresetAliasLoader {
    private static final Logger LOGGER = Logger.getLogger(PresetAliasLoader.class.getName());
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();

    public static final String DEFAULT_PRESET_OWNER = "__preset__";

    private PresetAliasLoader() {}

    /**
     * Parses key-value alias mappings from a Reader.
     */
    public static Map<String, String> loadFromJson(Reader reader) {
        if (reader == null) return Collections.emptyMap();
        try {
            Map<String, String> map = GSON.fromJson(reader, MAP_TYPE);
            return map != null ? new LinkedHashMap<>(map) : Collections.emptyMap();
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to parse alias preset JSON: " + e.getMessage(), e);
            return Collections.emptyMap();
        }
    }

    /**
     * Loads alias mappings from a JSON file.
     */
    public static Map<String, String> loadFromFile(Path file) {
        if (file == null || !Files.exists(file)) return Collections.emptyMap();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return loadFromJson(reader);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to read preset file " + file + ": " + e.getMessage(), e);
            return Collections.emptyMap();
        }
    }

    /**
     * Loads alias mappings from a classpath resource.
     */
    public static Map<String, String> loadFromResource(ClassLoader cl, String resourcePath) {
        if (cl == null || resourcePath == null) return Collections.emptyMap();
        try (InputStream in = cl.getResourceAsStream(resourcePath)) {
            if (in == null) {
                LOGGER.warning("Preset resource not found on classpath: " + resourcePath);
                return Collections.emptyMap();
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return loadFromJson(reader);
            }
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to load preset resource " + resourcePath + ": " + e.getMessage(), e);
            return Collections.emptyMap();
        }
    }

    /**
     * Syncs a default resource to a directory if not present, and loads all JSON preset files from that directory.
     */
    public static Map<String, String> loadPresetsFromDirectory(
            Path presetDir,
            ClassLoader cl,
            String defaultResourcePath,
            String defaultFileName) {

        Map<String, String> combined = new LinkedHashMap<>();

        try {
            if (presetDir != null) {
                if (!Files.exists(presetDir)) {
                    Files.createDirectories(presetDir);
                }

                // If target file doesn't exist, extract bundled default resource
                if (defaultFileName != null && defaultResourcePath != null && cl != null) {
                    Path defaultFile = presetDir.resolve(defaultFileName);
                    if (!Files.exists(defaultFile)) {
                        try (InputStream in = cl.getResourceAsStream(defaultResourcePath)) {
                            if (in != null) {
                                Files.copy(in, defaultFile);
                                LOGGER.info("Extracted default preset to " + defaultFile);
                            }
                        } catch (Exception e) {
                            LOGGER.warning("Could not extract default preset: " + e.getMessage());
                        }
                    }
                }

                // Load all .json files in preset directory
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(presetDir, "*.json")) {
                    for (Path file : stream) {
                        Map<String, String> fileMappings = loadFromFile(file);
                        LOGGER.info("Loaded " + fileMappings.size() + " preset aliases from " + file.getFileName());
                        combined.putAll(fileMappings);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to scan preset directory " + presetDir + ": " + e.getMessage(), e);
        }

        // Fallback to resource if directory was empty or failed
        if (combined.isEmpty() && cl != null && defaultResourcePath != null) {
            combined.putAll(loadFromResource(cl, defaultResourcePath));
        }

        return Collections.unmodifiableMap(combined);
    }

    /**
     * Registers a map of preset aliases into the given registry as global aliases.
     */
    public static void registerIntoRegistry(
            Map<String, String> presets,
            String ownerId,
            String ownerName,
            CommandAliasRegistry registry) {

        if (presets == null || registry == null) return;
        String owner = (ownerId != null && !ownerId.isEmpty()) ? ownerId : DEFAULT_PRESET_OWNER;
        String name = (ownerName != null && !ownerName.isEmpty()) ? ownerName : "Preset";

        for (Map.Entry<String, String> entry : presets.entrySet()) {
            String aliasName = entry.getKey();
            String command = entry.getValue();
            if (!registry.isPublishedGlobally(aliasName)) {
                registry.registerAlias(owner, name, aliasName, command);
                registry.publishAliasGlobally(owner, aliasName);
            }
        }
    }
}