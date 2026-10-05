package dev.buildpali.core.logic.command.alias;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Persistent storage for command aliases.
 * Saves aliases to JSON file so they persist across server restarts.
 */
public class AliasStorage {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type ALIAS_MAP_TYPE = new TypeToken<Map<String, AliasData>>() {}.getType();

    private AliasStorage() {}

    /**
     * Data structure for persisting aliases
     */
    public static class AliasData {
        public String aliasName;
        public String commandPhrase;
        public String ownerId;
        public String ownerName;

        public AliasData() {}

        public AliasData(String aliasName, String commandPhrase, String ownerId, String ownerName) {
            this.aliasName = aliasName;
            this.commandPhrase = commandPhrase;
            this.ownerId = ownerId;
            this.ownerName = ownerName;
        }
    }

    /**
     * Saves aliases to a JSON file
     */
    public static void save(Path file, CommandAliasRegistry registry) {
        try {
            // Create parent directories if they don't exist
            Files.createDirectories(file.getParent());

            // Get all aliases
            Map<String, String> allAliases = registry.getAllAliases();
            Map<String, AliasData> aliasDataMap = new HashMap<>();

            for (Map.Entry<String, String> entry : allAliases.entrySet()) {
                String aliasName = entry.getKey();
                String commandPhrase = entry.getValue();
                String ownerId = registry.getAliasOwner(aliasName);
                String ownerName = ownerId != null ? registry.getOwnerName(ownerId) : null;

                aliasDataMap.put(aliasName, new AliasData(aliasName, commandPhrase, ownerId, ownerName));
            }

            // Write to file
            try (Writer writer = Files.newBufferedWriter(file)) {
                GSON.toJson(aliasDataMap, writer);
            }

            LOGGER.debug("Saved {} aliases to {}", aliasDataMap.size(), file);

        } catch (IOException e) {
            LOGGER.error("Failed to save aliases to {}", file, e);
        }
    }

    /**
     * Loads aliases from a JSON file
     */
    public static void load(Path file, CommandAliasRegistry registry) {
        if (!Files.exists(file)) {
            LOGGER.debug("No alias file at {}, starting fresh", file);
            return;
        }

        try (Reader reader = Files.newBufferedReader(file)) {
            Map<String, AliasData> aliasDataMap = GSON.fromJson(reader, ALIAS_MAP_TYPE);

            if (aliasDataMap == null || aliasDataMap.isEmpty()) {
                LOGGER.debug("No aliases to load");
                return;
            }

            int loaded = 0;
            for (AliasData data : aliasDataMap.values()) {
                if (data.aliasName != null && data.commandPhrase != null && data.ownerId != null) {
                    boolean success = registry.registerAlias(data.ownerId, data.ownerName, data.aliasName, data.commandPhrase);
                    if (success) {
                        loaded++;
                    }
                }
            }

            LOGGER.info("Loaded {} aliases from {}", loaded, file);

        } catch (IOException e) {
            LOGGER.error("Failed to load aliases from {}", file, e);
        }
    }

    /**
     * Reloads aliases by clearing and loading from file
     */
    public static void reload(Path file, CommandAliasRegistry registry) {
        LOGGER.debug("Reloading aliases...");

        // Clear existing aliases
        // Note: We can't clear the registry directly, so we create a new one
        // The caller should handle this by replacing the registry reference

        load(file, registry);
    }
}

