package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stores user command presets for AXIOM OWO screen.
 */
public final class CommandPresetStore {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-gui");

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "buildpali-axiom-presets.json";

    private CommandPresetStore() {
    }

    public static PresetData load(MinecraftClient client) {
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

    public static void save(MinecraftClient client, PresetData data) {
        if (client == null || data == null) {
            return;
        }

        Path path = getPath(client);
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                GSON.toJson(normalize(data), writer);
            }
        } catch (IOException failure) {
            LOG.warn("Could not save the command presets to {}", path, failure);
        }
    }

    private static Path getPath(MinecraftClient client) {
        return client.runDirectory.toPath().resolve("config").resolve(FILE_NAME);
    }

    private static PresetData normalize(PresetData data) {
        PresetData defaults = PresetData.defaults();
        PresetData normalized = data == null ? PresetData.defaults() : data;
        normalized.slots = normalizeStringArray(normalized.slots, defaults.slots);
        normalized.slotNames = normalizeStringArray(normalized.slotNames, defaults.slotNames);
        normalized.slotBlocks = normalizeStringArray(normalized.slotBlocks, defaults.slotBlocks);
        normalized.slotRadii = normalizeIntArray(normalized.slotRadii, defaults.slotRadii);
        normalized.slotBiomes = normalizeStringArray(normalized.slotBiomes, defaults.slotBiomes);
        if (normalized.selectedBlock == null || normalized.selectedBlock.trim().isEmpty()) {
            normalized.selectedBlock = defaults.selectedBlock;
        }
        if (normalized.selectedRadius <= 0) {
            normalized.selectedRadius = defaults.selectedRadius;
        }
        if (normalized.selectedBiome == null || normalized.selectedBiome.trim().isEmpty()) {
            normalized.selectedBiome = defaults.selectedBiome;
        }
        return normalized;
    }

    public static final class PresetData {
        public static final int SLOT_COUNT = 5;
        String[] slots;
        String[] slotNames;
        String[] slotBlocks;
        int[] slotRadii;
        String[] slotBiomes;
        String selectedBlock;
        int selectedRadius;
        String selectedBiome;

        public static PresetData defaults() {
            PresetData d = new PresetData();
            d.slots = new String[] {
                "tool brush sphere stone 5",
                "tool brush erosion 4",
                "generate sphere stone 10",
                "edit fill stone",
                "edit fill air"
            };
            d.slotNames = new String[] {
                "Smooth",
                "Erosion",
                "Sphere Shape",
                "Fill (Stone)",
                "Clear (Air)"
            };
            d.slotBlocks = new String[] {"stone", "stone", "stone", "stone", "air"};
            d.slotRadii = new int[] {5, 4, 10, 5, 5};
            d.slotBiomes = new String[] {
                "minecraft:plains",
                "minecraft:plains",
                "minecraft:plains",
                "minecraft:plains",
                "minecraft:plains"
            };
            d.selectedBlock = "stone";
            d.selectedRadius = 5;
            d.selectedBiome = "minecraft:plains";
            return d;
        }

        public PresetData copy() {
            PresetData c = new PresetData();
            c.slots = Arrays.copyOf(this.slots, this.slots.length);
            c.slotNames = Arrays.copyOf(this.slotNames, this.slotNames.length);
            c.slotBlocks = Arrays.copyOf(this.slotBlocks, this.slotBlocks.length);
            c.slotRadii = Arrays.copyOf(this.slotRadii, this.slotRadii.length);
            c.slotBiomes = Arrays.copyOf(this.slotBiomes, this.slotBiomes.length);
            c.selectedBlock = this.selectedBlock;
            c.selectedRadius = this.selectedRadius;
            c.selectedBiome = this.selectedBiome;
            return c;
        }

        public int slotCount() {
            return this.slots == null ? 0 : this.slots.length;
        }

        public String getSlotCommand(int index) {
            if (index < 0 || index >= slotCount()) return "";
            return this.slots[index];
        }

        public String getSlotName(int index) {
            if (index < 0 || index >= slotCount()) return "";
            return this.slotNames[index];
        }

        public String getSlotBlock(int index) {
            if (index < 0 || index >= slotCount()) return this.selectedBlock;
            return this.slotBlocks[index];
        }

        public int getSlotRadius(int index) {
            if (index < 0 || index >= slotCount()) return this.selectedRadius;
            return this.slotRadii[index];
        }

        public String getSlotBiome(int index) {
            if (index < 0 || index >= slotCount()) return this.selectedBiome;
            return this.slotBiomes[index];
        }

        public void setSlot(int index, String name, String command, String block, int radius, String biome) {
            if (index < 0 || index >= slotCount()) return;
            this.slotNames[index] = name;
            this.slots[index] = command;
            this.slotBlocks[index] = block;
            this.slotRadii[index] = radius;
            this.slotBiomes[index] = biome;
        }

        public String getSelectedBlock() {
            return this.selectedBlock;
        }

        public int getSelectedRadius() {
            return this.selectedRadius;
        }

        public String getSelectedBiome() {
            return this.selectedBiome;
        }

        public void setSelectedForm(String block, int radius, String biome) {
            this.selectedBlock = block;
            this.selectedRadius = radius;
            this.selectedBiome = biome;
        }
    }

    private static String[] normalizeStringArray(String[] source, String[] defaults) {
        String[] result = source == null ? Arrays.copyOf(defaults, defaults.length) : Arrays.copyOf(source, defaults.length);
        for (int i = 0; i < result.length; i++) {
            if (result[i] == null || result[i].trim().isEmpty()) {
                result[i] = defaults[i];
            }
        }
        return result;
    }

    private static int[] normalizeIntArray(int[] source, int[] defaults) {
        int[] result = source == null ? Arrays.copyOf(defaults, defaults.length) : Arrays.copyOf(source, defaults.length);
        for (int i = 0; i < result.length; i++) {
            if (result[i] <= 0) {
                result[i] = defaults[i];
            }
        }
        return result;
    }
}
