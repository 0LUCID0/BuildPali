package dev.buildpali.core.platform.fabric.v1_21_1.service;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * File-based persistence for player and global macros.
 * Saves/loads macro sequences to config/buildpali_macros.json across server restarts.
 */
public final class MacroStorage {
    private static final Logger LOGGER = Logger.getLogger(MacroStorage.class.getName());
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class MacroFileFormat {
        public Map<String, Map<String, List<String>>> playerMacros = new HashMap<>();
        public Map<String, List<String>> globalMacros = new HashMap<>();
    }

    private static final Type FORMAT_TYPE = new TypeToken<MacroFileFormat>() {}.getType();

    private MacroStorage() {}

    public static void save(Path file, MacroService service) {
        if (file == null || service == null) return;
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }

            MacroFileFormat data = new MacroFileFormat();
            data.playerMacros = service.getAllPlayerMacros();
            data.globalMacros = service.getAllGlobalMacros();

            try (Writer writer = Files.newBufferedWriter(file)) {
                GSON.toJson(data, writer);
            }
            LOGGER.fine(() -> "Saved macros to " + file);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to save macros to " + file + ": " + e.getMessage(), e);
        }
    }

    public static void load(Path file, MacroService service) {
        if (file == null || !Files.exists(file) || service == null) return;
        try (Reader reader = Files.newBufferedReader(file)) {
            MacroFileFormat data = GSON.fromJson(reader, FORMAT_TYPE);
            if (data != null) {
                if (data.playerMacros != null) {
                    service.loadPlayerMacros(data.playerMacros);
                }
                if (data.globalMacros != null) {
                    service.loadGlobalMacros(data.globalMacros);
                }
                LOGGER.info("Loaded macros from " + file);
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to load macros from " + file + ": " + e.getMessage(), e);
        }
    }
}