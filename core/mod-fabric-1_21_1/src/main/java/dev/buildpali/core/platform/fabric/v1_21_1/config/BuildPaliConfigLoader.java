package dev.buildpali.core.platform.fabric.v1_21_1.config;

import dev.buildpali.api.io.SafeFiles;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads and persists BuildPali configuration from JSON.
 */
public final class BuildPaliConfigLoader {

    private static final Logger LOGGER = LoggerFactory.getLogger(BuildPaliConfigLoader.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path configPath;

    public BuildPaliConfigLoader(Path configDirectory) {
        this.configPath = configDirectory.resolve("buildpali-core.json");
    }

    public BuildPaliConfig load() {
        try {
            if (!Files.exists(configPath)) {
                BuildPaliConfig defaults = new BuildPaliConfig();
                save(defaults);
                return defaults;
            }
            try (var reader = Files.newBufferedReader(configPath)) {
                BuildPaliConfig loaded = GSON.fromJson(reader, BuildPaliConfig.class);
                if (loaded == null) throw new IOException("The file is empty");
                if (loaded.getHistoryMaxInMemory() <= 0) {
                    loaded.setHistoryMaxInMemory(loaded.getHistoryMaxSize());
                }
                return loaded;
            }
        } catch (IOException | RuntimeException ex) {
            LOGGER.error("Could not read {}: using the default settings; the file is kept as {}", configPath, SafeFiles.keepBroken(configPath), ex);
            return new BuildPaliConfig();
        }
    }

    public void save(BuildPaliConfig config) {
        try {
            Files.createDirectories(configPath.getParent());
            SafeFiles.write(configPath, GSON.toJson(config));
        } catch (IOException ex) {
            LOGGER.error("Failed to save BuildPali config.", ex);
        }
    }

    public Path getConfigPath() {
        return configPath;
    }
}
