package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import dev.buildpali.api.io.SafeFiles;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads AI config from disk (config/buildpali/ai/config.json).
 */
public final class AiConfigLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger(AiConfigLoader.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String DIR_BUILDPALI = "buildpali";
    private static final String DIR_AI = "ai";
    private static final String CONFIG_FILE_NAME = "config.json";

    private final Path configPath;

    public AiConfigLoader(Path configDir) {
        this.configPath = configDir.resolve(DIR_BUILDPALI).resolve(DIR_AI).resolve(CONFIG_FILE_NAME);
    }

    public AiConfig load() {
        try {
            if (!Files.exists(configPath)) {
                AiConfig defaults = new AiConfig();
                save(defaults);
                return defaults;
            }
            try (var reader = Files.newBufferedReader(configPath)) {
                AiConfig cfg = GSON.fromJson(reader, AiConfig.class);
                if (cfg == null) throw new IOException("The file is empty");
                return cfg;
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read {}: using the default settings; the file is kept as {}", configPath, SafeFiles.keepBroken(configPath), e);
            return new AiConfig();
        }
    }

    public void save(AiConfig config) {
        try {
            Files.createDirectories(configPath.getParent());
            SafeFiles.write(configPath, GSON.toJson(config));
        } catch (IOException e) {
            LOGGER.warn("Failed to save AI config", e);
        }
    }

    public Path getConfigPath() {
        return configPath;
    }
}
