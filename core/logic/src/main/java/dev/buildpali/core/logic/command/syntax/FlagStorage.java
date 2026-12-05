package dev.buildpali.core.logic.command.syntax;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Saves players' own flags to a JSON file ({"owner": {"m": "algo=prim"}}) so they survive a restart.
 */
public final class FlagStorage {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type TYPE = new TypeToken<Map<String, Map<String, String>>>() {}.getType();

    private FlagStorage() {}

    public static void save(Path file, FlagDictionary flags) {
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, Map<Character, String>> owner : flags.allUserFlags().entrySet()) {
            if (owner.getValue().isEmpty()) continue;
            Map<String, String> mine = new LinkedHashMap<>();
            for (Map.Entry<Character, String> f : owner.getValue().entrySet()) mine.put(String.valueOf(f.getKey()), f.getValue());
            out.put(owner.getKey(), mine);
        }
        try {
            Files.createDirectories(file.getParent());
            try (Writer w = Files.newBufferedWriter(file)) {
                GSON.toJson(out, w);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to save flags to {}", file, e);
        }
    }

    /** Loads what {@link #save} wrote; a flag that no longer passes {@link FlagDictionary#define} is skipped. */
    public static void load(Path file, FlagDictionary flags) {
        if (!Files.exists(file)) return;
        try (Reader r = Files.newBufferedReader(file)) {
            Map<String, Map<String, String>> in = GSON.fromJson(r, TYPE);
            if (in == null) return;
            int loaded = 0;
            for (Map.Entry<String, Map<String, String>> owner : in.entrySet()) {
                if (owner.getValue() == null) continue;
                for (Map.Entry<String, String> f : owner.getValue().entrySet()) {
                    if (f.getKey() == null || f.getKey().length() != 1) continue;
                    try {
                        flags.define(owner.getKey(), f.getKey().charAt(0), f.getValue());
                        loaded++;
                    } catch (OptionException e) {
                        LOGGER.warn("Skipped flag -{} of {}: {}", f.getKey(), owner.getKey(), e.getMessage());
                    }
                }
            }
            LOGGER.debug("Loaded {} flags from {}", loaded, file);
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Failed to load flags from {}", file, e);
        }
    }
}
