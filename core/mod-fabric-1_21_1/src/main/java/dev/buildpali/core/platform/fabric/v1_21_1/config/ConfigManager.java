package dev.buildpali.core.platform.fabric.v1_21_1.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages loading and saving of server and player configurations.
 */
public class ConfigManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConfigManager.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path serverConfigPath;
    private final Path playerConfigDirectory;

    private ServerConfig serverConfig;
    private final Map<UUID, PlayerConfig> playerConfigs = new ConcurrentHashMap<>();

    public ConfigManager(Path configDirectory) {
        this.serverConfigPath = configDirectory.resolve("buildpali-server.json");
        this.playerConfigDirectory = configDirectory.resolve("buildpali").resolve("players");
    }

    /**
     * Initialize and load server configuration.
     */
    public void initialize() {
        loadServerConfig();
        ensureDirectories();
    }

    private void ensureDirectories() {
        try {
            Files.createDirectories(playerConfigDirectory);
        } catch (IOException e) {
            LOGGER.error("Failed to create player config directory", e);
        }
    }

    // ========== Server Config ==========

    public ServerConfig getServerConfig() {
        if (serverConfig == null) {
            loadServerConfig();
        }
        return serverConfig;
    }

    public void loadServerConfig() {
        try {
            if (!Files.exists(serverConfigPath)) {
                serverConfig = new ServerConfig();
                saveServerConfig();
                LOGGER.info("Created default server config: {}", serverConfigPath);
            } else {
                try (var reader = Files.newBufferedReader(serverConfigPath)) {
                    serverConfig = GSON.fromJson(reader, ServerConfig.class);
                    if (serverConfig == null) {
                        serverConfig = new ServerConfig();
                    }
                }
                LOGGER.info("Loaded server config from: {}", serverConfigPath);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to load server config, using defaults", e);
            serverConfig = new ServerConfig();
        }
    }

    public void saveServerConfig() {
        try {
            Files.createDirectories(serverConfigPath.getParent());
            Files.writeString(serverConfigPath, GSON.toJson(serverConfig));
        } catch (IOException e) {
            LOGGER.error("Failed to save server config", e);
        }
    }

    public void reloadServerConfig() {
        loadServerConfig();
        LOGGER.info("Server config reloaded");
    }

    // ========== Player Config ==========

    public PlayerConfig getPlayerConfig(UUID playerId) {
        return playerConfigs.computeIfAbsent(playerId, this::loadPlayerConfig);
    }

    public PlayerConfig getPlayerConfig(String playerId) {
        return getPlayerConfig(UUID.fromString(playerId));
    }

    private PlayerConfig loadPlayerConfig(UUID playerId) {
        Path playerPath = getPlayerConfigPath(playerId);
        try {
            if (Files.exists(playerPath)) {
                try (var reader = Files.newBufferedReader(playerPath)) {
                    PlayerConfig config = GSON.fromJson(reader, PlayerConfig.class);
                    if (config != null) {
                        LOGGER.debug("Loaded player config for: {}", playerId);
                        return config;
                    }
                }
            }
        } catch (IOException e) {
            LOGGER.error("Failed to load player config for: {}", playerId, e);
        }
        return new PlayerConfig();
    }

    public void savePlayerConfig(UUID playerId) {
        PlayerConfig config = playerConfigs.get(playerId);
        if (config == null) {
            return;
        }

        Path playerPath = getPlayerConfigPath(playerId);
        try {
            Files.createDirectories(playerPath.getParent());
            Files.writeString(playerPath, GSON.toJson(config));
            LOGGER.debug("Saved player config for: {}", playerId);
        } catch (IOException e) {
            LOGGER.error("Failed to save player config for: {}", playerId, e);
        }
    }

    public void savePlayerConfig(String playerId) {
        savePlayerConfig(UUID.fromString(playerId));
    }

    public void unloadPlayerConfig(UUID playerId) {
        PlayerConfig config = playerConfigs.remove(playerId);
        if (config != null) {
            savePlayerConfig(playerId);
        }
    }

    private Path getPlayerConfigPath(UUID playerId) {
        return playerConfigDirectory.resolve(playerId.toString() + ".json");
    }

    // ========== Utility ==========

    public Path getServerConfigPath() {
        return serverConfigPath;
    }

    public Path getPlayerConfigDirectory() {
        return playerConfigDirectory;
    }

    /**
     * Get effective tick budget (ms) for a player.
     * Considers both server limits and player preferences.
     */
    public int getEffectiveTickBudgetMs(UUID playerId) {
        ServerConfig server = getServerConfig();
        PlayerConfig player = getPlayerConfig(playerId);

        int serverDefaultMs = server.getTickTimeBudgetMs();
        // Convert server autoSpeedMax (BPT) to ms for limit if consumers use BPT; assume 2000 BPT per ms inverse.
        int serverMaxMs = Math.max(5, Math.min(45, server.getAutoSpeedMax() / 2000));

        return player.getEffectiveTickBudgetMs(serverDefaultMs, serverMaxMs);
    }

    /**
     * Save all configurations (server + all loaded players).
     */
    public void saveAll() {
        saveServerConfig();
        for (UUID playerId : playerConfigs.keySet()) {
            savePlayerConfig(playerId);
        }
        LOGGER.info("Saved all configurations");
    }
}

