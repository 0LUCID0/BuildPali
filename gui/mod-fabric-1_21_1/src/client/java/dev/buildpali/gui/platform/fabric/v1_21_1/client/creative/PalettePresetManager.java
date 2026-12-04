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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.regex.Pattern;

/**
 * 건축 팔레트 프리셋 저장소
 *
 * 기능 2: Palette Presets
 * - 자주 사용하는 블록 조합(10~15개) 저장
 * - 커스텀 슬롯에서 한 번에 불러오기
 */
public class PalettePresetManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(PalettePresetManager.class);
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
            LOGGER.error("Failed to initialize palette preset directory", e);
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

        boolean ok = savePresetToFile(preset);
        saveUnifiedPatternsPack();
        return ok;
    }

    private static Path unifiedPacksDir() {
        return presetsDirectory != null ? presetsDirectory.getParent().resolve("presets") : Path.of("config", "buildpali", "presets");
    }

    private static void saveUnifiedPatternsPack() {
        try {
            Path file = unifiedPacksDir().resolve("user_patterns.json");
            Files.createDirectories(file.getParent());
            com.google.gson.JsonObject root = new com.google.gson.JsonObject();
            root.addProperty("buildpali_presets", 1);
            root.addProperty("name", "user_patterns");
            com.google.gson.JsonObject pats = new com.google.gson.JsonObject();
            for (PalettePreset p : presets.values()) {
                if (!p.blockIds.isEmpty()) {
                    pats.addProperty(p.name, String.join(",", p.blockIds));
                }
            }
            root.add("patterns", pats);
            Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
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
            LOGGER.error("Failed to save preset {}", preset.name, e);
            return false;
        }
    }

    /**
     * 파일에서 프리셋 로드 (레거시 palette_presets/*.txt + 통합 presets/*.json 모두 읽기)
     */
    private static void loadPresets() {
        if (presetsDirectory != null && Files.exists(presetsDirectory)) {
            try (var stream = Files.list(presetsDirectory)) {
                stream.filter(path -> path.toString().endsWith(".txt"))
                    .forEach(path -> {
                        try {
                            loadPresetFromFile(path);
                        } catch (IOException e) {
                            LOGGER.error("Failed to load preset from {}", path, e);
                        }
                    });
            } catch (IOException e) {
                LOGGER.error("Failed to load legacy presets", e);
            }
        }
        Path packsDir = unifiedPacksDir();
        if (Files.isDirectory(packsDir)) {
            try (var stream = Files.list(packsDir)) {
                stream.filter(path -> path.toString().endsWith(".json")
                        && !"preset_state.json".equals(path.getFileName().toString()))
                    .forEach(PalettePresetManager::loadUnifiedPatternsFromPack);
            } catch (IOException e) {
                LOGGER.error("Failed to load unified pattern packs", e);
            }
        }
    }

    private static void loadUnifiedPatternsFromPack(Path file) {
        try {
            String raw = Files.readString(file, java.nio.charset.StandardCharsets.UTF_8);
            com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(raw);
            if (!el.isJsonObject()) return;
            com.google.gson.JsonObject root = el.getAsJsonObject();
            if (!root.has("patterns") || !root.get("patterns").isJsonObject()) return;
            String packName = root.has("name") ? root.get("name").getAsString() : file.getFileName().toString();
            for (var e : root.getAsJsonObject("patterns").entrySet()) {
                if (!e.getValue().isJsonPrimitive()) continue;
                String pat = e.getValue().getAsString();
                List<String> ids = new ArrayList<>();
                for (String token : pat.split(",")) {
                    String blk = token.trim();
                    int pct = blk.indexOf('%');
                    if (pct >= 0) blk = blk.substring(pct + 1).trim();
                    int colon = blk.lastIndexOf(':');
                    if (colon > 0 && blk.substring(colon + 1).trim().matches("\\d+(?:\\.\\d+)?")) {
                        blk = blk.substring(0, colon).trim();
                    }
                    if (!blk.isEmpty()) ids.add(blk);
                }
                if (!ids.isEmpty()) {
                    presets.putIfAbsent(e.getKey(), new PalettePreset(e.getKey(), ids, packName));
                }
            }
        } catch (Exception ignored) {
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

    private static final Pattern SAFE_FILENAME_PATTERN =
            Pattern.compile("[^a-zA-Z0-9_\\-]");

    /**
     * 파일 이름 안전하게 변환
     */
    private static String sanitizeFileName(String name) {
        return SAFE_FILENAME_PATTERN.matcher(name).replaceAll("_");
    }

    /**
     * 기본 프리셋 생성 — 사용자의 완전한 창작 자유도를 위해 기본 강제 프리셋을 두지 않습니다.
     */
    public static void createDefaultPresets() {
        // No hardcoded presets; user creates custom palettes freely.
    }

    private static Block getBlock(String name) {
        return Registries.BLOCK.get(Identifier.of("minecraft", name));
    }
}

