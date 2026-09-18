package dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;

/**
 * Biome 자동완성 및 제안 관리.
 */
public class BiomeAutocomplete {
    private static final int DEFAULT_SUGGESTION_LIMIT = 10;
    private static final int DEFAULT_EMPTY_RESULT_LIMIT = 5;

    private static volatile List<String> cachedBiomeIds = null;
    private static volatile Set<String> cachedBiomeIdSet = null;

    /** 레지스트리 캐시 무효화 (월드 전환 시) */
    public static void invalidateCache() {
        cachedBiomeIds = null;
        cachedBiomeIdSet = null;
    }

    /**
     * Biome 제안 조회 (부분 매칭).
     * 예: "for" -> ["forest", "flower_forest", ...]
     */
    public static String[] suggest(String partial) {
        List<String> matched = new ArrayList<>();
        List<String> allBiomes = allBiomeIds();

        if (partial == null || partial.isEmpty()) {
            for (int i = 0; i < Math.min(DEFAULT_EMPTY_RESULT_LIMIT, allBiomes.size()); i++) {
                matched.add(allBiomes.get(i));
            }
            return matched.toArray(new String[0]);
        }

        String lowerPartial = partial.toLowerCase(Locale.ROOT);
        boolean hasNamespace = partial.contains(":");

        // namespace 포함 여부에 따라 다르게 처리
        if (hasNamespace) {
            // "minecraft:for" 형식
            String searchKey = lowerPartial.substring(lowerPartial.indexOf(":") + 1);
            for (String biome : allBiomes) {
                if (biome.toLowerCase(Locale.ROOT).contains(searchKey)) {
                    matched.add(biome);
                }
            }
        } else {
            // "for" 형식 (shorthand)
            for (String biome : allBiomes) {
                String name = biome.substring(biome.indexOf(":") + 1);  // "plains" 부분만
                if (name.toLowerCase(Locale.ROOT).contains(lowerPartial)) {
                    matched.add(biome);
                }
            }
        }

        // 결과가 없으면 사용자 입력을 정규화해서 반환
        if (matched.isEmpty()) {
            String normalized = normalizeBiomeInput(partial);
            matched.add(normalized);
        }

        if (matched.size() > DEFAULT_SUGGESTION_LIMIT) {
            matched = matched.subList(0, DEFAULT_SUGGESTION_LIMIT);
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
        return allBiomeIds().toArray(new String[0]);
    }

    /**
     * Biome 존재 여부 확인 (대략적).
     */
    public static boolean isBiomeKnown(String biomeId) {
        if (biomeId == null || biomeId.isEmpty()) {
            return false;
        }

        allBiomeIds(); // ensure cache populated
        String normalized = normalizeBiomeInput(biomeId).toLowerCase(Locale.ROOT);
        Set<String> set = cachedBiomeIdSet;
        return set != null && set.contains(normalized);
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

        for (String biome : allBiomeIds()) {
            String shortName = biome.substring(biome.indexOf(":") + 1);
            if (shortName.toLowerCase(Locale.ROOT).startsWith(lowerPartial)) {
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
        Map<String, String[]> grouped = new java.util.LinkedHashMap<>();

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

        if (!temperate.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.biome.temperate").getString(), temperate.toArray(new String[0]));
        if (!cold.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.biome.cold").getString(), cold.toArray(new String[0]));
        if (!hot.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.biome.hot").getString(), hot.toArray(new String[0]));
        if (!aquatic.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.biome.aquatic").getString(), aquatic.toArray(new String[0]));
        if (!special.isEmpty()) grouped.put(Text.translatable("gui.autocomplete.biome.special").getString(), special.toArray(new String[0]));

        return grouped;
    }

    private static List<String> allBiomeIds() {
        List<String> cached = cachedBiomeIds;
        if (cached == null) {
            synchronized (BiomeAutocomplete.class) {
                cached = cachedBiomeIds;
                if (cached == null) {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client != null && client.world != null) {
                        cached = client.world.getRegistryManager().get(RegistryKeys.BIOME).getIds().stream()
                            .map(Identifier::toString)
                            .sorted(Comparator.naturalOrder())
                            .collect(Collectors.toList());
                        cachedBiomeIds = cached;
                        cachedBiomeIdSet = new HashSet<>(cached);
                    } else {
                        return List.of();
                    }
                }
            }
        }
        return cached;
    }
}
