package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

/** The players' macros in config/buildpali_macros.json, written whole beside the old file and then put in its place. */
final class MacroStorage {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-macro");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final class Saved {
        Map<String, Map<String, List<String>>> playerMacros;
    }

    private MacroStorage() {}

    static void save(Path file, Map<String, Map<String, List<String>>> macros) {
        Saved data = new Saved();
        data.playerMacros = macros;
        Path next = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(next, GSON.toJson(data));
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.error("Could not save the macros to {}", file, e);
        }
    }

    /** Player to name to written steps; empty when there is no file or it cannot be read (the error is logged). */
    static Map<String, Map<String, List<String>>> load(Path file) {
        if (!Files.exists(file)) return Map.of();
        try (Reader reader = Files.newBufferedReader(file)) {
            Saved data = GSON.fromJson(reader, Saved.class);
            return data == null || data.playerMacros == null ? Map.of() : data.playerMacros;
        } catch (Exception e) {
            LOGGER.error("Could not read the macros in {}", file, e);
            return Map.of();
        }
    }
}
