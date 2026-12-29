package dev.buildpali.ai.logic.analysis;

import dev.buildpali.core.logic.analysis.MaterialClassifier.MaterialType;

import java.util.*;

/**
 * Analyzes architectural styles and suggests block palettes based on material composition.
 */
public final class BuildingStyleAnalyzer {

    private BuildingStyleAnalyzer() {}

    /**
     * 건축 스타일 분류
     */
    public enum BuildingStyle {
        MEDIEVAL("medieval", "Medieval", MaterialType.STONE, MaterialType.WOOD),
        MODERN("modern", "Modern", MaterialType.CONCRETE, MaterialType.GLASS),
        RUSTIC("rustic", "Rustic", MaterialType.WOOD, MaterialType.NATURAL),
        INDUSTRIAL("industrial", "Industrial", MaterialType.METAL, MaterialType.STONE),
        JAPANESE("japanese", "Japanese", MaterialType.WOOD, MaterialType.NATURAL),
        FANTASY("fantasy", "Fantasy", MaterialType.DECORATIVE, MaterialType.STONE),
        NATURAL("natural", "Nature", MaterialType.NATURAL, MaterialType.WOOD),
        MIXED("mixed", "Mixed", MaterialType.UNKNOWN);

        private final String id;
        private final String displayName;
        private final MaterialType[] primaryMaterials;

        BuildingStyle(String id, String displayName, MaterialType... primaryMaterials) {
            this.id = id;
            this.displayName = displayName;
            this.primaryMaterials = primaryMaterials;
        }

        public String getId() { return id; }
        public String getDisplayName() { return displayName; }
        public MaterialType[] getPrimaryMaterials() { return primaryMaterials; }
    }

    /**
     * Estimates architectural building style from material distribution.
     */
    public static BuildingStyle estimateStyle(Map<MaterialType, Integer> materialCounts) {
        if (materialCounts == null || materialCounts.isEmpty()) {
            return BuildingStyle.MIXED;
        }

        List<Map.Entry<MaterialType, Integer>> sorted = new ArrayList<>(materialCounts.entrySet());
        sorted.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        MaterialType primary = sorted.get(0).getKey();
        MaterialType secondary = sorted.size() > 1 ? sorted.get(1).getKey() : MaterialType.UNKNOWN;

        int total = materialCounts.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return BuildingStyle.MIXED;

        int primaryCount = sorted.get(0).getValue();
        double primaryRatio = (double) primaryCount / total;

        // 주요 재료가 70% 이상이면 그에 맞는 스타일
        if (primaryRatio > 0.7) {
            if (primary == MaterialType.STONE) {
                return BuildingStyle.MEDIEVAL;
            }
            if (primary == MaterialType.WOOD) {
                return BuildingStyle.RUSTIC;
            }
            if (primary == MaterialType.CONCRETE) {
                return BuildingStyle.MODERN;
            }
            if (primary == MaterialType.NATURAL) {
                return BuildingStyle.NATURAL;
            }
        }

        // 조합으로 스타일 추정
        if (primary == MaterialType.STONE && secondary == MaterialType.WOOD) {
            return BuildingStyle.MEDIEVAL;
        }
        if (primary == MaterialType.CONCRETE && secondary == MaterialType.GLASS) {
            return BuildingStyle.MODERN;
        }
        if (primary == MaterialType.WOOD && secondary == MaterialType.NATURAL) {
            return BuildingStyle.RUSTIC;
        }
        if (primary == MaterialType.METAL && secondary == MaterialType.STONE) {
            return BuildingStyle.INDUSTRIAL;
        }
        if (primary == MaterialType.WOOD && secondary == MaterialType.DECORATIVE) {
            return BuildingStyle.JAPANESE;
        }

        return BuildingStyle.MIXED;
    }

    /**
     * Formats material distribution into a human-readable summary string (e.g. "stone(60%) wood(30%)").
     */
    public static String formatMaterialSummary(Map<MaterialType, Integer> materialCounts) {
        if (materialCounts == null) return "empty";
        int total = materialCounts.values().stream().mapToInt(Integer::intValue).sum();
        if (total == 0) {
            return "empty";
        }

        StringBuilder sb = new StringBuilder();
        materialCounts.entrySet().stream()
            .filter(e -> e.getKey() != MaterialType.UNKNOWN)
            .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
            .limit(3)
            .forEach(e -> {
                if (sb.length() > 0) sb.append(" ");
                int percent = (e.getValue() * 100) / total;
                sb.append(e.getKey().getId()).append("(").append(percent).append("%)");
            });

        return sb.toString();
    }

    /**
     * Suggests block palettes matching a given building style.
     */
    public static List<String> suggestBlocks(BuildingStyle style) {
        Map<BuildingStyle, List<String>> suggestions = new HashMap<>();

        suggestions.put(BuildingStyle.MEDIEVAL, Arrays.asList(
            "stone_bricks", "cobblestone", "oak_log", "spruce_log", "oak_planks"
        ));
        suggestions.put(BuildingStyle.MODERN, Arrays.asList(
            "white_concrete", "black_concrete", "glass", "iron_block", "quartz_block"
        ));
        suggestions.put(BuildingStyle.RUSTIC, Arrays.asList(
            "oak_log", "spruce_log", "oak_planks", "cobblestone", "dirt"
        ));
        suggestions.put(BuildingStyle.INDUSTRIAL, Arrays.asList(
            "iron_block", "stone", "cobblestone", "iron_bars", "chain"
        ));
        suggestions.put(BuildingStyle.JAPANESE, Arrays.asList(
            "dark_oak_log", "dark_oak_planks", "stone", "cherry_log", "bamboo"
        ));
        suggestions.put(BuildingStyle.FANTASY, Arrays.asList(
            "purpur_block", "end_stone_bricks", "prismarine", "sea_lantern", "glowstone"
        ));
        suggestions.put(BuildingStyle.NATURAL, Arrays.asList(
            "oak_log", "dirt", "grass_block", "moss_block", "leaves"
        ));

        return suggestions.getOrDefault(style, Arrays.asList("stone", "oak_planks"));
    }
}
