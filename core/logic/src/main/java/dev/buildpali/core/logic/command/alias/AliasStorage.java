package dev.buildpali.core.logic.command.alias;

import dev.buildpali.api.io.SafeFiles;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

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
        /** Everyone may run it (/bp alias publish). */
        public boolean published;
        /** The players it is shared with (their ids). */
        public List<String> sharedWith;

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
            // every player's alias, keyed owner:name (the same name may be two players'); the presets come from their
            // files each start. The key was the bare map key "owner:name" looked up as an alias name: no owner was
            // found, and the loader skipped every entry without one - aliases were gone after a restart.
            Map<String, AliasData> aliasDataMap = new LinkedHashMap<>();
            for (CommandAliasRegistry.AliasWithOwner a : registry.getAllAliasesWithOwners().values()) {
                if (a.ownerId == null || a.ownerId.startsWith("__")) continue;
                AliasData d = new AliasData(a.aliasName, a.command, a.ownerId, registry.getOwnerName(a.ownerId));
                d.published = a.ownerId.equals(registry.publishedOwner(a.aliasName));
                Set<String> shared = registry.getSharedWithPlayers(a.ownerId, a.aliasName);
                if (!shared.isEmpty()) d.sharedWith = new ArrayList<>(shared);
                aliasDataMap.put(a.ownerId + ":" + a.aliasName, d);
            }

            // Write to file
            SafeFiles.write(file, GSON.toJson(aliasDataMap));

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
                        if (data.published) registry.publishAliasGlobally(data.ownerId, data.aliasName);
                        if (data.sharedWith != null) {
                            for (String to : data.sharedWith) registry.shareAliasWithPlayer(data.ownerId, data.aliasName, to);
                        }
                    }
                }
            }

            LOGGER.info("Loaded {} aliases from {}", loaded, file);

        } catch (IOException | RuntimeException e) {
            // the next save writes the aliases there are now: without the copy a typing mistake cost everybody theirs
            LOGGER.error("Could not read the aliases from {}; the file is kept as {}", file, SafeFiles.keepBroken(file), e);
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

