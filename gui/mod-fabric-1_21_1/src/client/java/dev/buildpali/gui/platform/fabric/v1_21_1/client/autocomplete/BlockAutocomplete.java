package dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete;

import java.util.ArrayList;
import java.util.List;

/**
 * Block 자동완성 및 제안 관리.
 */
public class BlockAutocomplete {

    // 설치된 Minecraft content (1.21.1)의 기본 block 목록
    private static final String[] VANILLA_BLOCKS = {
        // Stones & Rocks
        "minecraft:stone", "minecraft:granite", "minecraft:diorite", "minecraft:andesite",
        "minecraft:deepslate", "minecraft:cobblestone", "minecraft:mossy_cobblestone",
        "minecraft:stone_bricks", "minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks",
        "minecraft:chiseled_stone_bricks",
        
        // Dirt & Soil
        "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:rooted_dirt", "minecraft:grass_block",
        "minecraft:podzol", "minecraft:crimson_nylium", "minecraft:warped_nylium", "minecraft:mycelium",
        "minecraft:mud", "minecraft:muddy_mangrove_roots",
        
        // Sand
        "minecraft:sand", "minecraft:red_sand", "minecraft:gravel", "minecraft:clay",
        "minecraft:calcite", "minecraft:tuff", "minecraft:raw_copper_block", "minecraft:raw_iron_block", "minecraft:raw_gold_block",
        
        // Wood & Logs
        "minecraft:oak_log", "minecraft:oak_wood", "minecraft:oak_planks", "minecraft:oak_leaves",
        "minecraft:spruce_log", "minecraft:spruce_wood", "minecraft:spruce_planks", "minecraft:spruce_leaves",
        "minecraft:birch_log", "minecraft:birch_wood", "minecraft:birch_planks", "minecraft:birch_leaves",
        "minecraft:jungle_log", "minecraft:jungle_wood", "minecraft:jungle_planks", "minecraft:jungle_leaves",
        "minecraft:acacia_log", "minecraft:acacia_wood", "minecraft:acacia_planks", "minecraft:acacia_leaves",
        "minecraft:dark_oak_log", "minecraft:dark_oak_wood", "minecraft:dark_oak_planks", "minecraft:dark_oak_leaves",
        "minecraft:mangrove_log", "minecraft:mangrove_wood", "minecraft:mangrove_planks", "minecraft:mangrove_leaves",
        "minecraft:cherry_log", "minecraft:cherry_wood", "minecraft:cherry_planks", "minecraft:cherry_leaves",
        "minecraft:crimson_stem", "minecraft:crimson_hyphae", "minecraft:warped_stem", "minecraft:warped_hyphae",
        
        // Ores
        "minecraft:coal_ore", "minecraft:deepslate_coal_ore",
        "minecraft:iron_ore", "minecraft:deepslate_iron_ore",
        "minecraft:copper_ore", "minecraft:deepslate_copper_ore",
        "minecraft:gold_ore", "minecraft:deepslate_gold_ore",
        "minecraft:lapis_ore", "minecraft:deepslate_lapis_ore",
        "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore",
        "minecraft:emerald_ore", "minecraft:deepslate_emerald_ore",
        "minecraft:redstone_ore", "minecraft:deepslate_redstone_ore",
        
        // Liquids
        "minecraft:water", "minecraft:lava", "minecraft:ice", "minecraft:packed_ice", "minecraft:blue_ice",
        
        // Grass & Plants
        "minecraft:grass", "minecraft:tall_grass", "minecraft:seagrass", "minecraft:tall_seagrass",
        "minecraft:red_mushroom", "minecraft:brown_mushroom", "minecraft:mushroom_stem",
        "minecraft:red_mushroom_block", "minecraft:brown_mushroom_block",
        "minecraft:cornflower", "minecraft:dandelion", "minecraft:poppy", "minecraft:allium",
        "minecraft:azure_bluet", "minecraft:white_tulip", "minecraft:orange_tulip", "minecraft:pink_tulip",
        "minecraft:red_tulip", "minecraft:oxeye_daisy", "minecraft:sunflower", "minecraft:lilac",
        "minecraft:rose_bush", "minecraft:peony",
        
        // Glass
        "minecraft:glass", "minecraft:glass_pane", "minecraft:tinted_glass",
        
        // Terracotta & Concrete
        "minecraft:terracotta", "minecraft:white_terracotta", "minecraft:orange_terracotta", "minecraft:magenta_terracotta",
        "minecraft:light_blue_terracotta", "minecraft:yellow_terracotta", "minecraft:lime_terracotta",
        "minecraft:pink_terracotta", "minecraft:gray_terracotta", "minecraft:light_gray_terracotta",
        "minecraft:cyan_terracotta", "minecraft:purple_terracotta", "minecraft:blue_terracotta",
        "minecraft:brown_terracotta", "minecraft:green_terracotta", "minecraft:red_terracotta",
        "minecraft:black_terracotta",
        "minecraft:white_concrete", "minecraft:orange_concrete", "minecraft:magenta_concrete",
        "minecraft:light_blue_concrete", "minecraft:yellow_concrete", "minecraft:lime_concrete",
        "minecraft:pink_concrete", "minecraft:gray_concrete", "minecraft:light_gray_concrete",
        "minecraft:cyan_concrete", "minecraft:purple_concrete", "minecraft:blue_concrete",
        "minecraft:brown_concrete", "minecraft:green_concrete", "minecraft:red_concrete",
        "minecraft:black_concrete",
        
        // Wool
        "minecraft:white_wool", "minecraft:orange_wool", "minecraft:magenta_wool", "minecraft:light_blue_wool",
        "minecraft:yellow_wool", "minecraft:lime_wool", "minecraft:pink_wool", "minecraft:gray_wool",
        "minecraft:light_gray_wool", "minecraft:cyan_wool", "minecraft:purple_wool", "minecraft:blue_wool",
        "minecraft:brown_wool", "minecraft:green_wool", "minecraft:red_wool", "minecraft:black_wool",
        
        // Special Blocks
        "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:bedrock", "minecraft:end_stone",
        "minecraft:end_stone_bricks", "minecraft:nether_bricks", "minecraft:red_nether_bricks",
        "minecraft:soul_sand", "minecraft:soul_soil", "minecraft:netherrack",
        "minecraft:shroomlight", "minecraft:warped_wart_block", "minecraft:target",
        
        // Stairs & Slabs
        "minecraft:oak_stairs", "minecraft:stone_stairs", "minecraft:brick_stairs",
        "minecraft:oak_slab", "minecraft:stone_slab", "minecraft:brick_slab"
    };

    /**
     * Block 제안 조회 (부분 매칭).
     * 예: "oak_" -> ["oak_log", "oak_wood", "oak_planks", ...]
     */
    public static String[] suggest(String partial) {
        List<String> matched = new ArrayList<>();

        if (partial == null || partial.isEmpty()) {
            // 자주 사용되는 block들 먼저
            matched.add("minecraft:stone");
            matched.add("minecraft:dirt");
            matched.add("minecraft:grass_block");
            matched.add("minecraft:oak_log");
            matched.add("minecraft:oak_planks");
            return matched.toArray(new String[0]);
        }

        String lowerPartial = partial.toLowerCase();
        boolean hasNamespace = partial.contains(":");

        // namespace 포함 여부에 따라 다르게 처리
        if (hasNamespace) {
            // "minecraft:oak_" 형식
            String searchKey = lowerPartial.substring(lowerPartial.indexOf(":") + 1);
            for (String block : VANILLA_BLOCKS) {
                if (block.toLowerCase().contains(searchKey)) {
                    matched.add(block);
                }
            }
        } else {
            // "oak_" 형식 (shorthand)
            for (String block : VANILLA_BLOCKS) {
                String name = block.substring(block.indexOf(":") + 1);  // "log" 부분만
                if (name.toLowerCase().contains(lowerPartial)) {
                    matched.add(block);
                }
            }
        }

        // 결과가 없으면 사용자 입력을 정규화해서 반환
        if (matched.isEmpty()) {
            String normalized = normalizeBlockInput(partial);
            matched.add(normalized);
        }

        // 최대 10개 제안로 제한
        if (matched.size() > 10) {
            matched = matched.subList(0, 10);
        }

        return matched.toArray(new String[0]);
    }

    /**
     * Block 이름 정규화.
     */
    private static String normalizeBlockInput(String input) {
        if (input == null || input.isEmpty()) {
            return "minecraft:stone";
        }

        String trimmed = input.trim();
        if (trimmed.contains(":")) {
            return trimmed;
        }
        return "minecraft:" + trimmed;
    }

    /**
     * 모든 Vanilla block 목록 (디버깅/검증용).
     */
    public static String[] getAllBlocks() {
        return VANILLA_BLOCKS.clone();
    }

    /**
     * Block 존재 여부 확인 (대략적).
     */
    public static boolean isBlockKnown(String blockId) {
        if (blockId == null || blockId.isEmpty()) {
            return false;
        }

        String normalized = blockId.toLowerCase();
        for (String block : VANILLA_BLOCKS) {
            if (block.equals(normalized)) {
                return true;
            }
        }

        // custom namespace의 경우는 일단 허용 (mod 지원)
        return blockId.contains(":");
    }

    /**
     * 짧은 이름으로 검색 (UI 표시 편의).
     * 예: "oak_" -> suggestions with "oak_log", "oak_planks", ...
     */
    public static String[] suggestShort(String partialShortName) {
        if (partialShortName == null || partialShortName.isEmpty()) {
            return new String[] {};
        }

        String lowerPartial = partialShortName.toLowerCase();
        List<String> matched = new ArrayList<>();

        for (String block : VANILLA_BLOCKS) {
            String shortName = block.substring(block.indexOf(":") + 1);
            if (shortName.toLowerCase().startsWith(lowerPartial)) {
                matched.add(shortName);  // shortName만 반환
            }
        }

        return matched.toArray(new String[0]);
    }

    /**
     * 자동 완성 그룹화 (카테고리별).
     * 광석, 나무, 돌 등으로 분류.
     */
    public static java.util.Map<String, String[]> suggestGrouped(String partial) {
        java.util.Map<String, String[]> grouped = new java.util.LinkedHashMap<>();

        String[] suggestions = suggest(partial);
        List<String> stones = new ArrayList<>();
        List<String> ores = new ArrayList<>();
        List<String> wood = new ArrayList<>();
        List<String> plants = new ArrayList<>();
        List<String> utility = new ArrayList<>();

        for (String block : suggestions) {
            if (block.contains("ore")) {
                ores.add(block);
            } else if (block.contains("log") || block.contains("wood") || block.contains("planks") || block.contains("leaves")) {
                wood.add(block);
            } else if (block.contains("stone") || block.contains("brick") || block.contains("granite") || 
                       block.contains("diorite") || block.contains("andesite") || block.contains("deepslate")) {
                stones.add(block);
            } else if (block.contains("grass") || block.contains("tall_") || block.contains("mushroom") || 
                       block.contains("flower") || block.contains("seagrass")) {
                plants.add(block);
            } else {
                utility.add(block);
            }
        }

        if (!stones.isEmpty()) grouped.put("돌", stones.toArray(new String[0]));
        if (!wood.isEmpty()) grouped.put("목재", wood.toArray(new String[0]));
        if (!ores.isEmpty()) grouped.put("광석", ores.toArray(new String[0]));
        if (!plants.isEmpty()) grouped.put("식생", plants.toArray(new String[0]));
        if (!utility.isEmpty()) grouped.put("기타", utility.toArray(new String[0]));

        return grouped;
    }

    /**
     * 특정 재질 카테고리의 모든 색상 변종 조회.
     * 예: "wool" -> ["white_wool", "orange_wool", ...]
     */
    public static String[] getColorVariants(String material) {
        List<String> variants = new ArrayList<>();
        String[] colors = {
            "white", "orange", "magenta", "light_blue", "yellow", "lime",
            "pink", "gray", "light_gray", "cyan", "purple", "blue",
            "brown", "green", "red", "black"
        };

        for (String color : colors) {
            String block = "minecraft:" + color + "_" + material;
            // Vanilla에 포함된 것만 필터
            for (String vanilla : VANILLA_BLOCKS) {
                if (vanilla.equals(block)) {
                    variants.add(block);
                    break;
                }
            }
        }

        return variants.toArray(new String[0]);
    }
}

