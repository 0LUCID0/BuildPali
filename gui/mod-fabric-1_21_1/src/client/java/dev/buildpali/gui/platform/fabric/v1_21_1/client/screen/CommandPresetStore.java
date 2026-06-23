package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Stores user command presets for AXIOM OWO screen.
 */
final class CommandPresetStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "buildpali-axiom-presets.json";

    private CommandPresetStore() {
    }

    static PresetData load(MinecraftClient client) {
        PresetData fallback = PresetData.defaults();
        if (client == null) {
            return fallback;
        }

        Path path = getPath(client);
        if (!Files.exists(path)) {
            return fallback;
        }

        try (Reader reader = Files.newBufferedReader(path)) {
            PresetData data = GSON.fromJson(reader, PresetData.class);
            return normalize(data);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    static void save(MinecraftClient client, PresetData data) {
        if (client == null || data == null) {
            return;
        }

        Path path = getPath(client);
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                GSON.toJson(normalize(data), writer);
            }
        } catch (IOException ignored) {
            // Intentionally non-fatal: GUI should remain usable even if persistence fails.
        }
    }

    private static Path getPath(MinecraftClient client) {
        return client.runDirectory.toPath().resolve("config").resolve(FILE_NAME);
    }

    private static PresetData normalize(PresetData data) {
        PresetData normalized = data == null ? PresetData.defaults() : data;
        if (normalized.slots == null || normalized.slots.length != 3) {
            normalized.slots = PresetData.defaults().slots;
        }
        for (int i = 0; i < normalized.slots.length; i++) {
            if (normalized.slots[i] == null || normalized.slots[i].trim().isEmpty()) {
                normalized.slots[i] = PresetData.defaults().slots[i];
            }
        }
        if (normalized.selectedBlock == null || normalized.selectedBlock.trim().isEmpty()) {
            normalized.selectedBlock = PresetData.defaults().selectedBlock;
        }
        if (normalized.selectedRadius <= 0) {
            normalized.selectedRadius = PresetData.defaults().selectedRadius;
        }
        if (normalized.selectedBiome == null || normalized.selectedBiome.trim().isEmpty()) {
            normalized.selectedBiome = PresetData.defaults().selectedBiome;
        }
        return normalized;
    }

    static final class PresetData {
        String[] slots;
        String selectedBlock;
        int selectedRadius;
        String selectedBiome;

        static PresetData defaults() {
            PresetData d = new PresetData();
            d.slots = new String[] {
                "edit smooth 2",
                "brush sphere stone 5",
                "gen tree oak"
            };
            d.selectedBlock = "stone";
            d.selectedRadius = 5;
            d.selectedBiome = "minecraft:plains";
            return d;
        }

        PresetData copy() {
            PresetData c = new PresetData();
            c.slots = Arrays.copyOf(this.slots, this.slots.length);
            c.selectedBlock = this.selectedBlock;
            c.selectedRadius = this.selectedRadius;
            c.selectedBiome = this.selectedBiome;
            return c;
        }
    }
}


