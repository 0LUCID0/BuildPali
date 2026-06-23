package dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete;

import java.util.ArrayList;
import java.util.List;

/**
 * Biome 자동완성 및 제안 관리.
 */
public class BiomeAutocomplete {

    // 설치된 Minecraft content (1.21.1)의 기본 biome 목록
    private static final String[] VANILLA_BIOMES = {
        "minecraft:plains",
        "minecraft:sunflower_plains",
        "minecraft:snowy_plains",
        "minecraft:ice_spikes",
        "minecraft:desert",
        "minecraft:savanna",
        "minecraft:savanna_plateau",
        "minecraft:forest",
        "minecraft:flower_forest",
        "minecraft:birch_forest",
        "minecraft:dark_forest",
        "minecraft:old_growth_birch_forest",
        "minecraft:old_growth_pine_taiga",
        "minecraft:old_growth_spruce_taiga",
        "minecraft:taiga",
        "minecraft:snowy_taiga",
        "minecraft:jungle",
        "minecraft:sparse_jungle",
        "minecraft:bamboo_jungle",
        "minecraft:badlands",
        "minecraft:eroded_badlands",
        "minecraft:wooded_badlands",
        "minecraft:meadow",
        "minecraft:cherry_grove",
        "minecraft:mountain",
        "minecraft:windswept_gravelly_hills",
        "minecraft:windswept_forest",
        "minecraft:windswept_hills",
        "minecraft:windswept_savanna",
        "minecraft:warm_ocean",
        "minecraft:lukewarm_ocean",
        "minecraft:cold_ocean",
        "minecraft:frozen_ocean",
        "minecraft:deep_warm_ocean",
        "minecraft:deep_lukewarm_ocean",
        "minecraft:deep_cold_ocean",
        "minecraft:deep_frozen_ocean",
        "minecraft:ocean",
        "minecraft:deep_ocean",
        "minecraft:river",
        "minecraft:frozen_river",
        "minecraft:beach",
        "minecraft:snowy_beach",
        "minecraft:stony_shore",
        "minecraft:mushroom_fields",
        "minecraft:swamp",
        "minecraft:mangrove_swamp",
        "minecraft:dripstone_caves",
        "minecraft:lush_caves",
        "minecraft:deep_dark",
        "minecraft:nether_wastes",
        "minecraft:crimson_forest",
        "minecraft:warped_forest",
        "minecraft:soul_sand_valley",
        "minecraft:basalt_deltas",
        "minecraft:the_end"
    };

    /**
     * Biome 제안 조회 (부분 매칭).
     * 예: "for" -> ["forest", "flower_forest", ...]
     */
    public static String[] suggest(String partial) {
        List<String> matched = new ArrayList<>();

        if (partial == null || partial.isEmpty()) {
            // 자주 사용되는 biome들 먼저
            matched.add("minecraft:plains");
            matched.add("minecraft:forest");
            matched.add("minecraft:desert");
            matched.add("minecraft:mountains");
            matched.add("minecraft:taiga");
            return matched.toArray(new String[0]);
        }

        String lowerPartial = partial.toLowerCase();
        boolean hasNamespace = partial.contains(":");

        // namespace 포함 여부에 따라 다르게 처리
        if (hasNamespace) {
            // "minecraft:for" 형식
            String searchKey = lowerPartial.substring(lowerPartial.indexOf(":") + 1);
            for (String biome : VANILLA_BIOMES) {
                if (biome.toLowerCase().contains(searchKey)) {
                    matched.add(biome);
                }
            }
        } else {
            // "for" 형식 (shorthand)
            for (String biome : VANILLA_BIOMES) {
                String name = biome.substring(biome.indexOf(":") + 1);  // "plains" 부분만
                if (name.toLowerCase().contains(lowerPartial)) {
                    matched.add(biome);
                }
            }
        }

        // 결과가 없으면 사용자 입력을 정규화해서 반환
        if (matched.isEmpty()) {
            String normalized = normalizeBiomeInput(partial);
            matched.add(normalized);
        }

        return matched.toArray(new String[0]);
    }

    /**
     * Biome 이름 정규화.
     */
    private static String normalizeBiomeInput(String input) {
        if (input == null || input.isEmpty()) {
            return "minecraft:plains";
        }

        String trimmed = input.trim();
        if (trimmed.contains(":")) {
            return trimmed;
        }
        return "minecraft:" + trimmed;
    }

    /**
     * 모든 Vanilla biome 목록 (디버깅/검증용).
     */
    public static String[] getAllBiomes() {
        return VANILLA_BIOMES.clone();
    }

    /**
     * Biome 존재 여부 확인 (대략적).
     */
    public static boolean isBiomeKnown(String biomeId) {
        if (biomeId == null || biomeId.isEmpty()) {
            return false;
        }

        String normalized = biomeId.toLowerCase();
        for (String biome : VANILLA_BIOMES) {
            if (biome.equals(normalized)) {
                return true;
            }
        }

        // custom namespace의 경우는 일단 허용 (mod 지원)
        return biomeId.contains(":");
    }

    /**
     * 짧은 이름으로 검색 (UI 표시 편의).
     * 예: "for" -> suggestions with "forest"
     */
    public static String[] suggestShort(String partialShortName) {
        if (partialShortName == null || partialShortName.isEmpty()) {
            return new String[] {};
        }

        String lowerPartial = partialShortName.toLowerCase();
        List<String> matched = new ArrayList<>();

        for (String biome : VANILLA_BIOMES) {
            String shortName = biome.substring(biome.indexOf(":") + 1);
            if (shortName.toLowerCase().startsWith(lowerPartial)) {
                matched.add(shortName);  // shortName만 반환
            }
        }

        return matched.toArray(new String[0]);
    }

    /**
     * 자동 완성 그룹화 (카테고리별).
     * 사막, 숲, 물, 특수 등으로 분류.
     */
    public static java.util.Map<String, String[]> suggestGrouped(String partial) {
        java.util.Map<String, String[]> grouped = new java.util.LinkedHashMap<>();

        String[] suggestions = suggest(partial);
        List<String> temperate = new ArrayList<>();
        List<String> cold = new ArrayList<>();
        List<String> hot = new ArrayList<>();
        List<String> aquatic = new ArrayList<>();
        List<String> special = new ArrayList<>();

        for (String biome : suggestions) {
            if (biome.contains("desert") || biome.contains("savanna") || biome.contains("badlands")) {
                hot.add(biome);
            } else if (biome.contains("snow") || biome.contains("ice") || biome.contains("taiga")) {
                cold.add(biome);
            } else if (biome.contains("ocean") || biome.contains("swamp") || biome.contains("river") || biome.contains("beach")) {
                aquatic.add(biome);
            } else if (biome.contains("nether") || biome.contains("end") || biome.contains("mushroom") || biome.contains("deep_dark")) {
                special.add(biome);
            } else {
                temperate.add(biome);
            }
        }

        if (!temperate.isEmpty()) grouped.put("온대", temperate.toArray(new String[0]));
        if (!cold.isEmpty()) grouped.put("한대", cold.toArray(new String[0]));
        if (!hot.isEmpty()) grouped.put("열대", hot.toArray(new String[0]));
        if (!aquatic.isEmpty()) grouped.put("수생", aquatic.toArray(new String[0]));
        if (!special.isEmpty()) grouped.put("특수", special.toArray(new String[0]));

        return grouped;
    }
}

