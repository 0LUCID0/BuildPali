package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 건축 팔레트 프리셋 저장소
 *
 * 기능 2: Palette Presets
 * - 자주 사용하는 블록 조합(10~15개) 저장
 * - 커스텀 슬롯에서 한 번에 불러오기
 */
public class PalettePresetManager {

    private static final int MAX_BLOCKS_PER_PRESET = 15;
    private static final int MAX_PRESETS = 50;

    private static final Map<String, PalettePreset> presets = new HashMap<>();
    private static Path presetsDirectory;

    public static class PalettePreset {
        public final String name;
        public final List<String> blockIds; // Identifier string 형태
        public final long createdAt;
        public final String description;

        public PalettePreset(String name, List<String> blockIds, String description) {
            this.name = name;
            this.blockIds = new ArrayList<>(blockIds);
            this.createdAt = System.currentTimeMillis();
            this.description = description != null ? description : "";
        }

        /**
         * 블록 리스트 가져오기
         */
        public List<Block> getBlocks() {
            return blockIds.stream()
                .map(id -> {
                    try {
                        Identifier identifier = Identifier.tryParse(id);
                        return identifier != null ? Registries.BLOCK.get(identifier) : null;
                    } catch (Exception e) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        }
    }

    /**
     * 초기화
     */
    public static void initialize(Path configDir) {
        presetsDirectory = configDir.resolve("buildpali").resolve("palette_presets");
        try {
            Files.createDirectories(presetsDirectory);
            loadPresets();
        } catch (IOException e) {
            System.err.println("Failed to initialize palette preset directory: " + e.getMessage());
        }
    }

    /**
     * 프리셋 저장
     */
    public static boolean savePreset(String name, List<Block> blocks, String description) {
        if (name == null || name.trim().isEmpty()) return false;
        if (blocks == null || blocks.isEmpty()) return false;
        if (blocks.size() > MAX_BLOCKS_PER_PRESET) return false;
        if (presets.size() >= MAX_PRESETS && !presets.containsKey(name)) return false;

        List<String> blockIds = blocks.stream()
            .map(block -> Registries.BLOCK.getId(block).toString())
            .collect(Collectors.toList());

        PalettePreset preset = new PalettePreset(name, blockIds, description);
        presets.put(name, preset);

        return savePresetToFile(preset);
    }

    /**
     * 프리셋 불러오기
     */
    public static PalettePreset getPreset(String name) {
        return presets.get(name);
    }

    /**
     * 모든 프리셋 가져오기
     */
    public static List<PalettePreset> getAllPresets() {
        return new ArrayList<>(presets.values());
    }

    /**
     * 프리셋 삭제
     */
    public static boolean deletePreset(String name) {
        PalettePreset removed = presets.remove(name);
        if (removed != null) {
            try {
                Path file = presetsDirectory.resolve(sanitizeFileName(name) + ".txt");
                Files.deleteIfExists(file);
                return true;
            } catch (IOException e) {
                return false;
            }
        }
        return false;
    }

    /**
     * 파일에 프리셋 저장
     */
    private static boolean savePresetToFile(PalettePreset preset) {
        if (presetsDirectory == null) return false;

        try {
            Path file = presetsDirectory.resolve(sanitizeFileName(preset.name) + ".txt");

            try (BufferedWriter writer = Files.newBufferedWriter(file)) {
                writer.write("# Palette Preset: " + preset.name);
                writer.newLine();
                writer.write("# Created: " + new Date(preset.createdAt));
                writer.newLine();
                if (!preset.description.isEmpty()) {
                    writer.write("# Description: " + preset.description);
                    writer.newLine();
                }
                writer.write("# Blocks:");
                writer.newLine();

                for (String blockId : preset.blockIds) {
                    writer.write(blockId);
                    writer.newLine();
                }
            }

            return true;
        } catch (IOException e) {
            System.err.println("Failed to save preset " + preset.name + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * 파일에서 프리셋 로드
     */
    private static void loadPresets() {
        if (presetsDirectory == null) return;

        try {
            if (!Files.exists(presetsDirectory)) return;

            try (var stream = Files.list(presetsDirectory)) {
                stream.filter(path -> path.toString().endsWith(".txt"))
                    .forEach(path -> {
                        try {
                            loadPresetFromFile(path);
                        } catch (IOException e) {
                            System.err.println("Failed to load preset from " + path + ": " + e.getMessage());
                        }
                    });
            }

        } catch (IOException e) {
            System.err.println("Failed to load presets: " + e.getMessage());
        }
    }

    /**
     * 파일에서 프리셋 로드
     */
    private static void loadPresetFromFile(Path file) throws IOException {
        String name = null;
        String description = "";
        List<String> blockIds = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(file)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                if (line.startsWith("# Palette Preset:")) {
                    name = line.substring("# Palette Preset:".length()).trim();
                } else if (line.startsWith("# Description:")) {
                    description = line.substring("# Description:".length()).trim();
                } else if (!line.startsWith("#") && !line.isEmpty()) {
                    blockIds.add(line);
                }
            }
        }

        if (name != null && !blockIds.isEmpty()) {
            presets.put(name, new PalettePreset(name, blockIds, description));
        }
    }

    /**
     * 파일 이름 안전하게 변환
     */
    private static String sanitizeFileName(String name) {
        return name.replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }

    /**
     * 기본 프리셋 생성
     */
    public static void createDefaultPresets() {
        // Medieval Stone
        savePreset("Medieval Stone",
            Arrays.asList(
                getBlock("stone_bricks"),
                getBlock("cobblestone"),
                getBlock("oak_planks"),
                getBlock("spruce_planks"),
                getBlock("stone_brick_stairs"),
                getBlock("cobblestone_stairs"),
                getBlock("oak_log"),
                getBlock("glass_pane")
            ),
            "중세 건축용 돌 팔레트");

        // Modern Concrete
        savePreset("Modern Concrete",
            Arrays.asList(
                getBlock("white_concrete"),
                getBlock("light_gray_concrete"),
                getBlock("gray_concrete"),
                getBlock("black_concrete"),
                getBlock("glass"),
                getBlock("iron_block"),
                getBlock("quartz_block")
            ),
            "현대 건축용 콘크리트 팔레트");

        // Nature
        savePreset("Nature",
            Arrays.asList(
                getBlock("grass_block"),
                getBlock("dirt"),
                getBlock("oak_log"),
                getBlock("oak_leaves"),
                getBlock("stone"),
                getBlock("water"),
                getBlock("sand")
            ),
            "자연 지형 팔레트");
    }

    private static Block getBlock(String name) {
        return Registries.BLOCK.get(Identifier.of("minecraft", name));
    }
}

