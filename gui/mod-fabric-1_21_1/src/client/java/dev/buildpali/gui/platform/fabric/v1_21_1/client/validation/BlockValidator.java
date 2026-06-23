package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

import net.minecraft.util.Identifier;

/**
 * Block ID 유효성 검사 및 정규화.
 * 형식: "namespace:name" (예: "minecraft:stone")
 */
public class BlockValidator {

    /**
     * Block ID 유효성 검사.
     * 형식: "namespace:name" 또는 shorthand (자동으로 "minecraft:" 추가)
     */
    public static boolean isValid(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return false;
        }

        String trimmed = blockId.trim();

        // 네임스페이스 포함 형식 검사
        if (!trimmed.contains(":")) {
            // Shorthand 형식 검사 (알파벳, 숫자, 언더스코어만 허용)
            return trimmed.matches("^[a-z0-9_]+$");
        }

        try {
            // Minecraft Identifier 형식 검사
            Identifier id = Identifier.of(trimmed);
            String namespace = id.getNamespace();
            String path = id.getPath();

            // 네임스페이스와 경로가 비어있지 않고 유효한 문자만 포함
            return !namespace.isEmpty() && !path.isEmpty()
                && namespace.matches("^[a-z0-9_\\-]*$")
                && path.matches("^[a-z0-9_/\\-]*$");
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Block ID 정규화.
     * "stone" -> "minecraft:stone"
     * "custom:oak_log" -> "custom:oak_log" (그대로 유지)
     */
    public static String normalize(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return "minecraft:stone"; // 기본값
        }

        String trimmed = blockId.trim();

        // 이미 네임스페이스 포함
        if (trimmed.contains(":")) {
            return trimmed;
        }

        // Shorthand -> minecraft 추가
        return "minecraft:" + trimmed;
    }

    /**
     * Block short name 추출 (표시용).
     * "minecraft:stone" -> "stone"
     */
    public static String shortName(String blockId) {
        if (blockId == null) {
            return "?";
        }
        int idx = blockId.indexOf(':');
        return idx >= 0 ? blockId.substring(idx + 1) : blockId;
    }

    /**
     * Block namespace 추출.
     * "minecraft:stone" -> "minecraft"
     */
    public static String namespace(String blockId) {
        if (blockId == null) {
            return "minecraft";
        }
        int idx = blockId.indexOf(':');
        return idx >= 0 ? blockId.substring(0, idx) : "minecraft";
    }

    /**
     * 사용자 입력에서 제안 생성.
     * 예: "gra" -> ["minecraft:grass_block", "minecraft:gravel", ...]
     */
    public static String[] getSuggestions(String partial) {
        if (partial == null || partial.isEmpty()) {
            return new String[] {
                "minecraft:stone",
                "minecraft:dirt",
                "minecraft:grass_block",
                "minecraft:oak_wood",
                "minecraft:stone_bricks"
            };
        }

        String normalized = normalize(partial).toLowerCase();

        // 일반적인 blocks
        String[] commonBlocks = {
            "minecraft:stone", "minecraft:dirt", "minecraft:grass_block", "minecraft:cobblestone",
            "minecraft:oak_log", "minecraft:oak_wood", "minecraft:oak_leaves", "minecraft:oak_planks",
            "minecraft:spruce_log", "minecraft:spruce_wood", "minecraft:spruce_leaves", "minecraft:spruce_planks",
            "minecraft:birch_log", "minecraft:birch_wood", "minecraft:birch_leaves", "minecraft:birch_planks",
            "minecraft:jungle_log", "minecraft:jungle_wood", "minecraft:jungle_leaves", "minecraft:jungle_planks",
            "minecraft:acacia_log", "minecraft:acacia_wood", "minecraft:acacia_leaves", "minecraft:acacia_planks",
            "minecraft:dark_oak_log", "minecraft:dark_oak_wood", "minecraft:dark_oak_leaves", "minecraft:dark_oak_planks",
            "minecraft:sand", "minecraft:red_sand", "minecraft:gravel", "minecraft:water",
            "minecraft:lava", "minecraft:ice", "minecraft:packed_ice", "minecraft:blue_ice",
            "minecraft:grass", "minecraft:seagrass", "minecraft:tall_grass", "minecraft:tall_seagrass",
            "minecraft:red_mushroom", "minecraft:brown_mushroom", "minecraft:mushroom_stem",
            "minecraft:stone_bricks", "minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks",
            "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:bedrock",
            "minecraft:clay", "minecraft:hardened_clay", "minecraft:terracotta",
            "minecraft:iron_ore", "minecraft:copper_ore", "minecraft:coal_ore", "minecraft:gold_ore",
            "minecraft:lapis_ore", "minecraft:diamond_ore", "minecraft:emerald_ore", "minecraft:redstone_ore",
            "minecraft:oak_stairs", "minecraft:stone_stairs", "minecraft:brick_stairs",
            "minecraft:oak_slab", "minecraft:stone_slab", "minecraft:brick_slab"
        };

        // 부분 매칭으로 제안 필터링
        java.util.List<String> suggestions = new java.util.ArrayList<>();
        for (String block : commonBlocks) {
            if (block.toLowerCase().contains(normalized)) {
                suggestions.add(block);
            }
        }

        // namespace 수정 제안 (biome namespace 보정)
        if (!isValid(partial)) {
            String corrected = normalize(partial);
            if (!suggestions.contains(corrected)) {
                suggestions.add(0, corrected);
            }
        }

        return suggestions.isEmpty()
            ? new String[] { normalize(partial) }
            : suggestions.toArray(new String[0]);
    }

    /**
     * Block properties 유효성 검사 (향후 확장용).
     * 예: "powered=true,facing=north"
     */
    public static boolean isValidProperties(String properties) {
        if (properties == null || properties.isEmpty()) {
            return true; // properties는 선택사항
        }

        // 기본 형식 검사 (key=value,key2=value2)
        String[] pairs = properties.split(",");
        for (String pair : pairs) {
            if (!pair.matches("^[a-z_]+=.+$")) {
                return false;
            }
        }
        return true;
    }
}

