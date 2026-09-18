package dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.validation.BlockValidator;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;

/**
 * Block 자동완성 및 제안 관리.
 */
public class BlockAutocomplete {
    private static final int DEFAULT_SUGGESTION_LIMIT = 10;
    private static final int DEFAULT_EMPTY_RESULT_LIMIT = 5;

    private static volatile List<String> cachedBlockIds = null;
    private static volatile Set<String> cachedBlockIdSet = null;

    /** 레지스트리 캐시 무효화 (월드 조인/데이터팩 리로드 시) */
    public static void invalidateCache() {
        cachedBlockIds = null;
        cachedBlockIdSet = null;
    }

    /**
     * Block 제안 조회 (부분 매칭).
     * 예: "oak_" -> ["oak_log", "oak_wood", "oak_planks", ...]
     */
    public static String[] suggest(String partial) {
        List<String> allBlocks = allBlockIds();

        if (partial == null || partial.trim().isEmpty()) {
            return allBlocks.stream().limit(DEFAULT_EMPTY_RESULT_LIMIT).toArray(String[]::new);
        }

        String lowerPartial = partial.trim().toLowerCase(Locale.ROOT);
        boolean hasNamespace = lowerPartial.contains(":");
        String searchKey = hasNamespace ? lowerPartial.substring(lowerPartial.indexOf(":") + 1) : lowerPartial;

        List<String> candidates = allBlocks;
        if (hasNamespace) {
            String ns = lowerPartial.substring(0, lowerPartial.indexOf(":") + 1);
            List<String> nsFiltered = allBlocks.stream()
                .filter(b -> b.toLowerCase(Locale.ROOT).startsWith(ns))
                .toList();
            if (!nsFiltered.isEmpty()) {
                candidates = nsFiltered;
            }
        }

        List<String> ranked = dev.buildpali.gui.common.search.FuzzyMatcher.rankMatches(candidates, searchKey, DEFAULT_SUGGESTION_LIMIT);

        // 결과가 없으면 사용자 입력을 정규화해서 반환
        if (ranked.isEmpty()) {
            String normalized = normalizeBlockInput(partial);
            return new String[] { normalized };
        }

        return ranked.toArray(String[]::new);
    }

    /**
     * Block 이름 정규화.
     */
    private static String normalizeBlockInput(String input) {
        return BlockValidator.normalize(input);
    }

    /**
     * 모든 Vanilla block 목록 (디버깅/검증용).
     */
    public static String[] getAllBlocks() {
        return allBlockIds().toArray(new String[0]);
    }

    /**
     * Block 존재 여부 확인 (대략적).
     */
    public static boolean isBlockKnown(String blockId) {
        if (blockId == null || blockId.isEmpty()) {
            return false;
        }

        allBlockIds(); // ensure cache populated
        String normalized = normalizeBlockInput(blockId).toLowerCase(Locale.ROOT);
        Set<String> set = cachedBlockIdSet;
        return set != null && set.contains(normalized);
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

        for (String block : allBlockIds()) {
            String shortName = block.substring(block.indexOf(":") + 1);
            if (shortName.toLowerCase(Locale.ROOT).startsWith(lowerPartial)) {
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
        Map<String, String[]> grouped = new java.util.LinkedHashMap<>();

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

        if (!stones.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.block.stone").getString(), stones.toArray(new String[0]));
        if (!wood.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.block.wood").getString(), wood.toArray(new String[0]));
        if (!ores.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.block.ore").getString(), ores.toArray(new String[0]));
        if (!plants.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.block.plant").getString(), plants.toArray(new String[0]));
        if (!utility.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.block.misc").getString(), utility.toArray(new String[0]));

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
            String block = "minecraft:" + color + "_" + material.toLowerCase(Locale.ROOT);
            if (isBlockKnown(block)) {
                variants.add(block);
            }
        }

        return variants.toArray(new String[0]);
    }

    private static final List<String> DEFAULT_FALLBACK_BLOCKS = List.of(
        "minecraft:air",
        "minecraft:andesite",
        "minecraft:black_wool",
        "minecraft:blue_wool",
        "minecraft:brown_wool",
        "minecraft:cyan_wool",
        "minecraft:deepslate",
        "minecraft:diamond_ore",
        "minecraft:diorite",
        "minecraft:dirt",
        "minecraft:gold_ore",
        "minecraft:granite",
        "minecraft:grass_block",
        "minecraft:gray_wool",
        "minecraft:green_wool",
        "minecraft:iron_ore",
        "minecraft:light_blue_wool",
        "minecraft:light_gray_wool",
        "minecraft:lime_wool",
        "minecraft:magenta_wool",
        "minecraft:oak_log",
        "minecraft:oak_planks",
        "minecraft:orange_wool",
        "minecraft:pink_wool",
        "minecraft:purple_wool",
        "minecraft:red_wool",
        "minecraft:sand",
        "minecraft:stone",
        "minecraft:stone_bricks",
        "minecraft:white_wool",
        "minecraft:yellow_wool"
    );

    private static boolean isMinecraftBootstrapped() {
        try {
            for (java.lang.reflect.Field field : net.minecraft.Bootstrap.class.getDeclaredFields()) {
                if (field.getType() == boolean.class && java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    return field.getBoolean(null);
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static List<String> allBlockIds() {
        List<String> cached = cachedBlockIds;
        if (cached == null) {
            synchronized (BlockAutocomplete.class) {
                cached = cachedBlockIds;
                if (cached == null) {
                    if (!isMinecraftBootstrapped()) {
                        cached = DEFAULT_FALLBACK_BLOCKS;
                    } else {
                        try {
                            if (Registries.BLOCK != null && Registries.BLOCK.getIds() != null && !Registries.BLOCK.getIds().isEmpty()) {
                                cached = Registries.BLOCK.getIds().stream()
                                    .map(Identifier::toString)
                                    .sorted(Comparator.naturalOrder())
                                    .collect(Collectors.toList());
                            } else {
                                cached = DEFAULT_FALLBACK_BLOCKS;
                            }
                        } catch (Throwable t) {
                            cached = DEFAULT_FALLBACK_BLOCKS;
                        }
                    }
                    if (cached == null || cached.isEmpty()) {
                        cached = DEFAULT_FALLBACK_BLOCKS;
                    }
                    cachedBlockIds = cached;
                    cachedBlockIdSet = new HashSet<>(cached);
                }
            }
        }
        return cached;
    }
}
